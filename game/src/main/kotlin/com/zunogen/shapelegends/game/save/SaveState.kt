package com.zunogen.shapelegends.game.save

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.SkillGenerator
import com.zunogen.shapelegends.game.model.SkillSet
import com.zunogen.shapelegends.game.model.Stats
import com.zunogen.shapelegends.game.procgen.Genome
import kotlinx.serialization.Serializable

/**
 * The whole saved game. It is small (well under 1 MB with hundreds of Shapes) and is written
 * atomically after every meaningful change, together with the claim ledger, so a reward and the
 * record that it was claimed always land on disk together or not at all.
 */
@Serializable
data class SaveState(
    val formatVersion: Int = CURRENT_VERSION,
    val installSalt: Long,
    val createdAt: Long,
    val profile: Profile = Profile(),
    val wallet: Wallet = Wallet(),
    val shapes: List<OwnedShape> = emptyList(),
    val nextShapeId: Long = 1,
    /** Active team: up to three Shape ids, leader first. */
    val team: List<Long> = emptyList(),
    val presets: List<TeamPreset> = emptyList(),
    val slots: Int = 200,
    val campaign: CampaignState = CampaignState(),
    val tower: TowerState = TowerState(),
    val arena: ArenaState = ArenaState(),
    val season: SeasonState = SeasonState(),
    val quests: QuestState = QuestState(),
    val achievements: AchievementState = AchievementState(),
    val inbox: List<InboxItem> = emptyList(),
    val nextInboxId: Long = 1,
    val shop: ShopState = ShopState(),
    val login: LoginState = LoginState(),
    val forge: ForgeState = ForgeState(),
    val challenges: ChallengeState = ChallengeState(),
    /** The season that just ended, for S74. */
    val lastSeason: SeasonSummary? = null,
    val ftue: FtueState = FtueState(),
    val stats: LifetimeStats = LifetimeStats(),
    val discovered: Set<String> = emptySet(),
    /** One-time flags: feature unlocks seen, rate prompt, coach marks… */
    val flags: Set<String> = emptySet(),
    /** Exactly-once ledger. Bounded: time-keyed ids expire, see [Claims]. */
    val claims: List<String> = emptyList(),
    val pendingBattle: PendingBattle? = null,
    /** Shapes from the latest Forge pull (S52) and the latest Fusion child (S54). */
    val lastForged: List<Long> = emptyList(),
    val lastFused: Long = 0,
    val lastFusedParents: List<Genome> = emptyList(),
    val lastResult: BattleRecord? = null,
    val clock: ClockState = ClockState(),
    /** Consumable items: "sweep", "boost", "doubleCoins", chests "chest:epic", "chest:free", "chest:bonus". */
    val items: Map<String, Long> = emptyMap(),
    /** Wall time until which battle Coins are doubled. */
    val doubleCoinsUntil: Long = 0,
) {
    fun item(k: String): Long = items[k] ?: 0
    fun shape(id: Long): OwnedShape? = shapes.firstOrNull { it.id == id }
    val teamShapes: List<OwnedShape> get() = team.mapNotNull { shape(it) }
    val leader: OwnedShape? get() = teamShapes.firstOrNull() ?: shapes.firstOrNull()

    fun teamPower(b: Balance): Long = teamShapes.sumOf { it.power(b) }

    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class Profile(
    val name: String = "",
    val avatarShapeId: Long = 0,
    val title: String = "Shape Seeker",
    val frame: String = "Ember",
    val level: Int = 1,
    val xp: Long = 0,
    val titles: List<String> = listOf("Shape Seeker"),
)

/** Currencies. All arithmetic saturates: balances never wrap and never go negative. */
@Serializable
data class Wallet(
    val coins: Long = 0,
    val gems: Long = 0,
    val essence: Long = 0,
    val cores: Long = 0,
    val tickets: Long = 0,
) {
    fun canPay(c: Cost): Boolean = coins >= c.coins && gems >= c.gems && essence >= c.essence && cores >= c.cores && tickets >= c.tickets

    fun pay(c: Cost): Wallet {
        require(canPay(c)) { "insufficient funds" }
        return Wallet(coins - c.coins, gems - c.gems, essence - c.essence, cores - c.cores, tickets - c.tickets)
    }

    fun add(r: RewardSpec): Wallet = Wallet(
        sat(coins, r.coins), sat(gems, r.gems), sat(essence, r.essence), sat(cores, r.cores), sat(tickets, r.tickets),
    )

    companion object {
        fun sat(a: Long, b: Long): Long {
            val s = a + b
            return when {
                b > 0 && s < a -> Long.MAX_VALUE
                s < 0 -> 0
                else -> s
            }
        }
    }
}

@Serializable
data class Cost(val coins: Long = 0, val gems: Long = 0, val essence: Long = 0, val cores: Long = 0, val tickets: Long = 0)

@Serializable
data class OwnedShape(
    val id: Long,
    val genome: Genome,
    val level: Int = 1,
    val stars: Int = 0,
    /** Skill 1, Skill 2, Ultimate, Passive. */
    val skillLevels: List<Int> = listOf(1, 1, 1, 1),
    val skin: Int = 0,
    val locked: Boolean = false,
    val isNew: Boolean = true,
    val createdAt: Long = 0,
    val battles: Int = 0,
    val wins: Int = 0,
) {
    fun stats(b: Balance, boost: Double = 1.0): Stats = Formulas.stats(genome, level, stars, b, boost)
    fun power(b: Balance): Long = stats(b).power(b)
    fun levelCap(b: Balance): Int = Formulas.levelCap(stars, b)
    fun skillCap(b: Balance): Int = Formulas.skillCap(stars, b)
    val skills: SkillSet get() = SkillGenerator.generate(genome)
}

@Serializable
data class TeamPreset(val name: String, val ids: List<Long>)

@Serializable
data class CampaignState(
    /** Index of the next stage to beat (0 = stage 1-1). Everything below is cleared. */
    val next: Long = 0,
    /** Stars per stage index (0..3). Stored sparsely: only stages with stars. */
    val stars: Map<Long, Int> = emptyMap(),
    /** Losses per stage for the fairness boost. */
    val losses: Map<Long, Int> = emptyMap(),
    /** Chapter chest claims: "chapter:threshold". */
    val chests: Set<String> = emptySet(),
    val generatorVersion: Int = 1,
    val sweepDay: Long = -1,
    val sweepsUsed: Int = 0,
) {
    fun starsIn(chapter: Long, perChapter: Int): Int {
        val start = chapter * perChapter
        return (0 until perChapter).sumOf { stars[start + it] ?: 0 }
    }
    val totalStars: Long get() = stars.values.sumOf { it.toLong() }
}

@Serializable
data class TowerState(val best: Long = 0, val next: Long = 1, val attemptsDay: Long = -1, val attemptsUsed: Int = 0)

@Serializable
data class ArenaLogEntry(val at: Long, val opponent: String, val won: Boolean, val delta: Int, val rating: Int)

@Serializable
data class ArenaState(
    val rating: Int = 1000,
    val peak: Int = 1000,
    val refreshIndex: Long = 0,
    val ticketDay: Long = -1,
    val log: List<ArenaLogEntry> = emptyList(),
    val wins: Int = 0,
    val losses: Int = 0,
    /** Free daily tickets used on [ticketDay]. Extra tickets live in the wallet. */
    val ticketsUsed: Int = 0,
    val freeRefreshAt: Long = 0,
    /** Highest rank order ever reached; each new one sends a reward to the Inbox. */
    val bestOrder: Long = 0,
    /** The fight in progress, so a quit still costs the rating it would have lost. */
    val pending: ArenaPending? = null,
    /** Rank change from the last fight, shown once on S63. */
    val lastChange: ArenaChange? = null,
)

@Serializable
data class ArenaPending(val opponent: String, val rating: Int, val winDelta: Int, val lossDelta: Int)

@Serializable
data class ArenaChange(val fromRating: Int, val toRating: Int, val reward: Long = 0)

@Serializable
data class SeasonState(
    val index: Long = -1,
    val xp: Long = 0,
    /** Pass tiers claimed (1-based). Bonus tiers past the last one are counted in [bonusClaimed]. */
    val claimed: Set<Int> = emptySet(),
    val bonusClaimed: Int = 0,
    val missionProgress: Map<String, Long> = emptyMap(),
    val missionsClaimed: Set<String> = emptySet(),
    /** Season whose end screen still needs to be shown (S74), and the intro (S75). */
    val pendingEnd: Long = -1,
    val pendingIntro: Long = -1,
    val featuredWins: Int = 0,
    /** For the "▲ N today" rank change on S73: the day and the Season XP at its start. */
    val dayKey: Long = -1,
    val dayStartXp: Long = 0,
)

@Serializable
data class QuestState(
    val dayKey: Long = -1,
    val weekKey: Long = -1,
    val progress: Map<String, Long> = emptyMap(),
    val claimed: Set<String> = emptySet(),
)

@Serializable
data class AchievementState(
    /** Tier already claimed per achievement id (0 = none). */
    val claimedTier: Map<String, Int> = emptyMap(),
    val showcase: List<String> = emptyList(),
)

@Serializable
data class InboxItem(
    val id: Long,
    val title: String,
    val body: String,
    val reward: RewardSpec = RewardSpec(),
    val at: Long,
    val claimed: Boolean = false,
    val kind: String = "gift",
)

@Serializable
data class ShopState(
    val dayKey: Long = -1,
    val sold: Set<Int> = emptySet(),
    /** Wall time the free chest becomes available. */
    val freeChestAt: Long = 0,
    val chestsOpened: Int = 0,
)

@Serializable
data class LoginState(
    val lastDay: Long = -1,
    val streak: Int = 0,
    val totalDays: Int = 0,
    /** The Monday (epoch day) of the 7-day calendar on S13, and which of its days were claimed (0–6). */
    val weekKey: Long = -1,
    val claimedDays: Set<Int> = emptySet(),
)

@Serializable
data class ForgeState(val pity: Int = 0, val freeDay: Long = -1, val total: Long = 0, val fusions: Long = 0)

@Serializable
data class ChallengeState(
    val done: Set<String> = emptySet(),
    val weeklyProgress: Map<String, Int> = emptyMap(),
    val trialBest: Map<String, Long> = emptyMap(),
)

@Serializable
data class FtueState(
    val splashSeen: Boolean = false,
    val starterChosen: Boolean = false,
    val named: Boolean = false,
    val tutorialDone: Boolean = false,
    val tutorialSkipped: Boolean = false,
) {
    val complete: Boolean get() = starterChosen && named && (tutorialDone || tutorialSkipped)
}

@Serializable
data class LifetimeStats(
    val battles: Long = 0,
    val wins: Long = 0,
    val losses: Long = 0,
    val draws: Long = 0,
    val kos: Long = 0,
    val maxCombo: Int = 0,
    val perfectGuards: Long = 0,
    val ultimates: Long = 0,
    val forged: Long = 0,
    val fused: Long = 0,
    val recycled: Long = 0,
    val coinsEarned: Long = 0,
    val stagesCleared: Long = 0,
    val bossesBeaten: Long = 0,
    val towerFloors: Long = 0,
    val arenaWins: Long = 0,
    val challengesDone: Long = 0,
    val skillsUpgraded: Long = 0,
    val levelsGained: Long = 0,
    val ascensions: Long = 0,
    val playDays: Long = 0,
    val shapesFound: Long = 0,
    val ultimateKos: Long = 0,
    val advantageHits: Long = 0,
    val flawlessWins: Long = 0,
    val tagStrikes: Long = 0,
    val bestHit: Long = 0,
    val seasonsPlayed: Long = 0,
    val skillsUsed: Long = 0,
)

/** A battle that was started but not yet resolved. If the app dies, it is treated as abandoned. */
@Serializable
data class PendingBattle(val id: Long, val mode: String, val key: String, val startedAt: Long)

@Serializable
data class BattleRecord(
    val id: Long,
    val mode: String,
    val key: String,
    val outcome: String,
    val stars: Int,
    val goals: List<Boolean>,
    val reward: RewardSpec,
    val firstClear: Boolean,
    val xpShapes: Map<Long, Int> = emptyMap(),
    val playerLevelUp: Boolean = false,
    val newPlayerLevel: Int = 0,
    val durationSec: Int = 0,
    val maxCombo: Int = 0,
    val perfectGuards: Int = 0,
    val tags: Int = 0,
    val ultimates: Int = 0,
    val hpPercent: Int = 0,
    val ratingDelta: Int = 0,
    val enemyHpPercent: Int = 0,
    val timeUp: Boolean = false,
    val fromLevel: Int = 0,
    val hits: Int = 0,
    val damage: Long = 0,
    /** Mode label for result screens, e.g. "Floor 12" or a challenge name. */
    val title: String = "",
    val ratingFrom: Int = 0,
    val ratingTo: Int = 0,
    val enemies: List<com.zunogen.shapelegends.game.procgen.Genome> = emptyList(),
)

/** Clock-safety bookkeeping (see TimeGuard). */
@Serializable
data class ClockState(val lastTrustedWall: Long = 0, val suspicious: Boolean = false)
