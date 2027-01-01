package com.zunogen.shapelegends.nav

import kotlinx.serialization.Serializable

/** Type-safe routes, one per design screen ID. */
@Serializable object S01Splash
@Serializable object S02Loading
@Serializable object S03Welcome
@Serializable object S04Starter
@Serializable object S05Name
@Serializable object S06Tutorial
@Serializable object S07TutorialDone
@Serializable object S10Home
@Serializable object S11Profile
@Serializable object S12EditProfile
@Serializable object S13DailyLogin
@Serializable object S14Inbox
@Serializable data class S16FeatureUnlock(val feature: String, val preview: Boolean = false)
@Serializable object S20WorldMap
@Serializable data class S21ChapterMap(val chapter: Long)
@Serializable data class S22StageDetail(val stage: Long)
/** [mode] is campaign, tower, arena, challenge or training; [key] identifies the fight within the mode. */
@Serializable data class S23Team(val mode: String = "", val key: String = "")
@Serializable data class S24Versus(val mode: String, val key: String)
@Serializable data class S30Battle(val mode: String, val key: String)
@Serializable object S33Victory
@Serializable object S34Defeat
@Serializable object S35TimeUp
@Serializable object S36LevelUp
@Serializable data class S37BossIntro(val stage: Long)
@Serializable object S40Collection
@Serializable data class S41ShapeDetail(val id: Long)
@Serializable data class S42ShapeLevelUp(val id: Long)
@Serializable data class S43Ascend(val id: Long)
@Serializable data class S44Skills(val id: Long, val slot: Int = 0)
@Serializable data class S45Skins(val id: Long)
@Serializable object S46Shapedex
@Serializable data class S47Compare(val a: Long, val b: Long)
@Serializable data class S48Recycle(val preselect: Long = 0)
@Serializable object S50ShapeLab
@Serializable object S51Forge
@Serializable data class S52ForgeReveal(val count: Int)
@Serializable object S53Fusion
@Serializable object S54FusionResult
@Serializable data class S55Odds(val tab: String = "forge")
@Serializable object S60Modes
@Serializable object S61Tower
@Serializable object S62Arena
@Serializable object S63ArenaRank
@Serializable object S64Challenges
@Serializable data class S65ChallengeDetail(val id: String)
@Serializable object S66Training
@Serializable object S70Season
@Serializable object S71SeasonPass
@Serializable object S72SeasonMissions
@Serializable object S73SeasonRivals
@Serializable object S74SeasonEnd
@Serializable object S75NewSeason
@Serializable object S80Quests
@Serializable object S81Achievements
@Serializable object S82Shop
@Serializable data class S83ChestOpen(val source: String)
@Serializable object S84Inventory
@Serializable data class S85Purchase(val currency: String = "Coins")
@Serializable object S90Settings
@Serializable object S91ControlsEditor
@Serializable object S92HowToPlay
@Serializable object S93Data
@Serializable object S94About
