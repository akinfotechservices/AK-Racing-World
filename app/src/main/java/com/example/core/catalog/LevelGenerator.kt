package com.example.core.catalog

import com.example.core.model.DifficultyChapter
import com.example.core.model.GameWorld
import com.example.core.model.LevelConfig
import com.example.core.model.MissionType
import com.example.core.model.TimeOfDay
import com.example.core.model.WeatherMode

/**
 * Generates 500 distinct, balanced, playable level configurations (100 per world x 10 chapters).
 * Each level varies mission type, weather, lighting, target values, traffic/terrain/signal density,
 * AI skill, distance, rewards, and star thresholds.
 */
object LevelGenerator {

    private val highwayRoutes = listOf(
        "Mumbai-Pune", "Yamuna Exp", "NH-44 North", "Golden Quad", "Delhi-Meerut",
        "Chennai Coast", "Hyderabad Ring", "Jaipur Dusk", "Kochi Breeze", "Agra Sprint"
    )
    private val stuntArenas = listOf(
        "Jaipur Dome", "Goa Pier", "Pune Steel", "Kochi Sky", "Delhi Nitro",
        "Surat Loop", "Indore Mega", "Nagpur Bowl", "Bhopal Jump", "Udaipur Crest"
    )
    private val offroadTrails = listOf(
        "Leh Pass", "Manali Mud", "Spiti Ridge", "Coorg Forest", "Munnar Mist",
        "Ladakh Gorge", "Sikkim Peak", "Rishikesh Ford", "Zoji Climb", "Kaza Valley"
    )
    private val railwayCorridors = listOf(
        "Konkan Ghats", "Nilgiri Line", "Deccan Mail", "Howrah Fast", "Kalka Climb",
        "Ganga Bridge", "Bhopal Sec", "Mumbai Local", "Araku Tunnel", "Satpura Pass"
    )
    private val islandZones = listOf(
        "Palm Cove", "Coral Bay", "Volcano Rim", "Sunken Pier", "Lagoon Run",
        "Emerald Arch", "Sunset Cliffs", "Amber Dunes", "Mystic Reef", "Crown Atoll"
    )

    val allLevels: List<LevelConfig> by lazy {
        buildList(500) {
            for (world in GameWorld.entries) {
                for (num in 1..100) {
                    add(generateLevel(world, num))
                }
            }
        }
    }

    fun levelsForWorld(worldId: Int): List<LevelConfig> = allLevels.filter { it.worldId == worldId }

    fun findLevel(levelId: String): LevelConfig = allLevels.firstOrNull { it.levelId == levelId } ?: allLevels.first()

    fun nextLevelAfter(current: LevelConfig): LevelConfig? {
        if (current.levelNumber >= 100) return null
        return allLevels.firstOrNull { it.worldId == current.worldId && it.levelNumber == current.levelNumber + 1 }
    }

    private fun generateLevel(world: GameWorld, num: Int): LevelConfig {
        val chapter = DifficultyChapter.forLevel(num)
        val mult = chapter.difficultyMultiplier
        val seed = (world.id * 997 + num * 131) % 1000
        val weather = when {
            num <= 6 -> WeatherMode.CLEAR
            seed % 11 == 0 -> WeatherMode.STORM
            seed % 5 == 0 -> WeatherMode.RAIN
            seed % 4 == 0 -> WeatherMode.FOG
            else -> WeatherMode.CLEAR
        }
        val timeOfDay = when ((num + world.id) % 4) {
            0 -> TimeOfDay.DAWN
            1 -> TimeOfDay.DAY
            2 -> TimeOfDay.DUSK
            else -> TimeOfDay.NIGHT
        }
        val routeIdx = (num - 1) % 10
        val envVariant = (chapter.index + num) % 4
        val requiredStars = if (num == 1) 0 else ((num - 1) * 1.15f).toInt().coerceAtMost(110)

        return when (world) {
            GameWorld.HIGHWAY -> {
                val mission = when (num % 3) {
                    0 -> MissionType.TIME_TRIAL
                    1 -> MissionType.DISTANCE_RUN
                    else -> MissionType.OVERTAKE_TARGET
                }
                val distance = 900 + num * 38
                val target = when (mission) {
                    MissionType.OVERTAKE_TARGET -> 6 + (num / 5)
                    MissionType.TIME_TRIAL -> distance
                    else -> distance
                }
                val timeLimit = when (mission) {
                    MissionType.TIME_TRIAL -> (38 + num / 3).coerceAtMost(75)
                    else -> (55 + num / 2).coerceAtMost(110)
                }
                val baseScore = (1200 * mult + num * 55).toInt()
                LevelConfig(
                    levelId = "w1_l${num.toString().padStart(3, '0')}",
                    worldId = 1,
                    chapter = chapter,
                    levelNumber = num,
                    enTitle = "${highwayRoutes[routeIdx]} #$num",
                    hiTitle = "${highwayRoutes[routeIdx]} #$num",
                    missionType = mission,
                    enObjective = when (mission) {
                        MissionType.OVERTAKE_TARGET -> "Close-pass $target traffic vehicles"
                        MissionType.TIME_TRIAL -> "Race ${distance}m before time runs out"
                        else -> "Cover ${distance}m on the highway"
                    },
                    hiObjective = when (mission) {
                        MissionType.OVERTAKE_TARGET -> "$target वाहनों को पास से ओवरटेक करें"
                        MissionType.TIME_TRIAL -> "समय से पहले ${distance}मी पूरा करें"
                        else -> "हाईवे पर ${distance}मी की दूरी तय करें"
                    },
                    weather = weather,
                    timeOfDay = timeOfDay,
                    timeLimitSec = timeLimit,
                    targetValue = target,
                    distanceMeters = distance,
                    obstacleDensity = (0.35f + num * 0.0055f).coerceAtMost(0.92f),
                    aiSkill = (0.35f + num * 0.006f).coerceAtMost(0.95f),
                    oneStarScore = baseScore,
                    twoStarScore = (baseScore * 1.45f).toInt(),
                    threeStarScore = (baseScore * 1.95f).toInt(),
                    xpReward = 90 + num * 12,
                    coinReward = 140 + num * 18,
                    requiredStarsInWorld = requiredStars,
                    environmentVariant = envVariant
                )
            }

            GameWorld.STUNT -> {
                val mission = if (num % 2 == 0) MissionType.CLEAN_FLIPS else MissionType.STUNT_SCORE
                val flipsTarget = 2 + (num / 10)
                val targetScore = (900 + num * 95)
                val distance = 750 + num * 30
                val baseScore = (1000 * mult + num * 60).toInt()
                LevelConfig(
                    levelId = "w2_l${num.toString().padStart(3, '0')}",
                    worldId = 2,
                    chapter = chapter,
                    levelNumber = num,
                    enTitle = "${stuntArenas[routeIdx]} #$num",
                    hiTitle = "${stuntArenas[routeIdx]} #$num",
                    missionType = mission,
                    enObjective = if (mission == MissionType.CLEAN_FLIPS) {
                        "Land $flipsTarget clean front or back flips"
                    } else {
                        "Score $targetScore stunt points to clear"
                    },
                    hiObjective = if (mission == MissionType.CLEAN_FLIPS) {
                        "$flipsTarget क्लीन फ्रंट या बैक फ्लिप लैंड करें"
                    } else {
                        "$targetScore स्टंट पॉइंट्स हासिल करें"
                    },
                    weather = weather,
                    timeOfDay = timeOfDay,
                    timeLimitSec = (50 + num / 3).coerceAtMost(95),
                    targetValue = if (mission == MissionType.CLEAN_FLIPS) flipsTarget else targetScore,
                    distanceMeters = distance,
                    obstacleDensity = (0.30f + num * 0.0058f).coerceAtMost(0.90f),
                    aiSkill = (0.30f + num * 0.0062f).coerceAtMost(0.95f),
                    oneStarScore = baseScore,
                    twoStarScore = (baseScore * 1.4f).toInt(),
                    threeStarScore = (baseScore * 1.9f).toInt(),
                    xpReward = 95 + num * 12,
                    coinReward = 150 + num * 19,
                    requiredStarsInWorld = requiredStars,
                    environmentVariant = envVariant
                )
            }

            GameWorld.OFFROAD -> {
                val mission = if (num % 2 == 0) MissionType.FUEL_SAVER else MissionType.HILL_CLIMB
                val distance = 700 + num * 26
                val baseScore = (1100 * mult + num * 50).toInt()
                LevelConfig(
                    levelId = "w3_l${num.toString().padStart(3, '0')}",
                    worldId = 3,
                    chapter = chapter,
                    levelNumber = num,
                    enTitle = "${offroadTrails[routeIdx]} #$num",
                    hiTitle = "${offroadTrails[routeIdx]} #$num",
                    missionType = mission,
                    enObjective = if (mission == MissionType.FUEL_SAVER) {
                        "Reach ${distance}m with fuel remaining"
                    } else {
                        "Climb ${distance}m through mud & hills"
                    },
                    hiObjective = if (mission == MissionType.FUEL_SAVER) {
                        "फ्यूल बचाकर ${distance}मी तक पहुंचें"
                    } else {
                        "कीचड़ और पहाड़ियों में ${distance}मी चढ़ाई करें"
                    },
                    weather = weather,
                    timeOfDay = timeOfDay,
                    timeLimitSec = (65 + num / 2).coerceAtMost(120),
                    targetValue = distance,
                    distanceMeters = distance,
                    obstacleDensity = (0.32f + num * 0.0058f).coerceAtMost(0.93f),
                    aiSkill = (0.32f + num * 0.006f).coerceAtMost(0.94f),
                    oneStarScore = baseScore,
                    twoStarScore = (baseScore * 1.42f).toInt(),
                    threeStarScore = (baseScore * 1.90f).toInt(),
                    xpReward = 100 + num * 13,
                    coinReward = 160 + num * 20,
                    requiredStarsInWorld = requiredStars,
                    environmentVariant = envVariant
                )
            }

            GameWorld.RAILWAY -> {
                val mission = when (num % 3) {
                    0 -> MissionType.TIMETABLE_EXPRESS
                    1 -> MissionType.STATION_STOP
                    else -> MissionType.FREIGHT_HAUL
                }
                val stations = 2 + (num / 20).coerceAtMost(4)
                val distance = 1200 + num * 45
                val baseScore = (1150 * mult + num * 52).toInt()
                LevelConfig(
                    levelId = "w4_l${num.toString().padStart(3, '0')}",
                    worldId = 4,
                    chapter = chapter,
                    levelNumber = num,
                    enTitle = "${railwayCorridors[routeIdx]} #$num",
                    hiTitle = "${railwayCorridors[routeIdx]} #$num",
                    missionType = mission,
                    enObjective = when (mission) {
                        MissionType.TIMETABLE_EXPRESS -> "Stop at $stations stations on time"
                        MissionType.FREIGHT_HAUL -> "Haul freight cleanly across ${distance}m"
                        else -> "Obey signals & stop at $stations stations"
                    },
                    hiObjective = when (mission) {
                        MissionType.TIMETABLE_EXPRESS -> "समय पर $stations स्टेशनों पर रुकें"
                        MissionType.FREIGHT_HAUL -> "${distance}मी तक सुरक्षित मालगाड़ी चलाएं"
                        else -> "सिग्नल का पालन करें और $stations स्टेशनों पर रुकें"
                    },
                    weather = weather,
                    timeOfDay = timeOfDay,
                    timeLimitSec = (65 + num / 2).coerceAtMost(130),
                    targetValue = stations,
                    distanceMeters = distance,
                    obstacleDensity = (0.28f + num * 0.006f).coerceAtMost(0.92f),
                    aiSkill = (0.30f + num * 0.006f).coerceAtMost(0.95f),
                    oneStarScore = baseScore,
                    twoStarScore = (baseScore * 1.45f).toInt(),
                    threeStarScore = (baseScore * 1.95f).toInt(),
                    xpReward = 105 + num * 13,
                    coinReward = 165 + num * 20,
                    requiredStarsInWorld = requiredStars,
                    environmentVariant = envVariant
                )
            }

            GameWorld.ISLAND -> {
                val mission = if (num % 2 == 0) MissionType.TREASURE_HUNT else MissionType.ISLAND_RACE
                val chests = 3 + (num / 14).coerceAtMost(8)
                val distance = 950 + num * 32
                val baseScore = (1250 * mult + num * 58).toInt()
                LevelConfig(
                    levelId = "w5_l${num.toString().padStart(3, '0')}",
                    worldId = 5,
                    chapter = chapter,
                    levelNumber = num,
                    enTitle = "${islandZones[routeIdx]} #$num",
                    hiTitle = "${islandZones[routeIdx]} #$num",
                    missionType = mission,
                    enObjective = if (mission == MissionType.TREASURE_HUNT) {
                        "Collect $chests treasure chests & finish"
                    } else {
                        "Outrace AI buggies to the finish"
                    },
                    hiObjective = if (mission == MissionType.TREASURE_HUNT) {
                        "$chests खज़ाना पेटी इकट्ठा कर फ़िनिश करें"
                    } else {
                        "AI बग्गी को हराकर फ़िनिश लाइन पार करें"
                    },
                    weather = weather,
                    timeOfDay = timeOfDay,
                    timeLimitSec = (55 + num / 2).coerceAtMost(115),
                    targetValue = chests,
                    distanceMeters = distance,
                    obstacleDensity = (0.30f + num * 0.0056f).coerceAtMost(0.90f),
                    aiSkill = (0.38f + num * 0.0058f).coerceAtMost(0.96f),
                    oneStarScore = baseScore,
                    twoStarScore = (baseScore * 1.45f).toInt(),
                    threeStarScore = (baseScore * 1.95f).toInt(),
                    xpReward = 110 + num * 14,
                    coinReward = 175 + num * 21,
                    requiredStarsInWorld = requiredStars,
                    environmentVariant = envVariant
                )
            }
        }
    }
}
