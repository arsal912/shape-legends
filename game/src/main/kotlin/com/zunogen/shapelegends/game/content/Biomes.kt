package com.zunogen.shapelegends.game.content

import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.procgen.SplitMix64

/** Colours for an arena/chapter biome: sky top, sky bottom, silhouettes, ground glow. ARGB. */
data class Biome(val element: Element, val sky1: Long, val sky2: Long, val silhouette: Long, val glow: Long, val timeOfDay: Int)

object Biomes {
    private val COLORS = mapOf(
        Element.Water to longArrayOf(0xFF0E2A5C, 0xFF1F66E0, 0xFF0A2A66, 0xFF5AA9FF),
        Element.Air to longArrayOf(0xFF0D3B3A, 0xFF2BB596, 0xFF0D4A3F, 0xFF8AF3DE),
        Element.Fire to longArrayOf(0xFF2A0D1C, 0xFFE2401F, 0xFF3A1226, 0xFFFF8A4C),
        Element.Earth to longArrayOf(0xFF2A1A0C, 0xFFA0622A, 0xFF3F240C, 0xFFDDA460),
        Element.Light to longArrayOf(0xFF4A3A0C, 0xFFF2B126, 0xFF5E3F00, 0xFFFFE47E),
        Element.Shadow to longArrayOf(0xFF1A0B33, 0xFF6A2BD0, 0xFF22074F, 0xFFBE7BFF),
    )

    fun of(element: Element, timeOfDay: Int = 0): Biome {
        val c = COLORS.getValue(element)
        return Biome(element, c[0], c[1], c[2], c[3], timeOfDay)
    }

    /** The design's first six chapters, then seeded names forever. */
    private val FIXED = listOf(
        "Tidal Hollow" to Element.Water, "Gale Spires" to Element.Air, "Ember Wastes" to Element.Fire,
        "Granite Steps" to Element.Earth, "Dawn Citadel" to Element.Light, "Umbra Depths" to Element.Shadow,
    )
    private val PREFIX = mapOf(
        Element.Fire to listOf("Ember", "Cinder", "Blaze", "Ash", "Magma", "Scorch", "Kiln", "Pyre"),
        Element.Water to listOf("Tidal", "Frost", "Coral", "Brine", "Mist", "Glacier", "Reef", "Rain"),
        Element.Earth to listOf("Granite", "Moss", "Quarry", "Clay", "Basalt", "Canyon", "Root", "Dune"),
        Element.Air to listOf("Gale", "Cloud", "Zephyr", "Storm", "Sky", "Whirl", "Feather", "Thunder"),
        Element.Light to listOf("Dawn", "Prism", "Solar", "Halo", "Gleam", "Aurora", "Lumen", "Sun"),
        Element.Shadow to listOf("Umbra", "Dusk", "Void", "Shade", "Night", "Eclipse", "Gloom", "Hollow"),
    )
    private val PLACE = listOf(
        "Wastes", "Spires", "Hollow", "Steps", "Citadel", "Depths", "Reach", "Vale", "Basin", "Peaks",
        "Gardens", "Ruins", "Crossing", "Maze", "Dunes", "Falls", "Gate", "Sanctum", "Rift", "Shore",
    )

    fun chapterElement(chapter: Long, salt: Long): Element {
        if (chapter < FIXED.size) return FIXED[chapter.toInt()].second
        val r = SplitMix64(SplitMix64.seedFor(salt, "chapter", chapter, 1))
        return Element.entries[r.nextInt(6)]
    }

    fun chapterName(chapter: Long, salt: Long): String {
        if (chapter < FIXED.size) return FIXED[chapter.toInt()].first
        val r = SplitMix64(SplitMix64.seedFor(salt, "chapter", chapter, 1))
        val e = Element.entries[r.nextInt(6)]
        return PREFIX.getValue(e)[r.nextInt(8)] + " " + PLACE[r.nextInt(PLACE.size)]
    }
}
