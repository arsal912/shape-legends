package com.zunogen.shapelegends.game.save

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.content.SeasonGenerator
import com.zunogen.shapelegends.game.content.SeasonMission
import com.zunogen.shapelegends.game.content.SeasonSpec
import com.zunogen.shapelegends.game.model.Element
import kotlinx.serialization.Serializable

/** What S74 shows after a season ends. Kept until the player has seen it. */
@Serializable
data class SeasonSummary(
    val index: Long,
    val name: String,
    val element: Element,
    val rank: Int,
    val entries: Int,
    val tier: Int,
    val wins: Long,
    val towerBest: Long,
    val lines: List<SummaryLine>,
)

@Serializable
data class SummaryLine(val label: String, val why: String, val kind: String)

/** Season pass, weekly missions, the local rival board and the season rollover. */
object SeasonLogic {
    fun current(s: SaveState, day: Long, b: Balance): SeasonSpec =
        SeasonGenerator.generate(SeasonGenerator.indexFor(day, b), s.installSalt, b)

    fun tier(s: SaveState, b: Balance): Int = SeasonGenerator.tier(s.season.xp, b)

    // ---- Pass (S71) ----

    fun readyTiers(s: SaveState, b: Balance): List<Int> =
        (1..minOf(tier(s, b), b.season.passTiers)).filter { it !in s.season.claimed }

    fun readyBonus(s: SaveState, b: Balance): Int =
        ((tier(s, b) - b.season.passTiers).coerceAtLeast(0) - s.season.bonusClaimed).coerceAtLeast(0)

    fun readyCount(s: SaveState, b: Balance): Int = readyTiers(s, b).size + readyBonus(s, b)

    fun claimTier(s: SaveState, t: Int, b: Balance): SaveState {
        if (t !in readyTiers(s, b)) return s
        val x = Items.grantWithChests(s, SeasonGenerator.passTier(t, b).reward, b)
        return x.copy(season = x.season.copy(claimed = x.season.claimed + t))
    }

    /** Every bonus tier reached past the last one gives a bonus chest. */
    fun claimBonus(s: SaveState, b: Balance): SaveState {
        val n = readyBonus(s, b)
        if (n <= 0) return s
        val x = Items.grantWithChests(s, RewardSpec(bonusChests = n), b)
        return x.copy(season = x.season.copy(bonusClaimed = x.season.bonusClaimed + n))
    }

    fun claimAllPass(s: SaveState, b: Balance): SaveState = claimBonus(readyTiers(s, b).fold(s) { acc, t -> claimTier(acc, t, b) }, b)

    // ---- Missions (S72) ----

    /** Season weeks start on the season's Monday, so they match the quest week key. */
    fun weekIndex(day: Long, spec: SeasonSpec): Int = ((day - spec.startDay) / 7).toInt().coerceIn(0, 3)
    fun weekKey(day: Long, spec: SeasonSpec): Long = spec.startDay + weekIndex(day, spec) * 7L

    fun unlocked(s: SaveState, b: Balance): (String) -> Boolean = { f ->
        val gate = when (f) {
            "forge" -> b.features.forge; "tower" -> b.features.tower; "challenges" -> b.features.challenges
            "arena" -> b.features.arena; "fusion" -> b.features.fusion; else -> 0
        }
        s.campaign.next >= gate
    }

    fun missions(s: SaveState, day: Long, b: Balance): List<SeasonMission> {
        val spec = current(s, day, b)
        return SeasonGenerator.missions(spec.index, weekIndex(day, spec), s.installSalt, b, unlocked(s, b))
    }

    fun progress(s: SaveState, m: SeasonMission, week: Long): Long = s.season.missionProgress["w$week:${m.metric}"] ?: 0

    fun claimed(s: SaveState, m: SeasonMission, week: Long): Boolean = "w$week:${m.id}" in s.season.missionsClaimed

    fun missionReady(s: SaveState, m: SeasonMission, week: Long): Boolean = progress(s, m, week) >= m.goal && !claimed(s, m, week)

    fun claimMission(s: SaveState, m: SeasonMission, week: Long, b: Balance): SaveState {
        if (!missionReady(s, m, week)) return s
        val x = GameLogic.grant(s, RewardSpec(seasonXp = m.xp), b)
        // Only this week's claims are kept.
        val keep = x.season.missionsClaimed.filter { it.startsWith("w$week:") }.toSet()
        return x.copy(season = x.season.copy(missionsClaimed = keep + "w$week:${m.id}"))
    }

    fun claimAllMissions(s: SaveState, day: Long, b: Balance): SaveState {
        val week = weekKey(day, current(s, day, b))
        return missions(s, day, b).fold(s) { acc, m -> claimMission(acc, m, week, b) }
    }

    fun missionsReady(s: SaveState, day: Long, b: Balance): Int {
        val week = weekKey(day, current(s, day, b))
        return missions(s, day, b).count { missionReady(s, it, week) }
    }

    // ---- Rivals (S73) ----

    data class Entry(val rank: Int, val name: String, val avatarSeed: Long, val element: Element, val score: Long, val me: Boolean)

    /** The board [days] into the season: 50 rivals plus you, highest score first (ties go to you). */
    fun board(s: SaveState, spec: SeasonSpec, days: Double, myScore: Long, b: Balance, myName: String = s.profile.name, mySeed: Long = 0): List<Entry> {
        val rows = SeasonGenerator.rivals(spec.index, s.installSalt, b).map { Triple(it, SeasonGenerator.rivalScore(it, days), false) }
        val all = rows.map { (rv, sc, _) -> Entry(0, rv.name, rv.avatarSeed, rv.element, sc, false) } +
            Entry(0, myName, mySeed, spec.element, myScore, true)
        return all.sortedWith(compareByDescending<Entry> { it.score }.thenByDescending { it.me }).mapIndexed { i, e -> e.copy(rank = i + 1) }
    }

    fun rank(s: SaveState, spec: SeasonSpec, days: Double, myScore: Long, b: Balance): Int =
        1 + SeasonGenerator.rivals(spec.index, s.installSalt, b).count { SeasonGenerator.rivalScore(it, days) > myScore }

    // ---- Rollover ----

    /**
     * Brings the season up to date. When the season you played has ended: final rewards go to the
     * Inbox, the Arena rating eases back, and S74 then S75 are queued. If several seasons passed,
     * only the one you played is rewarded and the newest intro is shown. Also tracks the day start
     * for the rival board's "today" change. Idempotent.
     */
    fun sync(s: SaveState, day: Long, now: Long, b: Balance): SaveState {
        val idx = SeasonGenerator.indexFor(day, b)
        var x = s
        val st = s.season
        when {
            // First time: adopt the current season and keep any Season XP already earned.
            st.index < 0 -> x = x.copy(season = st.copy(index = idx, dayKey = day, dayStartXp = st.xp))
            st.index < idx -> {
                val old = SeasonGenerator.generate(st.index, s.installSalt, b)
                val played = st.xp > 0
                var summary: SeasonSummary? = null
                if (played) {
                    val finalRank = rank(s, old, b.season.lengthDays.toDouble(), st.xp, b)
                    val tier = tier(s, b)
                    val lines = ArrayList<SummaryLine>()
                    val rankReward = SeasonGenerator.endReward(finalRank)
                    val label = SeasonGenerator.END_TIERS.first { finalRank <= it.first }.second
                    x = Inbox.add(x, "Season ${old.number} · ${old.name}", "You finished #$finalRank of ${b.season.rivals + 1}. Here is your season-end reward.", rankReward, now, kind = "season")
                    lines += SummaryLine(rewardName(rankReward), if (label == "Everyone") "Season reward" else "$label rival", "rank")
                    // Pass rewards you reached but did not claim are not lost.
                    val unclaimed = readyTiers(s, b).fold(RewardSpec()) { acc, t -> acc.plus(SeasonGenerator.passTier(t, b).reward) }.plus(RewardSpec(bonusChests = readyBonus(s, b)))
                    if (unclaimed != RewardSpec()) {
                        x = Inbox.add(x, "Unclaimed pass rewards", "Rewards from ${old.name} pass tiers you reached.", unclaimed, now, kind = "season")
                        lines += SummaryLine(rewardName(unclaimed), "Pass tier $tier", "pass")
                    }
                    val badge = "${old.name} Veteran"
                    x = x.copy(profile = x.profile.copy(titles = x.profile.titles + badge), stats = x.stats.copy(seasonsPlayed = x.stats.seasonsPlayed + 1))
                    lines += SummaryLine("$badge title", "Played the season", "badge")
                    summary = SeasonSummary(old.index, old.name, old.element, finalRank, b.season.rivals + 1, tier, st.missionProgress["s:wins"] ?: 0, x.tower.best, lines)
                }
                x = ArenaLogic.softReset(x, b)
                x = x.copy(
                    season = SeasonState(
                        index = idx, pendingEnd = if (summary != null) old.index else -1, pendingIntro = idx,
                        dayKey = day, dayStartXp = 0,
                    ),
                    lastSeason = summary ?: x.lastSeason,
                )
            }
        }
        if (x.season.dayKey != day) x = x.copy(season = x.season.copy(dayKey = day, dayStartXp = x.season.xp))
        return x
    }

    fun rewardName(r: RewardSpec): String = buildList {
        if (r.legendaryChests > 0) add(if (r.legendaryChests == 1) "Legendary chest" else "${r.legendaryChests} Legendary chests")
        if (r.chests > 0) add(if (r.chests == 1) "Epic chest" else "${r.chests} Epic chests")
        if (r.bonusChests > 0) add(if (r.bonusChests == 1) "Bonus chest" else "${r.bonusChests} Bonus chests")
        if (r.gems > 0) add("${r.gems} Gems")
        if (r.cores > 0) add("${r.cores} Cores")
        if (r.coins > 0) add("%,d Coins".format(r.coins))
        if (r.essence > 0) add("${r.essence} Essence")
    }.take(2).joinToString(" + ").ifEmpty { "Rewards" }

    fun seenEnd(s: SaveState): SaveState = s.copy(season = s.season.copy(pendingEnd = -1))
    fun seenIntro(s: SaveState): SaveState = s.copy(season = s.season.copy(pendingIntro = -1, pendingEnd = -1))
}
