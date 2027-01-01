package com.zunogen.shapelegends.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.zunogen.shapelegends.data.Settings
import java.util.concurrent.Executors

/** Every sound the game can make. Code plays cues, never file names. Files come from tools/sfx/make_audio.py. */
enum class Cue(val file: String, val maxVoices: Int = 2, val minGapMs: Int = 35, val gain: Float = 1f, val voice: Boolean = false) {
    UiTap("ui_tap", 2, 40, 0.7f), UiBack("ui_back", 1, 60, 0.7f), UiConfirm("ui_confirm", 1, 80), UiError("ui_error", 1, 150), UiToggle("ui_toggle", 2, 40, 0.8f),
    Claim("claim", 2, 120), RewardPop("reward_pop", 3, 40), LevelUp("level_up", 1, 500), Star1("star_1", 1, 50), Star2("star_2", 1, 50), Star3("star_3", 1, 50),
    ChestOpen("chest_open", 1, 300), ForgeCharge("forge_charge", 1, 300), ForgeReveal("forge_reveal", 1, 300), RevealRare("reveal_rare", 1, 300), Purchase("purchase", 1, 150),
    SwingLight("swing_light", 3, 30, 0.6f), SwingHeavy("swing_heavy", 2, 40, 0.7f),
    HitLight("hit_light", 3, 30, 0.9f), HitHeavy("hit_heavy", 2, 40), HitCrit("hit_crit", 2, 40), Block("block", 2, 40, 0.8f), PerfectGuard("perfect_guard", 1, 80),
    Ko("ko", 1, 200), Jump("jump", 2, 60, 0.6f), Land("land", 2, 60, 0.6f), Dash("dash", 2, 60, 0.7f), Tag("tag", 1, 150), Projectile("projectile", 3, 40, 0.8f),
    SkillFire("skill_fire", 2, 80), SkillWater("skill_water", 2, 80), SkillEarth("skill_earth", 2, 80), SkillAir("skill_air", 2, 80), SkillLight("skill_light", 2, 80), SkillShadow("skill_shadow", 2, 80),
    UltCharge("ult_charge", 1, 300), UltHit("ult_hit", 2, 60), Heal("heal", 1, 150, 0.8f), Shield("shield", 1, 150, 0.8f), Status("status", 2, 100, 0.5f),
    Tick("tick", 1, 500, 0.8f), TimeUp("time_up", 1, 500), JingleVictory("jingle_victory", 1, 1000), JingleDefeat("jingle_defeat", 1, 1000),
    // Fighter shouts; follow the Voices volume instead of Sound effects.
    VoAttack("vo_attack", 2, 250, 0.8f, true), VoHeavy("vo_heavy", 2, 350, 0.9f, true), VoHurt("vo_hurt", 2, 450, 0.85f, true),
    VoKo("vo_ko", 1, 600, 1f, true), VoUlt("vo_ult", 1, 800, 1f, true), VoVictory("vo_victory", 1, 1000, 1f, true);

    companion object {
        fun skill(element: Int): Cue = when (element) { 0 -> SkillFire; 1 -> SkillWater; 2 -> SkillEarth; 3 -> SkillAir; 4 -> SkillLight; else -> SkillShadow }
    }
}

enum class MusicTrack(val file: String) { Menu("music_menu"), Battle("music_battle"), Boss("music_boss") }

/**
 * SFX through a preloaded SoundPool with per-cue polyphony limits; music through two MediaPlayers
 * so tracks crossfade. Honours the Music and SFX volume settings, ducks music during Ultimates,
 * pauses when the app is in the background and follows audio focus.
 */
class AudioEngine(private val context: Context, private val settings: () -> Settings) {
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(attrs).build()
    private val ids = IntArray(Cue.entries.size)
    @Volatile private var ready = BooleanArray(Cue.entries.size)
    private val last = LongArray(Cue.entries.size)
    private val voices = Array(Cue.entries.size) { IntArray(it.let { i -> Cue.entries[i].maxVoices }) }
    private val voiceNext = IntArray(Cue.entries.size)
    private val main = Handler(Looper.getMainLooper())
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var current: MediaPlayer? = null
    private var currentTrack: MusicTrack? = null
    private var fadingOut: MediaPlayer? = null
    private var fade = 1f
    private var duck = 1f
    private var focusDuck = 1f
    private var inBackground = false
    private var focusLost = false
    private var wanted: MusicTrack? = null

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setOnAudioFocusChangeListener({ change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { focusLost = true; current?.takeIf { it.isPlaying }?.pause() }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> { focusDuck = 0.3f; applyVolume() }
                AudioManager.AUDIOFOCUS_GAIN -> { focusLost = false; focusDuck = 1f; if (!inBackground) current?.start(); applyVolume() }
            }
        }, main)
        .build()

    init {
        val r = BooleanArray(Cue.entries.size)
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            val i = ids.indexOf(sampleId)
            if (i >= 0 && status == 0) { r[i] = true; ready = r }
        }
        Executors.newSingleThreadExecutor().execute {
            Cue.entries.forEach { c ->
                runCatching { context.assets.openFd("audio/${c.file}.ogg").use { ids[c.ordinal] = pool.load(it, 1) } }
                    .onFailure { Log.w(TAG, "missing sfx ${c.file}", it) }
            }
        }
    }

    /** Plays a cue. [pitch] 0.5–2, [pan] −1 (left) to 1 (right). Safe to call from any thread. */
    fun play(cue: Cue, pitch: Float = 1f, pan: Float = 0f, gain: Float = 1f) {
        val i = cue.ordinal
        if (!ready[i] || inBackground) return
        val st = settings()
        val vol = if (st.mute) 0f else (if (cue.voice) st.voice else st.sfx) * cue.gain * gain
        if (vol <= 0.001f) return
        val now = SystemClock.uptimeMillis()
        synchronized(last) {
            if (now - last[i] < cue.minGapMs) return
            last[i] = now
            val v = voices[i]
            val slot = voiceNext[i]
            if (v[slot] != 0) pool.stop(v[slot])
            val l = vol * (if (pan > 0) 1 - pan else 1f)
            val r = vol * (if (pan < 0) 1 + pan else 1f)
            v[slot] = pool.play(ids[i], l.coerceIn(0f, 1f), r.coerceIn(0f, 1f), 1, 0, pitch.coerceIn(0.5f, 2f))
            voiceNext[i] = (slot + 1) % v.size
        }
    }

    /** Switches music with a crossfade. Null stops music. */
    fun music(track: MusicTrack?) = main.post {
        wanted = track
        if (track == currentTrack) { if (track != null && current?.isPlaying == false && !inBackground && !focusLost) current?.start(); return@post }
        fadingOut?.release()
        fadingOut = current
        current = null
        currentTrack = track
        if (track != null) {
            current = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    context.assets.openFd("audio/${track.file}.ogg").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                    isLooping = true
                    prepare()
                    setVolume(0f, 0f)
                }
            }.onFailure { Log.w(TAG, "music ${track.file}", it) }.getOrNull()
            if (!inBackground && am.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) current?.start()
        }
        fade = 0f
        stepFade()
    }

    private fun stepFade() {
        fade = (fade + 0.08f).coerceAtMost(1f)
        applyVolume()
        fadingOut?.let { val v = (1 - fade) * baseMusic(); it.setVolume(v, v) }
        if (fade < 1f) main.postDelayed({ stepFade() }, 40) else { fadingOut?.release(); fadingOut = null }
    }

    private fun baseMusic(): Float = settings().let { if (it.mute) 0f else it.music } * duck * focusDuck

    private fun applyVolume() {
        val v = baseMusic() * fade
        current?.setVolume(v, v)
    }

    /** Lowers music during the Ultimate cinematic and result jingles. */
    fun duckMusic(on: Boolean) = main.post { duck = if (on) 0.3f else 1f; applyVolume() }

    /** Re-reads the volume settings (called when Settings change). */
    fun refreshVolumes() = main.post { applyVolume() }

    fun onBackground() = main.post {
        inBackground = true
        pool.autoPause()
        current?.takeIf { it.isPlaying }?.pause()
    }

    fun onForeground() = main.post {
        inBackground = false
        pool.autoResume()
        if (wanted != null && !focusLost && am.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) current?.start()
    }

    private companion object { const val TAG = "AudioEngine" }
}
