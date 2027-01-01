package com.zunogen.shapelegends.data

import com.zunogen.shapelegends.BuildConfig
import com.zunogen.shapelegends.game.save.SaveState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The export file (S93): the save plus a checksum so damaged or edited files are rejected on import. */
@Serializable
data class SaveExport(val formatVersion: Int, val gameVersion: String, val createdAt: Long, val data: String, val sha256: String)

object SaveTransfer {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun export(store: GameStore, s: SaveState, now: Long): String {
        val data = store.encode(s)
        return json.encodeToString(SaveExport.serializer(), SaveExport(s.formatVersion, BuildConfig.VERSION_NAME, now, data, AtomicJsonFile.sha256(data.toByteArray())))
    }

    sealed class ImportResult {
        data class Ok(val save: SaveState) : ImportResult()
        object NotASave : ImportResult()
        object Damaged : ImportResult()
        object TooNew : ImportResult()
    }

    fun parse(store: GameStore, text: String): ImportResult {
        val file = runCatching { json.decodeFromString(SaveExport.serializer(), text) }.getOrNull() ?: return ImportResult.NotASave
        if (AtomicJsonFile.sha256(file.data.toByteArray()) != file.sha256) return ImportResult.Damaged
        if (file.formatVersion > SaveState.CURRENT_VERSION) return ImportResult.TooNew
        val s = store.decodeExternal(file.data) ?: return ImportResult.Damaged
        return ImportResult.Ok(s)
    }
}
