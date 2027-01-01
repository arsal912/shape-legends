package com.zunogen.shapelegends.battle

import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.zunogen.shapelegends.game.engine.Battle
import com.zunogen.shapelegends.game.engine.Input
import java.util.concurrent.atomic.AtomicInteger

/**
 * Touch input from the UI thread, consumed once per tick on the render thread. Presses are
 * latched as bits so a quick tap between two ticks is never lost; held values are volatile.
 */
class InputLatch {
    private val presses = AtomicInteger(0)
    /** Called on the UI thread for every press (the tutorial listens to it). */
    @Volatile var listener: ((Int) -> Unit)? = null
    @Volatile var moveX = 0
    @Volatile var guard = false
    @Volatile var tag = -1

    /** Training input log. */
    @Volatile var trace: ((Int) -> Unit)? = null

    fun press(bit: Int) { presses.updateAndGet { it or bit }; listener?.invoke(bit); trace?.invoke(bit) }
    fun tagTo(index: Int) { tag = index; press(TAG) }

    fun consume(into: Input) {
        val p = presses.getAndSet(0)
        into.moveX = moveX
        into.guard = guard
        into.attack = p and ATTACK != 0
        into.skill1 = p and SKILL1 != 0
        into.skill2 = p and SKILL2 != 0
        into.ult = p and ULT != 0
        into.jump = p and JUMP != 0
        into.dash = if (p and DASH_R != 0) 1 else if (p and DASH_L != 0) -1 else 0
        into.tag = if (p and TAG != 0) tag else -1
    }

    fun reset() { presses.set(0); moveX = 0; guard = false }

    companion object {
        const val ATTACK = 1; const val SKILL1 = 2; const val SKILL2 = 4; const val ULT = 8
        const val JUMP = 16; const val DASH_L = 32; const val DASH_R = 64; const val TAG = 128
    }
}

/**
 * The battle surface: a dedicated render thread, paced by vsync through its own Choreographer,
 * steps the simulation at a fixed 60 Hz (scaled by Speed Rush and KO slow motion) and draws
 * interpolated frames with a hardware canvas.
 */
@android.annotation.SuppressLint("ViewConstructor") // Only ever created in code with its session, never inflated.
class BattleSurface(context: Context, private val session: BattleSession) : SurfaceView(context), SurfaceHolder.Callback {
    private var thread: HandlerThread? = null
    @Volatile private var running = false

    init {
        holder.addCallback(this)
        keepScreenOn = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (Build.VERSION.SDK_INT >= 30) runCatching { holder.surface.setFrameRate(session.targetFps.toFloat(), Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        stop()
        session.prepare(width, height)
        running = true
        val t = HandlerThread("battle-render", android.os.Process.THREAD_PRIORITY_DISPLAY).apply { start() }
        thread = t
        Handler(t.looper).post { FrameDriver(holder).start() }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) = stop()

    private fun stop() {
        running = false
        val t = thread ?: return
        thread = null
        t.quitSafely()
        runCatching { t.join(500) }
    }

    /** Runs on the render thread: one step-and-draw per vsync. */
    private inner class FrameDriver(private val holder: SurfaceHolder) : Choreographer.FrameCallback {
        private val battle: Battle = session.battle
        private val tickNs = 1_000_000_000.0 / battle.b.engine.ticksPerSecond
        private val input = Input()
        private var last = 0L
        private var acc = 0.0
        private var skip = false
        private val choreographer = Choreographer.getInstance()

        fun start() = choreographer.postFrameCallback(this)

        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            choreographer.postFrameCallback(this)
            // 30 fps setting: draw every other vsync.
            if (session.targetFps < 50) { skip = !skip; if (skip) return }
            if (last == 0L) last = frameTimeNanos
            val dt = (frameTimeNanos - last).coerceIn(0L, 100_000_000L)
            last = frameTimeNanos
            val renderer = session.renderer ?: return
            if (!session.paused) {
                val speed = battle.speed * session.playback * (if (renderer.slowMo > 0f) 0.35 else 1.0)
                acc += dt * speed
                var steps = 0
                while (acc >= tickNs && steps < 5) {
                    session.beforeTick()
                    renderer.beforeStep()
                    session.latch.consume(input)
                    battle.step(input)
                    acc -= tickNs
                    steps++
                }
                if (steps == 5) acc = 0.0
            }
            val alpha = (acc / tickNs).toFloat().coerceIn(0f, 1f)
            var canvas: Canvas? = null
            try {
                if (!holder.surface.isValid) return
                canvas = holder.lockHardwareCanvas()
                if (canvas != null) renderer.draw(canvas, alpha, if (session.paused) 0f else dt / 1e9f)
            } catch (_: IllegalStateException) {
                // The surface went away; surfaceDestroyed stops the driver.
            } catch (_: IllegalArgumentException) {
            } finally {
                if (canvas != null) runCatching { holder.unlockCanvasAndPost(canvas) }
            }
            session.publishHud()
        }
    }
}
