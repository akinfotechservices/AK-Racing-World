package com.example

import com.example.core.catalog.LevelGenerator
import com.example.core.catalog.WorldCatalog
import com.example.core.managers.EconomyManager
import com.example.core.managers.ProgressionManager
import com.example.core.model.DifficultyChapter
import com.example.core.model.GameWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionAndLevelTest {

    @Test
    fun generates500UniqueLevelsAcross5WorldsAnd10Chapters() {
        val all = LevelGenerator.allLevels
        assertEquals(500, all.size)
        assertEquals(500, all.map { it.levelId }.toSet().size)

        for (world in GameWorld.entries) {
            val worldLevels = LevelGenerator.levelsForWorld(world.id)
            assertEquals("World ${world.id} must have 100 levels", 100, worldLevels.size)
            val chaptersPresent = worldLevels.map { it.chapter }.toSet()
            assertEquals(10, chaptersPresent.size)
            assertEquals(DifficultyChapter.BEGINNER, worldLevels.first().chapter)
            assertEquals(DifficultyChapter.ULTIMATE, worldLevels.last().chapter)
        }
    }

    @Test
    fun progressionCurveCoversLevels1To100() {
        assertEquals(1, ProgressionManager.calculateGlobalLevel(0))
        assertTrue(ProgressionManager.calculateGlobalLevel(1000) > 1)
        assertEquals(100, ProgressionManager.calculateGlobalLevel(10_000_000))
    }

    @Test
    fun rewardsAndStarsScaleCorrectly() {
        val level = LevelGenerator.findLevel("w1_l001")
        assertEquals(0, ProgressionManager.starsForScore(level, 5000, completed = false))
        assertEquals(3, ProgressionManager.starsForScore(level, level.threeStarScore + 50, completed = true))
        assertEquals(2, ProgressionManager.starsForScore(level, level.twoStarScore + 10, completed = true))
        assertEquals(1, ProgressionManager.starsForScore(level, 100, completed = true))

        val firstCoins = EconomyManager.levelRewardCoins(level, 3, isFirstClear = true, improvedStars = 3)
        val replayCoins = EconomyManager.levelRewardCoins(level, 3, isFirstClear = false, improvedStars = 0)
        assertTrue(firstCoins > replayCoins)
    }

    @Test
    fun catalogHas5WorldsAnd15Vehicles() {
        assertEquals(5, GameWorld.entries.size)
        assertEquals(15, WorldCatalog.vehicles.size)
        assertEquals(12, WorldCatalog.achievements.size)
        assertTrue(EconomyManager.upgradeCost(5) > EconomyManager.upgradeCost(1))
    }
}
