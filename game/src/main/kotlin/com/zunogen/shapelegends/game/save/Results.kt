package com.zunogen.shapelegends.game.save

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.content.BattleStats
import com.zunogen.shapelegends.game.content.Goal
import com.zunogen.shapelegends.game.content.Goals
import com.zunogen.shapelegends.game.model.Element
import kotlin.math.roundToLong

/** Quest, mission and achievement counters. Metric names are shared with the generators. */
object Metric {
    const val BATTLES = "battles"
    const val WINS = "wins"
    const val STAGES = "stages"
    const val TOWER = "tower"
    const val ARENA = "arena"
    const val FORGED = "forged"
    const val ULTIMATES = "ultimates"
    const val PERFECT_GUARDS = "perfectGuards"
    const val COMBO10 = "combo10"
    const val LEVELS = "levels"
    const val SKILLS = "skills"
    const val CHALLENGES = "challenges"
    const val FEATURED_WINS = "featuredWins"
    const val COINS_SPENT = "coinsSpent"
    const val KOS = "kos"
    const val COMBO30 = "combo30"
    const val SKILLS_USED = "skillsUsed"
    const val FUSED = "fused"
    const val STARS = "stars"
    const val ULT_USE = "ultimates"
}

object Progress {
    /** Adds [amount] to today's and this week's quest counters and to the season mission counters. */
    fun track(s: SaveState, metric: String, amount: Long, day: Long, week: Long): SaveState {
        if (amount <= 0) return s
        var q = s.quests
        if (q.dayKey != day || q.weekKey != week) {
            // New day or week: drop the counters of the period that ended.
            val keep = q.progress.filterKeys { k -> (k.startsWith("d:") && q.dayKey == day) || (k.startsWith("w:") && q.weekKey == week) }
            val claimed = q.claimed.filter { k -> (k.startsWith("d:$day:")) || (k.startsWith("w:$week:")) }.toSet()
            q = q.copy(dayKey = day, weekKey = week, progress = keep, claimed = claimed)
        }
        val p = q.progress.toMutableMap()
        p["d:$metric"] = Wallet.sat(p["d:$metric"] ?: 0, amount)
        p["w:$metric"] = Wallet.sat(p["w:$metric"] ?: 0, amount)
        // Season missions are weekly ("w<week>:metric"); season totals ("s:metric") feed the season-end screen.
        val sp = s.season.missionProgress.filterKeys { it.startsWith("s:") || it.startsWith("w$week:") }.toMutableMap()
        sp["w$week:$metric"] = Wallet.sat(sp["w$week:$metric"] ?: 0, amount)
        sp["s:$metric"] = Wallet.sat(sp["s:$metric"] ?: 0, amount)
        return s.copy(quests = q.copy(progress = p), season = s.season.copy(missionProgress = sp))
    }

    fun trackBattle(s: SaveState, st: BattleStats, day: Long, week: Long, featured: Boolean): SaveState {
        var x = track(s, Metric.BATTLES, 1, day, week)
        if (st.won) x = track(x, Metric.WINS, 1, day, week)
        if (st.won && featured) x = track(x, Metric.FEATURED_WINS, 1, day, week)
        x = track(x, Metric.ULTIMATES, st.ultimates.toLong(), day, week)
        x = track(x, Metric.PERFECT_GUARDS, st.perfectGuards.toLong(), day, week)
        x = track(x, Metric.KOS, st.kos.toLong(), day, week)
        if (st.maxCombo >= 10) x = track(x, Metric.COMBO10, 1, day, week)
        if (st.maxCombo >= 30) x = track(x, Metric.COMBO30, 1, day, week)
        x = track(x, Metric.SKILLS_USED, st.skillsUsed.toLong(), day, week)
        val ls = x.stats
        return x.copy(
            stats = ls.copy(
                battles = ls.battles + 1, wins = ls.wins + if (st.won) 1 else 0,
                losses = ls.losses + if (!st.won && !st.draw) 1 else 0, draws = ls.draws + if (st.draw) 1 else 0,
                kos = ls.kos + st.kos, maxCombo = maxOf(ls.maxCombo, st.maxCombo),
                perfectGuards = ls.perfectGuards + st.perfectGuards, ultimates = ls.ultimates + st.ultimates,
                ultimateKos = ls.ultimateKos + st.ultimateKos, advantageHits = ls.advantageHits + st.advantageHits,
                flawlessWins = ls.flawlessWins + if (st.won && st.fightersLost == 0 && st.hpPercent >= 100) 1 else 0,
                tagStrikes = ls.tagStrikes + st.tagStrikes, bestHit = maxOf(ls.bestHit, st.bestHit), skillsUsed = ls.skillsUsed + st.skillsUsed,
            ),
        )
    }
}

object Results {
    /** Stars earned: one per goal met. Goal 0 is always "Win". */
    fun stars(goals: List<Goal>, st: BattleStats): List<Boolean> = goals.map { Goals.met(it, st) }

    fun seasonXp(base: Long, teamElements: List<Element>, featured: Element?, b: Balance): Long =
        if (featured != null && featured in teamElements) (base * (1 + b.season.featuredBonus)).roundToLong() else base

    /**
     * Applies the outcome of a finished battle: rewards, stars, counters and the record shown on the
     * results screens. Call inside [GameLogic.claim] with "battle:<id>" so it runs exactly once.
     */
    fun finishBattle(
        s: SaveState, b: Balance, mode: String, key: String, battleId: Long, st: BattleStats,
        goals: List<Goal>, reward: RewardSpec, firstClearReward: RewardSpec?, featured: Element?,
        day: Long, week: Long, onWin: (SaveState) -> SaveState = { it }, onLoss: (SaveState) -> SaveState = { it },
        title: String = "", enemies: List<com.zunogen.shapelegends.game.procgen.Genome> = emptyList(),
    ): SaveState {
        val met = stars(goals, st)
        val starCount = if (st.won) met.count { it } else 0
        val team = s.teamShapes
        val featuredTeam = featured != null && team.any { it.genome.element == featured }
        var x = Progress.trackBattle(s, st, day, week, featuredTeam)
        var granted = RewardSpec()
        if (st.won) {
            val sx = seasonXp(reward.seasonXp, team.map { it.genome.element }, featured, b)
            granted = reward.copy(seasonXp = sx)
            if (firstClearReward != null) granted = granted.plus(firstClearReward)
            x = onWin(x)
        } else {
            x = onLoss(x)
        }
        val levelBefore = x.profile.level
        x = Items.grantWithChests(x, granted, b)
        if (x.profile.level > levelBefore) x = x.copy(flags = x.flags + "levelup:${x.profile.level}")
        val ids = team.map { it.id }.toSet()
        x = x.copy(shapes = x.shapes.map { if (it.id in ids) it.copy(battles = it.battles + 1, wins = it.wins + if (st.won) 1 else 0) else it })
        return x.copy(
            pendingBattle = null,
            flags = x.flags - GameLogic.BOOST_ACTIVE,
            lastResult = BattleRecord(
                id = battleId, mode = mode, key = key,
                outcome = if (st.won) "win" else if (st.draw) "draw" else "loss",
                stars = starCount, goals = if (st.won) met else met.map { false }, reward = granted,
                firstClear = st.won && firstClearReward != null,
                playerLevelUp = x.profile.level > levelBefore, newPlayerLevel = x.profile.level,
                durationSec = st.seconds, maxCombo = st.maxCombo, perfectGuards = st.perfectGuards, tags = st.tags,
                ultimates = st.ultimates, hpPercent = st.hpPercent,
                enemyHpPercent = st.enemyHpPercent, timeUp = st.timeUp, fromLevel = levelBefore, hits = st.hits, damage = st.damageDealt,
                title = title, ratingFrom = s.arena.rating, ratingTo = x.arena.rating, ratingDelta = x.arena.rating - s.arena.rating, enemies = enemies,
            ),
        )
    }

    /** Campaign stage bookkeeping for a win: stars, next stage, counters. */
    fun campaignWin(s: SaveState, index: Long, stars: Int, boss: Boolean, day: Long = -1, week: Long = -1): SaveState {
        val c = s.campaign
        val best = maxOf(c.stars[index] ?: 0, stars)
        val first = index == c.next
        val gained = (best - (c.stars[index] ?: 0)).toLong()
        val tracked = if (day >= 0) Progress.track(Progress.track(s, Metric.STARS, gained, day, week), Metric.STAGES, if (first) 1 else 0, day, week) else s
        return campaignWinInner(tracked, index, best, first, boss)
    }

    private fun campaignWinInner(s: SaveState, index: Long, best: Int, first: Boolean, boss: Boolean): SaveState {
        val c = s.campaign
        return s.copy(
            campaign = c.copy(stars = c.stars + (index to best), next = if (first) c.next + 1 else c.next, losses = c.losses - index),
            stats = s.stats.copy(stagesCleared = s.stats.stagesCleared + if (first) 1 else 0, bossesBeaten = s.stats.bossesBeaten + if (first && boss) 1 else 0),
        )
    }

    fun campaignLoss(s: SaveState, index: Long): SaveState =
        s.copy(campaign = s.campaign.copy(losses = s.campaign.losses + (index to ((s.campaign.losses[index] ?: 0) + 1))))
}

operator fun RewardSpec.plus(o: RewardSpec): RewardSpec = RewardSpec(
    coins = Wallet.sat(coins, o.coins), gems = Wallet.sat(gems, o.gems), essence = Wallet.sat(essence, o.essence),
    cores = Wallet.sat(cores, o.cores), tickets = Wallet.sat(tickets, o.tickets), seasonXp = Wallet.sat(seasonXp, o.seasonXp),
    playerXp = Wallet.sat(playerXp, o.playerXp), chests = chests + o.chests,
    legendaryChests = legendaryChests + o.legendaryChests, bonusChests = bonusChests + o.bonusChests,
)
