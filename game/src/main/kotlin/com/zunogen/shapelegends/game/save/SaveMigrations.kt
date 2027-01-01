package com.zunogen.shapelegends.game.save

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Versioned save migrations. Each step turns format N into N+1 on the raw JSON, so old saves load
 * after an update. There is no destructive fallback: an unknown newer version is refused.
 */
object SaveMigrations {
    /** step[n] migrates version n to n + 1. Version 1 is the first released format. */
    private val steps: Map<Int, (JsonObject) -> JsonObject> = emptyMap()

    fun version(root: JsonElement): Int =
        (root as? JsonObject)?.get("formatVersion")?.jsonPrimitive?.intOrNull ?: 1

    fun migrate(root: JsonElement): JsonElement {
        var obj = root as? JsonObject ?: error("save is not an object")
        var v = version(obj)
        require(v <= SaveState.CURRENT_VERSION) { "save is from a newer version ($v)" }
        while (v < SaveState.CURRENT_VERSION) {
            val step = steps[v] ?: error("no migration from $v")
            obj = step(obj)
            v++
            obj = JsonObject(obj + ("formatVersion" to JsonPrimitive(v)))
        }
        return obj
    }
}
