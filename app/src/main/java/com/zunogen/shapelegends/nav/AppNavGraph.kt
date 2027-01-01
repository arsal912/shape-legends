package com.zunogen.shapelegends.nav

import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.zunogen.shapelegends.AppContainer
import com.zunogen.shapelegends.battle.BattleNav
import com.zunogen.shapelegends.battle.BattleScreen
import com.zunogen.shapelegends.battle.Modes
import com.zunogen.shapelegends.feature.campaign.BossIntroScreen
import com.zunogen.shapelegends.feature.campaign.ChapterMapScreen
import com.zunogen.shapelegends.feature.campaign.DefeatScreen
import com.zunogen.shapelegends.feature.campaign.LevelUpScreen
import com.zunogen.shapelegends.feature.campaign.ResultNav
import com.zunogen.shapelegends.feature.campaign.StageDetailScreen
import com.zunogen.shapelegends.feature.campaign.TeamScreen
import com.zunogen.shapelegends.feature.campaign.TimeUpScreen
import com.zunogen.shapelegends.feature.campaign.VersusScreen
import com.zunogen.shapelegends.feature.campaign.VictoryScreen
import com.zunogen.shapelegends.feature.campaign.WorldMapScreen
import com.zunogen.shapelegends.feature.ftue.LoadingScreen
import com.zunogen.shapelegends.feature.ftue.NameScreen
import com.zunogen.shapelegends.feature.ftue.SplashScreen
import com.zunogen.shapelegends.feature.ftue.StarterScreen
import com.zunogen.shapelegends.feature.ftue.TutorialDoneScreen
import com.zunogen.shapelegends.feature.ftue.WelcomeScreen
import com.zunogen.shapelegends.feature.home.HomeNav
import com.zunogen.shapelegends.feature.home.HomeScreen
import com.zunogen.shapelegends.ftueNext
import com.zunogen.shapelegends.ui.components.Toaster
import com.zunogen.shapelegends.feature.meta.AchievementsScreen
import com.zunogen.shapelegends.feature.meta.ChestOpenScreen
import com.zunogen.shapelegends.feature.meta.DailyLoginScreen
import com.zunogen.shapelegends.feature.meta.InboxScreen
import com.zunogen.shapelegends.feature.meta.InventoryScreen
import com.zunogen.shapelegends.feature.meta.MetaNav
import com.zunogen.shapelegends.feature.meta.PurchaseScreen
import com.zunogen.shapelegends.feature.meta.QuestsScreen
import com.zunogen.shapelegends.feature.meta.ShopScreen
import com.zunogen.shapelegends.feature.shapes.AscendScreen
import com.zunogen.shapelegends.feature.shapes.CompareScreen
import com.zunogen.shapelegends.feature.shapes.ForgeRevealScreen
import com.zunogen.shapelegends.feature.shapes.ForgeScreen
import com.zunogen.shapelegends.feature.shapes.FusionResultScreen
import com.zunogen.shapelegends.feature.shapes.FusionScreen
import com.zunogen.shapelegends.feature.shapes.LabNav
import com.zunogen.shapelegends.feature.shapes.OddsScreen
import com.zunogen.shapelegends.feature.shapes.RecycleScreen
import com.zunogen.shapelegends.feature.shapes.ShapeLabScreen
import com.zunogen.shapelegends.feature.shapes.ShapedexScreen
import com.zunogen.shapelegends.feature.shapes.CollectionScreen
import com.zunogen.shapelegends.feature.shapes.ShapeDetailScreen
import com.zunogen.shapelegends.feature.shapes.ShapeLevelUpScreen
import com.zunogen.shapelegends.feature.shapes.ShapeNav
import com.zunogen.shapelegends.feature.shapes.SkillsScreen
import com.zunogen.shapelegends.feature.shapes.SkinsScreen
import com.zunogen.shapelegends.feature.profile.EditProfileScreen
import com.zunogen.shapelegends.feature.profile.ProfileScreen
import com.zunogen.shapelegends.feature.settings.AboutScreen
import com.zunogen.shapelegends.feature.settings.ControlsEditorScreen
import com.zunogen.shapelegends.feature.settings.DataScreen
import com.zunogen.shapelegends.feature.settings.HowToPlayScreen
import com.zunogen.shapelegends.feature.settings.SettingsNav
import com.zunogen.shapelegends.feature.settings.SettingsScreen
import com.zunogen.shapelegends.feature.modes.ArenaRankScreen
import com.zunogen.shapelegends.feature.modes.ArenaScreen
import com.zunogen.shapelegends.feature.modes.ChallengeDetailScreen
import com.zunogen.shapelegends.feature.modes.ChallengesScreen
import com.zunogen.shapelegends.feature.modes.Feature
import com.zunogen.shapelegends.feature.modes.FeatureUnlockScreen
import com.zunogen.shapelegends.feature.modes.ModesNav
import com.zunogen.shapelegends.feature.modes.ModesScreen
import com.zunogen.shapelegends.feature.modes.TowerScreen
import com.zunogen.shapelegends.feature.season.NewSeasonScreen
import com.zunogen.shapelegends.feature.season.SeasonEndScreen
import com.zunogen.shapelegends.feature.season.SeasonMissionsScreen
import com.zunogen.shapelegends.feature.season.SeasonNav
import com.zunogen.shapelegends.feature.season.SeasonPassScreen
import com.zunogen.shapelegends.feature.season.SeasonRivalsScreen
import com.zunogen.shapelegends.feature.season.SeasonScreen
import com.zunogen.shapelegends.game.util.localDay

/** Single-activity navigation graph. Every design screen ID maps to one route. */
@Composable
fun AppNavGraph(nav: NavHostController, app: AppContainer, activity: Activity, toaster: Toaster) {
    fun soon(what: String) = toaster.show("$what arrives in the next build.")
    fun home() { if (!nav.popBackStack(S10Home, false)) nav.navigate(S10Home) { popUpTo(0) { inclusive = true } } }

    val resultNav = object : ResultNav {
        private fun last() = app.store.current.lastResult
        override fun home() = home()
        override fun replay() { last()?.let { nav.navigate(S24Versus(it.mode, it.key)) { popUpTo(S10Home) } } }
        override fun upgrade(shapeId: Long) { nav.navigate(S41ShapeDetail(shapeId)) }
        override fun next(stage: Long) { nav.navigate(S22StageDetail(stage)) { popUpTo(S10Home) } }
        override fun levelUp() { nav.navigate(S36LevelUp) }
        override fun editTeam() { last()?.let { nav.navigate(S23Team(it.mode, it.key)) { popUpTo(S10Home) } } }
        override fun howToPlay() { nav.navigate(S92HowToPlay) }
        override fun defeatTips() { nav.navigate(S34Defeat) { popUpTo(S10Home) } }
        override fun victory() { nav.navigate(S33Victory) { popUpTo(S10Home) } }
        override fun modeHub(mode: String) {
            val dest: Any = when (mode) {
                Modes.TOWER -> S61Tower
                Modes.ARENA -> if (app.store.current.arena.lastChange != null) S63ArenaRank else S62Arena
                Modes.CHALLENGE -> S64Challenges
                else -> S10Home
            }
            nav.navigate(dest) { popUpTo(S10Home) }
        }
    }

    val modesNav = object : ModesNav {
        override fun back() { nav.popBackStack() }
        override fun hub() { if (!nav.popBackStack(S60Modes, false)) nav.navigate(S60Modes) { popUpTo(S10Home) } }
        override fun home() = home()
        override fun campaign() { nav.navigate(S20WorldMap) }
        override fun tower() { nav.navigate(S61Tower) }
        override fun arena() { nav.navigate(S62Arena) }
        override fun arenaRank() { nav.navigate(S63ArenaRank) }
        override fun challenges() { nav.navigate(S64Challenges) }
        override fun challenge(id: String) { nav.navigate(S65ChallengeDetail(id)) }
        override fun training() { nav.navigate(S30Battle(Modes.TRAINING, "0")) }
        override fun versus(mode: String, key: String) { nav.navigate(S24Versus(mode, key)) }
        override fun team(mode: String, key: String) { nav.navigate(S23Team(mode, key)) }
        override fun preview(feature: String) { nav.navigate(S16FeatureUnlock(feature, preview = true)) }
        override fun tickets() { nav.navigate(S85Purchase("Tickets")) }
    }
    val seasonNav = object : SeasonNav {
        override fun back() { nav.popBackStack() }
        override fun home() = home()
        override fun pass() { nav.navigate(S71SeasonPass) }
        override fun missions() { nav.navigate(S72SeasonMissions) }
        override fun rivals() { nav.navigate(S73SeasonRivals) }
        override fun inbox() { nav.navigate(S14Inbox) { popUpTo(S10Home) } }
        override fun newSeason() { nav.navigate(S75NewSeason) { popUpTo(S10Home) } }
    }

    fun openMode(feature: Feature, go: () -> Unit) {
        if (com.zunogen.shapelegends.feature.common.Derived.unlocked(feature.gate(app.balance), app.store.current)) go() else modesNav.preview(feature.key)
    }

    val labNav = object : LabNav {
        override fun back() { nav.popBackStack() }
        override fun forge() { nav.navigate(S51Forge) { popUpTo(S50ShapeLab) } }
        override fun fusion() { nav.navigate(S53Fusion) { popUpTo(S50ShapeLab) } }
        override fun odds(tab: String) { nav.navigate(S55Odds(tab)) }
        override fun reveal(count: Int) { nav.navigate(S52ForgeReveal(count)) }
        override fun shape(id: Long) { nav.navigate(S41ShapeDetail(id)) }
        override fun collection() { nav.navigate(S40Collection) { popUpTo(S10Home) } }
        override fun fusionResult() { nav.navigate(S54FusionResult) { popUpTo(S53Fusion) { inclusive = true } } }
        override fun cores() { nav.navigate(S85Purchase("Cores")) }
    }

    val settingsNav = object : SettingsNav {
        override fun back() { nav.popBackStack() }
        override fun controls() { nav.navigate(S91ControlsEditor) }
        override fun howToPlay() { nav.navigate(S92HowToPlay) }
        override fun data() { nav.navigate(S93Data) }
        override fun about() { nav.navigate(S94About) }
        override fun restart() { nav.navigate(S01Splash) { popUpTo(0) { inclusive = true } } }
    }

    val metaNav = object : MetaNav {
        override fun back() { nav.popBackStack() }
        override fun home() = home()
        override fun link(key: String) {
            when (key) {
                "battle" -> nav.navigate(S22StageDetail(app.store.current.campaign.next))
                "campaign" -> nav.navigate(S20WorldMap)
                "forge" -> nav.navigate(S51Forge)
                "fusion" -> nav.navigate(S53Fusion)
                "collection" -> nav.navigate(S40Collection)
                "quests" -> nav.navigate(S80Quests)
                "daily" -> nav.navigate(S13DailyLogin)
                "shop" -> nav.navigate(S82Shop)
                "recycle" -> nav.navigate(S48Recycle())
                "achievements" -> nav.navigate(S81Achievements)
                "modes" -> nav.navigate(S60Modes)
                "season" -> nav.navigate(S70Season)
                "tower" -> openMode(Feature.Tower, modesNav::tower)
                "arena" -> openMode(Feature.Arena, modesNav::arena)
                "challenges" -> openMode(Feature.Challenges, modesNav::challenges)
                else -> soon(key.replaceFirstChar { it.uppercase() })
            }
        }
        override fun chest(kind: String) { nav.navigate(S83ChestOpen(kind)) }
        override fun shape(id: Long) { nav.navigate(S41ShapeDetail(id)) }
        override fun purchase(currency: String) { nav.navigate(S85Purchase(currency)) }
        override fun inventory() { nav.navigate(S84Inventory) }
        override fun shop() { nav.navigate(S82Shop) }
    }

    NavHost(
        nav, startDestination = S01Splash,
        enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(200)) }, popExitTransition = { fadeOut(tween(200)) },
    ) {
        composable<S01Splash> { SplashScreen { nav.navigate(S02Loading) { popUpTo(S01Splash) { inclusive = true } } } }
        composable<S02Loading> { LoadingScreen { nav.navigate(ftueNext(app.store.current)) { popUpTo(S02Loading) { inclusive = true } } } }
        composable<S03Welcome> { WelcomeScreen { nav.navigate(S04Starter) } }
        composable<S04Starter> { StarterScreen { nav.navigate(S05Name) { popUpTo(S03Welcome) { inclusive = true } } } }
        composable<S05Name> { NameScreen { nav.navigate(ftueNext(app.store.current)) { popUpTo(0) { inclusive = true } } } }
        composable<S06Tutorial> {
            BattleScreen(Modes.TUTORIAL, "0", object : BattleNav {
                override fun results(outcome: String, timeUp: Boolean) = Unit
                override fun replay() = Unit
                override fun home() = Unit
                override fun settings() = Unit
                override fun tutorialDone() {
                    // A replay from How to play goes back to Home; the first run continues to the starter rewards.
                    if ("ftue:rewards" in app.store.current.claims) home()
                    else nav.navigate(S07TutorialDone) { popUpTo(0) { inclusive = true } }
                }
            })
        }
        composable<S07TutorialDone> { TutorialDoneScreen { nav.navigate(S10Home) { popUpTo(0) { inclusive = true } } } }

        composable<S10Home> {
            // A feature that just opened is announced once (S16), one at a time. This runs each time
            // Home comes back into view; keying on the claims would re-fire during the S16 transition.
            val st = app.store.state.collectAsState().value
            LaunchedEffect(st != null) {
                if (st == null) return@LaunchedEffect
                // Season rollover first (S74 then S75), then feature announcements.
                app.store.update { com.zunogen.shapelegends.game.save.SeasonLogic.sync(it, app.time.localDay(), app.time.now(), app.balance) }
                val cur = app.store.current
                when {
                    cur.season.pendingEnd >= 0 && cur.lastSeason != null -> nav.navigate(S74SeasonEnd)
                    cur.season.pendingIntro >= 0 -> nav.navigate(S75NewSeason)
                    else -> com.zunogen.shapelegends.feature.modes.pendingUnlock(cur, app.balance)?.let { nav.navigate(S16FeatureUnlock(it.key)) }
                }
            }
            HomeScreen(object : HomeNav {
                override fun profile() = nav.navigate(S11Profile)
                override fun settings() = nav.navigate(S90Settings)
                override fun purchase(currency: String) = nav.navigate(S85Purchase(currency))
                override fun quests() = nav.navigate(S80Quests)
                override fun daily() = nav.navigate(S13DailyLogin)
                override fun inbox() = nav.navigate(S14Inbox)
                override fun shop() = nav.navigate(S82Shop)
                override fun collection() = nav.navigate(S40Collection)
                override fun team() = nav.navigate(S23Team())
                override fun shapeLab() = nav.navigate(S50ShapeLab)
                override fun season() = nav.navigate(S70Season)
                override fun campaign() = nav.navigate(S20WorldMap)
                override fun tower() = openMode(Feature.Tower, modesNav::tower)
                override fun arena() = openMode(Feature.Arena, modesNav::arena)
                override fun challenges() = openMode(Feature.Challenges, modesNav::challenges)
                override fun battle(stage: Long) = nav.navigate(S22StageDetail(stage))
                override fun exit() = activity.finish()
            })
        }

        // Campaign.
        composable<S20WorldMap> {
            WorldMapScreen(onBack = { nav.popBackStack() }, onChapter = { nav.navigate(S21ChapterMap(it)) }, onContinue = { nav.navigate(S22StageDetail(it)) })
        }
        composable<S21ChapterMap> { e ->
            val r = e.toRoute<S21ChapterMap>()
            ChapterMapScreen(r.chapter, onBack = { nav.popBackStack() }, onStage = { nav.navigate(S22StageDetail(it)) }, onBossPreview = { nav.navigate(S37BossIntro(it)) })
        }
        composable<S22StageDetail> { e ->
            val r = e.toRoute<S22StageDetail>()
            StageDetailScreen(
                r.stage, onBack = { nav.popBackStack() },
                onTeam = { nav.navigate(S23Team(Modes.CAMPAIGN, r.stage.toString())) },
                onBattle = { nav.navigate(S23Team(Modes.CAMPAIGN, r.stage.toString())) },
            )
        }
        composable<S37BossIntro> { e ->
            val r = e.toRoute<S37BossIntro>()
            BossIntroScreen(r.stage, onBack = { nav.popBackStack() }, onFight = { nav.navigate(S24Versus(Modes.CAMPAIGN, r.stage.toString())) })
        }
        composable<S23Team> { e ->
            val r = e.toRoute<S23Team>()
            TeamScreen(r.mode, r.key, onBack = { nav.popBackStack() }, onStart = if (r.mode.isEmpty()) null else ({ nav.navigate(S24Versus(r.mode, r.key)) }))
        }
        composable<S24Versus> { e ->
            val r = e.toRoute<S24Versus>()
            VersusScreen(r.mode, r.key) { nav.navigate(S30Battle(r.mode, r.key)) { popUpTo(S24Versus(r.mode, r.key)) { inclusive = true } } }
        }
        composable<S30Battle> { e ->
            val r = e.toRoute<S30Battle>()
            BattleScreen(r.mode, r.key, object : BattleNav {
                override fun results(outcome: String, timeUp: Boolean) {
                    val dest: Any = when {
                        timeUp -> S35TimeUp
                        outcome == "win" -> S33Victory
                        else -> S34Defeat
                    }
                    nav.navigate(dest) { popUpTo(S30Battle(r.mode, r.key)) { inclusive = true } }
                }
                override fun replay() { nav.navigate(S24Versus(r.mode, r.key)) { popUpTo(S30Battle(r.mode, r.key)) { inclusive = true } } }
                override fun home() = home()
                override fun settings() { nav.navigate(S90Settings) }
                override fun tutorialDone() = Unit
            })
        }
        composable<S33Victory> { VictoryScreen(resultNav) }

        // Modes.
        composable<S16FeatureUnlock> { e ->
            val r = e.toRoute<S16FeatureUnlock>()
            FeatureUnlockScreen(r.feature, r.preview, onGo = {
                val dest: Any = when (Feature.of(r.feature)) {
                    Feature.Tower -> S61Tower; Feature.Arena -> S62Arena; Feature.Challenges -> S64Challenges
                    Feature.Forge -> S51Forge; Feature.Fusion -> S53Fusion; null -> S10Home
                }
                nav.navigate(dest) { popUpTo(S10Home) }
            }, onLater = { nav.popBackStack() })
        }
        composable<S60Modes> { ModesScreen(modesNav) }
        composable<S61Tower> { androidx.activity.compose.BackHandler { modesNav.hub() }; TowerScreen(modesNav) }
        composable<S62Arena> { androidx.activity.compose.BackHandler { modesNav.hub() }; ArenaScreen(modesNav) }
        composable<S63ArenaRank> { ArenaRankScreen { nav.navigate(S62Arena) { popUpTo(S10Home) } } }
        composable<S64Challenges> { androidx.activity.compose.BackHandler { modesNav.hub() }; ChallengesScreen(modesNav) }
        composable<S65ChallengeDetail> { e -> ChallengeDetailScreen(e.toRoute<S65ChallengeDetail>().id, modesNav) }

        // Season.
        composable<S70Season> { SeasonScreen(seasonNav) }
        composable<S71SeasonPass> { SeasonPassScreen(seasonNav) }
        composable<S72SeasonMissions> { SeasonMissionsScreen(seasonNav) }
        composable<S73SeasonRivals> { SeasonRivalsScreen(seasonNav) }
        composable<S74SeasonEnd> { SeasonEndScreen(seasonNav) }
        composable<S75NewSeason> { NewSeasonScreen(seasonNav) }

        // Profile and settings.
        composable<S11Profile> { ProfileScreen(onBack = { nav.popBackStack() }, onEdit = { nav.navigate(S12EditProfile) }, onAchievements = { nav.navigate(S81Achievements) }) }
        composable<S12EditProfile> { EditProfileScreen(onDone = { nav.popBackStack() }, onMoreAvatars = { nav.navigate(S40Collection) }) }
        composable<S90Settings> { SettingsScreen(settingsNav) }
        composable<S91ControlsEditor> { ControlsEditorScreen { nav.popBackStack() } }
        composable<S92HowToPlay> { HowToPlayScreen(onBack = { nav.popBackStack() }, onReplayTutorial = { nav.navigate(S06Tutorial) }) }
        composable<S93Data> { DataScreen(settingsNav) }
        composable<S94About> { AboutScreen { nav.popBackStack() } }

        // Meta.
        composable<S13DailyLogin> { DailyLoginScreen(metaNav) }
        composable<S14Inbox> { InboxScreen(metaNav) }
        composable<S80Quests> { QuestsScreen(metaNav) }
        composable<S81Achievements> { AchievementsScreen(metaNav) }
        composable<S82Shop> { ShopScreen(metaNav) }
        composable<S83ChestOpen> { e -> ChestOpenScreen(e.toRoute<S83ChestOpen>().source, metaNav) }
        composable<S84Inventory> { InventoryScreen(metaNav) }
        composable<S85Purchase> { e -> PurchaseScreen(e.toRoute<S85Purchase>().currency, metaNav) }

        // Shapes.
        composable<S40Collection> {
            CollectionScreen(onBack = { nav.popBackStack() }, onShape = { nav.navigate(S41ShapeDetail(it)) }, onShapedex = { nav.navigate(S46Shapedex) }, onRecycle = { nav.navigate(S48Recycle()) })
        }
        composable<S41ShapeDetail> { e ->
            val r = e.toRoute<S41ShapeDetail>()
            ShapeDetailScreen(r.id, object : ShapeNav {
                override fun back() { nav.popBackStack() }
                override fun levelUp(id: Long) = nav.navigate(S42ShapeLevelUp(id))
                override fun ascend(id: Long) = nav.navigate(S43Ascend(id))
                override fun skills(id: Long, slot: Int) = nav.navigate(S44Skills(id, slot))
                override fun skins(id: Long) = nav.navigate(S45Skins(id))
                override fun compare(a: Long, b: Long) = nav.navigate(S47Compare(a, b))
                override fun recycle() = nav.navigate(S48Recycle(r.id))
                override fun open(id: Long) = nav.navigate(S41ShapeDetail(id)) { popUpTo(S41ShapeDetail(r.id)) { inclusive = true } }
            })
        }
        composable<S46Shapedex> { ShapedexScreen { nav.popBackStack() } }
        composable<S47Compare> { e ->
            val r = e.toRoute<S47Compare>()
            CompareScreen(r.a, r.b, onBack = { nav.popBackStack() }, onTeam = { nav.navigate(S23Team()) })
        }
        composable<S48Recycle> { e -> RecycleScreen({ nav.popBackStack() }, e.toRoute<S48Recycle>().preselect) }
        composable<S50ShapeLab> { ShapeLabScreen(labNav) }
        composable<S51Forge> { ForgeScreen(labNav) }
        composable<S52ForgeReveal> { e -> ForgeRevealScreen(e.toRoute<S52ForgeReveal>().count, labNav) }
        composable<S53Fusion> { FusionScreen(labNav) }
        composable<S54FusionResult> { FusionResultScreen(labNav) }
        composable<S55Odds> { e -> OddsScreen(e.toRoute<S55Odds>().tab) { nav.popBackStack() } }
        composable<S42ShapeLevelUp> { e ->
            val r = e.toRoute<S42ShapeLevelUp>()
            ShapeLevelUpScreen(r.id, onBack = { nav.popBackStack() }, onAscend = { nav.navigate(S43Ascend(r.id)) }, onCoins = { nav.navigate(S85Purchase("Coins")) })
        }
        composable<S43Ascend> { e ->
            val r = e.toRoute<S43Ascend>()
            AscendScreen(r.id, onBack = { nav.popBackStack() }, onRecycle = { nav.navigate(S48Recycle()) })
        }
        composable<S44Skills> { e ->
            val r = e.toRoute<S44Skills>()
            SkillsScreen(r.id, r.slot, onBack = { nav.popBackStack() }, onAscend = { nav.navigate(S43Ascend(r.id)) })
        }
        composable<S45Skins> { e ->
            val r = e.toRoute<S45Skins>()
            SkinsScreen(r.id, onBack = { nav.popBackStack() }, onAscend = { nav.navigate(S43Ascend(r.id)) })
        }
        composable<S34Defeat> { DefeatScreen(resultNav) }
        composable<S35TimeUp> { TimeUpScreen(resultNav) }
        composable<S36LevelUp> { LevelUpScreen { nav.popBackStack() } }
    }
}
