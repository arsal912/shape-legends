package com.zunogen.shapelegends.battle

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.zunogen.shapelegends.R
import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.engine.Battle
import com.zunogen.shapelegends.game.engine.Outcome
import com.zunogen.shapelegends.game.engine.St

/** Plain snapshot of what the HUD shows, filled by the render thread and copied by the UI thread. */
class HudFrame {
    var tick = 0
    var timer = 0
    var outcome = Outcome.None
    var freeze = 0
    var freezeSide = -1
    var combo = 0
    val active = IntArray(2)
    val tagCd = IntArray(2)
    val hp = Array(2) { FloatArray(3) }
    val alive = Array(2) { BooleanArray(3) }
    val hpNow = LongArray(2)
    val hpMax = LongArray(2)
    val energy = FloatArray(2)
    val cd = IntArray(2)
    val cdMax = IntArray(2)
    var activeStuck = false

    fun copyFrom(o: HudFrame) {
        tick = o.tick; timer = o.timer; outcome = o.outcome; freeze = o.freeze; freezeSide = o.freezeSide; combo = o.combo
        for (s in 0..1) {
            active[s] = o.active[s]; tagCd[s] = o.tagCd[s]; hpNow[s] = o.hpNow[s]; hpMax[s] = o.hpMax[s]; energy[s] = o.energy[s]
            for (i in 0..2) { hp[s][i] = o.hp[s][i]; alive[s][i] = o.alive[s][i] }
        }
        cd[0] = o.cd[0]; cd[1] = o.cd[1]; cdMax[0] = o.cdMax[0]; cdMax[1] = o.cdMax[1]; activeStuck = o.activeStuck
    }
}

/**
 * One battle on screen: the simulation, its renderer, touch input and the HUD snapshot.
 * Created when the battle screen opens; survives configuration changes via the ViewModel store.
 */
class BattleSession(
    val plan: BattlePlan,
    val battleId: Long,
    private val context: Context,
    private val balance: Balance,
    val options: RenderOptions,
    val targetFps: Int,
    val fx: BattleFx?,
) {
    val battle = Battle(plan.setup, balance)
    /** Real-time playback rate; 1.5 on cleared campaign stages when the player turns that on. Never changes the simulation. */
    @Volatile var playback = 1.0
    val latch = InputLatch()
    @Volatile var paused = false
    @Volatile var renderer: BattleRenderer? = null
        private set
    private var atlases: Array<Array<FighterAtlas>>? = null
    private var backdrop: Backdrop? = null
    private var size = 0 to 0
    private val hud = HudFrame()
    /** Set once the result has been written to the save. */
    @Volatile var resultApplied = false

    @Synchronized
    fun prepare(w: Int, h: Int) {
        if (size == (w to h) && renderer != null) return
        size = w to h
        val pxPerDp = h / 360f
        val k = 0.75f * pxPerDp * 1.15f * 1.3f
        if (atlases == null) {
            atlases = Array(2) { s -> battle.sides[s].fighters.map { FighterAtlas(it.genome, it.setup.skin, k) }.toTypedArray() }
        }
        backdrop = Backdrop(plan.biome, plan.setup.seed, w, h, pxPerDp, 960f, options.quality)
        val tf: Typeface = ResourcesCompat.getFont(context, R.font.russo_one) ?: Typeface.DEFAULT_BOLD
        renderer = BattleRenderer(battle, atlases!!, backdrop!!, w, h, pxPerDp, options, tf, fx)
    }

    /** Requests from the UI thread, applied on the render thread before the next tick. */
    @Volatile var fillEnergy = false

    fun beforeTick() {
        if (fillEnergy) { fillEnergy = false; battle.sides[0].f.energy = 100.0 }
    }

    /** Called by the render thread after each frame. */
    fun publishHud() {
        synchronized(hud) {
            hud.tick = battle.tick; hud.timer = battle.secondsLeft(); hud.outcome = battle.outcome
            hud.freeze = battle.freeze; hud.freezeSide = battle.freezeSide
            for (s in 0..1) {
                val side = battle.sides[s]
                hud.active[s] = side.active; hud.tagCd[s] = side.tagCd
                side.fighters.forEachIndexed { i, f -> hud.hp[s][i] = f.hpFrac.toFloat(); hud.alive[s][i] = f.alive }
                val f = side.f
                hud.hpNow[s] = f.hp.toLong().coerceAtLeast(0); hud.hpMax[s] = f.maxHp.toLong(); hud.energy[s] = f.energy.toFloat()
            }
            val p = battle.sides[0].f
            hud.cd[0] = p.cd[0]; hud.cd[1] = p.cd[1]
            hud.cdMax[0] = (p.skill(0).cooldown(p.lv1) * 60).toInt(); hud.cdMax[1] = (p.skill(1).cooldown(p.lv2) * 60).toInt()
            val e = battle.sides[1].f
            hud.combo = if (e.st == St.HitStun || e.st == St.Knockdown) e.comboTaken else 0
            hud.activeStuck = !p.free
        }
    }

    fun readHud(into: HudFrame) = synchronized(hud) { into.copyFrom(hud) }

    /**
     * Drops the renderer and its bitmaps. They are not recycled by hand: the render thread may
     * still be finishing a frame with them, and the garbage collector frees them safely.
     */
    fun release() {
        renderer = null
        atlases = null; backdrop = null
    }
}
