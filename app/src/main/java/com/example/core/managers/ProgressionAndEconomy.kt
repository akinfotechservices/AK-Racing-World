package com.example.core.managers

import com.example.core.model.LevelConfig
import kotlin.math.pow
import kotlin.math.sqrt

object ProgressionManager {

    /**
     * Global XP curve for Player Levels 1–100.
     * Level 1 starts at 0 XP; each level scales smoothly.
     */
    fun xpRequiredForLevel(level: Int): Int {
        val l = level.coerceIn(1, 100)
        if (l == 1) return 0
        return (180 * (l - 1).toDouble().pow(1.42)).toInt()
    }

    fun calculateGlobalLevel(totalXp: Int): Int {
        var lvl = 1
        while (lvl < 100 && totalXp >= xpRequiredForLevel(lvl + 1)) {
            lvl++
        }
        return lvl
    }

    fun xpProgressFraction(totalXp: Int): Float {
        val lvl = calculateGlobalLevel(totalXp)
        if (lvl >= 100) return 1f
        val cur = xpRequiredForLevel(lvl)
        val next = xpRequiredForLevel(lvl + 1)
        return ((totalXp - cur).toFloat() / (next - cur).coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    fun starsForScore(level: LevelConfig, score: Int, completed: Boolean): Int {
        if (!completed) return 0
        return when {
            score >= level.threeStarScore -> 3
            score >= level.twoStarScore -> 2
            score >= level.oneStarScore -> 1
            else -> 1
        }
    }

    fun masteryPercent(completedLevelsInWorld: Int, starsInWorld: Int): Int {
        val pct = (completedLevelsInWorld * 0.4f + (starsInWorld / 3f) * 0.6f)
        return pct.toInt().coerceIn(0, 100)
    }
}

object EconomyManager {
    fun upgradeCost(currentLevel: Int): Int {
        val lvl = currentLevel.coerceIn(1, 10)
        return (220 * lvl * lvl * 0.55f).toInt()
    }

    fun levelRewardCoins(level: LevelConfig, stars: Int, isFirstClear: Boolean, improvedStars: Int): Int {
        if (stars <= 0) return (level.coinReward * 0.15f).toInt()
        return if (isFirstClear) {
            level.coinReward + (stars - 1) * (level.coinReward / 4)
        } else if (improvedStars > 0) {
            improvedStars * (level.coinReward / 3)
        } else {
            (level.coinReward * 0.25f).toInt()
        }
    }

    fun levelRewardXp(level: LevelConfig, stars: Int, isFirstClear: Boolean): Int {
        if (stars <= 0) return (level.xpReward * 0.2f).toInt()
        return if (isFirstClear) {
            level.xpReward + stars * 20
        } else {
            (level.xpReward * 0.35f).toInt()
        }
    }

    fun effectiveStat(base: Float, upgradeLevel: Int): Float {
        return (base + (upgradeLevel - 1) * 0.045f).coerceIn(0.1f, 1.35f)
    }
}
