package com.zunogen.shapelegends.game.engine

import com.zunogen.shapelegends.game.model.SkillTemplate
import com.zunogen.shapelegends.game.procgen.SplitMix64
import kotlin.math.abs

/**
 * Utility-based AI. Every [reaction] ticks it scores approach, retreat, attack, guard, skills,
 * Ultimate, tag, jump and dash from what it can see (positions, states, HP, cooldowns) and commits
 * to the best one. It only reads state that has already happened, and its randomness comes from
 * the battle seed, so battles stay deterministic.
 */
class Ai(seed: Long, val skill: Double, val scripted: Boolean = false, val dummy: Boolean = false, private val training: TrainingRules? = null) {
    private val r = SplitMix64(seed)
    /** 300 ms at skill 0 down to 120 ms at skill 1. */
    val reaction: Int = (18 - 11 * skill).toInt().coerceIn(7, 18)
    private val guardProb = 0.15 + 0.6 * skill
    private val pgChance = 0.05 + 0.45 * skill
    private val comboRate = 0.35 + 0.6 * skill
    private val aggression = if (scripted) 0.25 else 0.45 + 0.4 * skill
    private val skillUse = 0.35 + 0.6 * skill

    private enum class Plan { Wait, Approach, Retreat, Attack, Guard, Jump }

    private var plan = Plan.Wait
    private var nextDecision = 0
    private var comboGoal = 1

    private var trainGuard = false
    private var trainUntil = 0

    fun decide(b: Battle, s: Side, out: Input) {
        out.clear()
        if (dummy) return
        when (training?.dummy) {
            DummyMode.Stand -> return
            DummyMode.Block -> { out.guard = true; return }
            DummyMode.Random -> {
                // Switch between guarding and fighting every second or so.
                if (b.tick >= trainUntil) { trainGuard = r.nextDouble() < 0.4; trainUntil = b.tick + 40 + r.nextInt(50) }
                if (trainGuard) { out.guard = true; return }
            }
            else -> Unit
        }
        val f = s.f
        val o = b.opp(s.id).f
        if (!f.alive || f.st == St.Bench) return
        val gap = abs(o.x - f.x) - f.hw - o.hw
        val toward = if (o.x >= f.x) 1 else -1

        // Keep a started combo going, as far as this AI's skill allows.
        if (f.st == St.Attack && f.comboStep < comboGoal && f.sf >= 5) out.attack = true

        when (plan) {
            Plan.Approach -> if (gap > U.dp(24)) out.moveX = toward
            Plan.Retreat -> out.moveX = -toward
            Plan.Guard -> out.guard = true
            else -> Unit
        }
        if (b.tick < nextDecision) return
        nextDecision = b.tick + reaction + r.nextInt(6) + if (scripted) 20 else 0

        val threat = o.st == St.Attack || o.st == St.Skill || o.st == St.TagIn || (o.st == St.Air && o.move == MoveId.AirAtk)
        val oStartup = o.st == St.Attack && o.sf <= 4

        var best = -1.0
        var choice = 0
        fun consider(id: Int, score: Double) {
            val v = score + r.nextDouble() * 0.15
            if (v > best) { best = v; choice = id }
        }
        // 0 wait, 1 approach, 2 retreat, 3 attack, 4 guard, 5 skill1, 6 skill2, 7 ult, 8 tag, 9 jump, 10 dash in
        consider(0, 0.1)
        if (gap > U.dp(30)) consider(1, 0.25 + 0.45 * aggression)
        if (f.hpFrac < 0.35 && gap < U.dp(60) && !scripted) consider(2, 0.3 * (1 - skill))
        if (gap <= U.dp(38) && f.free) consider(3, 0.5 + 0.35 * aggression)
        if (threat && gap < U.dp(90) && !scripted) consider(4, guardProb * (if (oStartup && r.nextDouble() < pgChance) 1.3 else 0.9))
        if (!b.silence && !scripted) {
            for (slot in 0..1) if (f.cd[slot] == 0 && f.free && skillFits(f.skill(slot).template, gap, f, threat)) consider(5 + slot, 0.45 + 0.4 * skillUse)
        }
        if (f.energy >= b.b.engine.ultimateCost && f.free && gap < U.dp(220) && !scripted) consider(7, 0.75 + 0.2 * skillUse)
        if (s.tagCd == 0 && f.free && f.hpFrac < 0.35 && !scripted) {
            val bench = s.fighters.indices.filter { it != s.active && s.fighters[it].alive && s.fighters[it].hpFrac > f.hpFrac + 0.25 }
            if (bench.isNotEmpty()) consider(8, 0.7 + 0.2 * skill)
        }
        if (f.grounded && f.free && r.nextDouble() < 0.06 + 0.04 * skill) consider(9, 0.35)
        if (gap > U.dp(170) && f.free && !scripted) consider(10, 0.35 + 0.3 * aggression)

        plan = Plan.Wait
        when (choice) {
            1 -> plan = Plan.Approach
            2 -> plan = Plan.Retreat
            3 -> { out.attack = true; comboGoal = if (r.nextDouble() < comboRate) 4 else 1 + r.nextInt(3) }
            4 -> { plan = Plan.Guard; out.guard = true }
            5 -> out.skill1 = true
            6 -> out.skill2 = true
            7 -> out.ult = true
            8 -> out.tag = s.fighters.indices.filter { it != s.active && s.fighters[it].alive }.maxByOrNull { s.fighters[it].hpFrac } ?: -1
            9 -> { out.jump = true; out.moveX = toward }
            10 -> out.dash = toward
        }
    }

    private fun skillFits(t: SkillTemplate?, gap: Int, f: Fighter, threat: Boolean): Boolean = when (t) {
        SkillTemplate.Projectile -> gap in U.dp(40)..U.dp(600)
        SkillTemplate.DashStrike -> gap in U.dp(50)..U.dp(260)
        SkillTemplate.Uppercut -> gap <= U.dp(40)
        SkillTemplate.AreaBurst -> gap <= U.dp(80)
        SkillTemplate.Shield -> threat || f.hpFrac < 0.7
        SkillTemplate.HealOverTime -> f.hpFrac < 0.6
        SkillTemplate.Trap -> gap in U.dp(60)..U.dp(400)
        SkillTemplate.Barrage -> gap <= U.dp(48)
        SkillTemplate.CounterStance -> threat && gap < U.dp(90)
        SkillTemplate.Pull -> gap in U.dp(90)..U.dp(320)
        null -> false
    }
}
