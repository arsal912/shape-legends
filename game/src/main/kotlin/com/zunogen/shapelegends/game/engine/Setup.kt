package com.zunogen.shapelegends.game.engine

import com.zunogen.shapelegends.game.content.Modifier
import com.zunogen.shapelegends.game.procgen.Genome
import kotlinx.serialization.Serializable

/** One fighter entering a battle. */
@Serializable
data class FighterSetup(
    val genome: Genome,
    val level: Int,
    val stars: Int,
    /** Skill 1, Skill 2, Ultimate, Passive levels. */
    val skillLevels: List<Int>,
    val skin: Int = 0,
    val boss: Boolean = false,
    /** Campaign fairness boost, or boss stat bump. */
    val statBoost: Double = 1.0,
    /** Save id for player Shapes (0 for generated enemies). */
    val shapeId: Long = 0,
)

@Serializable
data class BattleSetup(
    val seed: Long,
    val player: List<FighterSetup>,
    val enemy: List<FighterSetup>,
    val modifiers: List<Modifier> = emptyList(),
    /** Enemy AI skill, 0..1. */
    val difficulty: Double = 0.5,
    /** Seconds; 0 = no timer (training). */
    val timeLimit: Int = 90,
    /** Player side driven by AI too (headless balance tests, auto-battle). */
    val playerAi: Double? = null,
    /** Tutorial: the enemy never wins and takes it easy. */
    val scripted: Boolean = false,
    /** Training dummy: the enemy stands still and regenerates. */
    val dummy: Boolean = false,
    /** Training mode (S66): nobody is knocked out and [TrainingRules] can change while it runs. */
    val training: Boolean = false,
)

enum class DummyMode { Stand, Block, FightBack, Random }

/** Live Training options. Written from the UI thread, read by the simulation. */
class TrainingRules {
    @Volatile var dummy: DummyMode = DummyMode.Stand
    @Volatile var infiniteEnergy: Boolean = true
    /** Set from the UI; the simulation puts both fighters back at the start on its next step. */
    @Volatile var resetRequested: Boolean = false
}

/** Per-tick input for one side. Press fields are edges (true for one tick). */
class Input {
    var moveX = 0
    var jump = false
    var attack = false
    var guard = false
    var skill1 = false
    var skill2 = false
    var ult = false
    var dash = 0
    var tag = -1

    fun clear() {
        moveX = 0; jump = false; attack = false; guard = false; skill1 = false; skill2 = false; ult = false; dash = 0; tag = -1
    }

    fun copyFrom(o: Input) {
        moveX = o.moveX; jump = o.jump; attack = o.attack; guard = o.guard; skill1 = o.skill1; skill2 = o.skill2; ult = o.ult; dash = o.dash; tag = o.tag
    }
}

enum class Outcome { None, Win, Loss, Draw }
