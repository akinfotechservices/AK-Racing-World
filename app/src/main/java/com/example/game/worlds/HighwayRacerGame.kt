package com.example.game.worlds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

private data class TrafficVehicle(
    val lane: Int,
    var z: Float, // 0f = far horizon, 1f = player line, >1f = passed
    val speedRatio: Float,
    val color: Color,
    val isTruck: Boolean,
    var overtaken: Boolean = false
)

private data class RoadCoin(
    val lane: Int,
    var z: Float,
    var collected: Boolean = false
)

@Composable
fun HighwayRacerGame(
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

    var playerLane by remember(restartSeed) { mutableIntStateOf(1) }
    var visualLaneX by remember(restartSeed) { mutableFloatStateOf(1f) }
    var speedKmh by remember(restartSeed) { mutableFloatStateOf(110f) }
    var distanceM by remember(restartSeed) { mutableFloatStateOf(0f) }
    var score by remember(restartSeed) { mutableIntStateOf(0) }
    var overtakes by remember(restartSeed) { mutableIntStateOf(0) }
    var health by remember(restartSeed) { mutableFloatStateOf(100f) }
    var nitro by remember(restartSeed) { mutableFloatStateOf(100f) }
    var elapsedSec by remember(restartSeed) { mutableFloatStateOf(0f) }
    var roadScroll by remember(restartSeed) { mutableFloatStateOf(0f) }
    var hitFlash by remember(restartSeed) { mutableFloatStateOf(0f) }
    var spawnTimer by remember(restartSeed) { mutableFloatStateOf(0f) }
    var coinTimer by remember(restartSeed) { mutableFloatStateOf(0f) }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    var boosting by remember { mutableStateOf(false) }
    var braking by remember { mutableStateOf(false) }

    val traffic = remember(restartSeed) { mutableStateListOf<TrafficVehicle>() }
    val coins = remember(restartSeed) { mutableStateListOf<RoadCoin>() }
    val truckColors = remember { listOf(Color(0xFFFF8F00), Color(0xFF00ACC1), Color(0xFF8E24AA), Color(0xFFD81B60), Color(0xFF43A047)) }

    val startTimeMs = remember(restartSeed) { mutableLongStateOf(System.currentTimeMillis()) }

    fun finishRace(completed: Boolean) {
        if (gameEnded) return
        gameEnded = true
        val finalScore = score + (health.toInt() * 4) + ((level.timeLimitSec - elapsedSec).coerceAtLeast(0f).toInt() * 15)
        val stars = ProgressionManager.starsForScore(level, finalScore, completed)
        val coinsEarned = EconomyManager.levelRewardCoins(level, stars, isFirstClear, if (isFirstClear) stars else 0)
        val xpEarned = EconomyManager.levelRewardXp(level, stars, isFirstClear)
        if (completed) soundManager.playVictory() else soundManager.playCrash()
        onFinish(
            GameResult(
                levelConfig = level,
                completed = completed,
                score = finalScore,
                stars = stars,
                elapsedMs = (elapsedSec * 1000L).toLong().coerceAtLeast(100L),
                xpEarned = xpEarned,
                coinsEarned = coinsEarned,
                bonusStatLabel = if (lang == AppLanguage.HI) "ओवरटेक" else "Overtakes",
                bonusStatValue = "$overtakes",
                eventId = "w1_${level.levelId}_${UUID.randomUUID().toString().take(8)}"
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
                hitFlash = max(0f, hitFlash - dt * 3.5f)

                val maxSpeed = (185f + level.levelNumber * 0.9f) * stats.speedFactor
                val targetSpeed = when {
                    braking -> maxSpeed * 0.42f
                    boosting && nitro > 2f -> maxSpeed * (1.28f * stats.boostFactor)
                    else -> maxSpeed * 0.84f
                }
                speedKmh += (targetSpeed - speedKmh) * (dt * (if (braking) 4.2f * stats.brakeFactor else 2.4f))

                if (boosting && nitro > 2f) {
                    nitro = (nitro - dt * 32f).coerceAtLeast(0f)
                } else {
                    nitro = (nitro + dt * 11f).coerceAtMost(100f)
                }

                val metersPerSec = speedKmh / 3.2f
                distanceM += metersPerSec * dt
                roadScroll = (roadScroll + dt * (speedKmh / 62f)) % 1f
                score += (metersPerSec * dt * 0.9f).toInt()

                // Smooth lane glide
                visualLaneX += (playerLane - visualLaneX) * (dt * 12f * stats.handlingFactor)

                // Spawn AI traffic
                spawnTimer -= dt
                val spawnInterval = (1.35f - level.obstacleDensity * 0.72f).coerceIn(0.45f, 1.35f)
                if (spawnTimer <= 0f) {
                    spawnTimer = spawnInterval
                    val lane = Random.nextInt(4)
                    if (traffic.none { it.lane == lane && it.z < 0.25f }) {
                        traffic.add(
                            TrafficVehicle(
                                lane = lane,
                                z = 0.02f,
                                speedRatio = 0.34f + Random.nextFloat() * 0.26f,
                                color = truckColors.random(),
                                isTruck = Random.nextFloat() < 0.38f
                            )
                        )
                    }
                }

                // Spawn collectible coins
                coinTimer -= dt
                if (coinTimer <= 0f) {
                    coinTimer = 0.85f
                    val lane = Random.nextInt(4)
                    coins.add(RoadCoin(lane = lane, z = 0.02f))
                }

                // Advance traffic & check collisions / close-pass overtakes
                val speedNorm = speedKmh / 150f
                val iter = traffic.iterator()
                while (iter.hasNext()) {
                    val tv = iter.next()
                    tv.z += dt * (0.58f * speedNorm * (1f - tv.speedRatio * 0.35f)).coerceAtLeast(0.18f)

                    if (tv.z in 0.80f..0.93f && abs(tv.lane - visualLaneX) < 0.42f) {
                        health = (health - 28f).coerceAtLeast(0f)
                        hitFlash = 1f
                        soundManager.playCrash()
                        iter.remove()
                        continue
                    }

                    if (!tv.overtaken && tv.z > 0.94f) {
                        tv.overtaken = true
                        overtakes++
                        score += if (abs(tv.lane - visualLaneX) < 1.2f) 160 else 80
                        nitro = (nitro + 12f).coerceAtMost(100f)
                    }
                    if (tv.z > 1.25f) iter.remove()
                }

                // Advance coins
                val coinIter = coins.iterator()
                while (coinIter.hasNext()) {
                    val c = coinIter.next()
                    c.z += dt * (0.62f * speedNorm).coerceAtLeast(0.22f)
                    if (!c.collected && c.z in 0.80f..0.93f && abs(c.lane - visualLaneX) < 0.55f) {
                        c.collected = true
                        score += 110
                        soundManager.playCoin()
                        coinIter.remove()
                        continue
                    }
                    if (c.z > 1.2f) coinIter.remove()
                }

                // Win / Fail checks
                val completed = when (level.missionType) {
                    MissionType.OVERTAKE_TARGET -> overtakes >= level.targetValue
                    else -> distanceM >= level.distanceMeters
                }
                if (completed) {
                    finishRace(true)
                } else if (health <= 0f || elapsedSec >= level.timeLimitSec) {
                    finishRace(false)
                }
            }
        }
    }

    val progressFraction = when (level.missionType) {
        MissionType.OVERTAKE_TARGET -> overtakes.toFloat() / level.targetValue.coerceAtLeast(1)
        else -> distanceM / level.distanceMeters.coerceAtLeast(1)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        if (dragAccum > 68f) {
                            playerLane = (playerLane + 1).coerceAtMost(3)
                            dragAccum = 0f
                            soundManager.playTap()
                        } else if (dragAccum < -68f) {
                            playerLane = (playerLane - 1).coerceAtLeast(0)
                            dragAccum = 0f
                            soundManager.playTap()
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.34f
            val roadTopW = w * 0.14f
            val roadBottomW = w * 0.96f

            // Sky
            drawRect(
                brush = Brush.verticalGradient(
                    colors = skyColorsFor(level.timeOfDay, GameWorld.HIGHWAY.accent),
                    startY = 0f,
                    endY = horizonY
                ),
                size = Size(w, horizonY)
            )

            // Glowing horizon sun/moon
            drawCircle(
                color = IgnitionSaffron.copy(alpha = 0.65f),
                radius = w * 0.14f,
                center = Offset(w * 0.5f, horizonY - 10f)
            )
            drawCircle(
                color = Color(0xFFFFE599).copy(alpha = 0.85f),
                radius = w * 0.08f,
                center = Offset(w * 0.5f, horizonY - 10f)
            )

            // City skyline silhouette
            val buildingCount = 12
            for (i in 0 until buildingCount) {
                val bx = i * (w / buildingCount)
                val bh = 30f + ((i * 37 + level.environmentVariant * 29) % 72)
                drawRect(
                    color = Color(0xFF0E1525),
                    topLeft = Offset(bx, horizonY - bh),
                    size = Size((w / buildingCount) - 4f, bh)
                )
            }

            // Ground flanks
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF14211E), Color(0xFF0D1514)),
                    startY = horizonY,
                    endY = h
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )

            // Highway trapezoid
            val roadPath = Path().apply {
                moveTo((w - roadTopW) / 2f, horizonY)
                lineTo((w + roadTopW) / 2f, horizonY)
                lineTo((w + roadBottomW) / 2f, h)
                lineTo((w - roadBottomW) / 2f, h)
                close()
            }
            drawPath(roadPath, color = Color(0xFF1A2232))

            // Side rumble strips
            val rumbleCount = 10
            for (i in 0 until rumbleCount) {
                val t0 = ((i.toFloat() + roadScroll) / rumbleCount).coerceIn(0f, 1f)
                val t1 = (((i + 0.5f) + roadScroll) / rumbleCount).coerceIn(0f, 1f)
                val y0 = horizonY + (h - horizonY) * t0 * t0
                val y1 = horizonY + (h - horizonY) * t1 * t1
                val rw0 = roadTopW + (roadBottomW - roadTopW) * t0 * t0
                val rw1 = roadTopW + (roadBottomW - roadTopW) * t1 * t1
                val col = if (i % 2 == 0) IgnitionSaffron else Color.White
                drawLine(col, Offset((w - rw0) / 2f, y0), Offset((w - rw1) / 2f, y1), strokeWidth = 4f + t0 * 7f)
                drawLine(col, Offset((w + rw0) / 2f, y0), Offset((w + rw1) / 2f, y1), strokeWidth = 4f + t0 * 7f)
            }

            // 4-lane dashed markings
            for (laneSep in 1..3) {
                val frac = laneSep / 4f
                for (i in 0 until 10) {
                    val t0 = ((i + roadScroll) / 10f).coerceIn(0f, 1f)
                    val t1 = ((i + 0.45f + roadScroll) / 10f).coerceIn(0f, 1f)
                    val y0 = horizonY + (h - horizonY) * t0 * t0
                    val y1 = horizonY + (h - horizonY) * t1 * t1
                    val rw0 = roadTopW + (roadBottomW - roadTopW) * t0 * t0
                    val rw1 = roadTopW + (roadBottomW - roadTopW) * t1 * t1
                    val x0 = (w - rw0) / 2f + rw0 * frac
                    val x1 = (w - rw1) / 2f + rw1 * frac
                    drawLine(
                        color = Color.White.copy(alpha = 0.65f),
                        start = Offset(x0, y0),
                        end = Offset(x1, y1),
                        strokeWidth = 2f + t0 * 4.5f
                    )
                }
            }

            // Helper to project lane & z into screen coordinates
            fun project(lane: Float, z: Float): Triple<Float, Float, Float> {
                val persp = (z * z).coerceIn(0f, 1.3f)
                val y = horizonY + (h - horizonY) * persp
                val rw = roadTopW + (roadBottomW - roadTopW) * persp
                val x = (w - rw) / 2f + rw * ((lane + 0.5f) / 4f)
                return Triple(x, y, persp)
            }

            // Draw coins
            coins.filter { !it.collected }.forEach { c ->
                val (cx, cy, s) = project(c.lane.toFloat(), c.z)
                val r = 6f + s * 16f
                drawCircle(TrophyGold, radius = r, center = Offset(cx, cy - r))
                drawCircle(Color(0xFFFFF2A6), radius = r * 0.58f, center = Offset(cx, cy - r))
            }

            // Draw AI traffic vehicles
            traffic.sortedBy { it.z }.forEach { tv ->
                val (tx, ty, s) = project(tv.lane.toFloat(), tv.z)
                val vw = (24f + s * 62f) * (if (tv.isTruck) 1.12f else 0.94f)
                val vh = (18f + s * (if (tv.isTruck) 72f else 44f))
                // Shadow
                drawRoundRect(
                    Color.Black.copy(alpha = 0.45f),
                    topLeft = Offset(tx - vw * 0.56f, ty - 4f),
                    size = Size(vw * 1.12f, 12f * s + 4f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                // Body
                drawRoundRect(
                    tv.color,
                    topLeft = Offset(tx - vw / 2f, ty - vh),
                    size = Size(vw, vh),
                    cornerRadius = CornerRadius(10f * s + 3f, 10f * s + 3f)
                )
                // Windshield / rear cargo stripe
                drawRoundRect(
                    Color(0xFF101929),
                    topLeft = Offset(tx - vw * 0.38f, ty - vh * 0.78f),
                    size = Size(vw * 0.76f, vh * 0.28f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                // Taillights
                drawCircle(RedlineCrimson, radius = 2.5f + s * 4.5f, center = Offset(tx - vw * 0.32f, ty - vh * 0.16f))
                drawCircle(RedlineCrimson, radius = 2.5f + s * 4.5f, center = Offset(tx + vw * 0.32f, ty - vh * 0.16f))
            }

            // Draw player car
            val (px, py, ps) = project(visualLaneX, 0.87f)
            val cw = 76f
            val ch = 46f
            // Boost flame
            if (boosting && nitro > 2f) {
                drawOval(
                    color = NitroCyan.copy(alpha = 0.85f),
                    topLeft = Offset(px - 18f, py - 2f),
                    size = Size(36f, 26f)
                )
            }
            // Shadow
            drawRoundRect(
                Color.Black.copy(alpha = 0.55f),
                topLeft = Offset(px - cw * 0.58f, py - 6f),
                size = Size(cw * 1.16f, 14f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            // Body
            drawRoundRect(
                stats.bodyColor,
                topLeft = Offset(px - cw / 2f, py - ch),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(14f, 14f)
            )
            // Racing stripe
            drawRect(
                stats.stripeColor,
                topLeft = Offset(px - 6f, py - ch + 2f),
                size = Size(12f, ch - 6f)
            )
            // Cabin glass
            drawRoundRect(
                Color(0xFF0A1424),
                topLeft = Offset(px - cw * 0.36f, py - ch + 8f),
                size = Size(cw * 0.72f, 18f),
                cornerRadius = CornerRadius(8f, 8f)
            )
            // Glowing rear LEDs
            drawRoundRect(
                RedlineCrimson,
                topLeft = Offset(px - cw * 0.42f, py - 12f),
                size = Size(18f, 6f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                RedlineCrimson,
                topLeft = Offset(px + cw * 0.42f - 18f, py - 12f),
                size = Size(18f, 6f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Hit flash overlay
            if (hitFlash > 0f) {
                drawRect(RedlineCrimson.copy(alpha = hitFlash * 0.35f))
            }
        }

        WeatherOverlay(weather = level.weather, animTick = elapsedSec)

        // Top HUD
        GameTopHud(
            level = level,
            lang = lang,
            score = score,
            progressFraction = progressFraction,
            timeLeftSec = (level.timeLimitSec - elapsedSec).toInt().coerceAtLeast(0),
            primaryMetricLabel = if (lang == AppLanguage.HI) "स्पीड" else "KM/H",
            primaryMetricValue = "${speedKmh.toInt()}",
            secondaryMetricLabel = if (lang == AppLanguage.HI) "हेल्थ" else "HP",
            secondaryMetricValue = "${health.toInt()}%",
            secondaryMetricColor = if (health < 35f) RedlineCrimson else VictoryEmerald,
            soundEnabled = soundManager.soundEnabled,
            onToggleSound = onToggleSound,
            onPause = { paused = true }
        )

        // Bottom Controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "बाएं" else "LEFT",
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                accent = NitroCyan,
                isActive = false,
                modifier = Modifier.weight(1f)
            ) { pressed ->
                if (pressed) {
                    playerLane = (playerLane - 1).coerceAtLeast(0)
                    soundManager.playTap()
                }
            }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "ब्रेक" else "BRAKE",
                icon = Icons.Rounded.PanTool,
                accent = RedlineCrimson,
                isActive = braking,
                modifier = Modifier.weight(0.9f)
            ) { braking = it }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "नाइट्रो" else "NITRO ${nitro.toInt()}%",
                icon = Icons.Rounded.Bolt,
                accent = IgnitionSaffron,
                isActive = boosting,
                modifier = Modifier.weight(1.1f)
            ) {
                boosting = it
                if (it && nitro > 10f) soundManager.playBoost()
            }
            HoldControlButton(
                label = if (lang == AppLanguage.HI) "दाएं" else "RIGHT",
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                accent = NitroCyan,
                isActive = false,
                modifier = Modifier.weight(1f)
            ) { pressed ->
                if (pressed) {
                    playerLane = (playerLane + 1).coerceAtMost(3)
                    soundManager.playTap()
                }
            }
        }

        if (paused) {
            PauseOverlay(
                level = level,
                lang = lang,
                onResume = { paused = false },
                onRestart = {
                    paused = false
                    restartSeed++
                },
                onExit = onExit
            )
        }
    }
}
