package com.zunogen.shapelegends.game.procgen

import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the Kotlin generator against golden output from the design's JS reference (tools/procgen_golden.mjs). */
class GenomeParityTest {
    private val golden: JsonObject by lazy {
        val dir = System.getProperty("golden.dir") ?: "src/test/resources/golden"
        Json.parseToJsonElement(File(dir, "genome_v1.json").readText()).jsonObject
    }

    @Test
    fun prngStreamMatchesJs() {
        val r = Mulberry32(123456789)
        golden.getValue("stream").jsonArray.forEachIndexed { i, v ->
            assertEquals("value $i", v.jsonPrimitive.double, r.next(), 0.0)
        }
    }

    @Test
    fun genomesMatchJsForEveryGoldenCase() {
        val cases = golden.getValue("cases").jsonArray
        assertTrue(cases.size > 2000)
        for (c in cases) {
            val o = c.jsonObject
            val seed = o.getValue("seed").jsonPrimitive.long
            fun opt(k: String) = o.getValue(k).jsonPrimitive.content.ifEmpty { null }
            val g = GenomeGenerator.generate(
                seed,
                opt("fe")?.let(Element::of), opt("fc")?.let(ShapeClass::of), opt("fr")?.let(Rarity::of),
            )
            val e = o.getValue("g").jsonObject
            val msg = "seed $seed"
            assertEquals(msg, e.s("element"), g.element.label)
            assertEquals(msg, e.s("class"), g.shapeClass.label)
            assertEquals(msg, e.s("rarity"), g.rarity.label)
            assertEquals(msg, e.s("body"), g.body)
            assertEquals(msg, e.i("pattern"), g.pattern)
            assertEquals(msg, e.i("eyes"), g.eyes)
            assertEquals(msg, e.i("mouth"), g.mouth)
            assertEquals(msg, e.i("limb"), g.limb)
            assertEquals(msg, e.i("head"), g.head)
            assertEquals(msg, e.i("back"), g.back)
            assertEquals(msg, e.getValue("weapon").let { if (it is JsonNull) null else it.jsonPrimitive.content }, g.weapon)
            assertEquals(msg, e.i("palette"), g.palette)
            assertEquals(msg, e.getValue("size").jsonPrimitive.double, g.size, 0.0)
            assertEquals(msg, e.s("name"), g.name)
            assertEquals(msg, e.s("epithet"), g.epithet)
            assertTrue(msg, GenomeGenerator.isValid(g))
        }
    }

    @Test
    fun partPathsMatchJs() {
        val p = golden.getValue("paths").jsonObject
        p.getValue("body").jsonObject.forEach { (k, v) -> assertEquals(k, v.jsonPrimitive.content, ShapeData.BODY.getValue(k).d) }
        p.getValue("patterns").jsonArray.strings().forEachIndexed { i, s -> assertEquals("pattern $i", s, ShapeData.PATTERN_D[i]) }
        p.getValue("eyes").jsonArray.forEachIndexed { i, e ->
            val (b, pp) = (e as JsonArray).strings()
            assertEquals("eyes $i base", b, ShapeData.EYES[i].b)
            assertEquals("eyes $i pupils", pp, ShapeData.EYES[i].p)
        }
        p.getValue("mouths").jsonArray.strings().forEachIndexed { i, s -> assertEquals("mouth $i", s, ShapeData.MOUTHS[i]) }
        p.getValue("limbs").jsonArray.strings().forEachIndexed { i, s -> assertEquals("limb $i", s, ShapeData.LIMB_D[i]) }
        p.getValue("heads").jsonArray.strings().forEachIndexed { i, s -> assertEquals("head $i", s, ShapeData.HEAD_D[i]) }
        p.getValue("backs").jsonArray.strings().forEachIndexed { i, s -> assertEquals("back $i", s, ShapeData.BACK[i].d) }
        p.getValue("weapons").jsonObject.forEach { (k, v) -> assertEquals(k, v.jsonPrimitive.content, ShapeData.WEAPONS.getValue(k).d) }
        val ex = p.getValue("expr").jsonObject
        assertEquals(ex.getValue("hurt").jsonPrimitive.content, ShapeData.EXPR.getValue("hurt").p)
        assertEquals(ex.getValue("ko").jsonPrimitive.content, ShapeData.EXPR.getValue("ko").p)
    }

    private fun JsonObject.s(k: String) = getValue(k).jsonPrimitive.content
    private fun JsonObject.i(k: String) = getValue(k).jsonPrimitive.int
    private fun JsonArray.strings() = map { it.jsonPrimitive.content }
}
