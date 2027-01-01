package com.zunogen.shapelegends.feature.shapes

import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.PassiveKind
import com.zunogen.shapelegends.game.model.ShapeClass
import com.zunogen.shapelegends.game.model.SkillDef
import com.zunogen.shapelegends.game.model.SkillSlot
import com.zunogen.shapelegends.game.model.SkillTemplate
import com.zunogen.shapelegends.game.model.status
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.ui.components.IconPaths
import java.util.Locale

/** Player-facing text for generated skills: type, description and the numbers per level. */
object SkillTexts {
    fun type(s: SkillDef): String = when (s.slot) {
        SkillSlot.Ultimate -> "Cinematic flurry"
        SkillSlot.Passive -> "Always on"
        else -> s.template?.label ?: ""
    }

    fun icon(s: SkillDef): String = when (s.slot) {
        SkillSlot.Ultimate -> IconPaths.STAR_BIG
        SkillSlot.Passive -> IconPaths.FLAME
        else -> com.zunogen.shapelegends.battle.skillIcon(s.template)
    }

    fun describe(s: SkillDef, level: Int): String {
        val st = s.element.status().label
        return when (s.slot) {
            SkillSlot.Ultimate -> "A ${s.hits(level)}-hit flurry that ends in an explosion. Costs a full Energy ring."
            SkillSlot.Passive -> when (s.passive) {
                PassiveKind.Kindle -> "Every combo hit adds a stack that raises ATK for 5 s, up to 10 stacks."
                PassiveKind.Bulwark -> "Guarding hardens this Shape: DEF rises while you block."
                PassiveKind.Swift -> "Energy fills faster, so the Ultimate comes around sooner."
                PassiveKind.Leech -> "Every hit heals a little of the damage dealt."
                PassiveKind.Focus -> "A sharper eye: higher chance to land critical hits."
                PassiveKind.Tenacity -> "Below 30% HP, this Shape takes less damage."
                null -> ""
            }
            else -> when (s.template) {
                SkillTemplate.Projectile -> "Fires a bolt of ${s.element.label} energy across the arena. Hits apply $st."
                SkillTemplate.DashStrike -> "Dash through the enemy and leave them with $st."
                SkillTemplate.Uppercut -> "A rising strike that launches the enemy into the air and applies $st."
                SkillTemplate.AreaBurst -> "A ring of ${s.element.label.lowercase(Locale.ROOT)} bursts around you and knocks nearby enemies back."
                SkillTemplate.Shield -> "Raise a shield that soaks up damage for 5 s."
                SkillTemplate.HealOverTime -> "Restore ${22 + 2 * level}% HP over 5 s."
                SkillTemplate.Trap -> "Plant a trap at the enemy's feet. It bursts when they step on it."
                SkillTemplate.Barrage -> "A ${s.hits(level)}-hit flurry at close range. The last hit pushes back."
                SkillTemplate.CounterStance -> "Brace for a hit. If struck, answer with a heavy counter that applies $st."
                SkillTemplate.Pull -> "Yank the enemy toward you from across the arena and strike."
                null -> ""
            }
        }
    }

    /** Rows of (label, value now, change at next level). */
    fun rows(s: SkillDef, l: Int): List<Triple<String, String, String>> {
        fun pct(v: Double) = "${Math.round(v * 100)}%"
        fun sec(v: Double) = String.format(Locale.US, "%.1f s", v)
        return when (s.slot) {
            SkillSlot.Ultimate -> listOf(
                Triple("Damage", "${pct(s.power(l))} ATK", "+${pct(s.power(l + 1) - s.power(l))}"),
                Triple("Energy", "100", ""),
                Triple("Hits", "${s.hits(l)}", if (s.hits(l + 1) > s.hits(l)) "+1" else ""),
            )
            SkillSlot.Passive -> listOf(
                Triple(passiveLabel(s.passive), pct(s.passiveValue(l)), "+${pct(s.passiveValue(l + 1) - s.passiveValue(l))}"),
                Triple(if (s.passive == PassiveKind.Kindle) "Max stacks" else "Works", if (s.passive == PassiveKind.Kindle) "10" else "Always", ""),
                Triple("Duration", if (s.passive == PassiveKind.Kindle) "5 s" else "Whole battle", ""),
            )
            else -> listOfNotNull(
                if (s.template != SkillTemplate.HealOverTime) Triple("Damage", "${pct(s.power(l))} ATK", "+${pct(s.power(l + 1) - s.power(l))}") else Triple("Heal", "${22 + 2 * l}%", "+2%"),
                Triple("Cooldown", sec(s.cooldown(l)), String.format(Locale.US, "−%.1f s", s.cooldown(l) - s.cooldown(l + 1)).takeIf { s.cooldown(l + 1) < s.cooldown(l) } ?: ""),
                if (s.template == SkillTemplate.Barrage) Triple("Hits", "${s.hits(l)}", if (s.hits(l + 1) > s.hits(l)) "+1" else "")
                else Triple(s.element.status().label, sec(s.statusSeconds(l)), "+0.5 s"),
            )
        }
    }

    private fun passiveLabel(k: PassiveKind?) = when (k) {
        PassiveKind.Kindle -> "ATK per stack"
        PassiveKind.Bulwark -> "DEF while guarding"
        PassiveKind.Swift -> "Energy regen"
        PassiveKind.Leech -> "Lifesteal"
        PassiveKind.Focus -> "Crit chance"
        PassiveKind.Tenacity -> "Damage reduction"
        null -> ""
    }
}

/** One generated flavour line per Shape, from its element and class (S41). */
object Lore {
    private val ORIGIN = mapOf(
        Element.Fire to listOf("Born in a forge that never cools", "Sparked from a falling ember", "Raised by the heat of old volcanoes"),
        Element.Water to listOf("Carved by a thousand tides", "Found sleeping in a frozen lake", "Shaped by rain on ancient stones"),
        Element.Earth to listOf("Dug out of the deepest quarry", "Grown from roots older than maps", "Pressed together by mountains"),
        Element.Air to listOf("Blown in on a summer storm", "Spun from the highest clouds", "Carried by a wind that never lands"),
        Element.Light to listOf("Lit by the first ray of dawn", "Polished by starlight", "Woven from a beam of noon sun"),
        Element.Shadow to listOf("Stepped out of a moonless night", "Whispered into being at dusk", "Pieced together from long shadows"),
    )
    private val DEED = mapOf(
        ShapeClass.Guardian to listOf("it stands where others fall", "it guards its friends without a word", "no storm has ever moved it"),
        ShapeClass.Blitz to listOf("it strikes before the sparks land", "it is gone before you blink", "it turns every second into a combo"),
        ShapeClass.Mystic to listOf("it bends the arena to its will", "it reads a fight three moves ahead", "its spells hum long after the battle"),
        ShapeClass.Striker to listOf("it never takes a step back", "it hits hard and laughs harder", "it treats every fight like a final"),
    )

    fun of(g: Genome): String {
        val o = ORIGIN.getValue(g.element); val d = DEED.getValue(g.shapeClass)
        return "\"${o[(g.seed % o.size).toInt()]}, ${d[((g.seed / 7) % d.size).toInt()]}.\""
    }
}
