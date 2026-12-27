package com.example.ui.viewmodel

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.catalog.LevelGenerator
import com.example.core.catalog.WorldCatalog
import com.example.core.managers.EconomyManager
import com.example.core.model.AppLanguage
import com.example.core.model.DailyMission
import com.example.core.model.GameResult
import com.example.core.model.GraphicsQuality
import com.example.core.model.LevelConfig
import com.example.core.model.UiState
import com.example.core.model.VehicleDef
import com.example.data.local.AchievementEntity
import com.example.data.local.LevelProgressEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.VehicleUpgradeEntity
import com.example.data.remote.GameRepository
import com.example.data.remote.LeaderboardEntryDto
import com.example.data.remote.UserProfileDto
import com.example.game.VehicleRuntimeStats
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainGameViewModel(
    private val repository: GameRepository,
    initialDisplayName: String
) : ViewModel() {

    private val _selectedLeaderboardWorld = MutableStateFlow(0)
    val selectedLeaderboardWorld: StateFlow<Int> = _selectedLeaderboardWorld.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    // Reactive Cloud profile with two-tier Flow error unwrapping
    val profileState: StateFlow<UiState<UserProfileDto>> = repository.observeUserProfile()
        .map<UserProfileDto?, UiState<UserProfileDto>> { dto ->
            UiState.Success(dto ?: UserProfileDto(displayName = initialDisplayName))
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Offline mode active"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    // Reactive Cloud leaderboard filtered by worldId (0 = global)
    val leaderboardState: StateFlow<UiState<List<LeaderboardEntryDto>>> =
        _selectedLeaderboardWorld.flatMapLatest { worldId ->
            repository.observeLeaderboard(worldId)
                .map<List<LeaderboardEntryDto>, UiState<List<LeaderboardEntryDto>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(UiState.Error(fsError?.message ?: "Unable to load leaderboard"))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    // Local offline Room streams
    val progressList: StateFlow<List<LevelProgressEntity>> = repository.localProgress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vehicleList: StateFlow<List<VehicleUpgradeEntity>> = repository.localVehicles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transactionList: StateFlow<List<TransactionEntity>> = repository.localTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val achievementList: StateFlow<List<AchievementEntity>> = repository.localAchievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.ensureUserProfileExists(initialDisplayName)
            _isSyncing.value = false
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun selectLeaderboardWorld(worldId: Int) {
        _selectedLeaderboardWorld.value = worldId
    }

    fun currentProfileOrFallback(): UserProfileDto {
        return (profileState.value as? UiState.Success)?.data ?: UserProfileDto()
    }

    fun currentLanguage(): AppLanguage {
        return AppLanguage.fromCode(currentProfileOrFallback().language)
    }

    fun runtimeStatsForWorld(worldId: Int): VehicleRuntimeStats {
        val profile = currentProfileOrFallback()
        val worldVehicles = WorldCatalog.vehiclesForWorld(worldId)
        val equipped = worldVehicles.firstOrNull { it.id == profile.selectedVehicleId }
            ?: worldVehicles.firstOrNull { profile.ownedVehicleIds.contains(it.id) }
            ?: WorldCatalog.defaultVehicleForWorld(worldId)
        val upg = vehicleList.value.firstOrNull { it.vehicleId == equipped.id }
            ?: VehicleUpgradeEntity(vehicleId = equipped.id, unlocked = true)
        val skin = WorldCatalog.findSkin(upg.selectedSkin)
        val useSkin = upg.selectedSkin != "stock"
        return VehicleRuntimeStats(
            bodyColor = if (useSkin) skin.bodyColor else Color(equipped.primaryColorHex),
            stripeColor = if (useSkin) skin.stripeColor else Color(equipped.accentColorHex),
            speedFactor = EconomyManager.effectiveStat(equipped.baseSpeed, upg.engineLevel),
            handlingFactor = EconomyManager.effectiveStat(equipped.baseHandling, upg.handlingLevel),
            brakeFactor = EconomyManager.effectiveStat(equipped.baseBrakes, upg.brakesLevel),
            boostFactor = EconomyManager.effectiveStat(equipped.baseBoost, upg.boostLevel)
        )
    }

    fun continueLevel(): LevelConfig {
        val progress = progressList.value.associateBy { it.levelId }
        val next = LevelGenerator.allLevels.firstOrNull { progress[it.levelId]?.completed != true }
        return next ?: LevelGenerator.allLevels.first()
    }

    fun dailyMissions(): List<DailyMission> {
        val prog = progressList.value
        val hwWins = prog.count { it.worldId == 1 && it.completed }
        val stWins = prog.count { it.worldId == 2 && it.completed }
        val totalStars = prog.sumOf { it.stars }
        return listOf(
            DailyMission("dm_1", "Clear 2 Highway Missions", "2 हाईवे मिशन पूरे करें", 1, 2, hwWins.coerceAtMost(2), 250, 120, hwWins >= 2),
            DailyMission("dm_2", "Clear 1 Stunt Challenge", "1 बाइक स्टंट चैलेंज जीतें", 2, 1, stWins.coerceAtMost(1), 200, 100, stWins >= 1),
            DailyMission("dm_3", "Collect 5 Career Stars", "कुल 5 करियर स्टार जीतें", 0, 5, totalStars.coerceAtMost(5), 400, 180, totalStars >= 5)
        )
    }

    fun recordResult(result: GameResult) {
        viewModelScope.launch {
            val profile = currentProfileOrFallback()
            val equippedId = WorldCatalog.vehiclesForWorld(result.levelConfig.worldId)
                .firstOrNull { it.id == profile.selectedVehicleId }?.id
                ?: WorldCatalog.defaultVehicleForWorld(result.levelConfig.worldId).id
            val res = repository.recordGameResult(result, profile, progressList.value, equippedId)
            if (res.isFailure) {
                _statusMessage.value = "Saved locally • Cloud sync pending"
            }
        }
    }

    fun purchaseVehicle(vehicle: VehicleDef) {
        viewModelScope.launch {
            val res = repository.purchaseVehicle(vehicle, currentProfileOrFallback())
            _statusMessage.value = if (res.isSuccess) "${vehicle.enName} unlocked!" else res.exceptionOrNull()?.message
        }
    }

    fun equipVehicle(vehicleId: String) {
        viewModelScope.launch {
            val res = repository.equipVehicle(vehicleId)
            if (res.isFailure) _statusMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun upgradeVehicleStat(vehicleId: String, stat: String) {
        viewModelScope.launch {
            val res = repository.upgradeVehicleStat(vehicleId, stat, currentProfileOrFallback())
            _statusMessage.value = if (res.isSuccess) "Upgraded $stat!" else res.exceptionOrNull()?.message
        }
    }

    fun selectSkin(vehicleId: String, skinId: String, costGems: Int) {
        viewModelScope.launch {
            val res = repository.selectSkin(vehicleId, skinId, costGems, currentProfileOrFallback())
            _statusMessage.value = if (res.isSuccess) "Skin equipped!" else res.exceptionOrNull()?.message
        }
    }

    fun claimAchievement(achievementId: String) {
        viewModelScope.launch {
            val res = repository.claimAchievement(achievementId, currentProfileOrFallback())
            _statusMessage.value = if (res.isSuccess) "Reward claimed!" else res.exceptionOrNull()?.message
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { repository.updatePreferences(language = lang) }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch { repository.updatePreferences(graphicsQuality = quality) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updatePreferences(soundEnabled = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updatePreferences(hapticsEnabled = enabled) }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            val res = repository.updatePreferences(displayName = name)
            if (res.isSuccess) _statusMessage.value = "Racer name updated"
        }
    }

    fun clearLocalCacheOnSignOut() {
        viewModelScope.launch { repository.clearLocalCache() }
    }
}
