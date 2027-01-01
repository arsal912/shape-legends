package com.zunogen.shapelegends.game.balance

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Every tuning value in the game. The defaults here are written to app/src/main/assets/balance/balance_v1.json
 * by `./gradlew :game:writeBalance`; the app loads that file, so tuning never needs a code change.
 * BalanceJsonInSyncTest fails if the asset and these defaults drift apart.
 */
@Serializable
data class Balance(
    val version: Int = 1,
    val engine: EngineBalance = EngineBalance(),
    val stats: StatBalance = StatBalance(),
    val economy: EconomyBalance = EconomyBalance(),
    val campaign: CampaignBalance = CampaignBalance(),
    val tower: TowerBalance = TowerBalance(),
    val arena: ArenaBalance = ArenaBalance(),
    val challenges: ChallengeBalance = ChallengeBalance(),
    val season: SeasonBalance = SeasonBalance(),
    val forge: ForgeBalance = ForgeBalance(),
    val fusion: FusionBalance = FusionBalance(),
    val features: FeatureGates = FeatureGates(),
) {
    companion object {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
        fun parse(text: String): Balance = json.decodeFromString(serializer(), text)
        fun Balance.toJson(): String = json.encodeToString(serializer(), this)
    }
}

@Serializable
data class EngineBalance(
    val ticksPerSecond: Int = 60,
    val roundSeconds: Int = 90,
    /** Frame data: startup / active / recovery. */
    val light: FrameData = FrameData(5, 3, 10),
    val finisher: FrameData = FrameData(12, 4, 20),
    val dash: FrameData = FrameData(3, 12, 6),
    val comboWindow: Int = 12,
    val hitstunLight: Int = 14,
    val hitstunFinisher: Int = 22,
    val blockstun: Int = 8,
    val knockdown: Int = 40,
    val getUpInvulnerable: Int = 30,
    val perfectGuardWindow: Int = 6,
    val perfectGuardCounterWindow: Int = 30,
    val perfectGuardEnergy: Int = 15,
    val ultimateFreeze: Int = 72,
    val ultimateCost: Int = 100,
    val energyPerHitDealt: Int = 5,
    val energyPerHitTaken: Int = 3,
    val energyPerSecond: Int = 2,
    val elementAdvantage: Double = 1.30,
    val elementDisadvantage: Double = 0.80,
    val critMultiplier: Double = 1.5,
    val comboScaling: List<Double> = listOf(1.0, 0.92, 0.85, 0.78, 0.72, 0.66, 0.6, 0.55, 0.5),
    val chipMultiplier: Double = 0.2,
    val varianceMin: Double = 0.95,
    val varianceMax: Double = 1.05,
    val tagCooldownSeconds: Int = 8,
    val benchRegenPerSecond: Double = 0.01,
    val hitStopLight: Int = 2,
    val hitStopHeavy: Int = 5,
    val lightMultipliers: List<Double> = listOf(0.55, 0.6, 0.7),
    val finisherMultiplier: Double = 1.2,
    val entryStrikeMultiplier: Double = 0.9,
    /** World units (1/16 of a design dp) per tick. */
    val walkSpeed: Int = 38,
    val dashSpeed: Int = 110,
    val jumpVelocity: Int = 150,
    val gravity: Int = 9,
    val statusTickFrames: Int = 30,
    val burnPerTick: Double = 0.04,
    val soakSlow: Double = 0.6,
    val staggerExtra: Int = 10,
    val gustKnockback: Int = 90,
    val radianceHeal: Double = 0.03,
    val drainFraction: Double = 0.25,
    val starHpPercent: Int = 50,
    val starTimeSeconds: Int = 45,
)

@Serializable
data class FrameData(val startup: Int, val active: Int, val recovery: Int) {
    val total: Int get() = startup + active + recovery
}

@Serializable
data class ClassBase(val hp: Double, val atk: Double, val def: Double, val spd: Double, val crit: Double, val energyRegen: Double)

@Serializable
data class StatBalance(
    val classBase: Map<String, ClassBase> = mapOf(
        "Guardian" to ClassBase(hp = 1500.0, atk = 92.0, def = 64.0, spd = 92.0, crit = 0.05, energyRegen = 1.0),
        "Blitz" to ClassBase(hp = 1080.0, atk = 118.0, def = 40.0, spd = 128.0, crit = 0.12, energyRegen = 1.1),
        "Mystic" to ClassBase(hp = 1120.0, atk = 124.0, def = 44.0, spd = 104.0, crit = 0.08, energyRegen = 1.2),
        "Striker" to ClassBase(hp = 1260.0, atk = 112.0, def = 52.0, spd = 110.0, crit = 0.08, energyRegen = 1.05),
    ),
    val rarityMultiplier: List<Double> = listOf(1.0, 1.15, 1.32, 1.52, 1.75),
    val genomeVariance: Double = 0.05,
    /** stat(L) = base × (1 + growth × (L − 1)). */
    val growth: Double = 0.1,
    val starBonus: Double = 0.12,
    val levelCapBase: Int = 20,
    val levelCapPerStar: Int = 10,
    val skillCapBase: Int = 3,
    /** power = (hp × hpWeight + atk × atkWeight + def × defWeight) × (1 + crit). */
    val powerHp: Double = 0.16,
    val powerAtk: Double = 2.0,
    val powerDef: Double = 2.6,
)

@Serializable
data class EconomyBalance(
    /** Coins to go from level L to L+1 = levelCostPerLevel × L. */
    val levelCostPerLevel: Long = 100,
    /** Essence to ascend from S to S+1 stars = ascendCostPerStar × S (min 1 star of cost) + ascendCostQuadratic × S². */
    val ascendCostPerStar: Long = 90,
    val ascendCostQuadratic: Long = 2,
    val skillCoinPerLevel: Long = 1500,
    val skillEssencePerLevel: Long = 20,
    val recycleValue: List<Long> = listOf(10, 25, 60, 150, 400),
    val recyclePerStar: Long = 20,
    val recyclePerLevel: Long = 1,
    val inventorySlots: Int = 200,
    val slotExpansion: Int = 10,
    val slotExpansionGems: Long = 400,
    val forgeCoreCost: Long = 1,
    val forgeTenCoreCost: Long = 9,
    val gemsToCoinsGems: Long = 100,
    val gemsToCoinsCoins: Long = 10_000,
    val gemsToCoresGems: Long = 150,
    val gemsToCoresCores: Long = 5,
    val freeChestHours: Int = 4,
    val arenaTicketGems: Long = 30,
    val startCoins: Long = 2_000,
    val startGems: Long = 100,
    val startEssence: Long = 0,
    val startCores: Long = 3,
    /** Player XP to reach the next account level = xpBase × L^xpExponent. */
    val playerXpBase: Double = 120.0,
    val playerXpExponent: Double = 1.35,
    /** S13: seven days; day 7 is an Epic chest. Amounts grow a little every week you keep playing. */
    val dailyLogin: List<RewardSpec> = listOf(
        RewardSpec(coins = 500), RewardSpec(gems = 20), RewardSpec(cores = 1), RewardSpec(coins = 1_000),
        RewardSpec(gems = 30), RewardSpec(cores = 2), RewardSpec(chests = 1),
    ),
    val dailyLoginScalePerWeek: Double = 0.15,
    val levelUpGems: Long = 100,
    val levelUpSlotsEvery: Int = 5,
)

@Serializable
data class RewardSpec(
    val coins: Long = 0, val gems: Long = 0, val essence: Long = 0, val cores: Long = 0,
    val tickets: Long = 0, val seasonXp: Long = 0, val playerXp: Long = 0,
    /** Epic chests, delivered to the inventory. */
    val chests: Int = 0,
    val legendaryChests: Int = 0,
    val bonusChests: Int = 0,
)

@Serializable
data class CampaignBalance(
    val stagesPerChapter: Int = 10,
    /** P(n) = p0 × (1 + a × n)^k. */
    val p0: Double = 460.0,
    val a: Double = 0.08,
    val k: Double = 1.9,
    val rampStart: Double = 0.85,
    val rampEnd: Double = 1.05,
    val bossMultiplier: Double = 1.08,
    val oneFighterUntil: Int = 4,
    val twoFightersUntil: Int = 19,
    val modifiersFromChapter: Int = 5,
    /**
     * Enemy AI skill by stage: start + (max − start) × (1 − e^(−n / scale)), plus a boss bump.
     * Gentle on purpose: power should decide most fights, not a near-perfect AI.
     */
    val aiStart: Double = 0.05,
    val aiMax: Double = 0.65,
    val aiScale: Double = 200.0,
    val aiBossBonus: Double = 0.05,
    /** Rewards grow with g(n) = 1 + rewardGrowth × n. coins = coinsBase × g^coinsExponent. */
    val rewardGrowth: Double = 0.1,
    val coinsBase: Double = 240.0,
    val coinsExponent: Double = 1.3,
    val playerXpBase: Double = 19.0,
    val playerXpExponent: Double = 0.9,
    val essenceBase: Double = 10.0,
    val essencePerStage: Double = 1.4,
    val firstClearGems: Long = 10,
    val firstClearBossGems: Long = 40,
    val firstClearCores: Long = 1,
    val seasonXp: Long = 80,
    val sweepStars: Int = 3,
    val sweepsPerDay: Int = 10,
    val boostAfterLosses: Int = 3,
    val boostMultiplier: Double = 1.10,
    val chapterChestStars: List<Int> = listOf(10, 20, 30),
    val elementBias: Double = 0.6,
)

@Serializable
data class TowerBalance(
    val p0: Double = 1100.0,
    val a: Double = 0.09,
    val k: Double = 1.85,
    val eliteEvery: Int = 5,
    val bossEvery: Int = 10,
    val eliteMultiplier: Double = 1.1,
    val bossMultiplier: Double = 1.2,
    val milestoneGems: Long = 50,
    val milestoneCores: Long = 2,
    /** Milestone gems grow by this much every 10 floors. */
    val milestoneGemsStep: Long = 10,
    val coinsBase: Double = 260.0,
    val coinsGrowth: Double = 0.06,
    val coinsExponent: Double = 1.3,
    val essenceBase: Long = 10,
    val playerXpBase: Long = 20,
    val seasonXp: Long = 30,
)

@Serializable
data class ArenaBalance(
    val startRating: Int = 1000,
    val kFactor: Int = 32,
    val window: Int = 150,
    val ticketsPerDay: Int = 10,
    val tiers: List<ArenaTier> = listOf(
        ArenaTier("Bronze", 0), ArenaTier("Silver", 1200), ArenaTier("Gold", 1400),
        ArenaTier("Platinum", 1600), ArenaTier("Diamond", 1800), ArenaTier("Master", 2000),
    ),
    /** Above the last tier: Legend N, one level per this many rating points. */
    val legendStart: Int = 2200,
    val legendStep: Int = 100,
    val logSize: Int = 20,
    val winCoins: Long = 600,
    val winSeasonXp: Long = 60,
    val winPlayerXp: Long = 40,
    val softResetFactor: Double = 0.5,
    /** Opponent team power = powerPerRating × R × (R / 1000)^powerExponent. */
    val powerPerRating: Double = 6.5,
    val powerExponent: Double = 1.5,
    /** Offsets from your rating for the easier, even and harder opponent, plus up to [jitter]. */
    val offsets: List<Int> = listOf(-110, 15, 120),
    val jitter: Int = 30,
    /** Extra tickets per Gem exchange (price is economy.arenaTicketGems). */
    val ticketPack: Int = 5,
    val refreshGems: Long = 20,
    val freeRefreshMinutes: Int = 10,
    /** Gems sent to the Inbox the first time you reach each division; Legend levels give [legendRewardGems]. */
    val divisionRewardGems: Long = 50,
    val legendRewardGems: Long = 100,
)

@Serializable
data class ArenaTier(val name: String, val minRating: Int)

@Serializable
data class ChallengeBalance(
    /** Enemy power vs. the campaign stage you are on, by difficulty tier 1..3. */
    val tierPower: List<Double> = listOf(0.9, 1.05, 1.2),
    val dailyCoinsFactor: Double = 2.5,
    val dailyGems: Long = 30,
    val dailyCores: Long = 1,
    val weeklyBosses: Int = 5,
    val weeklyBossPower: Double = 1.1,
    val trialDays: Int = 3,
    val trialPower: Double = 1.15,
    val trialGems: Long = 80,
    val seasonXp: Long = 40,
    val playerXp: Long = 30,
)

@Serializable
data class SeasonBalance(
    /** A Monday: 2026-12-28 = epoch day 20815. */
    val epochDay: Long = 20815,
    val lengthDays: Int = 28,
    val passTiers: Int = 50,
    val xpPerTier: Long = 500,
    val missionsPerWeek: Int = 8,
    val featuredBonus: Double = 0.2,
    val rivals: Int = 50,
    val battleXp: Long = 80,
    val bossXp: Long = 160,
)

@Serializable
data class ForgeBalance(
    val rates: List<Double> = listOf(50.0, 30.0, 14.0, 5.0, 1.0),
    val pity: Int = 50,
    val freePerDay: Int = 1,
)

@Serializable
data class FusionBalance(
    val mutationChance: Double = 0.10,
    val sameRarityUpChance: Double = 0.25,
    val coinCost: Long = 5_000,
)

/** Where each feature unlocks, as a campaign stage index (0-based, stage 1-1 = 0). */
@Serializable
data class FeatureGates(
    val team: Int = 1,
    val forge: Int = 2,
    val quests: Int = 3,
    val tower: Int = 8,
    val challenges: Int = 10,
    val fusion: Int = 24,
    val arena: Int = 30,
    val season: Int = 5,
    val recycle: Int = 12,
    val training: Int = 0,
)
