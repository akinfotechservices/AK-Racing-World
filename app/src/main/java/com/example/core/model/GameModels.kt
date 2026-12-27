package com.example.core.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"),
    HI("hi", "हिन्दी");

    companion object {
        fun fromCode(raw: String): AppLanguage = entries.firstOrNull { it.code == raw } ?: EN
    }
}

enum class GraphicsQuality {
    LOW, MEDIUM, HIGH;

    companion object {
        fun fromRaw(raw: String): GraphicsQuality = entries.firstOrNull { it.name == raw } ?: HIGH
    }
}

enum class GameWorld(
    val id: Int,
    val code: String,
    val accent: Color,
    @DrawableRes val bannerRes: Int?
) {
    HIGHWAY(1, "highway", Color(0xFFFF6B2B), com.example.R.drawable.img_world_highway),
    STUNT(2, "stunt", Color(0xFF00D8F5), com.example.R.drawable.img_world_stunt),
    OFFROAD(3, "offroad", Color(0xFF27C97E), com.example.R.drawable.img_world_offroad),
    RAILWAY(4, "railway", Color(0xFF3E8BFF), com.example.R.drawable.img_world_railway),
    ISLAND(5, "island", Color(0xFFFFC93C), null);

    companion object {
        fun fromId(id: Int): GameWorld = entries.firstOrNull { it.id == id } ?: HIGHWAY
    }
}

enum class DifficultyChapter(
    val index: Int,
    val startLevel: Int,
    val endLevel: Int,
    val enName: String,
    val hiName: String,
    val difficultyMultiplier: Float
) {
    BEGINNER(1, 1, 10, "Beginner", "शुरुआती", 1.0f),
    NORMAL(2, 11, 20, "Normal", "सामान्य", 1.15f),
    INTERMEDIATE(3, 21, 30, "Intermediate", "मध्यम", 1.32f),
    ADVANCED(4, 31, 40, "Advanced", "उन्नत", 1.50f),
    HARD(5, 41, 50, "Hard", "कठिन", 1.70f),
    EXPERT(6, 51, 60, "Expert", "विशेषज्ञ", 1.92f),
    PROFESSIONAL(7, 61, 70, "Professional", "प्रोफेशनल", 2.16f),
    MASTER(8, 71, 80, "Master", "मास्टर", 2.42f),
    LEGEND(9, 81, 90, "Legend", "लीजेंड", 2.70f),
    ULTIMATE(10, 91, 100, "Ultimate", "अल्टीमेट", 3.0f);

    companion object {
        fun forLevel(levelNumber: Int): DifficultyChapter {
            val clamped = levelNumber.coerceIn(1, 100)
            return entries.first { clamped in it.startLevel..it.endLevel }
        }
    }
}

enum class WeatherMode { CLEAR, RAIN, FOG, STORM }
enum class TimeOfDay { DAWN, DAY, DUSK, NIGHT }

enum class MissionType {
    DISTANCE_RUN,
    OVERTAKE_TARGET,
    TIME_TRIAL,
    STUNT_SCORE,
    CLEAN_FLIPS,
    HILL_CLIMB,
    FUEL_SAVER,
    STATION_STOP,
    TIMETABLE_EXPRESS,
    FREIGHT_HAUL,
    TREASURE_HUNT,
    ISLAND_RACE
}

data class LevelConfig(
    val levelId: String,
    val worldId: Int,
    val chapter: DifficultyChapter,
    val levelNumber: Int,
    val enTitle: String,
    val hiTitle: String,
    val missionType: MissionType,
    val enObjective: String,
    val hiObjective: String,
    val weather: WeatherMode,
    val timeOfDay: TimeOfDay,
    val timeLimitSec: Int,
    val targetValue: Int,
    val distanceMeters: Int,
    val obstacleDensity: Float,
    val aiSkill: Float,
    val oneStarScore: Int,
    val twoStarScore: Int,
    val threeStarScore: Int,
    val xpReward: Int,
    val coinReward: Int,
    val requiredStarsInWorld: Int,
    val environmentVariant: Int
)

data class VehicleDef(
    val id: String,
    val worldId: Int,
    val enName: String,
    val hiName: String,
    val enClass: String,
    val hiClass: String,
    val unlockCostCoins: Int,
    val unlockLevel: Int,
    val baseSpeed: Float,
    val baseHandling: Float,
    val baseBrakes: Float,
    val baseBoost: Float,
    val primaryColorHex: Long,
    val accentColorHex: Long
)

data class VehicleSkin(
    val id: String,
    val enName: String,
    val hiName: String,
    val bodyColor: Color,
    val stripeColor: Color,
    val costGems: Int
)

data class AchievementDef(
    val id: String,
    val enTitle: String,
    val hiTitle: String,
    val enDesc: String,
    val hiDesc: String,
    val rewardCoins: Int,
    val rewardGems: Int,
    val targetCount: Int,
    val category: String
)

data class DailyMission(
    val id: String,
    val enTitle: String,
    val hiTitle: String,
    val worldId: Int,
    val target: Int,
    val current: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val completed: Boolean
)

data class GameResult(
    val levelConfig: LevelConfig,
    val completed: Boolean,
    val score: Int,
    val stars: Int,
    val elapsedMs: Long,
    val xpEarned: Int,
    val coinsEarned: Int,
    val bonusStatLabel: String,
    val bonusStatValue: String,
    val eventId: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
