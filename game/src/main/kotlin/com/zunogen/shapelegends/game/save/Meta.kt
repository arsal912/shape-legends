package com.zunogen.shapelegends.game.save

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToLong

// ---- Daily login (S13) --------------------------------------------------------------------------

object DailyLogin {
    enum class DayState { Claimed, Missed, Today, Future }

    /** The 7-day calendar starts on the player's first day and repeats every 7 days after that. */
    fun cycleStart(day: Long, firstDay: Long): Long = firstDay + Math.floorDiv(day - firstDay, 7L) * 7

    fun reward(dayIndex: Int, weeksPlayed: Int, b: Balance): RewardSpec {
        val base = b.economy.dailyLogin[dayIndex.coerceIn(0, 6)]
        val k = 1 + b.economy.dailyLoginScalePerWeek * weeksPlayed.coerceAtMost(20)
        return base.copy(coins = (base.coins * k).roundToLong(), gems = (base.gems * k).roundToLong(), essence = (base.essence * k).roundToLong())
    }

    fun states(s: SaveState, day: Long, week: Long): List<DayState> {
        val claimed = if (s.login.weekKey == week) s.login.claimedDays else emptySet()
        val today = (day - week).toInt()
        return List(7) { i ->
            when {
                i in claimed -> DayState.Claimed
                i < today -> DayState.Missed
                i == today -> DayState.Today
                else -> DayState.Future
            }
        }
    }

    fun available(s: SaveState, day: Long, week: Long): Boolean = states(s, day, week)[(day - week).toInt().coerceIn(0, 6)] == DayState.Today

    /** Claim id "login:<day>". Day 7 gives an Epic chest into the inventory. */
    fun claim(s: SaveState, day: Long, week: Long, b: Balance): SaveState {
        if (!available(s, day, week)) return s
        val i = (day - week).toInt()
        val weeksPlayed = (s.login.totalDays / 7)
        val r = reward(i, weeksPlayed, b)
        val x = Items.grantWithChests(s, r, b)
        val claimed = (if (s.login.weekKey == week) s.login.claimedDays else emptySet()) + i
        val streak = if (s.login.lastDay == day - 1) s.login.streak + 1 else 1
        return x.copy(login = LoginState(lastDay = day, streak = streak, totalDays = s.login.totalDays + 1, weekKey = week, claimedDays = claimed),
            stats = x.stats.copy(playDays = x.stats.playDays + 1))
    }
}

// ---- Items and chests (S83, S84) ----------------------------------------------------------------

object Items {
    fun add(s: SaveState, key: String, n: Long): SaveState = s.copy(items = s.items + (key to Wallet.sat(s.item(key), n)))

    fun use(s: SaveState, key: String): SaveState? = if (s.item(key) <= 0) null else s.copy(items = s.items + (key to s.item(key) - 1))

    enum class ChestKind(val key: String, val label: String) {
        Free("chest:free", "Free chest"), Epic("chest:epic", "Epic chest"), Bonus("chest:bonus", "Bonus chest"), Legendary("chest:legendary", "Legendary chest"),
    }

    /** Grants a reward, putting any chests in it into the inventory. */
    fun grantWithChests(s: SaveState, r: RewardSpec, b: Balance): SaveState {
        var x = GameLogic.grant(s, r, b)
        if (r.chests > 0) x = add(x, ChestKind.Epic.key, r.chests.toLong())
        if (r.legendaryChests > 0) x = add(x, ChestKind.Legendary.key, r.legendaryChests.toLong())
        if (r.bonusChests > 0) x = add(x, ChestKind.Bonus.key, r.bonusChests.toLong())
        return x
    }

    @Serializable
    data class ChestLoot(val reward: RewardSpec, val shapeId: Long = 0, val sweep: Long = 0)

    /** Opens one chest of [kind] from the inventory. Contents scale with account level. Returns the new state and what was inside. */
    fun openChest(s: SaveState, kind: ChestKind, now: Long, b: Balance): Pair<SaveState, ChestLoot>? {
        val x0 = use(s, kind.key) ?: return null
        val idx = s.shop.chestsOpened
        val r = SplitMix64(SplitMix64.seedFor(s.installSalt, "chest", idx.toLong(), 1))
        val lv = s.profile.level.toDouble()
        val g = 1 + lv / 10
        val reward = when (kind) {
            ChestKind.Free -> RewardSpec(coins = (400 * g).roundToLong() + r.nextInt(200), gems = 5L + r.nextInt(10), cores = if (r.nextDouble() < 0.35) 1 else 0)
            ChestKind.Epic -> RewardSpec(coins = (1500 * g).roundToLong(), gems = 40, cores = 2, essence = (40 * g).roundToLong())
            ChestKind.Bonus -> RewardSpec(coins = (800 * g).roundToLong(), gems = 10, essence = (20 * g).roundToLong())
            ChestKind.Legendary -> RewardSpec(coins = (4000 * g).roundToLong(), gems = 100, cores = 5, essence = (120 * g).roundToLong())
        }
        var x = GameLogic.grant(x0, reward, b)
        var shapeId = 0L
        val wantsShape = kind == ChestKind.Epic || kind == ChestKind.Legendary || r.nextDouble() < (if (kind == ChestKind.Free) 0.3 else 0.5)
        if (wantsShape && x.shapes.size < x.slots) {
            val rarity = when (kind) {
                ChestKind.Legendary -> if (r.nextDouble() < 0.1) Rarity.Mythic else Rarity.Legendary
                ChestKind.Epic -> if (r.nextDouble() < 0.15) Rarity.Legendary else Rarity.Epic
                else -> if (r.nextDouble() < 0.3) Rarity.Rare else Rarity.Common
            }
            val (x2, sh) = GameLogic.addShape(x, GenomeGenerator.generate(r.nextSeed32(), forceRarity = rarity), now)
            x = x2; shapeId = sh.id
        }
        val sweep = if (r.nextDouble() < 0.4) 1L else 0L
        if (sweep > 0) x = add(x, "sweep", sweep)
        return x.copy(shop = x.shop.copy(chestsOpened = idx + 1)) to ChestLoot(reward, shapeId, sweep)
    }
}

// ---- Quests (S80) -------------------------------------------------------------------------------

@Serializable
data class Quest(val id: String, val text: String, val metric: String, val goal: Long, val points: Int, val coins: Long, val link: String)

object Quests {
    private val DAILY = listOf(
        Quest("win3", "Win 3 battles", Metric.WINS, 3, 20, 300, "battle"),
        Quest("skills5", "Use 5 skills", Metric.SKILLS_USED, 5, 10, 200, "battle"),
        Quest("pg3", "Land 3 Perfect Guards", Metric.PERFECT_GUARDS, 3, 20, 300, "battle"),
        Quest("forge1", "Forge 1 Shape", Metric.FORGED, 1, 20, 300, "forge"),
        Quest("chal1", "Clear 1 challenge", Metric.CHALLENGES, 1, 20, 300, "challenges"),
        Quest("lvl1", "Level up any Shape", Metric.LEVELS, 1, 10, 200, "collection"),
        Quest("stage2", "Clear 2 campaign stages", Metric.STAGES, 2, 20, 300, "campaign"),
        Quest("ult2", "Use 2 Ultimates", Metric.ULT_USE, 2, 10, 200, "battle"),
        Quest("tower2", "Climb 2 Tower floors", Metric.TOWER, 2, 20, 300, "tower"),
        Quest("arena2", "Win 2 Arena fights", Metric.ARENA, 2, 20, 300, "arena"),
        Quest("battle5", "Fight 5 battles", Metric.BATTLES, 5, 10, 200, "battle"),
        Quest("combo10", "Reach a 10-hit combo", Metric.COMBO10, 1, 10, 200, "battle"),
    )
    private val WEEKLY = listOf(
        Quest("win25", "Win 25 battles", Metric.WINS, 25, 30, 1500, "battle"),
        Quest("stage10", "Clear 10 campaign stages", Metric.STAGES, 10, 30, 1500, "campaign"),
        Quest("combo30", "Reach a 30-hit combo", Metric.COMBO30, 1, 20, 1000, "battle"),
        Quest("fuse2", "Fuse 2 Shapes", Metric.FUSED, 2, 30, 1500, "fusion"),
        Quest("arena10", "Win 10 Arena fights", Metric.ARENA, 10, 30, 1500, "arena"),
        Quest("stars30", "Earn 30 campaign stars", Metric.STARS, 30, 30, 1500, "campaign"),
        Quest("forge10", "Forge 10 Shapes", Metric.FORGED, 10, 30, 1500, "forge"),
        Quest("tower10", "Climb 10 Tower floors", Metric.TOWER, 10, 30, 1500, "tower"),
    )
    /** Activity-point chest thresholds and their reward. */
    val CHESTS = listOf(20, 40, 60, 80, 100)
    val CHEST_REWARD = RewardSpec(coins = 1000, gems = 10)

    /** Quests whose feature is open; link keys map to feature gates. */
    private fun open(q: Quest, s: SaveState, b: Balance): Boolean = when (q.link) {
        "forge" -> s.campaign.next >= b.features.forge
        "challenges" -> s.campaign.next >= b.features.challenges
        "tower" -> s.campaign.next >= b.features.tower
        "arena" -> s.campaign.next >= b.features.arena
        "fusion" -> s.campaign.next >= b.features.fusion
        else -> true
    }

    fun daily(s: SaveState, day: Long, b: Balance): List<Quest> {
        val r = SplitMix64(SplitMix64.seedFor(s.installSalt, "quests-d", day, 1))
        val pool = DAILY.filter { open(it, s, b) }.toMutableList()
        val fixed = listOf(pool.first { it.id == "win3" })
        pool.removeAll(fixed)
        return fixed + List(5.coerceAtMost(pool.size)) { pool.removeAt(r.nextInt(pool.size)) }
    }

    fun weekly(s: SaveState, week: Long, b: Balance): List<Quest> {
        val r = SplitMix64(SplitMix64.seedFor(s.installSalt, "quests-w", week, 1))
        val pool = WEEKLY.filter { open(it, s, b) }.toMutableList()
        return List(6.coerceAtMost(pool.size)) { pool.removeAt(r.nextInt(pool.size)) }
    }

    fun progress(s: SaveState, q: Quest, weekly: Boolean, day: Long, week: Long): Long {
        val fresh = if (weekly) s.quests.weekKey == week else s.quests.dayKey == day
        return if (!fresh) 0 else (s.quests.progress["${if (weekly) "w" else "d"}:${q.metric}"] ?: 0)
    }

    fun claimKey(q: Quest, weekly: Boolean, day: Long, week: Long) = if (weekly) "w:$week:${q.id}" else "d:$day:${q.id}"

    fun claimed(s: SaveState, key: String) = key in s.quests.claimed

    fun points(s: SaveState, day: Long, b: Balance): Int =
        daily(s, day, b).filter { claimed(s, claimKey(it, false, day, 0)) }.sumOf { it.points }

    /** Claim id = the quest's claim key. */
    fun claim(s: SaveState, q: Quest, weekly: Boolean, day: Long, week: Long, b: Balance): SaveState {
        val key = claimKey(q, weekly, day, week)
        if (claimed(s, key) || progress(s, q, weekly, day, week) < q.goal) return s
        val x = GameLogic.grant(s, RewardSpec(coins = q.coins, seasonXp = q.points * 5L), b)
        return x.copy(quests = x.quests.copy(claimed = x.quests.claimed + key))
    }

    fun claimChest(s: SaveState, threshold: Int, day: Long, b: Balance): SaveState {
        val key = "d:$day:chest:$threshold"
        if (claimed(s, key) || points(s, day, b) < threshold) return s
        val x = GameLogic.grant(s, CHEST_REWARD, b)
        return x.copy(quests = x.quests.copy(claimed = x.quests.claimed + key))
    }

    fun readyCount(s: SaveState, day: Long, week: Long, b: Balance): Int =
        daily(s, day, b).count { !claimed(s, claimKey(it, false, day, week)) && progress(s, it, false, day, week) >= it.goal } +
            weekly(s, week, b).count { !claimed(s, claimKey(it, true, day, week)) && progress(s, it, true, day, week) >= it.goal }
}

// ---- Achievements (S81) -------------------------------------------------------------------------

data class Achievement(val id: String, val category: Int, val name: String, val desc: String, val value: (SaveState, Balance) -> Long)

object Achievements {
    val CATEGORIES = listOf("Battle", "Collection", "Progress", "Mastery")
    val ALL = listOf(
        Achievement("wins", 0, "Battle Winner", "win battles") { s, _ -> s.stats.wins },
        Achievement("combo", 0, "Combo Artist", "best combo") { s, _ -> s.stats.maxCombo.toLong() },
        Achievement("pg", 0, "Perfect Defender", "Perfect Guards") { s, _ -> s.stats.perfectGuards },
        Achievement("ultko", 0, "Ultimate Finisher", "KOs with an Ultimate") { s, _ -> s.stats.ultimateKos },
        Achievement("found", 1, "Shape Hunter", "Shapes found") { s, _ -> s.stats.shapesFound },
        Achievement("forged", 1, "Forge Master", "Shapes forged") { s, _ -> s.stats.forged },
        Achievement("fused", 1, "Fusion Scientist", "fusions") { s, _ -> s.stats.fused },
        Achievement("legend", 1, "Legend Keeper", "Legendary Shapes") { s, _ -> s.shapes.count { it.genome.rarity >= Rarity.Legendary }.toLong() },
        Achievement("stages", 2, "Campaign Hero", "stages cleared") { s, _ -> s.campaign.next },
        Achievement("tower", 2, "Tower Climber", "best floor") { s, _ -> s.tower.best },
        Achievement("stars", 2, "Star Collector", "campaign stars") { s, _ -> s.campaign.totalStars },
        Achievement("seasons", 2, "Season Veteran", "seasons played") { s, _ -> s.stats.seasonsPlayed },
        Achievement("adv", 3, "Element Expert", "advantage hits") { s, _ -> s.stats.advantageHits },
        Achievement("flawless", 3, "Untouchable", "flawless wins") { s, _ -> s.stats.flawlessWins },
        Achievement("tag", 3, "Tag Master", "tag-in strikes") { s, _ -> s.stats.tagStrikes },
        Achievement("bighit", 3, "Big Numbers", "highest single hit") { s, _ -> s.stats.bestHit },
    )

    /** Infinite tiers: 10, 25, 50, 100, 250, 500, … Tier k (0-based) needs threshold(k). */
    fun threshold(k: Int): Long {
        val base = longArrayOf(10, 25, 50)[k % 3]
        val exp = k / 3
        return if (exp >= 17) Long.MAX_VALUE else base * 10.0.pow(exp).toLong()
    }

    /** Tiers reached by [value]. */
    fun reached(value: Long): Int { var k = 0; while (k < 60 && value >= threshold(k)) k++; return k }

    fun gems(tier: Int): Long = 10L * (tier + 1)

    fun claimedTier(s: SaveState, a: Achievement) = s.achievements.claimedTier[a.id] ?: 0

    fun ready(s: SaveState, a: Achievement, b: Balance): Boolean = reached(a.value(s, b)) > claimedTier(s, a)

    /** Claims the next unclaimed tier. Claim id "ach:<id>:<tier>". */
    fun claim(s: SaveState, a: Achievement, b: Balance): SaveState {
        val next = claimedTier(s, a)
        if (reached(a.value(s, b)) <= next) return s
        val x = GameLogic.grant(s, RewardSpec(gems = gems(next)), b)
        return x.copy(achievements = x.achievements.copy(claimedTier = x.achievements.claimedTier + (a.id to next + 1)))
    }

    fun readyCount(s: SaveState, b: Balance) = ALL.count { ready(s, it, b) }
}

// ---- Inbox (S14) --------------------------------------------------------------------------------

object Inbox {
    fun add(s: SaveState, title: String, body: String, reward: RewardSpec, now: Long, kind: String = "gift"): SaveState =
        s.copy(inbox = (listOf(InboxItem(s.nextInboxId, title, body, reward, now, kind = kind)) + s.inbox).take(100), nextInboxId = s.nextInboxId + 1)

    private fun hasReward(r: RewardSpec) = r != RewardSpec()

    /** Claim id "inbox:<id>". Messages without a reward are just marked read. */
    fun claim(s: SaveState, id: Long, b: Balance): SaveState {
        val item = s.inbox.firstOrNull { it.id == id && !it.claimed } ?: return s
        val x = Items.grantWithChests(s, item.reward, b)
        return x.copy(inbox = x.inbox.map { if (it.id == id) it.copy(claimed = true) else it })
    }

    fun claimAll(s: SaveState, b: Balance): SaveState = s.inbox.filter { !it.claimed }.fold(s) { acc, it -> claim(acc, it.id, b) }

    fun unread(s: SaveState) = s.inbox.count { !it.claimed }

    fun claimable(s: SaveState) = s.inbox.count { !it.claimed && hasReward(it.reward) }
}

// ---- Shop (S82, S85) ----------------------------------------------------------------------------

@Serializable
data class Deal(val index: Int, val label: String, val save: String, val price: Long, val reward: RewardSpec, val item: String? = null, val itemCount: Long = 0)

object Shop {
    fun deals(s: SaveState, day: Long): List<Deal> {
        val r = SplitMix64(SplitMix64.seedFor(s.installSalt, "shop", day, 1))
        val g = 1 + s.profile.level / 10.0
        val pool = listOf(
            Deal(0, "3 Forge Cores", "Save 40%", 54, RewardSpec(cores = 3)),
            Deal(0, "${Math.round(5000 * g)} Coins", "Save 25%", 38, RewardSpec(coins = (5000 * g).roundToLong())),
            Deal(0, "${Math.round(200 * g)} Essence", "Save 30%", 40, RewardSpec(essence = (200 * g).roundToLong())),
            Deal(0, "3 Sweep Tickets", "Save 35%", 30, RewardSpec(), "sweep", 3),
            Deal(0, "2 Boosts +10%", "Save 20%", 45, RewardSpec(), "boost", 2),
            Deal(0, "Double Coins 30 min", "Save 30%", 35, RewardSpec(), "doubleCoins", 1),
        ).toMutableList()
        return List(3) { i -> pool.removeAt(r.nextInt(pool.size)).copy(index = i) }
    }

    fun sold(s: SaveState, day: Long): Set<Int> = if (s.shop.dayKey == day) s.shop.sold else emptySet()

    fun buyDeal(s: SaveState, deal: Deal, day: Long, b: Balance): OpResult {
        if (deal.index in sold(s, day)) return OpResult.Refused(Reason.Empty)
        if (s.wallet.gems < deal.price) return OpResult.Refused(Reason.NotEnoughGems)
        var x = s.copy(wallet = s.wallet.pay(Cost(gems = deal.price)))
        x = GameLogic.grant(x, deal.reward, b)
        if (deal.item != null) x = Items.add(x, deal.item, deal.itemCount)
        return OpResult.Ok(x.copy(shop = x.shop.copy(dayKey = day, sold = sold(s, day) + deal.index)))
    }

    enum class Exchange(val label: String, val sub: String) { Coins("10,000 Coins", "for 100 Gems"), Cores("5 Forge Cores", "for 150 Gems"), Slots("+10 Shape slots", "for 400 Gems"), Tickets("5 Arena Tickets", "for 30 Gems") }

    fun exchangePrice(e: Exchange, b: Balance): Long = when (e) {
        Exchange.Coins -> b.economy.gemsToCoinsGems
        Exchange.Cores -> b.economy.gemsToCoresGems
        Exchange.Slots -> b.economy.slotExpansionGems
        Exchange.Tickets -> b.economy.arenaTicketGems
    }

    fun exchange(s: SaveState, e: Exchange, b: Balance): OpResult {
        val price = exchangePrice(e, b)
        if (s.wallet.gems < price) return OpResult.Refused(Reason.NotEnoughGems)
        val x = s.copy(wallet = s.wallet.pay(Cost(gems = price)))
        return OpResult.Ok(
            when (e) {
                Exchange.Coins -> GameLogic.grant(x, RewardSpec(coins = b.economy.gemsToCoinsCoins), b)
                Exchange.Cores -> GameLogic.grant(x, RewardSpec(cores = b.economy.gemsToCoresCores), b)
                Exchange.Slots -> x.copy(slots = x.slots + b.economy.slotExpansion)
                Exchange.Tickets -> GameLogic.grant(x, RewardSpec(tickets = b.arena.ticketPack.toLong()), b)
            },
        )
    }

    fun freeChestReady(s: SaveState, now: Long) = now >= s.shop.freeChestAt

    /** Takes the free chest (every few hours) into the inventory and opens it. */
    fun takeFreeChest(s: SaveState, now: Long, b: Balance): SaveState? {
        if (!freeChestReady(s, now)) return null
        val x = Items.add(s, "chest:free", 1)
        return x.copy(shop = x.shop.copy(freeChestAt = now + b.economy.freeChestHours * 3_600_000L))
    }
}
