package com.zunogen.shapelegends

import android.app.Application
import android.os.StrictMode
import com.zunogen.shapelegends.data.GameStore
import com.zunogen.shapelegends.data.SystemTime
import com.zunogen.shapelegends.game.balance.Balance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ShapeLegendsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectActivityLeaks().penaltyLog().build())
        }
        container = AppContainer(this)
    }
}

/** Manual dependency graph (see ARCHITECTURE.md for why this replaces Hilt). */
class AppContainer(val app: Application) {
    val balance: Balance = app.assets.open("balance/balance_v1.json").bufferedReader().use { Balance.parse(it.readText()) }
    val time = SystemTime()
    val store = GameStore(app, balance, time)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val haptics = Haptics(app) { store.settings.value.haptics }
    val audio = com.zunogen.shapelegends.audio.AudioEngine(app) { store.settings.value }

    /** False while the device clock looks tampered with; time-based rewards wait until it is consistent again. */
    fun clockOk(): Boolean = time.trusted(store.state.value?.clock?.lastTrustedWall ?: 0)

    /** Remembers the latest trusted wall time (at most every 10 minutes, to keep writes rare). */
    suspend fun markClockTrusted() {
        val s = store.state.value ?: return
        val now = time.now()
        if (clockOk() && now - s.clock.lastTrustedWall > 10 * 60_000L) store.update { it.copy(clock = it.clock.copy(lastTrustedWall = now, suspicious = false)) }
    }

    companion object {
        const val CLOCK_MESSAGE = "Your device clock jumped. Daily rewards pause until it is back to normal. Your progress is safe."
    }

    init {
        // Music and sound pause whenever the whole app leaves the screen.
        androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onStart(owner: androidx.lifecycle.LifecycleOwner) { audio.onForeground() }
            override fun onStop(owner: androidx.lifecycle.LifecycleOwner) { audio.onBackground() }
        })
    }
}
