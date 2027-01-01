package com.zunogen.shapelegends.game.model

/** The six elements. [label] matches the strings used by the design's generator. */
enum class Element(val label: String) {
    Fire("Fire"), Water("Water"), Earth("Earth"), Air("Air"), Light("Light"), Shadow("Shadow");

    /** Fire > Air > Earth > Water > Fire; Light and Shadow beat each other. */
    fun multiplierAgainst(other: Element, advantage: Double, disadvantage: Double): Double = when {
        beats(other) -> advantage
        other.beats(this) -> disadvantage
        else -> 1.0
    }

    fun beats(other: Element): Boolean = when (this) {
        Fire -> other == Air
        Air -> other == Earth
        Earth -> other == Water
        Water -> other == Fire
        Light -> other == Shadow
        Shadow -> other == Light
    }

    companion object {
        fun of(label: String): Element = entries.first { it.label == label }
    }
}

enum class ShapeClass(val label: String) {
    Guardian("Guardian"), Blitz("Blitz"), Mystic("Mystic"), Striker("Striker");

    companion object {
        fun of(label: String): ShapeClass = entries.first { it.label == label }
    }
}

enum class Rarity(val label: String) {
    Common("Common"), Rare("Rare"), Epic("Epic"), Legendary("Legendary"), Mythic("Mythic");

    val rank: Int get() = ordinal

    fun up(): Rarity = entries[minOf(ordinal + 1, entries.lastIndex)]

    companion object {
        fun of(label: String): Rarity = entries.first { it.label == label }
    }
}

/** Poses the design's ShapeFighter can draw. */
enum class Pose { Idle, Attack, Hurt, Ko, Victory }
