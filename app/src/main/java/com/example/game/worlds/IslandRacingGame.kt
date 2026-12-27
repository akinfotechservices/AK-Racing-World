package com.example.game.worlds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.example.audio.SoundManager
import com.example.core.managers.EconomyManager
import com.example.core.managers.ProgressionManager
import com.example.core.model.AppLanguage
import com.example.core.model.GameResult
import com.example.core.model.LevelConfig
import com.example.core.model.MissionType
import com.example.game.GameTopHud
import com.example.game.HoldControlButton
import com.example.game.PauseOverlay
import com.example.game.VehicleRuntimeStats
import com.example.game.WeatherOverlay
import com.example.ui.theme.IgnitionSaffron
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.VictoryEmerald
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private data class IslandObject(
    val trackOffset: Float, // -1f..1f
    val yDist: Float,
    val type: Int, // 0=treasure chest, 1=boulder, 2=boost pad
    var hit: Boolean = false
)

@Composable
fun IslandRacingGame(
    level: LevelConfig,
    stats: VehicleRuntimeStats,
    lang: AppLanguage,
    soundManager: SoundManager,
    isFirstClear: Boolean,
    onToggleSound: () -> Unit,
    onExit: () -> Unit,
    onFinish: (GameResult) -> Unit
) {
    var restartSeed by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var gameEnded by remember { mutableStateOf(false) }

    var playerX by remember(restartSeed) { mutableFloatStateOf(0f) } // -1f..1f across beach track
    var distM by remember(restartSeed) { mutableFloatStateOf(0f) }
    var speedMs by remember(restartSeed) { mutableFloatStateOf(30f) }
    var nitro by remember(restartSeed) { mutableFloatStateOf(100f) }
    var chestsCollected by remember(restartSeed) { mutableIntStateOf(0) }
    var score by remember(restartSeed) { mutableIntStateOf(0) }
    var elapsedSec by remember(restartSeed) { mutableFloatStateOf(0f) }
    var hitFlash by remember(restartSeed) { mutableFloatStateOf(0f) }

    // AI buggies progress
    var ai1Dist by remember(restartSeed) { mutableFloatStateOf(18f) }
    var ai2Dist by remember(restartSeed) { mutableFloatStateOf(6f) }

    var steerLeft by remember { mutableStateOf(false) }
    var steerRight by remember { mutableStateOf(false) }
    var boosting by remember { mutableStateOf(false) }

    val objects = remember(restartSeed) {
        mutableStateListOf<IslandObject>().apply {
            var d = 70f
            var i = 0
            while (d < level.distanceMeters) {
                val type = when {
                    i % 3 == 0 -> 0 // treasure chest
                    i % 4 == 1 -> 2 // boost pad
                    else -> 1 // boulder
                }
                add(IslandObject(trackOffset = (Random.nextFloat() * 1.5f) - 0.75f, yDist = d, type = type))
                d += 58f - (level.obstacleDensity * 14f)
                i++
            }
        }
    }

    fun finishRun(completed: Boolean, rank: Int) {
        if (gameEnded) return
        gameEnded = true
        val finalScore = score + chestsCollected * 260 + (if (rank == 1) 450 else if (rank == 2) 200 else 0)
        val stars = ProgressionManager.starsForScore(level, finalScore, completed)
        val coins = EconomyManager.levelRewardCoins(level, stars, isFirstClear, if (isFirstClear) stars else 0)
        val xp = EconomyManager.levelRewardXp(level, stars, isFirstClear)
        if (completed) soundManager.playVictory() else soundManager.playCrash()
        onFinish(
            GameResult(
                levelConfig = level,
                completed = completed,
                score = finalScore,
                stars = stars,
                elapsedMs = (elapsedSec * 1000L).toLong().coerceAtLeast(100L),
                xpEarned = xp,
                coinsEarned = coins,
                bonusStatLabel = if (lang == AppLanguage.HI) "रैंक / खज़ाना" else "Rank / Chests",
                bonusStatValue = "#$rank • $chestsCollected",
                eventId = "w5_${level.levelId}_${UUID.randomUUID().toString().take(8)}"
            )
        )
    }

    LaunchedEffect(restartSeed, paused, gameEnded) {
        if (paused || gameEnded) return@LaunchedEffect
        var lastNanos = 0L
        while (!paused && !gameEnded) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                elapsedSec += dt
                hitFlash = max(0f, hitFlash - dt * 3f)

                val steerDir = (if (steerRight) 1f else 0f) - (if (steerLeft) 1f else 0f)
                playerX = (playerX + steerDir * 1.95f * stats.handlingFactor * dt).coerceIn(-0.88f, 0.88f)

                val baseSpeed = (39f + level.levelNumber * 0.22f) * stats.speedFactor
                val targetSpeed = if (boosting && nitro > 2f) baseSpeed * 1.48f * stats.boostFactor else baseSpeed
                speedMs += (targetSpeed - speedMs) * dt * 3.2f
                distM += speedMs * dt
                score += (speedMs * dt * 1.15f).toInt()

                if (boosting && nitro > 2f) nitro = (nitro - dt * 34f).coerceAtLeast(0f)
                else nitro = (nitro + dt * 12f).coerceAtMost(100f)

                // Advance AI competitors
                val aiBase = (34f + level.aiSkill * 11f)
                ai1Dist += (aiBase + sin(elapsedSec * 1.2f) * 5f) * dt
                ai2Dist += (aiBase * 0.94f + sin(elapsedSec * 1.6f + 1.5f) * 4f) * dt

                // Object collisions
                objects.forEach { obj ->
                    if (!obj.hit && abs(obj.yDist - distM) < 8f && abs(obj.trackOffset - playerX) < 0.26f) {
                        obj.hit = true
                        when (obj.type) {
                            0 -> {
                                chestsCollected++
                                score += 260
                                nitro = (nitro + 18f).coerceAtMost(100f)
                                soundManager.playCoin()
                            }
                            2 -> {
                                speedMs *= 1.35f
                                score += 120
                                soundManager.playBoost()
                            }
                            1 -> {
                                speedMs *= 0.56f
                                hitFlash = 1f
                                soundManager.playCrash()
                            }
                        }
                    }
                }

                if (distM >= level.distanceMeters) {
                    val rank = 1 + (if (ai1Dist > distM) 1 else 0) + (if (ai2Dist > distM) 1 else 0)
                    val won = if (level.missionType == MissionType.TREASURE_HUNT) {
                        chestsCollected >= (level.targetValue / 2).coerceAtLeast(1)
                    } else {
                        rank <= 2
                    }
                    finishRun(won, rank)
                } else if (elapsedSec >= level.timeLimitSec) {
                    val rank = 1 + (if (ai1Dist > distM) 1 else 0) + (if (ai2Dist > distM) 1 else 0)
                    finishRun(false, rank)
                }
            }
        }
    }

    val rank = 1 + (if (ai1Dist > distM) 1 else 0) + (if (ai2Dist > distM) 1 else 0)
    val progressFraction = (distM / level.distanceMeters.coerceAtLeast(1)).coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val playerScreenY = h * 0.72f
            val pxPerMeter = 10f

            // Turquoise ocean backdrop
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0077A8), Color(0xFF00B4D8), Color(0xFF0077A8))))

            // Curved sandy beach rally track
            val trackPath = Path().apply {
                var sy = 0f
                val leftPts = mutableListOf<Offset>()
                val rightPts = mutableListOf<Offset>()
                while (sy <= h + 24f) {
                    val d = distM + (playerScreenY - sy) / pxPerMeter
                    val curve = sin(d * 0.015f) * w * 0.09f
                    val halfW = w * 0.34f
                    leftPts.add(Offset(w * 0.5f + curve - halfW, sy))
                    rightPts.add(Offset(w * 0.5f + curve + halfW, sy))
                    sy += 24f
                }
                moveTo(leftPts.first().x, leftPts.first().y)
                leftPts.forEach { lineTo(it.x, it.y) }
                rightPts.reversed().forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(trackPath, color = Color(0xFFE7C27D))

            // Jungle palm markers along track edge
            val palmSpacing = 45f
            val firstPalm = ((distM - 60f) / palmSpacing).toInt()
            for (i in firstPalm..(firstPalm + 12)) {
                val d = i * palmSpacing
                val sy = playerScreenY - (d - distM) * pxPerMeter
                if (sy in -40f..(h + 40f)) {
                    val curve = sin(d * 0.015f) * w * 0.09f
                    drawCircle(Color(0xFF0E7C47), 22f, Offset(w * 0.5f + curve - w * 0.40f, sy))
                    drawCircle(Color(0xFF149D5A), 14f, Offset(w * 0.5f + curve - w * 0.40f - 4f, sy - 4f))
                    drawCircle(Color(0xFF0E7C47), 22f, Offset(w * 0.5f + curve + w * 0.40f, sy))
                    drawCircle(Color(0xFF149D5A), 14f, Offset(w * 0.5f + curve + w * 0.40f + 4f, sy - 4f))
                }
            }

            fun screenPos(trackOffset: Float, worldDist: Float): Offset {
                val sy = playerScreenY - (worldDist - distM) * pxPerMeter
                val curve = sin(worldDist * 0.015f) * w * 0.09f
                val sx = w * 0.5f + curve + trackOffset * (w * 0.30f)
                return Offset(sx, sy)
            }

            // Draw objects (chests, boost pads, boulders)
            objects.filter { !it.hit }.forEach { obj ->
                val p = screenPos(obj.trackOffset, obj.yDist)
                if (p.y in -40f..(h + 40f)) {
                    when (obj.type) {
                        0 -> { // Treasure chest
                            drawRoundRect(Color(0xFF6D4C20), Offset(p.x - 18f, p.y - 14f), Size(36f, 28f), CornerRadius(6f, 6f))
                            drawRoundRect(TrophyGold, Offset(p.x - 18f, p.y - 14f), Size(36f, 10f), CornerRadius(4f, 4f))
                            drawCircle(Color.White, 4f, Offset(p.x, p.y))
                        }
                        2 -> { // Nitro boost pad
                            drawRoundRect(NitroCyan.copy(alpha = 0.85f), Offset(p.x - 20f, p.y - 18f), Size(40f, 36f), CornerRadius(8f, 8f))
                            drawCircle(Color.White.copy(alpha = 0.9f), 8f, p)
                        }
                        1 -> { // Coconut boulder
                            drawCircle(Color(0xFF4F5560), 19f, p)
                            drawCircle(Color(0xFF7B828E), 11f, Offset(p.x - 4f, p.y - 5f))
                        }
                    }
                }
            }

            // AI buggies
            listOf(Triple(ai1Dist, -0.35f, Color(0xFFFF3B5C)), Triple(ai2Dist, 0.38f, Color(0xFFB366FF))).forEach { (ad, lane, col) ->
                val p = screenPos(lane + sin(elapsedSec + lane) * 0.15f, ad)
                if (p.y in -60f..(h + 60f)) {
                    drawRoundRect(col, Offset(p.x - 20f, p.y - 30f), Size(40f, 60f), CornerRadius(12f, 12f))
                    drawRoundRect(Color(0xFF0E1826), Offset(p.x - 13f, p.y - 14f), Size(26f, 24f), CornerRadius(6f, 6f))
                }
            }

            // Player Buggy
            val pp = screenPos(playerX, distM)
            if (boosting && nitro > 2f) {
                drawOval(NitroCyan.copy(alpha = 0.85f), Offset(pp.x - 14f, pp.y + 22f), Size(28f, 26f))
            }
            // Shadow
            drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(pp.x - 25f, pp.y - 26f), Size(50f, 64f), CornerRadius(14f, 14f))
            // Wheels
            drawRoundRect(Color(0xFF10141E), Offset(pp.x - 28f, pp.y - 26f), Size(10f, 18f), CornerRadius(4f, 4f))
            drawRoundRect(Color(0xFF10141E), Offset(pp.x + 18f, pp.y - 26f), Size(10f, 18f), CornerRadius(4f, 4f))
            drawRoundRect(Color(0xFF10141E), Offset(pp.x - 28f, pp.y + 8f), Size(10f, 18f), CornerRadius(4f, 4f))
            drawRoundRect(Color(0xFF10141E), Offset(pp.x + 18f, pp.y + 8f), Size(10f, 18f), CornerRadius(4f, 4f))
            // Chassis
            drawRoundRect(stats.bodyColor, Offset(pp.x - 20f, pp.y - 32f), Size(40f, 64f), CornerRadius(12f, 12f))
            drawRect(stats.stripeColor, Offset(pp.x - 4f, pp.y - 30f), Size(8f, 60f))
            // Open roll-cage cockpit
            drawRoundRect(Color(0xFF111C2D), Offset(pp.x - 13f, pp.y - 12f), Size(26f, 22f), CornerRadius(6f, 6f))

            if (hitFlash > 0f) drawRect(RedlineCrimson.copy(alpha = hitFlash * 0.32f))
        }

        WeatherOverlay(weather = level.weather, animTick = elapsedSec)

        GameTopHud(
            level = level,
            lang = lang,
            score = score,
            progressFraction = progressFraction,
            timeLeftSec = (level.timeLimitSec - elapsedSec).toInt().coerceAtLeast(0),
            primaryMetricLabel = if (lang == AppLanguage.HI) "रैंक" else "RANK",
            primaryMetricValue = "#$rank/3",
            secondaryMetricLabel = if (lang == AppLanguage.HI) "खज़ाना" else "GOLD",
            secondaryMetricValue = "$chestsCollected",
            secondaryMetricColor = TrophyGold,
            soundEnabled = soundManager.soundEnabled,
            onToggleSound = onToggleSound,
            onPause = { paused = true }
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "बाएं" else "LEFT",
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                accent = TrophyGold,
                isActive = steerLeft,
                modifier = Modifier.weight(1f)
            ) { steerLeft = it }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "नाइट्रो" else "NITRO ${nitro.toInt()}%",
                icon = Icons.Rounded.Bolt,
                accent = NitroCyan,
                isActive = boosting,
                modifier = Modifier.weight(1.1f)
            ) {
                boosting = it
                if (it && nitro > 10f) soundManager.playBoost()
            }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "दाएं" else "RIGHT",
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                accent = TrophyGold,
                isActive = steerRight,
                modifier = Modifier.weight(1f)
            ) { steerRight = it }
        }

        if (paused) {
            PauseOverlay(level, lang, { paused = false }, { paused = false; restartSeed++ }, onExit)
        }
    }
}
