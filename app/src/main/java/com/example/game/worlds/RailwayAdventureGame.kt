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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dangerous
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
import kotlin.math.max
import kotlin.math.sin

private enum class SignalState { GREEN, AMBER, RED }
private data class RailStation(val xMeters: Float, var stopped: Boolean = false)
private data class RailSignal(val xMeters: Float, var state: SignalState, var timer: Float, var violated: Boolean = false)

@Composable
fun RailwayAdventureGame(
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
    var speedKmh by remember(restartSeed) { mutableFloatStateOf(30f) }
    var score by remember(restartSeed) { mutableIntStateOf(0) }
    var stopsCompleted by remember(restartSeed) { mutableIntStateOf(0) }
    var violations by remember(restartSeed) { mutableIntStateOf(0) }
    var elapsedSec by remember(restartSeed) { mutableFloatStateOf(0f) }
    var hitFlash by remember(restartSeed) { mutableFloatStateOf(0f) }

    var throttle by remember { mutableStateOf(false) }
    var brake by remember { mutableStateOf(false) }
    var emergencyBrake by remember { mutableStateOf(false) }

    val totalStations = level.targetValue.coerceIn(2, 6)
    val stations = remember(restartSeed) {
        mutableStateListOf<RailStation>().apply {
            val step = level.distanceMeters.toFloat() / totalStations
            for (i in 1..totalStations) {
                add(RailStation(xMeters = step * i - 40f))
            }
        }
    }
    val signals = remember(restartSeed) {
        mutableStateListOf<RailSignal>().apply {
            var sx = 240f
            var i = 0
            while (sx < level.distanceMeters - 80f) {
                add(
                    RailSignal(
                        xMeters = sx,
                        state = if (i % 2 == 0) SignalState.GREEN else SignalState.AMBER,
                        timer = 4.5f + (i % 3) * 2.1f
                    )
                )
                sx += 290f - (level.obstacleDensity * 55f)
                i++
            }
        }
    }

    fun finishRun(completed: Boolean) {
        if (gameEnded) return
        gameEnded = true
        val finalScore = (score + stopsCompleted * 450 - violations * 180).coerceAtLeast(0)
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
                bonusStatLabel = if (lang == AppLanguage.HI) "स्टेशन स्टॉप" else "Stops",
                bonusStatValue = "$stopsCompleted/$totalStations",
                eventId = "w4_${level.levelId}_${UUID.randomUUID().toString().take(8)}"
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

                val weightPenalty = 1f + level.obstacleDensity * 0.45f
                val maxSpeed = 135f * stats.speedFactor
                val accel = when {
                    emergencyBrake -> -72f * stats.brakeFactor / weightPenalty
                    brake -> -38f * stats.brakeFactor / weightPenalty
                    throttle -> 34f * stats.boostFactor / weightPenalty
                    else -> -4.5f
                }
                speedKmh = (speedKmh + accel * dt).coerceIn(0f, maxSpeed)
                distM += (speedKmh / 2.2f) * dt
                if (speedKmh > 5f) score += (speedKmh * dt * 0.65f).toInt()

                // Cycle signals
                signals.forEach { sig ->
                    sig.timer -= dt
                    if (sig.timer <= 0f) {
                        sig.state = when (sig.state) {
                            SignalState.GREEN -> SignalState.AMBER
                            SignalState.AMBER -> SignalState.RED
                            SignalState.RED -> SignalState.GREEN
                        }
                        sig.timer = when (sig.state) {
                            SignalState.GREEN -> 5.8f
                            SignalState.AMBER -> 2.8f
                            SignalState.RED -> 3.6f - (level.obstacleDensity * 0.6f)
                        }.coerceAtLeast(2.2f)
                    }
                    // Check red signal violation
                    if (!sig.violated && sig.state == SignalState.RED && abs(sig.xMeters - distM) < 8f && speedKmh > 14f) {
                        sig.violated = true
                        violations++
                        hitFlash = 1f
                        soundManager.playCrash()
                    }
                }

                // Check station boarding stops
                stations.forEach { st ->
                    if (!st.stopped && abs(st.xMeters - distM) < 38f && speedKmh < 8f) {
                        st.stopped = true
                        stopsCompleted++
                        score += 520
                        soundManager.playStationStop()
                    }
                }

                if (stopsCompleted >= totalStations || distM >= level.distanceMeters) {
                    finishRun(stopsCompleted >= (totalStations - 1).coerceAtLeast(1))
                } else if (violations >= 3 || elapsedSec >= level.timeLimitSec) {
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
            val trackY = h * 0.68f
            val pxPerMeter = 6.5f
            val locoScreenX = w * 0.34f

            // Sky
            drawRect(Brush.verticalGradient(skyColorsFor(level.timeOfDay, GameWorld.RAILWAY.accent)))

            // Western Ghats emerald hills
            val hillPath = Path().apply {
                moveTo(0f, h)
                var x = 0f
                while (x <= w + 40f) {
                    val wx = distM * 1.4f + x
                    val py = h * 0.48f - abs(sin(wx * 0.005f)) * 90f - abs(sin(wx * 0.011f)) * 38f
                    lineTo(x, py)
                    x += 28f
                }
                lineTo(w, h)
                close()
            }
            drawPath(hillPath, Color(0xFF1A4331))

            // Viaduct arches & valley floor
            drawRect(Color(0xFF10241C), topLeft = Offset(0f, trackY + 18f), size = Size(w, h - trackY))
            val archSpacing = 140f
            val archOffset = (distM * pxPerMeter) % archSpacing
            var ax = -archOffset
            while (ax <= w + archSpacing) {
                drawRect(Color(0xFF3E4B5B), Offset(ax, trackY + 12f), Size(28f, h - trackY))
                ax += archSpacing
            }

            // Overhead catenary wire & poles
            drawLine(Color(0xFF8EA2BF).copy(alpha = 0.55f), Offset(0f, trackY - 82f), Offset(w, trackY - 82f), strokeWidth = 2f)
            val poleSpacing = 220f
            val poleOffset = (distM * pxPerMeter) % poleSpacing
            var px = -poleOffset
            while (px <= w + poleSpacing) {
                drawLine(Color(0xFF4F627A), Offset(px, trackY + 8f), Offset(px, trackY - 90f), strokeWidth = 4f)
                px += poleSpacing
            }

            // Steel track bed
            drawRect(Color(0xFF344154), Offset(0f, trackY + 6f), Size(w, 16f))
            drawLine(Color(0xFFC5D5E8), Offset(0f, trackY + 6f), Offset(w, trackY + 6f), strokeWidth = 5f)

            // Draw Station Platforms
            stations.forEach { st ->
                val sx = locoScreenX + (st.xMeters - distM) * pxPerMeter
                if (sx in -280f..(w + 280f)) {
                    val zoneColor = if (st.stopped) VictoryEmerald else TrophyGold
                    drawRoundRect(
                        zoneColor.copy(alpha = 0.25f),
                        topLeft = Offset(sx - 130f, trackY - 120f),
                        size = Size(260f, 126f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    drawRect(zoneColor, topLeft = Offset(sx - 130f, trackY - 12f), size = Size(260f, 18f))
                    // Canopy roof
                    drawRect(Color(0xFF1F2C44), topLeft = Offset(sx - 115f, trackY - 96f), size = Size(230f, 14f))
                    drawRect(zoneColor, topLeft = Offset(sx - 115f, trackY - 96f), size = Size(230f, 4f))
                }
            }

            // Draw Signal Masts
            signals.forEach { sig ->
                val sx = locoScreenX + (sig.xMeters - distM) * pxPerMeter
                if (sx in -60f..(w + 60f)) {
                    drawLine(Color(0xFF8FA3BA), Offset(sx, trackY + 6f), Offset(sx, trackY - 135f), strokeWidth = 6f)
                    drawRoundRect(
                        Color(0xFF0B111C),
                        topLeft = Offset(sx - 16f, trackY - 150f),
                        size = Size(32f, 64f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    val redOn = sig.state == SignalState.RED
                    val amberOn = sig.state == SignalState.AMBER
                    val greenOn = sig.state == SignalState.GREEN
                    drawCircle(if (redOn) RedlineCrimson else Color(0xFF3A161D), 8f, Offset(sx, trackY - 136f))
                    drawCircle(if (amberOn) TrophyGold else Color(0xFF3B3210), 8f, Offset(sx, trackY - 118f))
                    drawCircle(if (greenOn) VictoryEmerald else Color(0xFF0B3524), 8f, Offset(sx, trackY - 100f))
                }
            }

            // Draw trailing passenger/freight coaches
            for (c in 1..2) {
                val cx = locoScreenX - c * 108f - 18f
                drawRoundRect(
                    stats.bodyColor.copy(alpha = 0.92f),
                    topLeft = Offset(cx - 48f, trackY - 50f),
                    size = Size(96f, 46f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawRect(stats.stripeColor, Offset(cx - 48f, trackY - 26f), Size(96f, 8f))
                for (win in 0..3) {
                    drawRoundRect(Color(0xFFFFF0A8).copy(alpha = 0.85f), Offset(cx - 38f + win * 22f, trackY - 42f), Size(14f, 12f), CornerRadius(2f, 2f))
                }
                drawCircle(Color(0xFF0A0E16), 9f, Offset(cx - 28f, trackY + 2f))
                drawCircle(Color(0xFF0A0E16), 9f, Offset(cx + 28f, trackY + 2f))
            }

            // Draw Locomotive
            drawRoundRect(
                stats.bodyColor,
                topLeft = Offset(locoScreenX - 58f, trackY - 58f),
                size = Size(116f, 54f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            // Nose accent stripe
            drawRect(stats.stripeColor, Offset(locoScreenX - 56f, trackY - 28f), Size(112f, 10f))
            // Cab windshield
            drawRoundRect(Color(0xFF0A1424), Offset(locoScreenX + 20f, trackY - 48f), Size(28f, 18f), CornerRadius(4f, 4f))
            // Pantograph reaching overhead wire
            drawLine(Color(0xFFE0E8F2), Offset(locoScreenX - 18f, trackY - 58f), Offset(locoScreenX - 6f, trackY - 82f), strokeWidth = 3f)
            drawLine(Color(0xFFE0E8F2), Offset(locoScreenX + 4f, trackY - 58f), Offset(locoScreenX - 6f, trackY - 82f), strokeWidth = 3f)
            // Glowing headlamp cone
            drawPath(
                Path().apply {
                    moveTo(locoScreenX + 58f, trackY - 38f)
                    lineTo(locoScreenX + 220f, trackY - 76f)
                    lineTo(locoScreenX + 220f, trackY + 4f)
                    close()
                },
                color = TrophyGold.copy(alpha = 0.22f)
            )
            drawCircle(TrophyGold, 8f, Offset(locoScreenX + 56f, trackY - 38f))
            drawCircle(Color(0xFF0A0E16), 10f, Offset(locoScreenX - 32f, trackY + 2f))
            drawCircle(Color(0xFF0A0E16), 10f, Offset(locoScreenX + 32f, trackY + 2f))

            if (hitFlash > 0f) drawRect(RedlineCrimson.copy(alpha = hitFlash * 0.35f))
        }

        WeatherOverlay(weather = level.weather, animTick = elapsedSec)

        GameTopHud(
            level = level,
            lang = lang,
            score = score,
            progressFraction = progressFraction,
            timeLeftSec = (level.timeLimitSec - elapsedSec).toInt().coerceAtLeast(0),
            primaryMetricLabel = if (lang == AppLanguage.HI) "स्पीड" else "KM/H",
            primaryMetricValue = "${speedKmh.toInt()}",
            secondaryMetricLabel = if (lang == AppLanguage.HI) "स्टेशन" else "STOPS",
            secondaryMetricValue = "$stopsCompleted/$totalStations",
            secondaryMetricColor = VictoryEmerald,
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
                label = if (lang == AppLanguage.HI) "आपात ब्रेक" else "E-BRAKE",
                icon = Icons.Rounded.Dangerous,
                accent = RedlineCrimson,
                isActive = emergencyBrake,
                modifier = Modifier.weight(1f)
            ) { emergencyBrake = it }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "ब्रेक" else "BRAKE",
                icon = Icons.Rounded.PanTool,
                accent = TrophyGold,
                isActive = brake,
                modifier = Modifier.weight(1f)
            ) { brake = it }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "हॉर्न" else "HORN",
                icon = Icons.Rounded.Campaign,
                accent = NitroCyan,
                isActive = false,
                modifier = Modifier.weight(0.8f)
            ) { if (it) soundManager.playStationStop() }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "थ्रॉटल" else "THROTTLE",
                icon = Icons.Rounded.Speed,
                accent = VictoryEmerald,
                isActive = throttle,
                modifier = Modifier.weight(1.1f)
            ) { throttle = it }
        }

        if (paused) {
            PauseOverlay(level, lang, { paused = false }, { paused = false; restartSeed++ }, onExit)
        }
    }
}
