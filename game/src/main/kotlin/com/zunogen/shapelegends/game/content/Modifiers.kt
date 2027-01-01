package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.model.Element
import kotlinx.serialization.Serializable

/** Battle modifiers from the design. Each is a rule hook the engine applies to both teams. */
enum class ModifierKind(val label: String, val text: String) {
    BurningGround("Burning Ground", "Standing still for more than 1 second burns 1% HP per second."),
    IronSkin("Iron Skin", "Everyone takes 30% less damage."),
    Overcharge("Overcharge", "Energy builds twice as fast."),
    LowGravity("Low Gravity", "Jumps go higher and fall slower."),
    GlassCannon("Glass Cannon", "Everyone deals double damage but has half HP."),
    SpeedRush("Speed Rush", "The whole battle runs 25% faster."),
    ElementalStorm("Elemental Storm", "Skills of the storm's element deal +50% damage, for both teams."),
    Silence("Silence", "Skills are sealed. Only attacks and Ultimates work."),
    BossRush("Boss Rush", "Every enemy fights like a boss: bigger and 25% stronger."),
    TinyTitans("Tiny Titans", "Everyone is smaller and 20% faster."),
}

@Serializable
data class Modifier(val kind: ModifierKind, val element: Element? = null) {
    val label: String get() = if (kind == ModifierKind.ElementalStorm && element != null) "${kind.label} · ${element.label}" else kind.label
    val text: String get() = if (kind == ModifierKind.ElementalStorm && element != null) "${element.label} skills deal +50% damage, for both teams." else kind.text
}

object Modifiers {
    /** Pairs that cancel each other out or make a battle unwinnable are never rolled together. */
    private val INCOMPATIBLE = setOf(
        setOf(ModifierKind.GlassCannon, ModifierKind.IronSkin),
        setOf(ModifierKind.Silence, ModifierKind.ElementalStorm),
        setOf(ModifierKind.SpeedRush, ModifierKind.TinyTitans),
    )

    fun compatible(a: ModifierKind, b: ModifierKind): Boolean = a != b && setOf(a, b) !in INCOMPATIBLE

    fun compatible(list: List<Modifier>): Boolean {
        for (i in list.indices) for (j in i + 1 until list.size) if (!compatible(list[i].kind, list[j].kind)) return false
        return true
    }

    /** Rolls [count] compatible modifiers. [pick] returns an index in 0 until n. */
    fun roll(count: Int, pool: List<ModifierKind>, pick: (Int) -> Int, storm: () -> Element): List<Modifier> {
        val out = ArrayList<Modifier>()
        var guard = 0
        while (out.size < count && guard < 50) {
            guard++
            val k = pool[pick(pool.size)]
            if (out.any { !compatible(it.kind, k) }) continue
            out += Modifier(k, if (k == ModifierKind.ElementalStorm) storm() else null)
        }
        return out
    }

    val CAMPAIGN_POOL = listOf(
        ModifierKind.BurningGround, ModifierKind.IronSkin, ModifierKind.Overcharge, ModifierKind.LowGravity,
        ModifierKind.GlassCannon, ModifierKind.SpeedRush, ModifierKind.ElementalStorm, ModifierKind.TinyTitans,
    )
    val ALL = ModifierKind.entries.toList()
}
