package com.zunogen.shapelegends.game.save

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.content.ArenaGenerator
import com.zunogen.shapelegends.game.content.ArenaOpponent
import com.zunogen.shapelegends.game.content.ChallengeGenerator
import com.zunogen.shapelegends.game.content.ChallengeKind
import com.zunogen.shapelegends.game.content.ChallengeSpec

/** Endless Tower bookkeeping. Floors are climbed in order and never replayed. */
object TowerLogic {
    fun win(s: SaveState, floor: Long, day: Long, week: Long): SaveState {
        if (floor != s.tower.next) return s
        val t = s.tower
        val x = s.copy(
            tower = t.copy(next = floor + 1, best = maxOf(t.best, floor)),
            stats = s.stats.copy(towerFloors = s.stats.towerFloors + 1),
        )
        return if (day >= 0) Progress.track(x, Metric.TOWER, 1, day, week) else x
    }
}

/** Arena tickets, opponents, Elo results and rank rewards. */
object ArenaLogic {
    fun freeTickets(s: SaveState, day: Long, b: Balance): Int =
        if (s.arena.ticketDay == day) (b.arena.ticketsPerDay - s.arena.ticketsUsed).coerceAtLeast(0) else b.arena.ticketsPerDay

    fun canFight(s: SaveState, day: Long, b: Balance): Boolean = freeTickets(s, day, b) > 0 || s.wallet.tickets > 0

    fun opponents(s: SaveState, day: Long, b: Balance): List<ArenaOpponent> =
        ArenaGenerator.opponents(s.arena.rating, s.arena.refreshIndex, day, s.installSalt, b)

    /** Uses a ticket (free ones first) and remembers the fight; null when there is none. */
    fun start(s: SaveState, opp: ArenaOpponent, day: Long, b: Balance): SaveState? {
        val a = s.arena
        val pending = ArenaPending(opp.name, opp.rating, opp.winDelta, opp.lossDelta)
        return when {
            freeTickets(s, day, b) > 0 -> s.copy(arena = a.copy(ticketDay = day, ticketsUsed = (if (a.ticketDay == day) a.ticketsUsed else 0) + 1, pending = pending))
            s.wallet.tickets > 0 -> s.copy(wallet = s.wallet.copy(tickets = s.wallet.tickets - 1), arena = a.copy(pending = pending))
            else -> null
        }
    }

    fun freeRefreshReady(s: SaveState, now: Long): Boolean = now >= s.arena.freeRefreshAt

    /** New opponents: free every few minutes, otherwise for Gems. */
    fun refresh(s: SaveState, now: Long, b: Balance): OpResult {
        val a = s.arena
        if (freeRefreshReady(s, now)) {
            return OpResult.Ok(s.copy(arena = a.copy(refreshIndex = a.refreshIndex + 1, freeRefreshAt = now + b.arena.freeRefreshMinutes * 60_000L)))
        }
        if (s.wallet.gems < b.arena.refreshGems) return OpResult.Refused(Reason.NotEnoughGems)
        return OpResult.Ok(s.copy(wallet = s.wallet.pay(Cost(gems = b.arena.refreshGems)), arena = a.copy(refreshIndex = a.refreshIndex + 1)))
    }

    /** Applies the pending fight's result. Called from the battle result and when a fight is abandoned. */
    fun finish(s: SaveState, won: Boolean, now: Long, b: Balance, day: Long = -1, week: Long = -1): SaveState {
        val a = s.arena
        val p = a.pending ?: return s
        val before = a.rating
        val after = if (won) before + p.winDelta else (before - p.lossDelta).coerceAtLeast(0)
        val rb = ArenaGenerator.rank(before, b)
        val ra = ArenaGenerator.rank(after, b)
        var x = s
        // First time at a rank: a reward for each newly reached one, sent to the Inbox.
        var gems = 0L
        if (ra.order > a.bestOrder && ra.order > rb.order) {
            for (o in (maxOf(a.bestOrder, rb.order) + 1)..ra.order) {
                gems += if (o > b.arena.tiers.size * 2L) b.arena.legendRewardGems else b.arena.divisionRewardGems
            }
            x = Inbox.add(x, "Arena: ${ra.name}", "You reached ${ra.name} for the first time. Here is your rank reward.", RewardSpec(gems = gems), now, kind = "arena")
        }
        val entry = ArenaLogEntry(now, p.opponent, won, after - before, after)
        x = x.copy(
            arena = a.copy(
                rating = after, peak = maxOf(a.peak, after), pending = null,
                refreshIndex = a.refreshIndex + 1,
                log = (listOf(entry) + a.log).take(b.arena.logSize),
                wins = a.wins + if (won) 1 else 0, losses = a.losses + if (won) 0 else 1,
                bestOrder = maxOf(a.bestOrder, ra.order),
                lastChange = if (ra.order != rb.order) ArenaChange(before, after, gems) else null,
            ),
            stats = x.stats.copy(arenaWins = x.stats.arenaWins + if (won) 1 else 0),
        )
        if (won && day >= 0) x = Progress.track(x, Metric.ARENA, 1, day, week)
        return x
    }

    fun winReward(rating: Int, b: Balance): RewardSpec {
        val tier = ArenaGenerator.rank(rating, b).order / 2
        return RewardSpec(coins = b.arena.winCoins + b.arena.winCoins * tier / 4, seasonXp = b.arena.winSeasonXp, playerXp = b.arena.winPlayerXp)
    }

    /** Season end: ratings above the start move halfway back toward it. */
    fun softReset(s: SaveState, b: Balance): SaveState {
        val r = s.arena.rating
        val start = b.arena.startRating
        val next = if (r > start) (start + (r - start) * b.arena.softResetFactor).toInt() else r
        return s.copy(arena = s.arena.copy(rating = next, refreshIndex = s.arena.refreshIndex + 1))
    }
}

/** Challenge completion per key: daily ids, weekly gauntlet progress and trial best times. */
object ChallengeLogic {
    fun done(s: SaveState, id: String) = id in s.challenges.done

    fun weeklyStep(s: SaveState, id: String) = s.challenges.weeklyProgress[id] ?: 0

    /** Best winning time in seconds for a trial, or null if not won yet. */
    fun trialBest(s: SaveState, id: String): Long? = s.challenges.trialBest[id]

    /** What a win pays right now: dailies and trials once, the gauntlet on its last boss. */
    fun rewardFor(s: SaveState, c: ChallengeSpec): RewardSpec = when {
        done(s, c.id) -> RewardSpec()
        c.kind == ChallengeKind.Weekly && weeklyStep(s, c.id) + 1 < c.steps -> RewardSpec(seasonXp = c.reward.seasonXp / c.steps, playerXp = c.reward.playerXp / c.steps)
        else -> c.reward
    }

    fun win(s: SaveState, c: ChallengeSpec, seconds: Int, day: Long, week: Long, b: Balance): SaveState {
        var ch = prune(s.challenges, day, week, b)
        var completed = false
        when (c.kind) {
            ChallengeKind.Daily -> if (c.id !in ch.done) { ch = ch.copy(done = ch.done + c.id); completed = true }
            ChallengeKind.Weekly -> {
                val step = (ch.weeklyProgress[c.id] ?: 0)
                if (step < c.steps) {
                    ch = ch.copy(weeklyProgress = ch.weeklyProgress + (c.id to step + 1))
                    if (step + 1 >= c.steps && c.id !in ch.done) { ch = ch.copy(done = ch.done + c.id); completed = true }
                }
            }
            ChallengeKind.Trial -> {
                val best = ch.trialBest[c.id]
                if (best == null || seconds < best) ch = ch.copy(trialBest = ch.trialBest + (c.id to seconds.toLong()))
                if (c.id !in ch.done) { ch = ch.copy(done = ch.done + c.id); completed = true }
            }
        }
        var x = s.copy(challenges = ch)
        if (completed) {
            x = x.copy(stats = x.stats.copy(challengesDone = x.stats.challengesDone + 1))
            if (day >= 0) x = Progress.track(x, Metric.CHALLENGES, 1, day, week)
        }
        return x
    }

    /** Keeps only keys that can still matter: today, this week and the current trial. */
    fun prune(c: ChallengeState, day: Long, week: Long, b: Balance): ChallengeState {
        val trial = "t:${ChallengeGenerator.trialBlock(day, b)}"
        fun live(id: String) = id.startsWith("d:$day:") || id == "w:$week" || id == trial
        return ChallengeState(
            done = c.done.filter(::live).toSet(),
            weeklyProgress = c.weeklyProgress.filterKeys(::live),
            trialBest = c.trialBest.filterKeys(::live),
        )
    }

    /** Open dailies today, for the Home badge. */
    fun openDailies(s: SaveState, day: Long, b: Balance): Int =
        ChallengeGenerator.daily(day, s.installSalt, b, s.campaign.next).count { !done(s, it.id) }
}
