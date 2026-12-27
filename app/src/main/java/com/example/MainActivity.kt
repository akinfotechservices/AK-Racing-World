package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.SoundManager
import com.example.auth.signOut
import com.example.core.catalog.LevelGenerator
import com.example.core.model.AppLanguage
import com.example.core.model.GameResult
import com.example.core.model.GameWorld
import com.example.core.model.LevelConfig
import com.example.core.model.UiState
import com.example.data.remote.GameRepository
import com.example.data.remote.UserProfileDto
import com.example.game.worlds.BikeStuntGame
import com.example.game.worlds.HighwayRacerGame
import com.example.game.worlds.IslandRacingGame
import com.example.game.worlds.OffroadAdventureGame
import com.example.game.worlds.RailwayAdventureGame
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LevelSelectScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.theme.AkRacingWorldTheme
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.IgnitionSaffron
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MainGameViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class AppTab { WORLDS, GARAGE, RANKS, PROFILE }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AkRacingWorldTheme {
                AkRacingAppRoot()
            }
        }
    }
}

@Composable
private fun AkRacingAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedGameShell(
                uid = user.uid,
                displayName = user.displayName ?: "AK Racer"
            )
        }
    }
}

@Composable
private fun AuthenticatedGameShell(uid: String, displayName: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val soundManager = remember(context) { SoundManager(context) }
    val repository = remember(context) { GameRepository(context) }
    val vm: MainGameViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer { MainGameViewModel(repository, displayName) }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val leaderboardState by vm.leaderboardState.collectAsStateWithLifecycle()
    val selectedLbWorld by vm.selectedLeaderboardWorld.collectAsStateWithLifecycle()
    val progressList by vm.progressList.collectAsStateWithLifecycle()
    val vehicleList by vm.vehicleList.collectAsStateWithLifecycle()
    val transactionList by vm.transactionList.collectAsStateWithLifecycle()
    val achievementList by vm.achievementList.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: UserProfileDto(userId = uid, displayName = displayName)
    val lang = AppLanguage.fromCode(profile.language)

    LaunchedEffect(profile.soundEnabled, profile.hapticsEnabled) {
        soundManager.soundEnabled = profile.soundEnabled
        soundManager.hapticsEnabled = profile.hapticsEnabled
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusMessage()
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.WORLDS) }
    var activeWorldSelect by remember { mutableStateOf<GameWorld?>(null) }
    var activePlayingLevel by remember { mutableStateOf<LevelConfig?>(null) }
    var lastResult by remember { mutableStateOf<GameResult?>(null) }

    // 1. Active gameplay takes over full screen cleanly!
    val playingLevel = activePlayingLevel
    if (playingLevel != null) {
        val runtimeStats = vm.runtimeStatsForWorld(playingLevel.worldId)
        val isFirstClear = progressList.none { it.levelId == playingLevel.levelId && it.completed }
        val handleFinish: (GameResult) -> Unit = { res ->
            vm.recordResult(res)
            activePlayingLevel = null
            lastResult = res
        }
        val handleToggleSound: () -> Unit = {
            val next = !soundManager.soundEnabled
            soundManager.soundEnabled = next
            vm.setSoundEnabled(next)
        }
        when (playingLevel.worldId) {
            1 -> HighwayRacerGame(playingLevel, runtimeStats, lang, soundManager, isFirstClear, handleToggleSound, { activePlayingLevel = null }, handleFinish)
            2 -> BikeStuntGame(playingLevel, runtimeStats, lang, soundManager, isFirstClear, handleToggleSound, { activePlayingLevel = null }, handleFinish)
            3 -> OffroadAdventureGame(playingLevel, runtimeStats, lang, soundManager, isFirstClear, handleToggleSound, { activePlayingLevel = null }, handleFinish)
            4 -> RailwayAdventureGame(playingLevel, runtimeStats, lang, soundManager, isFirstClear, handleToggleSound, { activePlayingLevel = null }, handleFinish)
            else -> IslandRacingGame(playingLevel, runtimeStats, lang, soundManager, isFirstClear, handleToggleSound, { activePlayingLevel = null }, handleFinish)
        }
        return
    }

    // 2. Results Screen overlay
    val res = lastResult
    if (res != null) {
        val next = LevelGenerator.nextLevelAfter(res.levelConfig)
        ResultsScreen(
            result = res,
            lang = lang,
            hasNextLevel = next != null,
            onNextLevel = {
                lastResult = null
                activePlayingLevel = next
            },
            onReplay = {
                val replayLvl = res.levelConfig
                lastResult = null
                activePlayingLevel = replayLvl
            },
            onBackToWorld = {
                activeWorldSelect = GameWorld.fromId(res.levelConfig.worldId)
                lastResult = null
            }
        )
        return
    }

    // 3. Main App Shell (Bottom NavigationBar for phones)
    Scaffold(
        containerColor = MidnightAsphalt,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (activeWorldSelect == null) {
                NavigationBar(containerColor = CarbonCard) {
                    val items = listOf(
                        Triple(AppTab.WORLDS, if (lang == AppLanguage.HI) "वर्ल्ड्स" else "Worlds", Icons.Rounded.Public to Icons.Outlined.Public),
                        Triple(AppTab.GARAGE, if (lang == AppLanguage.HI) "गैराज" else "Garage", Icons.Rounded.DirectionsCar to Icons.Outlined.DirectionsCar),
                        Triple(AppTab.RANKS, if (lang == AppLanguage.HI) "रैंकिंग" else "Ranks", Icons.Rounded.EmojiEvents to Icons.Outlined.EmojiEvents),
                        Triple(AppTab.PROFILE, if (lang == AppLanguage.HI) "प्रोफ़ाइल" else "Profile", Icons.Rounded.Person to Icons.Outlined.Person)
                    )
                    items.forEach { (tab, label, icons) ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                soundManager.playTap()
                                currentTab = tab
                            },
                            icon = { Icon(if (selected) icons.first else icons.second, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MidnightAsphalt,
                                selectedTextColor = IgnitionSaffron,
                                indicatorColor = IgnitionSaffron,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val worldSelected = activeWorldSelect
            if (worldSelected != null) {
                LevelSelectScreen(
                    world = worldSelected,
                    lang = lang,
                    progressList = progressList,
                    onBack = { activeWorldSelect = null },
                    onSelectLevel = { level ->
                        soundManager.playTap()
                        activePlayingLevel = level
                    }
                )
            } else {
                when (currentTab) {
                    AppTab.WORLDS -> HomeScreen(
                        profile = profile,
                        lang = lang,
                        progressList = progressList,
                        dailyMissions = vm.dailyMissions(),
                        continueLevel = vm.continueLevel(),
                        onContinuePlay = { level ->
                            soundManager.playTap()
                            activePlayingLevel = level
                        },
                        onOpenWorld = { world ->
                            soundManager.playTap()
                            activeWorldSelect = world
                        }
                    )
                    AppTab.GARAGE -> GarageScreen(
                        profile = profile,
                        lang = lang,
                        vehicleUpgrades = vehicleList,
                        onPurchase = vm::purchaseVehicle,
                        onEquip = vm::equipVehicle,
                        onUpgrade = vm::upgradeVehicleStat,
                        onSelectSkin = vm::selectSkin
                    )
                    AppTab.RANKS -> LeaderboardScreen(
                        selectedWorldId = selectedLbWorld,
                        lang = lang,
                        currentUid = uid,
                        leaderboardState = leaderboardState,
                        onSelectWorld = vm::selectLeaderboardWorld
                    )
                    AppTab.PROFILE -> ProfileScreen(
                        profile = profile,
                        lang = lang,
                        progressList = progressList,
                        achievements = achievementList,
                        transactions = transactionList,
                        onClaimAchievement = vm::claimAchievement,
                        onLanguageChange = vm::setLanguage,
                        onGraphicsChange = vm::setGraphicsQuality,
                        onSoundToggle = vm::setSoundEnabled,
                        onHapticsToggle = vm::setHapticsEnabled,
                        onUpdateName = vm::updateDisplayName,
                        onSignOut = {
                            vm.clearLocalCacheOnSignOut()
                            signOut(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }
}
