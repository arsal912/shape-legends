package com.zunogen.shapelegends.game.engine

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.PassiveKind
import com.zunogen.shapelegends.game.model.SkillDef
import com.zunogen.shapelegends.game.model.SkillGenerator
import com.zunogen.shapelegends.game.model.SkillSet

/** Fighter states. */
enum class St { Idle, Walk, Dash, BackDash, Air, Attack, Guard, HitStun, BlockStun, Knockdown, GetUp, Skill, UltFreeze, Ult, TagIn, Ko, Victory, Bench, Stance }

enum class MoveId { L1, L2, L3, Fin, AirAtk, Entry }

/** World units: 16 per design dp. */
object U {
    const val DP = 16
    const val WORLD_W = 960 * DP
    const val WALL = 40 * DP
    fun dp(v: Int) = v * DP
}

/**
 * Runtime state of one fighter. Mutable on purpose: the simulation updates it in place every tick
 * without allocating. [snapshot] copies the fields the renderer interpolates.
 */
class Fighter(val setup: FighterSetup, val side: Int, val index: Int, b: Balance, hpMul: Double, scaleMul: Double) {
    val genome = setup.genome
    val skills: SkillSet = SkillGenerator.generate(genome)
    val lv1 = setup.skillLevels.getOrElse(0) { 1 }
    val lv2 = setup.skillLevels.getOrElse(1) { 1 }
    val lvU = setup.skillLevels.getOrElse(2) { 1 }
    val lvP = setup.skillLevels.getOrElse(3) { 1 }
    private val stats = Formulas.stats(genome, setup.level, setup.stars, b, setup.statBoost)
    val maxHp: Double = (stats.hp * hpMul).coerceAtLeast(1.0)
    var hp: Double = maxHp
    val atk: Double = stats.atk.toDouble()
    val def: Double = stats.def.toDouble()
    val critChance: Double = stats.crit + if (skills.passive.passive == PassiveKind.Focus) skills.passive.passiveValue(lvP) else 0.0
    val energyRegen: Double = stats.energyRegen * (1 + if (skills.passive.passive == PassiveKind.Swift) skills.passive.passiveValue(lvP) else 0.0)
    val speedMul: Double = stats.spd / 110.0
    /** Visual and collision scale (genome size, bosses, Tiny Titans). */
    val scale: Double = genome.size * scaleMul
    val hw: Int = (30 * U.DP * scale).toInt()
    val height: Int = (84 * U.DP * scale).toInt()

    var x = 0
    var y = 0
    var vx = 0
    var vy = 0
    var facing = 1
    var st = St.Bench
    var sf = 0
    var stLen = 0
    var move = MoveId.L1
    var moveHit = false
    var chainQueued = false
    var comboStep = 0
    var skillSlot = 0
    var skillHits = 0
    var skillTick = 0
    var energy = 0.0
    val cd = IntArray(2)
    var guardTick = -1000
    var counter = 0
    var invuln = 0
    var burn = 0
    var burnDmg = 0.0
    var soak = 0
    var stagger = 0
    var radiance = 0
    var shieldHp = 0.0
    var shieldT = 0
    var hot = 0
    var hotPerTick = 0.0
    var kindle = 0
    var kindleT = 0
    var still = 0
    var comboTaken = 0
    var hitFlash = 0
    var koTick = -1
    var lastMoveX = 0

    // Stats for goals, quests and achievements.
    var hitsLanded = 0
    var damageDealt = 0.0
    var maxCombo = 0

    val alive: Boolean get() = hp > 0
    val hpFrac: Double get() = (hp / maxHp).coerceIn(0.0, 1.0)
    val grounded: Boolean get() = y <= 0
    val ult: SkillDef get() = skills.ultimate

    fun skill(slot: Int): SkillDef = if (slot == 0) skills.skill1 else skills.skill2
    fun skillLv(slot: Int): Int = if (slot == 0) lv1 else lv2

    fun setState(s: St, len: Int = 0) {
        st = s; sf = 0; stLen = len
    }

    fun passive(kind: PassiveKind): Double = if (skills.passive.passive == kind) skills.passive.passiveValue(lvP) else 0.0

    /** Actionable: can start a new action this tick. */
    val free: Boolean get() = st == St.Idle || st == St.Walk || st == St.Guard || (st == St.Air && move != MoveId.AirAtk)

    fun left(): Int = x - hw
    fun right(): Int = x + hw
}

/** Render-side copy of the fields that change each tick (for interpolation). */
class FighterView {
    var x = 0f; var y = 0f; var facing = 1; var st = St.Bench; var sf = 0; var stLen = 0
    var move = MoveId.L1; var skillSlot = 0; var hpFrac = 1f; var hitFlash = 0; var guard = false
    var burn = false; var soak = false; var stagger = false; var radiance = false; var shield = false; var hot = false
    var energy = 0f; var index = 0; var alive = true; var comboStep = 0

    fun from(f: Fighter) {
        x = f.x.toFloat(); y = f.y.toFloat(); facing = f.facing; st = f.st; sf = f.sf; stLen = f.stLen
        move = f.move; skillSlot = f.skillSlot; hpFrac = f.hpFrac.toFloat(); hitFlash = f.hitFlash; guard = f.st == St.Guard
        burn = f.burn > 0; soak = f.soak > 0; stagger = f.stagger > 0; radiance = f.radiance > 0; shield = f.shieldT > 0; hot = f.hot > 0
        energy = f.energy.toFloat(); index = f.index; alive = f.alive; comboStep = f.comboStep
    }
}
