package com.zunogen.shapelegends.game.engine

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.FrameData
import com.zunogen.shapelegends.game.content.BattleStats
import com.zunogen.shapelegends.game.content.ModifierKind
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.PassiveKind
import com.zunogen.shapelegends.game.model.SkillTemplate
import com.zunogen.shapelegends.game.model.Status
import com.zunogen.shapelegends.game.model.status
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

class Side(val id: Int, val fighters: List<Fighter>) {
    var active = 0
    var tagCd = 0
    var tags = 0
    var lost = 0
    var perfectGuards = 0
    var ultimates = 0
    var skillsUsed = 0
    var ultimateKos = 0
    var advantageHits = 0
    var tagStrikes = 0
    var bestHit = 0.0
    var autoSwapAt = -1
    val input = Input()
    var ai: Ai? = null
    val f: Fighter get() = fighters[active]
    val aliveCount: Int get() = fighters.count { it.alive }
    fun hpFrac(): Double {
        var h = 0.0; var m = 0.0
        for (x in fighters) { h += x.hp.coerceAtLeast(0.0); m += x.maxHp }
        return if (m <= 0) 0.0 else h / m
    }
}

/**
 * Deterministic fixed-step battle simulation (60 ticks per second). Given the same setup and the
 * same per-tick inputs, it always produces the same result. No Android, no wall clock, no
 * java.util.Random: randomness comes from [SplitMix64] seeded by [BattleSetup.seed].
 */
class Battle(val setup: BattleSetup, val b: Balance) {
    private val e = b.engine
    val events = EventRing()
    private val rng = SplitMix64(setup.seed xor 0x7A11L)

    private fun has(k: ModifierKind) = setup.modifiers.any { it.kind == k }
    private val glass = has(ModifierKind.GlassCannon)
    private val iron = has(ModifierKind.IronSkin)
    private val overcharge = has(ModifierKind.Overcharge)
    private val lowGravity = has(ModifierKind.LowGravity)
    val silence = has(ModifierKind.Silence)
    private val burningGround = has(ModifierKind.BurningGround)
    private val tiny = has(ModifierKind.TinyTitans)
    private val bossRush = has(ModifierKind.BossRush)
    private val storm: Element? = setup.modifiers.firstOrNull { it.kind == ModifierKind.ElementalStorm }?.element
    /** Simulation speed multiplier for Speed Rush (the runner steps faster). */
    val speed: Double = if (has(ModifierKind.SpeedRush)) 1.25 else 1.0

    val sides: Array<Side> = arrayOf(
        Side(0, setup.player.mapIndexed { i, s -> Fighter(s, 0, i, b, if (glass) 0.5 else 1.0, (if (tiny) 0.72 else 1.0) * (if (s.boss) 1.15 else 1.0)) }),
        Side(1, setup.enemy.mapIndexed { i, s ->
            val boost = if (bossRush) s.copy(statBoost = s.statBoost * 1.25, boss = true) else s
            Fighter(boost, 1, i, b, if (glass) 0.5 else 1.0, (if (tiny) 0.72 else 1.0) * (if (boost.boss) 1.15 else 1.0))
        }),
    )

    var tick = 0
        private set
    /** Ultimate cinematic: simulation is frozen while this counts down; only rendering continues. */
    var freeze = 0
        private set
    var freezeSide = -1
        private set
    var hitStop = 0
        private set
    var outcome = Outcome.None
        private set
    var endTick = -1
        private set
    val limitTicks: Int = setup.timeLimit * e.ticksPerSecond
    /** Training options (only used when setup.training). */
    val trainer = TrainingRules()
    private val g: Int get() = if (lowGravity) e.gravity / 2 else e.gravity

    // Projectiles and traps live in fixed arrays.
    private val maxProj = 8
    val pActive = BooleanArray(maxProj); val pSide = IntArray(maxProj); val pX = IntArray(maxProj); val pY = IntArray(maxProj)
    val pVx = IntArray(maxProj); val pLife = IntArray(maxProj); val pOwner = IntArray(maxProj); val pElement = IntArray(maxProj)
    private val pMult = DoubleArray(maxProj)
    private val maxTrap = 4
    val tActive = BooleanArray(maxTrap); val tSide = IntArray(maxTrap); val tX = IntArray(maxTrap); val tArm = IntArray(maxTrap); val tLife = IntArray(maxTrap)
    private val tOwner = IntArray(maxTrap); private val tMult = DoubleArray(maxTrap)

    init {
        for (s in sides) {
            s.fighters.forEach { it.setState(St.Bench) }
            val f = s.f
            f.setState(St.Idle)
            f.x = if (s.id == 0) U.WORLD_W / 2 - U.dp(130) else U.WORLD_W / 2 + U.dp(130)
            f.facing = if (s.id == 0) 1 else -1
        }
        sides[1].ai = Ai(setup.seed * 31 + 1, if (setup.scripted) 0.0 else setup.difficulty, scripted = setup.scripted, dummy = setup.dummy, training = if (setup.training) trainer else null)
        setup.playerAi?.let { sides[0].ai = Ai(setup.seed * 31 + 7, it) }
    }

    val finished: Boolean get() = outcome != Outcome.None
    fun secondsLeft(): Int = if (limitTicks <= 0) 0 else ceil((limitTicks - tick).coerceAtLeast(0) / e.ticksPerSecond.toDouble()).toInt()
    fun opp(side: Int) = sides[1 - side]

    /** Advances one tick. [player] is ignored when the player side is AI-driven. */
    fun step(player: Input?) {
        if (finished) return
        if (setup.training && trainer.resetRequested) { trainer.resetRequested = false; resetTraining() }
        if (freeze > 0) {
            freeze--
            if (freeze == 0) beginUltStrike(sides[freezeSide].f)
            return
        }
        if (hitStop > 0) { hitStop--; return }
        tick++
        // Inputs.
        val p = sides[0]
        if (p.ai != null) p.ai!!.decide(this, p, p.input) else if (player != null) p.input.copyFrom(player) else p.input.clear()
        sides[1].ai!!.decide(this, sides[1], sides[1].input)
        for (s in sides) handleTag(s)
        for (s in sides) update(s.f, s.input, opp(s.id).f, s)
        physics()
        for (s in sides) if (s.f.st == St.Attack || (s.f.st == St.Air && s.f.move == MoveId.AirAtk) || s.f.st == St.TagIn) checkMoveHit(s.f, opp(s.id).f)
        updateProjectiles()
        updateTraps()
        for (s in sides) tickStatus(s)
        if (finished) return
        checkEnd()
    }

    // ---- State machine ------------------------------------------------------------------------

    private fun walkSpeed(f: Fighter): Int {
        var v = e.walkSpeed * f.speedMul
        if (f.soak > 0) v *= e.soakSlow
        if (tiny) v *= 1.2
        return v.toInt()
    }

    private fun faceOpponent(f: Fighter, o: Fighter) {
        if (o.x != f.x) f.facing = if (o.x > f.x) 1 else -1
    }

    private fun update(f: Fighter, input: Input, o: Fighter, s: Side) {
        f.sf++
        if (f.hitFlash > 0) f.hitFlash--
        if (f.invuln > 0) f.invuln--
        if (f.counter > 0) f.counter--
        when (f.st) {
            St.Idle, St.Walk -> {
                faceOpponent(f, o)
                if (!startAction(f, input, o, s)) {
                    when {
                        input.guard -> { f.setState(St.Guard); f.guardTick = tick; f.vx = 0 }
                        input.jump -> { f.setState(St.Air); f.vy = if (lowGravity) (e.jumpVelocity * 0.85).toInt() else e.jumpVelocity; f.vx = input.moveX * walkSpeed(f); events.push(EventType.Jump, s.id, f.x, 0) }
                        input.dash != 0 -> startDash(f, input.dash)
                        input.moveX != 0 -> { if (f.st != St.Walk) f.setState(St.Walk); f.vx = input.moveX * walkSpeed(f) }
                        else -> { if (f.st != St.Idle) f.setState(St.Idle); f.vx = 0 }
                    }
                }
            }
            St.Guard -> {
                faceOpponent(f, o)
                f.vx = 0
                if (!input.guard) f.setState(St.Idle) else if (input.ult && f.energy >= e.ultimateCost) startUlt(f, s)
            }
            St.Air -> {
                if (f.move == MoveId.AirAtk) {
                    f.skillTick++
                    if (f.skillTick > 16) f.move = MoveId.L1
                } else if (input.attack) {
                    f.move = MoveId.AirAtk; f.skillTick = 0; f.moveHit = false
                    events.push(EventType.Attack, f.side, f.x, f.y, extra = 0)
                }
                if (input.moveX != 0) f.vx = (input.moveX * walkSpeed(f) * 0.85).toInt()
            }
            St.Attack -> updateAttack(f, input)
            St.TagIn -> updateAttack(f, input)
            St.Dash, St.BackDash -> {
                if (f.sf >= f.stLen) { f.setState(St.Idle); f.vx = 0 }
            }
            St.HitStun, St.BlockStun -> {
                f.vx = (f.vx * 0.85).toInt()
                if (f.sf >= f.stLen) { f.setState(St.Idle); f.comboTaken = 0 }
            }
            St.Knockdown -> {
                f.vx = (f.vx * 0.9).toInt()
                if (f.sf >= f.stLen && f.grounded) { f.setState(St.GetUp, 20); f.invuln = e.getUpInvulnerable; f.comboTaken = 0 }
            }
            St.GetUp -> if (f.sf >= f.stLen) f.setState(St.Idle)
            St.Skill -> updateSkill(f, o, s)
            St.Stance -> {
                f.vx = 0
                if (f.sf >= f.stLen) f.setState(St.Idle)
            }
            St.Ult -> updateUlt(f, o, s)
            St.UltFreeze, St.Ko, St.Victory, St.Bench -> Unit
        }
        f.lastMoveX = input.moveX
    }

    /** Ultimate, skills and attacks. Returns true if an action started. */
    private fun startAction(f: Fighter, input: Input, o: Fighter, s: Side): Boolean {
        if (input.ult && f.energy >= e.ultimateCost) { startUlt(f, s); return true }
        if (!silence) {
            if (input.skill1 && f.cd[0] == 0) { startSkill(f, 0, s); return true }
            if (input.skill2 && f.cd[1] == 0) { startSkill(f, 1, s); return true }
        }
        if (input.attack) { startMove(f, MoveId.L1); return true }
        return false
    }

    private fun startDash(f: Fighter, dir: Int) {
        val back = dir != f.facing
        f.setState(if (back) St.BackDash else St.Dash, e.dash.total)
        f.vx = (dir * e.dashSpeed * (if (back) 0.8 else 1.0) * (if (tiny) 1.2 else 1.0)).toInt()
        if (back) f.invuln = 8
        events.push(EventType.Dash, f.side, f.x, 0)
    }

    private fun frames(m: MoveId): FrameData = when (m) {
        MoveId.Fin -> e.finisher
        MoveId.Entry -> FrameData(6, 5, 14)
        else -> e.light
    }

    private fun startMove(f: Fighter, m: MoveId) {
        f.setState(if (m == MoveId.Entry) St.TagIn else St.Attack)
        f.move = m; f.moveHit = false; f.chainQueued = false
        f.comboStep = when (m) { MoveId.L1 -> 1; MoveId.L2 -> 2; MoveId.L3 -> 3; MoveId.Fin -> 4; else -> 0 }
        f.vx = 0
        events.push(EventType.Attack, f.side, f.x, f.height / 2, extra = if (m == MoveId.Fin || m == MoveId.Entry) 1 else 0)
    }

    private fun updateAttack(f: Fighter, input: Input) {
        val fd = frames(f.move)
        val activeEnd = fd.startup + fd.active
        if (f.sf < fd.startup) f.vx = f.facing * U.dp(1) else f.vx = 0
        if (input.attack && f.move in CHAIN && f.sf >= fd.startup) f.chainQueued = true
        val next = when (f.move) { MoveId.L1 -> MoveId.L2; MoveId.L2 -> MoveId.L3; MoveId.L3 -> MoveId.Fin; else -> null }
        if (next != null && f.chainQueued && f.sf >= activeEnd && f.sf - activeEnd <= e.comboWindow) { startMove(f, next); return }
        if (f.sf >= fd.total) { f.setState(St.Idle); f.comboStep = 0; if (!f.moveHit) events.push(EventType.Whiff, f.side, f.x, 0) }
    }

    private fun reach(m: MoveId): Int = when (m) {
        MoveId.L1 -> U.dp(40); MoveId.L2 -> U.dp(44); MoveId.L3 -> U.dp(48); MoveId.Fin -> U.dp(58); MoveId.AirAtk -> U.dp(42); MoveId.Entry -> U.dp(64)
    }

    private fun checkMoveHit(f: Fighter, o: Fighter) {
        if (f.moveHit || !o.alive) return
        val m = f.move
        val active = if (f.st == St.Air) f.skillTick in 4..10 else {
            val fd = frames(m); f.sf >= fd.startup && f.sf < fd.startup + fd.active
        }
        if (!active) return
        if (!inReach(f, o, reach(m))) return
        f.moveHit = true
        val mult = when (m) {
            MoveId.L1 -> e.lightMultipliers[0]; MoveId.L2 -> e.lightMultipliers[1]; MoveId.L3 -> e.lightMultipliers[2]
            MoveId.Fin -> e.finisherMultiplier; MoveId.AirAtk -> e.lightMultipliers[1]; MoveId.Entry -> e.entryStrikeMultiplier
        }
        val heavy = m == MoveId.Fin || m == MoveId.Entry
        hit(f, o, mult, if (heavy) HitKind.Heavy else HitKind.Light, if (heavy) e.hitstunFinisher else e.hitstunLight, knockdown = m == MoveId.Fin, push = if (heavy) U.dp(26) else U.dp(8))
    }

    /** Training: both active fighters back to their start marks, full HP, no statuses. */
    private fun resetTraining() {
        for (s in sides) {
            val f = s.f
            f.setState(St.Idle)
            f.x = if (s.id == 0) U.WORLD_W / 2 - U.dp(130) else U.WORLD_W / 2 + U.dp(130)
            f.y = 0; f.vx = 0; f.vy = 0
            f.facing = if (s.id == 0) 1 else -1
            f.hp = f.maxHp
            f.burn = 0; f.soak = 0; f.stagger = 0; f.still = 0
            f.comboTaken = 0
            f.energy = if (s.id == 0 && trainer.infiniteEnergy) 100.0 else 0.0
        }
    }

    /** Training overlay: the attack box while a normal attack is active, as [x0, y0, x1, y1] in world units. */
    fun activeHitbox(f: Fighter): IntArray? {
        val air = f.st == St.Air && f.move == MoveId.AirAtk
        if (f.st != St.Attack && !air) return null
        val m = f.move
        val active = if (air) f.skillTick in 4..10 else { val fd = frames(m); f.sf >= fd.startup && f.sf < fd.startup + fd.active }
        if (!active) return null
        val front = f.x + f.facing * (f.hw + reach(m))
        return intArrayOf(min(f.x, front), f.y + f.height / 5, max(f.x, front), f.y + f.height * 4 / 5)
    }

    private fun inReach(f: Fighter, o: Fighter, reach: Int): Boolean {
        val front = f.x + f.facing * (f.hw + reach)
        val lo = min(f.x, front); val hi = max(f.x, front)
        if (o.right() < lo || o.left() > hi) return false
        val fy0 = f.y + f.height / 5; val fy1 = f.y + f.height * 4 / 5
        return o.y <= fy1 && o.y + o.height >= fy0
    }

    // ---- Skills -------------------------------------------------------------------------------

    private fun skillLength(t: SkillTemplate?, f: Fighter, slot: Int): Int = when (t) {
        SkillTemplate.Projectile -> 26
        SkillTemplate.DashStrike -> 32
        SkillTemplate.Uppercut -> 30
        SkillTemplate.AreaBurst -> 32
        SkillTemplate.Shield -> 20
        SkillTemplate.HealOverTime -> 24
        SkillTemplate.Trap -> 22
        SkillTemplate.Barrage -> 6 + 8 * f.skill(slot).hits(f.skillLv(slot)) + 12
        SkillTemplate.CounterStance -> 45
        SkillTemplate.Pull -> 28
        null -> 20
    }

    private fun startSkill(f: Fighter, slot: Int, s: Side) {
        val sk = f.skill(slot)
        val lv = f.skillLv(slot)
        f.skillSlot = slot; f.skillTick = 0; f.moveHit = false
        f.skillHits = sk.hits(lv)
        f.cd[slot] = (sk.cooldown(lv) * e.ticksPerSecond).toInt()
        s.skillsUsed++
        if (sk.template == SkillTemplate.CounterStance) f.setState(St.Stance, 45) else f.setState(St.Skill, skillLength(sk.template, f, slot))
        f.vx = 0
        events.push(EventType.Skill, f.side, f.x, f.height, element = f.genome.element.ordinal, extra = sk.template?.ordinal ?: 0)
    }

    private fun skillMult(f: Fighter, slot: Int): Double {
        val sk = f.skill(slot)
        var m = sk.power(f.skillLv(slot))
        if (storm != null && sk.element == storm) m *= 1.5
        return m
    }

    private fun updateSkill(f: Fighter, o: Fighter, s: Side) {
        val sk = f.skill(f.skillSlot)
        val lv = f.skillLv(f.skillSlot)
        val t = f.sf
        when (sk.template) {
            SkillTemplate.Projectile -> if (t == 10) spawnProjectile(f, skillMult(f, f.skillSlot))
            SkillTemplate.DashStrike -> {
                if (t in 6 until 22) {
                    f.vx = (f.facing * e.dashSpeed * 1.3).toInt()
                    if (!f.moveHit && inReach(f, o, U.dp(20))) { f.moveHit = true; hitSkill(f, o, f.skillSlot, e.hitstunFinisher, knockdown = false, push = U.dp(30)) }
                } else f.vx = 0
            }
            SkillTemplate.Uppercut -> if (t in 7..11 && !f.moveHit && inReach(f, o, U.dp(44))) {
                f.moveHit = true; hitSkill(f, o, f.skillSlot, e.hitstunFinisher, knockdown = true, push = U.dp(10), launch = 120)
            }
            SkillTemplate.AreaBurst -> if (t == 12) {
                if (abs(o.x - f.x) <= U.dp(96) + o.hw && o.y < U.dp(80)) hitSkill(f, o, f.skillSlot, e.hitstunFinisher, knockdown = true, push = U.dp(60))
                events.push(EventType.Status, f.side, f.x, U.dp(40), extra = 100, element = f.genome.element.ordinal)
            }
            SkillTemplate.Shield -> if (t == 8) {
                f.shieldHp = skillMult(f, f.skillSlot) * f.atk * 3; f.shieldT = 5 * e.ticksPerSecond
                events.push(EventType.Shield, f.side, f.x, f.height)
            }
            SkillTemplate.HealOverTime -> if (t == 10) {
                val total = f.maxHp * (0.22 + 0.02 * lv)
                f.hot = 5 * e.ticksPerSecond; f.hotPerTick = total / f.hot
                events.push(EventType.Heal, f.side, f.x, f.height, total.toLong())
            }
            SkillTemplate.Trap -> if (t == 12) placeTrap(f, o.x, skillMult(f, f.skillSlot))
            SkillTemplate.Barrage -> {
                val k = t - 6
                if (k >= 0 && k % 8 == 0 && k / 8 < f.skillHits && inReach(f, o, U.dp(52))) {
                    val last = k / 8 == f.skillHits - 1
                    hitSkill(f, o, f.skillSlot, if (last) e.hitstunFinisher else e.hitstunLight + 6, knockdown = false, push = if (last) U.dp(24) else U.dp(4), divide = f.skillHits)
                }
            }
            SkillTemplate.Pull -> if (t == 10) {
                if (abs(o.x - f.x) <= U.dp(320) && o.alive && o.invuln == 0 && o.st != St.Ko) {
                    o.x = f.x + f.facing * (f.hw + o.hw + U.dp(6)); o.y = 0; o.vy = 0
                    hitSkill(f, o, f.skillSlot, e.hitstunFinisher + 6, knockdown = false, push = 0)
                }
            }
            SkillTemplate.CounterStance, null -> Unit
        }
        if (f.sf >= f.stLen) { f.setState(St.Idle); f.vx = 0 }
    }

    private fun hitSkill(f: Fighter, o: Fighter, slot: Int, stun: Int, knockdown: Boolean, push: Int, launch: Int = 0, divide: Int = 1) {
        val sk = f.skill(slot)
        hit(f, o, skillMult(f, slot) / divide, HitKind.Skill, stun, knockdown, push, launch, statusSeconds = sk.statusSeconds(f.skillLv(slot)))
    }

    private fun spawnProjectile(f: Fighter, mult: Double) {
        for (i in 0 until maxProj) if (!pActive[i]) {
            pActive[i] = true; pSide[i] = f.side; pOwner[i] = f.index; pX[i] = f.x + f.facing * f.hw; pY[i] = f.height / 2
            pVx[i] = f.facing * U.dp(7); pLife[i] = 90; pMult[i] = mult; pElement[i] = f.genome.element.ordinal
            events.push(EventType.Projectile, f.side, pX[i], pY[i], element = pElement[i])
            return
        }
    }

    private fun updateProjectiles() {
        for (i in 0 until maxProj) {
            if (!pActive[i]) continue
            pX[i] += pVx[i]; pLife[i]--
            val owner = sides[pSide[i]].fighters[pOwner[i]]
            val o = opp(pSide[i]).f
            if (o.alive && abs(o.x - pX[i]) <= o.hw && pY[i] in o.y..(o.y + o.height) && o.invuln == 0) {
                pActive[i] = false
                if (owner.alive) hit(owner, o, pMult[i], HitKind.Skill, e.hitstunFinisher, false, U.dp(18), statusSeconds = owner.skill(0).statusSeconds(owner.lv1))
                continue
            }
            if (pLife[i] <= 0 || pX[i] < U.WALL || pX[i] > U.WORLD_W - U.WALL) pActive[i] = false
        }
    }

    private fun placeTrap(f: Fighter, x: Int, mult: Double) {
        for (i in 0 until maxTrap) if (!tActive[i]) {
            tActive[i] = true; tSide[i] = f.side; tOwner[i] = f.index; tX[i] = x.coerceIn(U.WALL, U.WORLD_W - U.WALL); tArm[i] = 24; tLife[i] = 4 * e.ticksPerSecond; tMult[i] = mult
            return
        }
    }

    private fun updateTraps() {
        for (i in 0 until maxTrap) {
            if (!tActive[i]) continue
            if (tArm[i] > 0) { tArm[i]--; continue }
            tLife[i]--
            val owner = sides[tSide[i]].fighters[tOwner[i]]
            val o = opp(tSide[i]).f
            if (o.alive && o.grounded && abs(o.x - tX[i]) <= o.hw + U.dp(24) && o.invuln == 0) {
                tActive[i] = false
                if (owner.alive) hit(owner, o, tMult[i], HitKind.Skill, e.hitstunFinisher + e.staggerExtra, true, U.dp(8), launch = 60, statusSeconds = 3.0)
                continue
            }
            if (tLife[i] <= 0) tActive[i] = false
        }
    }

    // ---- Ultimate -----------------------------------------------------------------------------

    private fun startUlt(f: Fighter, s: Side) {
        f.energy -= e.ultimateCost
        f.setState(St.UltFreeze)
        freeze = e.ultimateFreeze; freezeSide = s.id
        s.ultimates++
        events.push(EventType.UltimateStart, s.id, f.x, f.height, element = f.genome.element.ordinal)
    }

    private fun beginUltStrike(f: Fighter) {
        val o = opp(f.side).f
        f.facing = if (o.x >= f.x) 1 else -1
        f.x = (o.x - f.facing * (f.hw + o.hw + U.dp(4))).coerceIn(U.WALL + f.hw, U.WORLD_W - U.WALL - f.hw)
        f.y = 0; f.vy = 0
        f.skillHits = f.ult.hits(f.lvU)
        f.setState(St.Ult, 8 * f.skillHits + 20)
        f.skillTick = 0
        if (o.alive && o.st != St.Ko) { o.setState(St.HitStun, f.stLen); o.vx = 0 }
    }

    private fun updateUlt(f: Fighter, o: Fighter, s: Side) {
        f.vx = 0
        val k = f.sf - 4
        if (k >= 0 && k % 8 == 0 && k / 8 < f.skillHits && o.alive) {
            val last = k / 8 == f.skillHits - 1
            var mult = f.ult.power(f.lvU) / f.skillHits
            if (storm != null && f.ult.element == storm) mult *= 1.5
            hit(f, o, mult, HitKind.Ult, if (last) e.hitstunFinisher else 12, knockdown = last, push = if (last) U.dp(40) else 0, statusSeconds = 3.0)
        }
        if (f.sf >= f.stLen) f.setState(St.Idle)
    }

    // ---- Hits ---------------------------------------------------------------------------------

    enum class HitKind { Light, Heavy, Skill, Ult }

    private fun hit(
        a: Fighter, d: Fighter, mult: Double, kind: HitKind, stun: Int, knockdown: Boolean, push: Int,
        launch: Int = 0, statusSeconds: Double = 0.0,
    ) {
        if (!d.alive || d.st == St.Ko || d.st == St.Bench) return
        if (d.invuln > 0 && kind != HitKind.Ult) { events.push(EventType.Whiff, a.side, d.x, d.height / 2); return }
        val dSide = sides[d.side]
        // Counter stance: the hit is negated and answered.
        if (d.st == St.Stance && kind != HitKind.Ult) {
            d.setState(St.Skill, 18)
            d.moveHit = true
            events.push(EventType.Counter, d.side, d.x, d.height)
            hit(d, a, skillMult(d, d.skillSlot), HitKind.Skill, e.hitstunFinisher + e.staggerExtra, true, U.dp(30), statusSeconds = d.skill(d.skillSlot).statusSeconds(d.skillLv(d.skillSlot)))
            return
        }
        val guarding = d.st == St.Guard && kind != HitKind.Ult && d.facing == -a.facing
        if (guarding && tick - d.guardTick <= e.perfectGuardWindow) {
            d.energy = min(100.0, d.energy + e.perfectGuardEnergy)
            d.counter = e.perfectGuardCounterWindow
            dSide.perfectGuards++
            a.setState(St.BlockStun, 20); a.vx = -a.facing * U.dp(6)
            hitStop = e.hitStopHeavy
            events.push(EventType.PerfectGuard, d.side, d.x, d.height * 2 / 3)
            return
        }
        // Damage: scale-invariant, so it works at any level.
        var atk = a.atk * (1 + a.kindle * a.passive(PassiveKind.Kindle))
        var def = d.def
        if (guarding) def *= 1 + d.passive(PassiveKind.Bulwark)
        var dmg = mult * atk * atk / (atk + def)
        dmg *= a.genome.element.multiplierAgainst(d.genome.element, e.elementAdvantage, e.elementDisadvantage)
        val crit = !guarding && rng.nextDouble() < a.critChance
        if (crit) dmg *= e.critMultiplier
        dmg *= e.comboScaling[min(d.comboTaken, e.comboScaling.lastIndex)]
        if (guarding) dmg *= e.chipMultiplier
        if (a.counter > 0 && !guarding) dmg *= 1.5
        if (glass) dmg *= 2.0
        if (iron) dmg *= 0.7
        if (d.hpFrac < 0.3) dmg *= 1 - d.passive(PassiveKind.Tenacity)
        dmg *= e.varianceMin + (e.varianceMax - e.varianceMin) * rng.nextDouble()
        if (setup.scripted) {
            if (a.side == 1) dmg *= 0.35 else dmg *= 1.3
        }
        if (d.shieldT > 0 && d.shieldHp > 0) {
            val absorbed = min(d.shieldHp, dmg)
            d.shieldHp -= absorbed; dmg -= absorbed
            if (d.shieldHp <= 0) d.shieldT = 0
        }
        // Scripted tutorial: the player can't lose.
        if (setup.scripted && d.side == 0) dmg = min(dmg, max(0.0, d.hp - d.maxHp * 0.2))
        d.hp -= dmg
        a.damageDealt += dmg
        a.hitsLanded++
        val aSide = sides[a.side]
        if (dmg > aSide.bestHit) aSide.bestHit = dmg
        if (a.genome.element.beats(d.genome.element)) aSide.advantageHits++
        if (a.move == MoveId.Entry && a.st == St.TagIn) aSide.tagStrikes++
        d.hitFlash = 6
        // Energy.
        val ov = if (overcharge) 2.0 else 1.0
        a.energy = min(100.0, a.energy + e.energyPerHitDealt * a.energyRegen * ov * (if (guarding) 0.5 else 1.0))
        d.energy = min(100.0, d.energy + e.energyPerHitTaken * d.energyRegen * ov)
        // Lifesteal and passives.
        val leech = a.passive(PassiveKind.Leech)
        if (leech > 0) a.hp = min(a.maxHp, a.hp + dmg * leech)
        if (kind == HitKind.Light || kind == HitKind.Heavy) { a.kindle = min(10, a.kindle + 1); a.kindleT = 5 * e.ticksPerSecond }
        if (guarding) {
            d.setState(St.BlockStun, e.blockstun)
            d.vx = a.facing * U.dp(5)
            events.push(EventType.Blocked, d.side, d.x, d.height / 2, dmg.toLong())
            hitStop = e.hitStopLight
        } else {
            d.comboTaken++
            a.maxCombo = max(a.maxCombo, d.comboTaken)
            val extra = if (d.stagger > 0) e.staggerExtra else 0
            if (knockdown || launch > 0) {
                d.setState(St.Knockdown, e.knockdown)
                d.vy = if (launch > 0) launch else 70
            } else {
                d.setState(St.HitStun, stun + extra)
            }
            d.vx = a.facing * (push + if (d.stagger > 0) 0 else 0)
            if (kind == HitKind.Skill || kind == HitKind.Ult) applyStatus(a, d, statusSeconds, dmg)
            events.push(if (crit) EventType.Crit else if (kind == HitKind.Ult) EventType.UltimateHit else EventType.Hit, a.side, d.x, d.y + d.height / 2, dmg.toLong(), a.genome.element.ordinal, d.comboTaken)
            hitStop = if (kind == HitKind.Light) e.hitStopLight else e.hitStopHeavy
        }
        if (d.hp <= 0) { if (kind == HitKind.Ult) sides[a.side].ultimateKos++; ko(d) }
    }

    private fun applyStatus(a: Fighter, d: Fighter, seconds: Double, dmg: Double) {
        if (seconds <= 0) return
        val frames = (seconds * e.ticksPerSecond).toInt()
        when (a.genome.element.status()) {
            Status.Burn -> { d.burn = frames; d.burnDmg = 0.15 * a.atk * a.atk / (a.atk + d.def) / e.statusTickFrames }
            Status.Soak -> d.soak = frames
            Status.Stagger -> d.stagger = frames
            Status.Gust -> d.vx += a.facing * e.gustKnockback
            Status.Radiance -> a.radiance = frames
            Status.Drain -> a.hp = min(a.maxHp, a.hp + dmg * e.drainFraction)
        }
        events.push(EventType.Status, d.side, d.x, d.height, element = a.genome.element.ordinal)
    }

    private fun ko(d: Fighter) {
        // Training never ends: a fighter that would be knocked out is simply restored.
        if (setup.training) { d.hp = d.maxHp; return }
        d.hp = 0.0
        d.setState(St.Ko)
        d.koTick = tick
        d.vx = 0
        val s = sides[d.side]
        s.lost++
        events.push(EventType.Ko, d.side, d.x, d.height / 2)
        if (s.aliveCount > 0) s.autoSwapAt = tick + 60
    }

    // ---- Tag ----------------------------------------------------------------------------------

    private fun handleTag(s: Side) {
        val f = s.f
        if (s.autoSwapAt in 1..tick && !f.alive) {
            val next = s.fighters.indexOfFirst { it.alive }
            if (next >= 0) swapIn(s, next, free = true)
            s.autoSwapAt = -1
            return
        }
        val want = s.input.tag
        if (want < 0 || want == s.active || want >= s.fighters.size) return
        if (s.tagCd > 0 || !s.fighters[want].alive || !f.free || !f.grounded) return
        swapIn(s, want, free = false)
    }

    private fun swapIn(s: Side, next: Int, free: Boolean) {
        val out = s.f
        val x = out.x
        if (out.alive) out.setState(St.Bench)
        s.active = next
        val f = s.f
        f.x = x; f.y = 0; f.vy = 0
        f.facing = if (opp(s.id).f.x >= x) 1 else -1
        startMove(f, MoveId.Entry)
        f.invuln = 10
        if (!free) { s.tagCd = e.tagCooldownSeconds * e.ticksPerSecond; s.tags++ }
        events.push(EventType.Tag, s.id, f.x, 0, extra = next)
    }

    // ---- Physics, statuses, end ---------------------------------------------------------------

    private fun physics() {
        for (s in sides) {
            val f = s.f
            if (f.st == St.Bench) continue
            f.x += f.vx
            if (!f.grounded || f.vy > 0) {
                f.y += f.vy
                f.vy -= g
                if (f.y <= 0) {
                    f.y = 0; f.vy = 0
                    if (f.st == St.Air) { f.setState(St.Idle); f.move = MoveId.L1; events.push(EventType.Land, s.id, f.x, 0) }
                }
            }
            f.x = f.x.coerceIn(U.WALL + f.hw, U.WORLD_W - U.WALL - f.hw)
        }
        // Push boxes: grounded fighters never overlap.
        val a = sides[0].f; val c = sides[1].f
        if (a.st != St.Ko && c.st != St.Ko && a.y < c.height && c.y < a.height) {
            val minD = a.hw + c.hw
            val d = c.x - a.x
            if (abs(d) < minD) {
                val dir = if (d >= 0) 1 else -1
                val over = minD - abs(d)
                a.x -= dir * (over / 2); c.x += dir * (over - over / 2)
                a.x = a.x.coerceIn(U.WALL + a.hw, U.WORLD_W - U.WALL - a.hw)
                c.x = c.x.coerceIn(U.WALL + c.hw, U.WORLD_W - U.WALL - c.hw)
                if (abs(c.x - a.x) < minD) {
                    if (a.x <= U.WALL + a.hw + 1) c.x = a.x + minD else a.x = c.x - minD
                }
            }
        }
    }

    private fun tickStatus(s: Side) {
        val ov = if (overcharge) 2.0 else 1.0
        if (s.tagCd > 0) s.tagCd--
        for (f in s.fighters) {
            for (i in 0..1) if (f.cd[i] > 0) f.cd[i]--
            if (!f.alive) continue
            if (f.st == St.Bench) { f.hp = min(f.maxHp, f.hp + f.maxHp * e.benchRegenPerSecond / e.ticksPerSecond); continue }
            f.energy = min(100.0, f.energy + e.energyPerSecond.toDouble() / e.ticksPerSecond * f.energyRegen * ov)
            if (setup.training && f.side == 0 && trainer.infiniteEnergy) f.energy = 100.0
            if (f.kindleT > 0 && --f.kindleT == 0) f.kindle = 0
            if (f.burn > 0) { f.burn--; f.hp -= f.burnDmg; if (f.hp <= 0 && !setup.scripted) { ko(f); continue } }
            if (f.soak > 0) f.soak--
            if (f.stagger > 0) f.stagger--
            if (f.radiance > 0) { f.radiance--; f.hp = min(f.maxHp, f.hp + f.maxHp * e.radianceHeal / e.ticksPerSecond) }
            if (f.shieldT > 0) { f.shieldT--; if (f.shieldT == 0) f.shieldHp = 0.0 }
            if (f.hot > 0) { f.hot--; f.hp = min(f.maxHp, f.hp + f.hotPerTick) }
            if (burningGround) {
                if (f.st == St.Idle || f.st == St.Guard) f.still++ else f.still = 0
                if (f.still > e.ticksPerSecond) { f.hp -= f.maxHp * 0.01 / e.ticksPerSecond; if (f.hp <= 0) { if (setup.scripted && f.side == 0) f.hp = 1.0 else { ko(f); continue } } }
            }
            if ((setup.dummy && f.side == 1 || setup.training) && f.st != St.HitStun && f.st != St.Knockdown && f.hp < f.maxHp) {
                f.still++
                if (f.still > 120) { f.hp = f.maxHp; f.still = 0 }
            }
        }
    }

    private fun checkEnd() {
        val p = sides[0]; val en = sides[1]
        val pOut = p.aliveCount == 0
        val eOut = en.aliveCount == 0
        when {
            pOut && eOut -> finish(Outcome.Draw)
            eOut -> finish(Outcome.Win)
            pOut -> finish(Outcome.Loss)
            limitTicks > 0 && tick >= limitTicks -> {
                events.push(EventType.TimeUp, 0, 0, 0)
                val a = p.hpFrac(); val c = en.hpFrac()
                finish(if (abs(a - c) < 1e-9) Outcome.Draw else if (a > c) Outcome.Win else Outcome.Loss)
            }
        }
    }

    private fun finish(o: Outcome) {
        outcome = o
        endTick = tick
        val winner = when (o) { Outcome.Win -> 0; Outcome.Loss -> 1; else -> -1 }
        if (winner >= 0) { val w = sides[winner].f; if (w.alive) w.setState(St.Victory) }
        events.push(EventType.RoundEnd, winner.coerceAtLeast(0), 0, 0, extra = o.ordinal)
    }

    /** Player-side results for star goals, quests and achievements. */
    /** Hash of the whole simulation state; equal seeds and inputs must give equal hashes (tests, replays). */
    fun stateHash(): Long {
        var h = 1125899906842597L
        fun mix(v: Long) { h = 31 * h + v }
        fun mix(d: Double) = mix(java.lang.Double.doubleToLongBits(d))
        mix(tick.toLong()); mix(outcome.ordinal.toLong()); mix(freeze.toLong()); mix(hitStop.toLong())
        for (s in sides) {
            mix(s.active.toLong()); mix(s.tagCd.toLong()); mix(s.lost.toLong())
            for (f in s.fighters) {
                mix(f.x.toLong()); mix(f.y.toLong()); mix(f.vx.toLong()); mix(f.vy.toLong()); mix(f.facing.toLong())
                mix(f.st.ordinal.toLong()); mix(f.sf.toLong()); mix(f.move.ordinal.toLong()); mix(f.comboStep.toLong())
                mix(f.hp); mix(f.energy); mix(f.shieldHp); mix(f.cd[0].toLong()); mix(f.cd[1].toLong())
                mix(f.burn.toLong()); mix(f.soak.toLong()); mix(f.stagger.toLong()); mix(f.comboTaken.toLong())
            }
        }
        return h
    }

    fun stats(): BattleStats {
        val p = sides[0]
        return BattleStats(
            won = outcome == Outcome.Win, draw = outcome == Outcome.Draw,
            hpPercent = (p.hpFrac() * 100).toInt(), tags = p.tags, seconds = tick / e.ticksPerSecond,
            perfectGuards = p.perfectGuards, maxCombo = p.fighters.maxOf { it.maxCombo }, ultimates = p.ultimates,
            fightersLost = p.lost, kos = sides[1].lost, hits = p.fighters.sumOf { it.hitsLanded }, skillsUsed = p.skillsUsed,
            damageDealt = p.fighters.sumOf { it.damageDealt }.toLong(),
            enemyHpPercent = (sides[1].hpFrac() * 100).toInt(),
            timeUp = limitTicks > 0 && tick >= limitTicks,
            ultimateKos = p.ultimateKos, advantageHits = p.advantageHits, tagStrikes = p.tagStrikes, bestHit = p.bestHit.toLong(),
        )
    }

    companion object {
        private val CHAIN = setOf(MoveId.L1, MoveId.L2, MoveId.L3)
    }
}
