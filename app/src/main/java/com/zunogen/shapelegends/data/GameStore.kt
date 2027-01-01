package com.zunogen.shapelegends.data

import android.content.Context
import android.util.Log
import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.save.SaveMigrations
import com.zunogen.shapelegends.game.save.SaveState
import com.zunogen.shapelegends.game.util.TimeSource
import com.zunogen.shapelegends.game.util.localDay
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom

/**
 * Owns the save. Every change goes through [update] (or [claim]), which applies a pure function
 * to the current state under a lock and writes the result atomically before publishing it, so the
 * screen never shows progress that is not on disk.
 */
class GameStore(
    context: Context,
    val balance: Balance,
    private val time: TimeSource,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val dir = File(context.filesDir, "save")
    private val main = AtomicJsonFile(dir, "save")
    private val settingsFile = AtomicJsonFile(dir, "settings")
    private val lock = Mutex()

    private val _state = MutableStateFlow<SaveState?>(null)
    val state: StateFlow<SaveState?> = _state.asStateFlow()

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    /** Set when the save was damaged and restored from a snapshot, or could not be restored. */
    private val _loadProblem = MutableStateFlow<LoadProblem?>(null)
    val loadProblem: StateFlow<LoadProblem?> = _loadProblem.asStateFlow()

    enum class LoadProblem { RestoredFromSnapshot, Unrecoverable }

    val current: SaveState get() = checkNotNull(_state.value) { "save not loaded" }

    suspend fun load(): SaveState = lock.withLock {
        _state.value?.let { return it }
        withContext(io) {
            _settings.value = settingsFile.read()?.let { runCatching { json.decodeFromString(Settings.serializer(), it) }.getOrNull() } ?: Settings()
            val text = main.read()
            var loaded: SaveState? = text?.let { decode(it) }
            if (loaded == null && main.exists()) {
                // The main file is damaged: fall back to the newest good snapshot.
                loaded = snapshots().firstNotNullOfOrNull { f -> runCatching { decode(f.readText()) }.getOrNull() }
                _loadProblem.value = if (loaded != null) LoadProblem.RestoredFromSnapshot else LoadProblem.Unrecoverable
            }
            val s = loaded ?: GameLogic.newGame(SecureRandom().nextLong(), time.now(), balance).also { write(it) }
            _state.value = s
            s
        }
    }

    private fun decode(text: String): SaveState? = runCatching {
        SaveMigrations.migrate(json.parseToJsonElement(text)).let { json.decodeFromJsonElement(SaveState.serializer(), it) }
    }.onFailure { Log.w(TAG, "save decode failed", it) }.getOrNull()

    /** Applies [f] to the save, writes it, then publishes it. Returns the new state. */
    suspend fun update(f: (SaveState) -> SaveState): SaveState = lock.withLock {
        val before = current
        val after = f(before)
        if (after !== before) {
            withContext(io) { write(after) }
            _state.value = after
        }
        after
    }

    /** Like [update], but the change runs at most once per [claimId], even across restarts. */
    suspend fun claim(claimId: String, f: (SaveState) -> SaveState): Boolean {
        var applied = false
        update { s -> GameLogic.claim(s, claimId) { applied = true; f(it) } }
        return applied
    }

    suspend fun updateSettings(f: (Settings) -> Settings) = lock.withLock {
        val next = f(_settings.value)
        withContext(io) { settingsFile.write(json.encodeToString(Settings.serializer(), next)) }
        _settings.value = next
    }

    /** Replaces the whole save (import). Keeps a backup of the old one first. */
    suspend fun replace(s: SaveState) = lock.withLock {
        withContext(io) {
            _state.value?.let { File(dir, "backup-before-import.json").writeText(json.encodeToString(SaveState.serializer(), it)) }
            write(s)
        }
        _state.value = s
    }

    /** Reset progress: deletes save, snapshots and settings, then starts a new game. */
    suspend fun reset() = lock.withLock {
        withContext(io) {
            dir.listFiles()?.forEach { it.deleteRecursively() }
            val s = GameLogic.newGame(SecureRandom().nextLong(), time.now(), balance)
            write(s)
            _state.value = s
            _settings.value = Settings()
        }
    }

    fun encode(s: SaveState): String = json.encodeToString(SaveState.serializer(), s)

    fun decodeExternal(text: String): SaveState? = decode(text)

    private fun write(s: SaveState) {
        main.write(encode(s))
        snapshotIfDue(s)
    }

    /** Keeps three rolling daily snapshots for corruption recovery. */
    private fun snapshotIfDue(s: SaveState) {
        val day = time.localDay()
        val snapDir = File(dir, "snapshots").apply { mkdirs() }
        val f = File(snapDir, "snap-$day.json")
        if (f.exists()) return
        f.writeText(encode(s))
        snapDir.listFiles { x -> x.name.startsWith("snap-") }?.sortedByDescending { it.name }?.drop(3)?.forEach { it.delete() }
    }

    private fun snapshots(): List<File> =
        File(dir, "snapshots").listFiles { x -> x.name.startsWith("snap-") }?.sortedByDescending { it.name } ?: emptyList()

    companion object {
        private const val TAG = "GameStore"
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }
    }
}
