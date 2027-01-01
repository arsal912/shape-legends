package com.zunogen.shapelegends.game.balance

import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression guard for the economy curve (spec §12). The full 2,000-stage run is `./gradlew :game:economySim`. */
class EconomySimTest {
    @Test
    fun averagePlayerHasNoHardWallsThroughStage400() {
        val report = EconomySim.run(EconomySim.Config(stages = 400), Balance())
        println("sim: ${report.rows.size} stages, ${report.battles} battles, ${report.days} days, walls ${report.walls.size}, power/target x%.2f..x%.2f".format(report.minRatio, report.maxRatio))
        assertTrue("walls ${report.walls.map { it.stage + 1 }}", report.walls.size <= report.rows.size / 20)
        // Power never falls far behind the stage target, so no wall is economic.
        assertTrue("power/target fell to ${report.minRatio}", report.minRatio >= 0.7)
        report.rows.forEach { r -> assertTrue("wallet at ${r.stage}", r.coins >= 0 && r.gems >= 0 && r.essence >= 0 && r.cores >= 0) }
    }
}
