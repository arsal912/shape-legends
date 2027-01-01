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
}
