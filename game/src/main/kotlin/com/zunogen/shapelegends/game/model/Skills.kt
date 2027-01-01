package com.zunogen.shapelegends.game.model

import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlinx.serialization.Serializable

/** Skill templates the engine knows how to execute. */
enum class SkillTemplate(val label: String) {
    Projectile("Projectile"), DashStrike("Dash strike"), Uppercut("Uppercut"), AreaBurst("Area burst"),
    Shield("Shield"), HealOverTime("Heal over time"), Trap("Trap"), Barrage("Multi-hit barrage"),
    CounterStance("Counter stance"), Pull("Pull"),
}

enum class PassiveKind(val label: String) { Kindle("Kindle"), Bulwark("Bulwark"), Swift("Swift"), Leech("Leech"), Focus("Focus"), Tenacity("Tenacity") }

enum class SkillSlot(val label: String) { Skill1("Skill 1"), Skill2("Skill 2"), Ultimate("Ultimate"), Passive("Passive") }

/** Status effects, one per element. */
enum class Status(val label: String) { Burn("Burn"), Soak("Soak"), Stagger("Stagger"), Gust("Gust"), Radiance("Radiance"), Drain("Drain") }

fun Element.status(): Status = when (this) {
    Element.Fire -> Status.Burn
    Element.Water -> Status.Soak
    Element.Earth -> Status.Stagger
    Element.Air -> Status.Gust
    Element.Light -> Status.Radiance
    Element.Shadow -> Status.Drain
}

/** A generated skill. Numbers at a given level come from the functions below, not stored values. */
@Serializable
data class SkillDef(
    val slot: SkillSlot,
    val name: String,
    val template: SkillTemplate? = null,
    val passive: PassiveKind? = null,
    val element: Element,
) {
    /** Damage as a fraction of ATK (1.8 = 180%). */
    fun power(level: Int): Double = when (slot) {
        SkillSlot.Ultimate -> 6.2 + 0.5 * level
        SkillSlot.Passive -> 0.0
        else -> when (template) {
            SkillTemplate.Projectile -> 1.6 + 0.14 * level
            SkillTemplate.DashStrike -> 1.8 + 0.15 * level
            SkillTemplate.Uppercut -> 1.9 + 0.15 * level
            SkillTemplate.AreaBurst -> 2.4 + 0.2 * level
            SkillTemplate.Shield -> 0.8 + 0.08 * level
            SkillTemplate.HealOverTime -> 0.0
            SkillTemplate.Trap -> 1.7 + 0.15 * level
            SkillTemplate.Barrage -> 2.2 + 0.18 * level
            SkillTemplate.CounterStance -> 2.6 + 0.2 * level
            SkillTemplate.Pull -> 1.5 + 0.12 * level
            null -> 0.0
        }
    }

    /** Cooldown in seconds: 6–14 s by template, shorter at higher levels, never below 4 s. */
    fun cooldown(level: Int): Double {
        val base = when (template) {
            SkillTemplate.Projectile -> 6.5
            SkillTemplate.DashStrike -> 7.0
            SkillTemplate.Uppercut -> 8.0
            SkillTemplate.AreaBurst -> 10.0
            SkillTemplate.Shield -> 12.0
            SkillTemplate.HealOverTime -> 14.0
            SkillTemplate.Trap -> 9.0
            SkillTemplate.Barrage -> 11.0
            SkillTemplate.CounterStance -> 10.0
            SkillTemplate.Pull -> 8.5
            null -> 0.0
        }
        val step = if (base >= 10) 0.4 else 0.3
        return (base - step * level).coerceAtLeast(4.0)
    }

    /** Status effect length in seconds. */
    fun statusSeconds(level: Int): Double = 2.0 + 0.5 * level

    fun hits(level: Int): Int = when {
        slot == SkillSlot.Ultimate -> 6 + level / 4
        template == SkillTemplate.Barrage -> 4 + level / 3
        else -> 1
    }

    /** Passive strength per level (meaning depends on [passive]). */
    /** Passive strength by level, capped so very high levels never break the fight (e.g. over 100% damage reduction). */
    fun passiveValue(level: Int): Double = when (passive) {
        PassiveKind.Kindle -> (0.02 + 0.005 * level).coerceAtMost(0.06)     // ATK per combo stack, up to 10 stacks
        PassiveKind.Bulwark -> (0.10 + 0.02 * level).coerceAtMost(0.60)     // DEF bonus while guarding
        PassiveKind.Swift -> (0.06 + 0.02 * level).coerceAtMost(0.80)       // Energy regen bonus
        PassiveKind.Leech -> (0.03 + 0.01 * level).coerceAtMost(0.25)       // Lifesteal on hits
        PassiveKind.Focus -> (0.03 + 0.01 * level).coerceAtMost(0.30)       // Extra crit chance
        PassiveKind.Tenacity -> (0.08 + 0.02 * level).coerceAtMost(0.50)    // Damage reduction below 30% HP
        null -> 0.0
    }
}

@Serializable
data class SkillSet(val skill1: SkillDef, val skill2: SkillDef, val ultimate: SkillDef, val passive: SkillDef) {
    val all: List<SkillDef> get() = listOf(skill1, skill2, ultimate, passive)
}

object SkillGenerator {
    private val POOLS = mapOf(
        ShapeClass.Guardian to listOf(SkillTemplate.Shield, SkillTemplate.CounterStance, SkillTemplate.AreaBurst, SkillTemplate.Pull, SkillTemplate.Uppercut),
        ShapeClass.Blitz to listOf(SkillTemplate.DashStrike, SkillTemplate.Barrage, SkillTemplate.Uppercut, SkillTemplate.Projectile, SkillTemplate.Trap),
        ShapeClass.Mystic to listOf(SkillTemplate.Projectile, SkillTemplate.HealOverTime, SkillTemplate.Trap, SkillTemplate.AreaBurst, SkillTemplate.Pull),
        ShapeClass.Striker to listOf(SkillTemplate.DashStrike, SkillTemplate.Uppercut, SkillTemplate.AreaBurst, SkillTemplate.Barrage, SkillTemplate.CounterStance),
    )
    private val PASSIVES = mapOf(
        ShapeClass.Guardian to listOf(PassiveKind.Bulwark, PassiveKind.Tenacity, PassiveKind.Leech),
        ShapeClass.Blitz to listOf(PassiveKind.Kindle, PassiveKind.Swift, PassiveKind.Focus),
        ShapeClass.Mystic to listOf(PassiveKind.Swift, PassiveKind.Leech, PassiveKind.Focus),
        ShapeClass.Striker to listOf(PassiveKind.Kindle, PassiveKind.Tenacity, PassiveKind.Focus),
    )
    private val PREFIX = mapOf(
        Element.Fire to listOf("Flame", "Ember", "Blaze", "Cinder"),
        Element.Water to listOf("Tide", "Frost", "Aqua", "Torrent"),
        Element.Earth to listOf("Stone", "Quake", "Boulder", "Granite"),
        Element.Air to listOf("Gale", "Cyclone", "Zephyr", "Storm"),
        Element.Light to listOf("Radiant", "Solar", "Prism", "Dawn"),
        Element.Shadow to listOf("Void", "Shade", "Umbra", "Dusk"),
    )
    private val NOUN = mapOf(
        SkillTemplate.Projectile to listOf("Bolt", "Shot", "Orb"),
        SkillTemplate.DashStrike to listOf("Dash", "Rush", "Lunge"),
        SkillTemplate.Uppercut to listOf("Rise", "Upper", "Launcher"),
        SkillTemplate.AreaBurst to listOf("Burst", "Nova", "Ring"),
        SkillTemplate.Shield to listOf("Ward", "Aegis", "Shell"),
        SkillTemplate.HealOverTime to listOf("Bloom", "Mend", "Renewal"),
        SkillTemplate.Trap to listOf("Snare", "Mine", "Sigil"),
        SkillTemplate.Barrage to listOf("Flurry", "Barrage", "Volley"),
        SkillTemplate.CounterStance to listOf("Riposte", "Counter", "Reversal"),
        SkillTemplate.Pull to listOf("Grasp", "Tether", "Vortex"),
    )
    private val ULT = listOf("Overdrive", "Cataclysm", "Tempest", "Requiem", "Apex", "Crescendo")
    private val PASSIVE_NAME = mapOf(
        PassiveKind.Kindle to mapOf(Element.Fire to "Kindle", Element.Water to "Swell", Element.Earth to "Momentum", Element.Air to "Tailwind", Element.Light to "Glow", Element.Shadow to "Hunger"),
        PassiveKind.Bulwark to mapOf(Element.Fire to "Forge Skin", Element.Water to "Ice Plate", Element.Earth to "Bedrock", Element.Air to "Wind Wall", Element.Light to "Halo Guard", Element.Shadow to "Dark Mantle"),
        PassiveKind.Swift to mapOf(Element.Fire to "Wildfire", Element.Water to "Current", Element.Earth to "Tremor", Element.Air to "Updraft", Element.Light to "Sunrise", Element.Shadow to "Nightfall"),
        PassiveKind.Leech to mapOf(Element.Fire to "Cauterize", Element.Water to "Tidal Heart", Element.Earth to "Rootdrink", Element.Air to "Breath", Element.Light to "Mercy", Element.Shadow to "Siphon"),
        PassiveKind.Focus to mapOf(Element.Fire to "Hot Streak", Element.Water to "Clear Eye", Element.Earth to "Fault Line", Element.Air to "Keen Wind", Element.Light to "Spotlight", Element.Shadow to "Ambush"),
        PassiveKind.Tenacity to mapOf(Element.Fire to "Last Ember", Element.Water to "Undertow", Element.Earth to "Unbroken", Element.Air to "Second Wind", Element.Light to "Resolve", Element.Shadow to "Spite"),
    )

    fun generate(g: Genome): SkillSet {
        val r = SplitMix64(g.seed * 31 + 0x5C177L)
        val pool = POOLS.getValue(g.shapeClass)
        val t1 = pool[r.nextInt(pool.size)]
        val rest = pool.filter { it != t1 }
        val t2 = rest[r.nextInt(rest.size)]
        val pre = PREFIX.getValue(g.element)
        fun name(t: SkillTemplate): String = pre[r.nextInt(pre.size)] + " " + NOUN.getValue(t)[r.nextInt(3)]
        val n1 = name(t1)
        var n2 = name(t2)
        if (n2.substringBefore(' ') == n1.substringBefore(' ')) n2 = pre[(pre.indexOf(n1.substringBefore(' ')) + 1) % pre.size] + " " + n2.substringAfter(' ')
        val epi = com.zunogen.shapelegends.game.procgen.ShapeData.EPI_E.getValue(g.element.label)[g.epithetElement]
        val ult = "$epi " + ULT[r.nextInt(ULT.size)]
        val pk = PASSIVES.getValue(g.shapeClass).let { it[r.nextInt(it.size)] }
        return SkillSet(
            skill1 = SkillDef(SkillSlot.Skill1, n1, template = t1, element = g.element),
            skill2 = SkillDef(SkillSlot.Skill2, n2, template = t2, element = g.element),
            ultimate = SkillDef(SkillSlot.Ultimate, ult, element = g.element),
            passive = SkillDef(SkillSlot.Passive, PASSIVE_NAME.getValue(pk).getValue(g.element), passive = pk, element = g.element),
        )
    }
}
