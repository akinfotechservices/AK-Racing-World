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
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.audio.SoundManager
import com.example.core.managers.EconomyManager
import com.example.core.managers.ProgressionManager
import com.example.core.model.AppLanguage
import com.example.core.model.GameResult
import com.example.core.model.GameWorld
import com.example.core.model.LevelConfig
import com.example.core.model.MissionType
import com.example.game.GameTopHud
import com.example.game.HoldControlButton
import com.example.game.PauseOverlay
import com.example.game.VehicleRuntimeStats
import com.example.game.WeatherOverlay
import com.example.game.skyColorsFor
import com.example.ui.theme.IgnitionSaffron
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.VictoryEmerald
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

@Composable
fun BikeStuntGame(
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

    var worldX by remember(restartSeed) { mutableFloatStateOf(0f) }
    var speedX by remember(restartSeed) { mutableFloatStateOf(160f) }
    var bikeY by remember(restartSeed) { mutableFloatStateOf(0f) } // altitude above ground
    var velY by remember(restartSeed) { mutableFloatStateOf(0f) }
    var angleDeg by remember(restartSeed) { mutableFloatStateOf(0f) }
    var airSpinAccum by remember(restartSeed) { mutableFloatStateOf(0f) }
    var flipsCount by remember(restartSeed) { mutableIntStateOf(0) }
    var score by remember(restartSeed) { mutableIntStateOf(0) }
    var crashes by remember(restartSeed) { mutableIntStateOf(0) }
    var elapsedSec by remember(restartSeed) { mutableFloatStateOf(0f) }
    var hitFlash by remember(restartSeed) { mutableFloatStateOf(0f) }
    var airborne by remember(restartSeed) { mutableStateOf(false) }

    var gas by remember { mutableStateOf(false) }
    var leanBack by remember { mutableStateOf(false) }
    var leanFwd by remember { mutableStateOf(false) }
    var jumpPressed by remember { mutableStateOf(false) }

    fun finishRun(completed: Boolean) {
        if (gameEnded) return
        gameEnded = true
        val finalScore = score + flipsCount * 220 + ((3 - crashes).coerceAtLeast(0) * 150)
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
                bonusStatLabel = if (lang == AppLanguage.HI) "फ्लिप्स" else "Clean Flips",
                bonusStatValue = "$flipsCount",
                eventId = "w2_${level.levelId}_${UUID.randomUUID().toString().take(8)}"
            )
        )
    }

    // Track ramp height function at world coordinate
    fun rampHeightAt(x: Float): Float {
        val spacing = 520f - (level.obstacleDensity * 110f)
        val mod = ((x % spacing) + spacing) % spacing
        return if (mod in 280f..400f) {
            val t = (mod - 280f) / 120f
            t * t * (95f + level.environmentVariant * 14f)
        } else 0f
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

                val maxSpd = 380f * stats.speedFactor
                val targetSpd = if (gas) maxSpd else 210f * stats.speedFactor
                speedX += (targetSpd - speedX) * dt * 2.5f
                val prevX = worldX
                worldX += speedX * dt

                val prevGround = rampHeightAt(prevX)
                val curGround = rampHeightAt(worldX)

                // Launch cleanly off end of ramp
                if (!airborne && prevGround > 60f && curGround < prevGround - 20f) {
                    airborne = true
                    velY = (360f + speedX * 0.62f) * stats.boostFactor
                    airSpinAccum = 0f
                    soundManager.playBoost()
                }

                // Manual jump when grounded
                if (!airborne && jumpPressed) {
                    airborne = true
                    velY = 390f * stats.boostFactor
                    airSpinAccum = 0f
                    jumpPressed = false
                    soundManager.playBoost()
                }

                if (airborne) {
                    velY -= 760f * dt // gravity
                    bikeY += velY * dt
                    val spinRate = 305f * stats.handlingFactor
                    when {
                        leanBack -> {
                            angleDeg -= spinRate * dt
                            airSpinAccum -= spinRate * dt
                        }
                        leanFwd -> {
                            angleDeg += spinRate * dt
                            airSpinAccum += spinRate * dt
                        }
                    }

                    // Landing detection
                    if (bikeY <= curGround) {
                        bikeY = curGround
                        val normalized = ((angleDeg % 360f) + 360f) % 360f
                        val isUpright = normalized < 65f || normalized > 295f
                        val completedFlips = (abs(airSpinAccum) / 290f).toInt()
                        if (isUpright) {
                            if (completedFlips > 0) {
                                flipsCount += completedFlips
                                score += completedFlips * 420
                                soundManager.playFlip()
                            } else {
                                score += 60
                            }
                        } else {
                            crashes++
                            hitFlash = 1f
                            speedX *= 0.55f
                            soundManager.playCrash()
                        }
                        angleDeg = 0f
                        velY = 0f
                        airborne = false
                        airSpinAccum = 0f
                    }
                } else {
                    bikeY = curGround
                    val slope = if (curGround > prevGround) -24f else 0f
                    angleDeg += (slope - angleDeg) * dt * 8f
                    score += (speedX * dt * 0.14f).toInt()
                }

                // Win / fail checks
                val completed = when (level.missionType) {
                    MissionType.CLEAN_FLIPS -> flipsCount >= level.targetValue
                    else -> score >= level.targetValue
                }
                if (completed) {
                    finishRun(true)
                } else if (crashes >= 3 || elapsedSec >= level.timeLimitSec) {
                    finishRun(false)
                }
            }
        }
    }

    val progressFraction = when (level.missionType) {
        MissionType.CLEAN_FLIPS -> flipsCount.toFloat() / level.targetValue.coerceAtLeast(1)
        else -> score.toFloat() / level.targetValue.coerceAtLeast(1)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseGroundY = h * 0.72f

            // Stadium sky
            drawRect(Brush.verticalGradient(skyColorsFor(level.timeOfDay, GameWorld.STUNT.accent)))

            // Stadium floodlights
            for (i in 0..3) {
                val fx = ((i * w * 0.36f - worldX * 0.15f) % (w + 180f) + w + 180f) % (w + 180f) - 90f
                drawLine(Color(0xFF28344B), Offset(fx, baseGroundY), Offset(fx, h * 0.24f), strokeWidth = 8f)
                drawCircle(NitroCyan.copy(alpha = 0.22f), radius = 64f, center = Offset(fx, h * 0.24f))
                drawCircle(Color.White.copy(alpha = 0.9f), radius = 14f, center = Offset(fx, h * 0.24f))
            }

            // Ground deck
            drawRect(
                Color(0xFF141B29),
                topLeft = Offset(0f, baseGroundY),
                size = Size(w, h - baseGroundY)
            )
            // Track surface stripe
            drawLine(NitroCyan.copy(alpha = 0.75f), Offset(0f, baseGroundY), Offset(w, baseGroundY), strokeWidth = 5f)

            // Draw scrolling stunt ramps
            val bikeScreenX = w * 0.28f
            val rampPath = Path()
            rampPath.moveTo(0f, baseGroundY + 120f)
            var sx = 0f
            while (sx <= w + 20f) {
                val wx = worldX + (sx - bikeScreenX)
                val ry = baseGroundY - rampHeightAt(wx)
                rampPath.lineTo(sx, ry)
                sx += 16f
            }
            rampPath.lineTo(w, baseGroundY + 120f)
            rampPath.close()
            drawPath(rampPath, color = Color(0xFF222C40))
            drawPath(rampPath, color = IgnitionSaffron, style = Stroke(width = 6f, cap = StrokeCap.Round))

            // Draw motorcycle
            val by = baseGroundY - bikeY - 26f
            rotate(degrees = angleDeg, pivot = Offset(bikeScreenX, by)) {
                // Wheels
                drawCircle(Color(0xFF0A0D14), 19f, Offset(bikeScreenX - 28f, by + 16f))
                drawCircle(NitroCyan, 11f, Offset(bikeScreenX - 28f, by + 16f), style = Stroke(3f))
                drawCircle(Color(0xFF0A0D14), 19f, Offset(bikeScreenX + 28f, by + 16f))
                drawCircle(IgnitionSaffron, 11f, Offset(bikeScreenX + 28f, by + 16f), style = Stroke(3f))
                // Exhaust flame
                if (gas || airborne) {
                    drawOval(
                        color = IgnitionSaffron.copy(alpha = 0.85f),
                        topLeft = Offset(bikeScreenX - 66f, by - 4f),
                        size = Size(28f, 12f)
                    )
                }
                // Chassis
                drawLine(stats.bodyColor, Offset(bikeScreenX - 28f, by + 12f), Offset(bikeScreenX + 22f, by - 12f), strokeWidth = 10f, cap = StrokeCap.Round)
                drawLine(stats.stripeColor, Offset(bikeScreenX - 18f, by - 2f), Offset(bikeScreenX + 26f, by - 6f), strokeWidth = 8f, cap = StrokeCap.Round)
                // Rider helmet & torso
                drawLine(Color.White, Offset(bikeScreenX - 8f, by - 4f), Offset(bikeScreenX + 6f, by - 28f), strokeWidth = 9f, cap = StrokeCap.Round)
                drawCircle(TrophyGold, 11f, Offset(bikeScreenX + 10f, by - 36f))
            }

            if (hitFlash > 0f) {
                drawRect(RedlineCrimson.copy(alpha = hitFlash * 0.35f))
            }
        }

        WeatherOverlay(weather = level.weather, animTick = elapsedSec)

        GameTopHud(
            level = level,
            lang = lang,
            score = score,
            progressFraction = progressFraction,
            timeLeftSec = (level.timeLimitSec - elapsedSec).toInt().coerceAtLeast(0),
            primaryMetricLabel = if (lang == AppLanguage.HI) "फ्लिप" else "FLIPS",
            primaryMetricValue = "$flipsCount",
            secondaryMetricLabel = if (lang == AppLanguage.HI) "क्रैश" else "LIVES",
            secondaryMetricValue = "${(3 - crashes).coerceAtLeast(0)}/3",
            secondaryMetricColor = if (crashes >= 2) RedlineCrimson else VictoryEmerald,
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "बैक फ्लिप" else "BACKFLIP",
                icon = Icons.Rounded.RotateLeft,
                accent = NitroCyan,
                isActive = leanBack,
                modifier = Modifier.weight(1f)
            ) { leanBack = it }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "फ्रंट फ्लिप" else "FRONTFLIP",
                icon = Icons.Rounded.RotateRight,
                accent = TrophyGold,
                isActive = leanFwd,
                modifier = Modifier.weight(1f)
            ) { leanFwd = it }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "जंप" else "JUMP",
                icon = Icons.Rounded.ArrowUpward,
                accent = VictoryEmerald,
                isActive = jumpPressed,
                modifier = Modifier.weight(0.9f)
            ) { if (it) jumpPressed = true }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "रेस" else "GAS",
                icon = Icons.Rounded.Speed,
                accent = IgnitionSaffron,
                isActive = gas,
                modifier = Modifier.weight(1f)
            ) { gas = it }
        }

        if (paused) {
            PauseOverlay(level, lang, { paused = false }, { paused = false; restartSeed++ }, onExit)
        }
    }
}
