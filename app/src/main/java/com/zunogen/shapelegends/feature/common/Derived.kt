package com.zunogen.shapelegends.feature.common

import com.zunogen.shapelegends.AppContainer
import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.content.Biomes
import com.zunogen.shapelegends.game.content.SeasonGenerator
import com.zunogen.shapelegends.game.content.SeasonSpec
import com.zunogen.shapelegends.game.save.SaveState
import com.zunogen.shapelegends.game.util.localDay

/** Values several screens show, computed from the save and the clock. */
object Derived {
    fun stageLabel(index: Long, b: Balance): String =
        "${index / b.campaign.stagesPerChapter + 1}-${index % b.campaign.stagesPerChapter + 1}"

    fun chapterName(chapter: Long, s: SaveState): String = Biomes.chapterName(chapter, s.installSalt)

    fun season(app: AppContainer, s: SaveState): SeasonSpec =
        SeasonGenerator.generate(SeasonGenerator.indexFor(app.time.localDay(), app.balance), s.installSalt, app.balance)

    fun seasonSecondsLeft(app: AppContainer, spec: SeasonSpec): Long {
        val endMillis = java.time.LocalDate.ofEpochDay(spec.endDay).atStartOfDay(app.time.zone()).toInstant().toEpochMilli()
        return ((endMillis - app.time.now()) / 1000).coerceAtLeast(0)
    }

    fun dailyAvailable(app: AppContainer, s: SaveState): Boolean = s.login.lastDay != app.time.localDay()

    fun inboxUnclaimed(s: SaveState): Int = s.inbox.count { !it.claimed }

    /** Whether the feature gated at campaign stage [gate] is open. */
    fun unlocked(gate: Int, s: SaveState): Boolean = s.campaign.next >= gate

    fun gateLabel(gate: Int, b: Balance): String = "Stage ${stageLabel(gate.toLong(), b)}"
}
