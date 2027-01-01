package com.zunogen.shapelegends.battle

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import com.zunogen.shapelegends.game.engine.Battle
import com.zunogen.shapelegends.game.engine.EventType
import com.zunogen.shapelegends.game.engine.Fighter
import com.zunogen.shapelegends.game.engine.MoveId
import com.zunogen.shapelegends.game.engine.St
import com.zunogen.shapelegends.game.engine.U
import com.zunogen.shapelegends.game.model.Pose
import com.zunogen.shapelegends.game.model.SkillTemplate
import com.zunogen.shapelegends.ui.fighter.Rig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Render options from Settings. */
class RenderOptions(val quality: Int, val shake: Boolean, val reduceMotion: Boolean, val damageNumbers: Boolean, val colorblind: Boolean)

/** Sound/haptic hooks for battle events (implemented by the audio layer). */
interface BattleFx {
    fun onEvent(type: EventType, side: Int, amount: Long, element: Int, extra: Int, pan: Float)
}

/**
 * Draws one battle frame on a hardware canvas. Everything it uses per frame is preallocated:
 * particles and damage numbers live in fixed pools and fighters are drawn from their atlases.
 */
class BattleRenderer(
    private val battle: Battle,
    private val atlases: Array<Array<FighterAtlas>>,
    private val backdrop: Backdrop,
    private val w: Int,
    private val h: Int,
    private val px: Float,
    private val opt: RenderOptions,
    typeface: Typeface,
    private val fx: BattleFx?,
) {
    private val worldWdp = U.WORLD_W / U.DP.toFloat()
    private val viewWdp = w / px
    var camX = worldWdp / 2; private set
    private var zoom = 1f
    private val ground = backdrop.ground
    private var time = 0f
    private var shake = 0f
    private var flash = 0f
    private var flashColor = Color.WHITE
    private var lastEvent = 0L
    /** Set on the final KO: the loop slows the game down for a moment. */
    var slowMo = 0f; private set

    // Interpolation: positions before the latest step.
    private val prevX = Array(2) { FloatArray(3) }
    private val prevY = Array(2) { FloatArray(3) }

    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val flashPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_ATOP) }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; alpha = 90 }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textAlign = Paint.Align.CENTER }
    private val numStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textAlign = Paint.Align.CENTER; style = Paint.Style.STROKE; color = 0xFF12070F.toInt(); strokeJoin = Paint.Join.ROUND }
    private val tmpPath = Path()
    private val rig = Rig()
    private val rigA = Rig()
    private val rigB = Rig()
    private val poseRigs = Pose.entries.map { Rig.of(it) }.toTypedArray()

    // Particle pool.
    private val maxP = if (opt.quality >= 2) 250 else if (opt.quality == 1) 140 else 60
    private val pX = FloatArray(maxP); private val pY = FloatArray(maxP); private val pVx = FloatArray(maxP); private val pVy = FloatArray(maxP)
    private val pLife = FloatArray(maxP); private val pMax = FloatArray(maxP); private val pSize = FloatArray(maxP); private val pColor = IntArray(maxP)
    private val pShape = IntArray(maxP); private val pGrav = FloatArray(maxP)
    private var pNext = 0

    // Damage numbers.
    private val maxN = 24
    private val nX = FloatArray(maxN); private val nY = FloatArray(maxN); private val nLife = FloatArray(maxN); private val nSize = FloatArray(maxN)
    private val nColor = IntArray(maxN); private val nLen = IntArray(maxN); private val nText = Array(maxN) { CharArray(24) }
    private var nNext = 0

    private val elementColor = intArrayOf(0xFFFF5A36.toInt(), 0xFF2F8BFF.toInt(), 0xFFC98B3A.toInt(), 0xFF5EEAD4.toInt(), 0xFFFFD84D.toInt(), 0xFFB04BFF.toInt())

    fun beforeStep() {
        for (s in 0..1) for (f in battle.sides[s].fighters) { prevX[s][f.index] = f.x.toFloat(); prevY[s][f.index] = f.y.toFloat() }
    }

    private fun sx(worldU: Float): Float = ((worldU / U.DP) - camX) * px * zoom + w / 2f
    private fun sy(heightU: Float): Float = ground - heightU / U.DP * px * zoom

    fun draw(c: Canvas, alpha: Float, dt: Float) {
        time += dt
        consumeEvents()
        updateCamera(alpha, dt)
        var ox = 0f; var oy = 0f
        if (shake > 0 && opt.shake && !opt.reduceMotion) {
            ox = (sin(time * 71f) * shake * px); oy = (cos(time * 53f) * shake * px * 0.6f)
        }
        shake = max(0f, shake - dt * 14f)
        if (slowMo > 0) slowMo = max(0f, slowMo - dt)
        c.save()
        c.translate(ox, oy)
        drawBackdrop(c)
        drawTraps(c)
        // Draw the fighter that is attacking on top.
        val a = battle.sides[0].f; val b = battle.sides[1].f
        val aTop = a.st == St.Attack || a.st == St.Skill || a.st == St.Ult
        if (aTop) { drawFighter(c, b, alpha); drawFighter(c, a, alpha) } else { drawFighter(c, a, alpha); drawFighter(c, b, alpha) }
        drawProjectiles(c)
        updateAndDrawParticles(c, dt)
        if (opt.damageNumbers) drawNumbers(c, dt)
        if (showHitboxes) drawHitboxes(c)
        c.restore()
        if (battle.freeze > 0) { fill.color = 0xB8050814.toInt(); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fill) }
        if (flash > 0) {
            fill.color = flashColor; fill.alpha = (min(1f, flash) * 110).toInt()
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fill)
            flash = max(0f, flash - dt * 5f)
        }
    }

    /** Training: hurtboxes (cyan, dashed) and active attack boxes (red). */
    @Volatile var showHitboxes = false
    private val boxStroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE }
    private val boxFill = android.graphics.Paint()
    private var dash: android.graphics.DashPathEffect? = null

    private fun drawHitboxes(c: Canvas) {
        boxStroke.strokeWidth = 2f * px
        val d = dash ?: android.graphics.DashPathEffect(floatArrayOf(6f * px, 4f * px), 0f).also { dash = it }
        for (s in battle.sides) {
            val f = s.f
            if (!f.alive) continue
            val l = sx(f.left().toFloat()); val r = sx(f.right().toFloat())
            val top = sy((f.y + f.height).toFloat()); val bottom = sy(f.y.toFloat())
            boxFill.color = 0x1422D3EE; c.drawRect(l, top, r, bottom, boxFill)
            boxStroke.color = 0xFF22D3EE.toInt(); boxStroke.pathEffect = d; c.drawRect(l, top, r, bottom, boxStroke)
            battle.activeHitbox(f)?.let { hb ->
                val hl = sx(hb[0].toFloat()); val hr = sx(hb[2].toFloat())
                val ht = sy(hb[3].toFloat()); val hbm = sy(hb[1].toFloat())
                boxFill.color = 0x29EF4444; c.drawRect(hl, ht, hr, hbm, boxFill)
                boxStroke.color = 0xFFEF4444.toInt(); boxStroke.pathEffect = null; c.drawRect(hl, ht, hr, hbm, boxStroke)
            }
        }
    }

    private fun updateCamera(alpha: Float, dt: Float) {
        val a = battle.sides[0].f; val b = battle.sides[1].f
        val ax = lerp(prevX[0][a.index], a.x.toFloat(), alpha) / U.DP
        val bx = lerp(prevX[1][b.index], b.x.toFloat(), alpha) / U.DP
        val dist = abs(ax - bx)
        val targetZoom = if (opt.reduceMotion) 1f else (1.12f - (dist - 180f) / 1400f).coerceIn(1f, 1.12f)
        zoom += (targetZoom - zoom) * min(1f, dt * 3f)
        val half = viewWdp / 2 / zoom
        val mid = (ax + bx) / 2
        val target = if (half * 2 >= worldWdp) worldWdp / 2 else mid.coerceIn(half, worldWdp - half)
        camX += (target - camX) * min(1f, dt * 4f)
    }

    private fun drawBackdrop(c: Canvas) {
        // Layers are stored at backdrop.scale; draw them scaled back up to screen size.
        val k = backdrop.scale
        c.save()
        c.scale(1f / k, 1f / k)
        c.drawBitmap(backdrop.sky, 0f, 0f, bmpPaint)
        val left = camX - viewWdp / 2
        for (i in backdrop.layers.indices) {
            val f = backdrop.factors[i]
            val x = -(left * f) * px
            c.drawBitmap(backdrop.layers[i], (x - 20 * px) * k, 0f, bmpPaint)
        }
        c.restore()
        // Drifting embers/dust.
        if (opt.quality > 0 && !opt.reduceMotion) {
            fill.color = Backdrop.withAlpha(backdrop.biome.glow, 0.55f)
            for (i in 0 until 14) {
                val fx = ((i * 97.3f + time * (8f + i % 5 * 3f)) % (viewWdp + 40f)) - 20f
                val fy = (ground / px) * (0.2f + (i * 37 % 60) / 100f) + sin(time * 0.8f + i) * 6f
                c.drawCircle(fx * px, fy * px, (1.2f + i % 3 * 0.6f) * px, fill)
            }
        }
    }

    // ---- Fighters -----------------------------------------------------------------------------

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun ease(t: Float): Float { val x = t.coerceIn(0f, 1f); return 1 - (1 - x) * (1 - x) }

    private fun poseFor(f: Fighter, out: Rig) {
        val t = time
        val p = if (f.stLen > 0) (f.sf.toFloat() / f.stLen).coerceIn(0f, 1f) else 0f
        val idle = poseRigs[Pose.Idle.ordinal]; val atk = poseRigs[Pose.Attack.ordinal]; val hurt = poseRigs[Pose.Hurt.ordinal]
        val ko = poseRigs[Pose.Ko.ordinal]; val vic = poseRigs[Pose.Victory.ordinal]
        val still = opt.reduceMotion
        when (f.st) {
            St.Idle, St.Bench -> {
                out.lerp(idle, idle, 0f)
                if (!still) { out.dy += sin(t * 4.5f) * 2.5f; out.hands[1] += sin(t * 4.5f + 1f) * 3f; out.hands[3] += sin(t * 4.5f + 1.4f) * 3f }
            }
            St.Walk -> {
                out.lerp(idle, idle, 0f)
                val dir = if (f.vx * f.facing >= 0) 1f else -1f
                out.rot = 6f * dir
                if (!still) {
                    val s = sin(t * 13f)
                    out.feet[0] += s * 9f; out.feet[2] -= s * 9f
                    out.hands[0] -= s * 7f; out.hands[2] += s * 7f
                    out.dy -= abs(s) * 3f
                }
            }
            St.Dash, St.BackDash -> {
                out.lerp(idle, atk, 0.5f)
                val fwd = f.st == St.Dash
                out.rot = if (fwd) 16f else -12f
                out.sx = 1.1f; out.sy = 0.92f
                out.hands[0] -= 20f; out.hands[2] -= if (fwd) 30f else 0f
                out.expression = Pose.Attack
            }
            St.Air -> {
                if (f.move == MoveId.AirAtk) { out.lerp(idle, atk, ease(f.skillTick / 5f)); out.hands[3] += 30f; out.rot = 20f }
                else {
                    out.lerp(idle, vic, 0.35f)
                    val rising = f.vy > 0
                    out.sx = if (rising) 0.94f else 1.02f; out.sy = if (rising) 1.08f else 0.98f
                    out.feet[1] -= 8f; out.feet[3] -= 8f
                }
            }
            St.Attack, St.TagIn -> attackPose(f, out, idle, atk)
            St.Guard, St.Stance -> {
                out.lerp(idle, idle, 0f)
                out.hands[0] = 38f; out.hands[1] = -12f; out.hands[2] = 50f; out.hands[3] = 10f
                out.rot = -6f; out.dy = 2f
                out.expression = Pose.Attack
            }
            St.HitStun, St.BlockStun -> {
                out.lerp(hurt, hurt, 0f)
                if (!still) out.rot += sin(f.sf * 2.3f) * 4f * (1 - p)
                if (f.st == St.BlockStun) { out.hands[0] = 38f; out.hands[1] = -12f; out.hands[2] = 50f; out.hands[3] = 10f; out.expression = Pose.Attack }
            }
            St.Knockdown -> out.lerp(hurt, ko, ease(f.sf / 12f))
            St.GetUp -> out.lerp(ko, idle, ease(p))
            St.Skill -> skillPose(f, out, idle, atk, vic)
            St.UltFreeze -> { out.lerp(vic, vic, 0f); if (!still) out.dy += sin(t * 9f) * 2f }
            St.Ult -> {
                val k = ((f.sf - 4) / 8) % 2
                out.lerp(idle, atk, 1f)
                if (k == 1) { out.hands[0] = 84f; out.hands[1] = 4f; out.hands[2] = 50f; out.hands[3] = -20f }
                out.rot = 12f
            }
            St.Ko -> out.lerp(ko, ko, 0f)
            St.Victory -> { out.lerp(vic, vic, 0f); if (!still) { out.dy += sin(t * 6f) * 3f; out.hands[1] += sin(t * 6f) * 4f; out.hands[3] += cos(t * 6f) * 4f } }
        }
    }

    private fun attackPose(f: Fighter, out: Rig, idle: Rig, atk: Rig) {
        val fd = when (f.move) { MoveId.Fin -> battle.b.engine.finisher; MoveId.Entry -> com.zunogen.shapelegends.game.balance.FrameData(6, 5, 14); else -> battle.b.engine.light }
        val p = when {
            f.sf < fd.startup -> ease(f.sf.toFloat() / fd.startup)
            f.sf < fd.startup + fd.active -> 1f
            else -> 1f - ease((f.sf - fd.startup - fd.active).toFloat() / fd.recovery)
        }
        out.lerp(idle, atk, p)
        when (f.move) {
            MoveId.L2 -> { out.hands[0] = lerp(idle.hands[0], 80f, p); out.hands[1] = lerp(idle.hands[1], 2f, p); out.hands[2] = lerp(idle.hands[2], 40f, p); out.hands[3] = lerp(idle.hands[3], 14f, p); out.rot = 6f * p }
            MoveId.L3 -> { out.hands[3] = lerp(idle.hands[3], -42f, p); out.hands[2] = lerp(idle.hands[2], 72f, p); out.rot = -4f * p; out.dy -= 6f * p }
            MoveId.Fin, MoveId.Entry -> { out.hands[0] = lerp(idle.hands[0], 70f, p); out.hands[1] = lerp(idle.hands[1], -16f, p); out.hands[2] = lerp(idle.hands[2], 94f, p); out.rot = 14f * p; out.sx = 1f + 0.08f * p; out.sy = 1f - 0.05f * p }
            else -> Unit
        }
        out.expression = Pose.Attack
    }

    private fun skillPose(f: Fighter, out: Rig, idle: Rig, atk: Rig, vic: Rig) {
        val p = ease(f.sf / 8f)
        when (f.skill(f.skillSlot).template) {
            SkillTemplate.AreaBurst, SkillTemplate.Shield, SkillTemplate.HealOverTime -> { out.lerp(idle, vic, p); out.expression = Pose.Victory }
            SkillTemplate.DashStrike -> { out.lerp(idle, atk, p); out.rot = 18f * p; out.sx = 1.12f; out.sy = 0.92f }
            SkillTemplate.Uppercut -> { out.lerp(idle, atk, p); out.hands[3] = -50f * p; out.dy -= 10f * p }
            SkillTemplate.Barrage -> { out.lerp(idle, atk, 1f); if ((f.sf / 4) % 2 == 1) { out.hands[0] = 82f; out.hands[1] = 0f; out.hands[2] = 46f; out.hands[3] = 12f } }
            else -> { out.lerp(idle, atk, p) }
        }
        if (out.expression == Pose.Idle) out.expression = Pose.Attack
    }

    private fun drawFighter(c: Canvas, f: Fighter, alpha: Float) {
        if (f.st == St.Bench) return
        val at = atlases[f.side][f.index]
        val x = sx(lerp(prevX[f.side][f.index], f.x.toFloat(), alpha))
        val yU = lerp(prevY[f.side][f.index], f.y.toFloat(), alpha)
        val vb = 0.75f * px * zoom
        val s = f.scale.toFloat()
        // KO'd fighters fade out before the next one tags in.
        val fade = if (f.st == St.Ko && f.koTick >= 0) (1f - (battle.tick - f.koTick) / 70f).coerceIn(0.15f, 1f) else 1f
        // Shadow on the ground, smaller as the fighter rises.
        val lift = (yU / U.DP / 120f).coerceIn(0f, 0.6f)
        shadowPaint.alpha = (90 * fade * (1 - lift)).toInt()
        val rx = 46f * s * vb * (1 - lift * 0.5f)
        c.drawOval(x - rx, ground - 7 * vb + 0 * px, x + rx, ground + 7 * vb, shadowPaint)
        poseFor(f, rig)
        c.save()
        c.translate(x, sy(yU) - 92f * vb)
        c.scale(vb, vb)
        // Aura.
        at.auraPaint.alpha = (255 * fade).toInt()
        c.drawCircle(0f, 0f, 98f, at.auraPaint)
        c.translate(0f, rig.dy)
        c.scale(f.facing * s, s)
        c.rotate(rig.rot)
        c.scale(rig.sx, rig.sy)
        bmpPaint.alpha = (255 * fade).toInt()
        at.back?.let { drawPart(c, it, 0f, 0f, 1f, 1f, false) }
        val flashOn = f.hitFlash > 3
        if (at.weapon != null && !at.weaponFront) drawPart(c, at.weapon, rig.hands[2] + weaponDx(at), rig.hands[3], 1f, 1f, false)
        drawPart(c, at.core[rig.expression.ordinal], 0f, 0f, 1f, 1f, flashOn)
        for (i in 0..1) drawPart(c, at.limb, rig.feet[i * 2], rig.feet[i * 2 + 1], 1f, 0.72f, flashOn)
        for (i in 0..1) drawPart(c, at.limb, rig.hands[i * 2], rig.hands[i * 2 + 1], 1f, 1f, flashOn)
        if (at.weapon != null && at.weaponFront) drawPart(c, at.weapon, rig.hands[2] + weaponDx(at), rig.hands[3], 1f, 1f, false)
        // Guard bubble and status overlays, in body space.
        if (f.st == St.Guard || f.st == St.BlockStun) {
            stroke.color = 0xFFC9D2F2.toInt(); stroke.alpha = 150; stroke.strokeWidth = 4f
            c.drawArc(-10f, -70f, 110f, 70f, -70f, 140f, false, stroke)
        }
        if (f.st == St.Stance) { stroke.color = Color.WHITE; stroke.alpha = (140 + 100 * sin(time * 20f)).toInt().coerceIn(0, 255); stroke.strokeWidth = 5f; c.drawCircle(0f, 0f, 70f, stroke) }
        if (f.shieldT > 0) { stroke.color = 0xFF22D3EE.toInt(); stroke.alpha = 170; stroke.strokeWidth = 4f; c.drawCircle(0f, 0f, 78f + sin(time * 6f) * 3f, stroke) }
        if (f.radiance > 0 || f.hot > 0) { stroke.color = if (f.hot > 0) 0xFF4ADE80.toInt() else 0xFFFFD84D.toInt(); stroke.alpha = 120; stroke.strokeWidth = 3f; c.drawCircle(0f, 0f, 66f, stroke) }
        c.restore()
        // Status particles.
        if (opt.quality > 0 && (battle.tick % 6 == 0)) {
            val cx = x / px; val cy = (sy(yU) - 92f * vb) / px
            if (f.burn > 0) spawn(cx + (rand() - 0.5f) * 40f, cy + 20f, (rand() - 0.5f) * 20f, -60f, 0.5f, 3f, 0xFFFF8A4C.toInt(), 0, -30f)
            if (f.soak > 0) spawn(cx + (rand() - 0.5f) * 40f, cy, 0f, 30f, 0.6f, 2.5f, 0xFF5AA9FF.toInt(), 0, 200f)
            if (f.stagger > 0) spawn(cx + (rand() - 0.5f) * 30f, cy - 50f, (rand() - 0.5f) * 30f, -20f, 0.5f, 3f, 0xFFDDA460.toInt(), 1, 0f)
        }
    }

    private fun weaponDx(at: FighterAtlas): Float = at.look.weapon?.dx?.toFloat() ?: 0f

    private fun drawPart(c: Canvas, p: Part, tx: Float, ty: Float, sxx: Float, syy: Float, flash: Boolean) {
        c.save()
        c.translate(tx, ty)
        if (sxx != 1f || syy != 1f) c.scale(sxx, syy)
        val inv = 1f / p.k
        c.scale(inv, inv)
        c.drawBitmap(p.bitmap, -p.originX, -p.originY, bmpPaint)
        if (flash) { flashPaint.alpha = 150; c.drawBitmap(p.bitmap, -p.originX, -p.originY, flashPaint) }
        c.restore()
    }

    // ---- Projectiles and traps ----------------------------------------------------------------

    private fun drawProjectiles(c: Canvas) {
        for (i in battle.pActive.indices) {
            if (!battle.pActive[i]) continue
            val x = sx(battle.pX[i].toFloat()); val y = sy(battle.pY[i].toFloat())
            val col = elementColor[battle.pElement[i]]
            fill.color = col; fill.alpha = 90
            c.drawCircle(x, y, 18f * px * zoom, fill)
            fill.alpha = 255
            c.drawCircle(x, y, 9f * px * zoom, fill)
            fill.color = Color.WHITE
            c.drawCircle(x, y, 4f * px * zoom, fill)
            if (opt.quality > 0 && battle.tick % 2 == 0) spawn(x / px, y / px, -battle.pVx[i] / U.DP * 8f, (rand() - 0.5f) * 30f, 0.3f, 3f, col, shapeFor(battle.pElement[i]), 0f)
        }
    }

    private fun drawTraps(c: Canvas) {
        for (i in battle.tActive.indices) {
            if (!battle.tActive[i]) continue
            val x = sx(battle.tX[i].toFloat())
            val armed = battle.tArm[i] == 0
            stroke.color = elementColor[atlases[battle.tSide[i]][0].genome.element.ordinal]
            stroke.alpha = if (armed) (170 + 80 * sin(time * 10f)).toInt().coerceIn(0, 255) else 90
            stroke.strokeWidth = 3f * px
            c.drawOval(x - 26f * px, ground - 6f * px, x + 26f * px, ground + 6f * px, stroke)
        }
    }

    // ---- Events, particles, numbers -----------------------------------------------------------

    private var seed = 1234567
    private fun rand(): Float { seed = seed * 1103515245 + 12345; return ((seed ushr 8) and 0xFFFF) / 65535f }

    private fun shapeFor(element: Int): Int = if (!opt.colorblind) 0 else when (element) { 0 -> 2; 1 -> 0; 2 -> 1; 3 -> 3; 4 -> 4; else -> 1 }

    private fun consumeEvents() {
        val ev = battle.events
        val last = ev.written
        if (last - lastEvent > ev.capacity) lastEvent = last - ev.capacity
        while (lastEvent < last) {
            val i = ev.slot(lastEvent); lastEvent++
            val t = ev.type[i] ?: continue
            val x = sx(ev.x[i].toFloat()) / px
            val y = sy(ev.y[i].toFloat()) / px
            val el = ev.element[i]
            val col = if (el >= 0) elementColor[el] else Color.WHITE
            fx?.onEvent(t, ev.side[i], ev.amount[i], el, ev.extra[i], ((x - camX) / (viewWdp / 2)).coerceIn(-1f, 1f) * 0.6f)
            when (t) {
                EventType.Hit, EventType.Crit, EventType.UltimateHit -> {
                    burst(x, y - 20f, if (t == EventType.Hit) 8 else 16, col, shapeFor(el))
                    number(x, y - 60f, ev.amount[i], if (t == EventType.Crit) 0xFFFFC83D.toInt() else if (t == EventType.UltimateHit) 0xFFFFC83D.toInt() else Color.WHITE, if (t == EventType.Hit) 20f else 26f, t == EventType.Crit)
                    shake = max(shake, if (t == EventType.Hit) 1.5f else 3.5f)
                }
                EventType.Blocked -> { burst(x, y - 20f, 5, 0xFFC9D2F2.toInt(), 1); number(x, y - 60f, ev.amount[i], 0xFFC9D2F2.toInt(), 16f, false) }
                EventType.PerfectGuard -> { ring(x, y - 20f, 0xFF5EEAD4.toInt()); flash = 0.6f; flashColor = 0xFF5EEAD4.toInt(); label(x, y - 70f, "PERFECT GUARD", 0xFF5EEAD4.toInt(), 16f) }
                EventType.Ko -> { burst(x, y - 30f, 36, Color.WHITE, 0); shake = 6f; flash = 1f; flashColor = Color.WHITE; if (battle.finished) slowMo = 1.2f }
                EventType.UltimateStart -> { flash = 0.8f; flashColor = col }
                EventType.Tag -> { ring(x, y, 0xFF5EEAD4.toInt()); label(x, y - 110f, "TAG IN!", 0xFF5EEAD4.toInt(), 18f) }
                EventType.Status -> if (ev.extra[i] == 100) ring(x, y - 10f, col) else burst(x, y - 60f, 6, col, shapeFor(el))
                EventType.Skill -> ring(x, y - 40f, col)
                EventType.Counter -> { ring(x, y - 40f, Color.WHITE); label(x, y - 100f, "COUNTER!", Color.WHITE, 18f) }
                EventType.Heal -> label(x, y - 100f, "HEAL", 0xFF4ADE80.toInt(), 16f)
                EventType.Shield -> label(x, y - 100f, "SHIELD", 0xFF22D3EE.toInt(), 16f)
                EventType.Land -> if (opt.quality > 0) burst(x, 292f, 4, 0x66FFFFFF, 0)
                EventType.Dash -> if (opt.quality > 0) burst(x, 286f, 5, 0x88FFFFFF.toInt(), 0)
                else -> Unit
            }
        }
    }

    private fun spawn(x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float, color: Int, shape: Int, grav: Float) {
        val i = pNext; pNext = (pNext + 1) % maxP
        pX[i] = x; pY[i] = y; pVx[i] = vx; pVy[i] = vy; pLife[i] = life; pMax[i] = life; pSize[i] = size; pColor[i] = color; pShape[i] = shape; pGrav[i] = grav
    }

    private fun burst(x: Float, y: Float, n: Int, color: Int, shape: Int) {
        val count = if (opt.quality == 0) n / 2 + 1 else n
        for (k in 0 until count) {
            val a = rand() * 2 * PI.toFloat()
            val sp = 80f + rand() * 220f
            spawn(x, y, cos(a) * sp, sin(a) * sp - 60f, 0.35f + rand() * 0.3f, 2.5f + rand() * 3f, color, shape, 500f)
        }
    }

    private fun ring(x: Float, y: Float, color: Int) = spawn(x, y, 0f, 0f, 0.45f, 10f, color, 9, 0f)

    private fun updateAndDrawParticles(c: Canvas, dt: Float) {
        for (i in 0 until maxP) {
            if (pLife[i] <= 0) continue
            pLife[i] -= dt
            pVy[i] += pGrav[i] * dt
            pX[i] += pVx[i] * dt; pY[i] += pVy[i] * dt
            val k = (pLife[i] / pMax[i]).coerceIn(0f, 1f)
            val x = pX[i] * px; val y = pY[i] * px
            if (pShape[i] == 9) {
                stroke.color = pColor[i]; stroke.alpha = (255 * k).toInt(); stroke.strokeWidth = 3f * px
                c.drawCircle(x, y, (1 - k) * 70f * px + 8f * px, stroke)
                continue
            }
            fill.color = pColor[i]; fill.alpha = (255 * k).toInt().coerceAtMost(Color.alpha(pColor[i]))
            val r = pSize[i] * px * (0.5f + 0.5f * k)
            when (pShape[i]) {
                1 -> c.drawRect(x - r, y - r, x + r, y + r, fill)
                2 -> { tmpPath.reset(); tmpPath.moveTo(x, y - r * 1.3f); tmpPath.lineTo(x + r * 1.2f, y + r); tmpPath.lineTo(x - r * 1.2f, y + r); tmpPath.close(); c.drawPath(tmpPath, fill) }
                3 -> { tmpPath.reset(); tmpPath.moveTo(x, y - r * 1.4f); tmpPath.lineTo(x + r, y); tmpPath.lineTo(x, y + r * 1.4f); tmpPath.lineTo(x - r, y); tmpPath.close(); c.drawPath(tmpPath, fill) }
                else -> c.drawCircle(x, y, r, fill)
            }
        }
    }

    private fun number(x: Float, y: Float, value: Long, color: Int, size: Float, crit: Boolean) {
        val i = nNext; nNext = (nNext + 1) % maxN
        val buf = nText[i]
        var len = 0
        if (crit) { "CRIT ".forEach { buf[len++] = it } }
        buf[len++] = '-'
        len = writeNumber(value, buf, len)
        nLen[i] = len; nX[i] = x + (rand() - 0.5f) * 30f; nY[i] = y; nLife[i] = 0.85f; nColor[i] = color; nSize[i] = size
    }

    private fun label(x: Float, y: Float, text: String, color: Int, size: Float) {
        val i = nNext; nNext = (nNext + 1) % maxN
        val buf = nText[i]
        var len = 0
        for (ch in text) { if (len < buf.size) buf[len++] = ch }
        nLen[i] = len; nX[i] = x; nY[i] = y; nLife[i] = 0.9f; nColor[i] = color; nSize[i] = size
    }

    /** Grouped digits up to 99,999; K/M/B/T above. No allocation. */
    private fun writeNumber(v0: Long, buf: CharArray, start: Int): Int {
        var len = start
        val v = v0.coerceAtLeast(0)
        if (v <= 99_999) return writeDigits(v, buf, len, true)
        var u = 0
        var div = 1L
        while (v / div >= 1000 && u < 4) { div *= 1000; u++ }
        val whole = v / div
        len = writeDigits(whole, buf, len, false)
        if (whole < 100 && len + 3 < buf.size) { buf[len++] = '.'; buf[len++] = '0' + ((v % div) * 10 / div).toInt() }
        if (len < buf.size) buf[len++] = "KMBT"[u - 1]
        return len
    }

    private fun writeDigits(v: Long, buf: CharArray, start: Int, grouped: Boolean): Int {
        var n = 0
        var x = v
        do { tmpDigits[n++] = '0' + (x % 10).toInt(); x /= 10 } while (x > 0 && n < tmpDigits.size)
        var len = start
        for (k in n - 1 downTo 0) {
            if (len >= buf.size) break
            buf[len++] = tmpDigits[k]
            if (grouped && k > 0 && k % 3 == 0 && len < buf.size) buf[len++] = ','
        }
        return len
    }

    private val tmpDigits = CharArray(20)

    private fun drawNumbers(c: Canvas, dt: Float) {
        for (i in 0 until maxN) {
            if (nLife[i] <= 0) continue
            nLife[i] -= dt
            nY[i] -= 40f * dt
            val k = (nLife[i] / 0.85f).coerceIn(0f, 1f)
            val pop = if (k > 0.8f) 0.6f + (1 - k) * 2f else 1f
            val size = nSize[i] * px * pop
            numPaint.textSize = size; numStroke.textSize = size; numStroke.strokeWidth = size * 0.18f
            numPaint.color = nColor[i]; numPaint.alpha = (255 * min(1f, k * 2f)).toInt(); numStroke.alpha = numPaint.alpha
            c.drawText(nText[i], 0, nLen[i], nX[i] * px, nY[i] * px, numStroke)
            c.drawText(nText[i], 0, nLen[i], nX[i] * px, nY[i] * px, numPaint)
        }
    }
}
