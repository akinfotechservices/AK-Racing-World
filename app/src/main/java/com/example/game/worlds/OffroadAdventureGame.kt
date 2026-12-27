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
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Speed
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sin

private data class TrailPickup(val xMeters: Float, val isFuel: Boolean, var collected: Boolean = false)

@Composable
fun OffroadAdventureGame(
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

    var distM by remember(restartSeed) { mutableFloatStateOf(0f) }
    var speedMs by remember(restartSeed) { mutableFloatStateOf(0f) }
    var fuel by remember(restartSeed) { mutableFloatStateOf(100f) }
    var hp by remember(restartSeed) { mutableFloatStateOf(100f) }
    var score by remember(restartSeed) { mutableIntStateOf(0) }
    var elapsedSec by remember(restartSeed) { mutableFloatStateOf(0f) }
    var lowGear by remember(restartSeed) { mutableStateOf(false) }
    var suspensionBounce by remember(restartSeed) { mutableFloatStateOf(0f) }
    var hitFlash by remember(restartSeed) { mutableFloatStateOf(0f) }

    var gas by remember { mutableStateOf(false) }
    var brake by remember { mutableStateOf(false) }

    val pickups = remember(restartSeed) {
        mutableStateListOf<TrailPickup>().apply {
            var px = 110f
            var i = 0
            while (px < level.distanceMeters) {
                add(TrailPickup(px, isFuel = i % 3 != 2))
                px += 115f + (i % 3) * 28f
                i++
            }
        }
    }

    fun terrainElevation(xM: Float): Float {
        val steep = 1f + level.obstacleDensity * 0.7f
        return (sin(xM * 0.042f) * 34f + sin(xM * 0.115f + 1.2f) * 18f) * steep
    }

    fun isMudZone(xM: Float): Boolean {
        val mod = ((xM % 140f) + 140f) % 140f
        return mod in 58f..92f
    }

    fun finishRun(completed: Boolean) {
        if (gameEnded) return
        gameEnded = true
        val finalScore = score + fuel.toInt() * 12 + hp.toInt() * 8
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
                bonusStatLabel = if (lang == AppLanguage.HI) "बचा फ्यूल" else "Fuel Left",
                bonusStatValue = "${fuel.toInt()}%",
                eventId = "w3_${level.levelId}_${UUID.randomUUID().toString().take(8)}"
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

                val h0 = terrainElevation(distM)
                val h1 = terrainElevation(distM + 2f)
                val slope = (h1 - h0) / 2f // positive = downhill in screen Y
                val inMud = isMudZone(distM)

                val traction = if (lowGear) 1.0f else if (inMud) 0.36f else 0.9f
                val maxSpd = (if (lowGear) 21f else 36f) * stats.speedFactor * (if (inMud && !lowGear) 0.45f else 1f)
                val throttleForce = when {
                    brake -> -32f * stats.brakeFactor
                    gas -> 28f * traction * stats.boostFactor
                    else -> -6f
                }
                val gravityForce = slope * 0.85f
                speedMs = (speedMs + (throttleForce + gravityForce) * dt).coerceIn(-6f, maxSpd)
                distM = (distM + speedMs * dt).coerceAtLeast(0f)

                suspensionBounce = sin(distM * 1.4f) * (if (inMud) 5f else 2.6f) * (abs(speedMs) / 20f).coerceIn(0f, 1.5f)

                // Fuel drain (4x4 LOW gear uses slightly less in mud!)
                val fuelDrain = when {
                    gas && inMud && !lowGear -> 6.8f
                    gas && lowGear -> 3.6f
                    gas -> 4.3f
                    else -> 0.8f
                } * (1f + level.obstacleDensity * 0.25f)
                fuel = (fuel - fuelDrain * dt).coerceAtLeast(0f)

                // Mild damage if speeding too fast over mud
                if (inMud && speedMs > 24f && !lowGear) {
                    hp = (hp - 7f * dt).coerceAtLeast(0f)
                }

                // Collect fuel & repair wrenches
                pickups.forEach { p ->
                    if (!p.collected && abs(p.xMeters - distM) < 5.5f) {
                        p.collected = true
                        if (p.isFuel) {
                            fuel = (fuel + 32f).coerceAtMost(100f)
                            score += 120
                            soundManager.playCoin()
                        } else {
                            hp = (hp + 25f).coerceAtMost(100f)
                            score += 150
                            soundManager.playBoost()
                        }
                    }
                }

                if (speedMs > 1f) score += (speedMs * dt * 1.8f).toInt()

                if (distM >= level.distanceMeters) {
                    finishRun(true)
                } else if (fuel <= 0f || hp <= 0f || elapsedSec >= level.timeLimitSec) {
                    finishRun(false)
                }
            }
        }
    }

    val progressFraction = (distM / level.distanceMeters.coerceAtLeast(1)).coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseGroundY = h * 0.68f
            val pxPerMeter = 16f
            val suvScreenX = w * 0.27f

            // Sky
            drawRect(Brush.verticalGradient(skyColorsFor(level.timeOfDay, GameWorld.OFFROAD.accent)))

            // Distant Himalayan peaks
            val peakPath = Path().apply {
                moveTo(0f, h)
                var x = 0f
                while (x <= w + 60f) {
                    val wx = distM * 2f + x
                    val py = h * 0.48f - abs(sin(wx * 0.006f)) * 130f - abs(sin(wx * 0.014f)) * 55f
                    lineTo(x, py)
                    x += 36f
                }
                lineTo(w, h)
                close()
            }
            drawPath(peakPath, Color(0xFF1F2F3D))

            // Terrain curve + mud pits
            val terrainPath = Path().apply {
                moveTo(0f, h)
                var sx = 0f
                while (sx <= w + 20f) {
                    val xm = distM + (sx - suvScreenX) / pxPerMeter
                    val gy = baseGroundY + terrainElevation(xm)
                    lineTo(sx, gy)
                    sx += 12f
                }
                lineTo(w, h)
                close()
            }
            drawPath(terrainPath, Brush.verticalGradient(listOf(Color(0xFF2B4B29), Color(0xFF1A2218)), baseGroundY - 60f, h))

            // Highlight mud pits along terrain top
            var sx = 0f
            while (sx <= w) {
                val xm = distM + (sx - suvScreenX) / pxPerMeter
                val gy = baseGroundY + terrainElevation(xm)
                val mud = isMudZone(xm)
                drawRect(
                    color = if (mud) Color(0xFF5D3A1A) else VictoryEmerald.copy(alpha = 0.7f),
                    topLeft = Offset(sx, gy - 4f),
                    size = Size(14f, 10f)
                )
                sx += 12f
            }

            // Pickups
            pickups.filter { !it.collected }.forEach { p ->
                val px = suvScreenX + (p.xMeters - distM) * pxPerMeter
                if (px in -40f..(w + 40f)) {
                    val py = baseGroundY + terrainElevation(p.xMeters) - 24f
                    drawRoundRect(
                        color = if (p.isFuel) RedlineCrimson else NitroCyan,
                        topLeft = Offset(px - 14f, py - 18f),
                        size = Size(28f, 32f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawCircle(Color.White, radius = 5f, center = Offset(px, py - 2f))
                }
            }

            // SUV body angled with terrain slope
            val e0 = terrainElevation(distM - 1.5f)
            val e1 = terrainElevation(distM + 1.5f)
            val angleDeg = Math.toDegrees(atan2((e1 - e0).toDouble(), (3f * pxPerMeter).toDouble())).toFloat()
            val suvY = baseGroundY + terrainElevation(distM) - 24f + suspensionBounce

            rotate(angleDeg, pivot = Offset(suvScreenX, suvY)) {
                // Big knobby 4x4 tires
                drawCircle(Color(0xFF0A0D12), 20f, Offset(suvScreenX - 30f, suvY + 14f))
                drawCircle(Color(0xFF455A64), 10f, Offset(suvScreenX - 30f, suvY + 14f), style = Stroke(3f))
                drawCircle(Color(0xFF0A0D12), 20f, Offset(suvScreenX + 30f, suvY + 14f))
                drawCircle(Color(0xFF455A64), 10f, Offset(suvScreenX + 30f, suvY + 14f), style = Stroke(3f))
                // Body
                drawRoundRect(
                    stats.bodyColor,
                    topLeft = Offset(suvScreenX - 44f, suvY - 18f),
                    size = Size(88f, 28f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                // Roof cabin
                drawRoundRect(
                    stats.stripeColor.copy(alpha = 0.9f),
                    topLeft = Offset(suvScreenX - 30f, suvY - 38f),
                    size = Size(50f, 22f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                // Headlight beam
                drawCircle(TrophyGold, 6f, Offset(suvScreenX + 42f, suvY - 6f))
            }

            if (hitFlash > 0f) drawRect(RedlineCrimson.copy(alpha = hitFlash * 0.3f))
        }

        WeatherOverlay(weather = level.weather, animTick = elapsedSec)

        GameTopHud(
            level = level,
            lang = lang,
            score = score,
            progressFraction = progressFraction,
            timeLeftSec = (level.timeLimitSec - elapsedSec).toInt().coerceAtLeast(0),
            primaryMetricLabel = if (lang == AppLanguage.HI) "फ्यूल" else "FUEL",
            primaryMetricValue = "${fuel.toInt()}%",
            secondaryMetricLabel = if (lang == AppLanguage.HI) "हेल्थ" else "HP",
            secondaryMetricValue = "${hp.toInt()}%",
            secondaryMetricColor = if (hp < 35f || fuel < 25f) RedlineCrimson else VictoryEmerald,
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
                label = if (lang == AppLanguage.HI) "ब्रेक" else "BRAKE",
                icon = Icons.Rounded.PanTool,
                accent = RedlineCrimson,
                isActive = brake,
                modifier = Modifier.weight(1f)
            ) { brake = it }
            HoldControlButton(
                label = if (lowGear) "4x4 LOW ON" else "4x4 LOW",
                icon = Icons.Rounded.AllInclusive,
                accent = NitroCyan,
                isActive = lowGear,
                modifier = Modifier.weight(1.1f)
            ) { pressed ->
                if (pressed) {
                    lowGear = !lowGear
                    soundManager.playTap()
                }
            }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "रेस" else "DRIVE",
                icon = Icons.Rounded.Speed,
                accent = VictoryEmerald,
                isActive = gas,
                modifier = Modifier.weight(1.2f)
            ) { gas = it }
        }

        if (paused) {
            PauseOverlay(level, lang, { paused = false }, { paused = false; restartSeed++ }, onExit)
        }
    }
}
