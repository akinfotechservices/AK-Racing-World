package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.AppLanguage
import com.example.core.model.LevelConfig
import com.example.core.model.TimeOfDay
import com.example.core.model.WeatherMode
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.IgnitionSaffron
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.VictoryEmerald
import kotlin.math.sin

data class VehicleRuntimeStats(
    val bodyColor: Color,
    val stripeColor: Color,
    val speedFactor: Float,
    val handlingFactor: Float,
    val brakeFactor: Float,
    val boostFactor: Float
)

fun skyColorsFor(timeOfDay: TimeOfDay, accent: Color): List<Color> = when (timeOfDay) {
    TimeOfDay.DAWN -> listOf(Color(0xFF1A1E3A), Color(0xFF5D3A58), Color(0xFFE88D56))
    TimeOfDay.DAY -> listOf(Color(0xFF1B4F82), Color(0xFF2F84C1), Color(0xFF7EC8E3))
    TimeOfDay.DUSK -> listOf(Color(0xFF141830), Color(0xFF4A2545), accent.copy(alpha = 0.85f))
    TimeOfDay.NIGHT -> listOf(Color(0xFF050811), Color(0xFF0D1528), Color(0xFF1B2742))
}

@Composable
fun WeatherOverlay(weather: WeatherMode, animTick: Float, modifier: Modifier = Modifier) {
    if (weather == WeatherMode.CLEAR) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (weather) {
            WeatherMode.RAIN, WeatherMode.STORM -> {
                val count = if (weather == WeatherMode.STORM) 55 else 32
                val alpha = if (weather == WeatherMode.STORM) 0.36f else 0.24f
                for (i in 0 until count) {
                    val x = ((i * 97f + animTick * 210f) % (w + 60f)) - 30f
                    val y = ((i * 151f + animTick * 780f) % (h + 80f)) - 40f
                    drawLine(
                        color = Color(0xFFC5E8FF).copy(alpha = alpha),
                        start = Offset(x, y),
                        end = Offset(x - 10f, y + 30f),
                        strokeWidth = if (weather == WeatherMode.STORM) 2.5f else 1.8f,
                        cap = StrokeCap.Round
                    )
                }
                if (weather == WeatherMode.STORM && sin(animTick * 2.2f) > 0.965f) {
                    drawRect(Color.White.copy(alpha = 0.22f))
                }
            }
            WeatherMode.FOG -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFFD5E2EE).copy(alpha = 0.22f),
                            Color(0xFFBCCBD8).copy(alpha = 0.34f),
                            Color(0xFFD5E2EE).copy(alpha = 0.14f)
                        )
                    )
                )
            }
            WeatherMode.CLEAR -> Unit
        }
    }
}

@Composable
fun GameTopHud(
    level: LevelConfig,
    lang: AppLanguage,
    score: Int,
    progressFraction: Float,
    timeLeftSec: Int,
    primaryMetricLabel: String,
    primaryMetricValue: String,
    secondaryMetricLabel: String,
    secondaryMetricValue: String,
    secondaryMetricColor: Color = NitroCyan,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onPause: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pause & Audio controls (min 48.dp touch target)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MidnightAsphalt.copy(alpha = 0.72f),
                    modifier = Modifier.border(1.dp, BorderHairline, CircleShape)
                ) {
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier.testTag("game_pause_button")
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = TextPrimary)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MidnightAsphalt.copy(alpha = 0.72f),
                    modifier = Modifier.border(1.dp, BorderHairline, CircleShape)
                ) {
                    IconButton(onClick = onToggleSound) {
                        Icon(
                            if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = "Audio",
                            tint = if (soundEnabled) NitroCyan else TextSecondary
                        )
                    }
                }
            }

            // Score & timer pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidnightAsphalt.copy(alpha = 0.76f),
                modifier = Modifier.border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (lang == AppLanguage.HI) "स्कोर" else "SCORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            "$score",
                            style = MaterialTheme.typography.titleMedium,
                            color = TrophyGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(BorderHairline)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (lang == AppLanguage.HI) "समय" else "TIME",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            "${timeLeftSec}s",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (timeLeftSec <= 10) RedlineCrimson else TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Mission bar & telemetry metrics
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MidnightAsphalt.copy(alpha = 0.72f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderHairline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (lang == AppLanguage.HI) level.hiObjective else level.enObjective,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "$primaryMetricLabel: $primaryMetricValue",
                        style = MaterialTheme.typography.labelSmall,
                        color = IgnitionSaffron,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "$secondaryMetricLabel: $secondaryMetricValue",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryMetricColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = VictoryEmerald,
                    trackColor = BorderHairline
                )
            }
        }
    }
}

@Composable
fun HoldControlButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) accent.copy(alpha = 0.9f) else MidnightAsphalt.copy(alpha = 0.78f),
        modifier = modifier
            .height(64.dp)
            .border(
                width = if (isActive) 2.dp else 1.5.dp,
                color = if (isActive) Color.White else accent.copy(alpha = 0.85f),
                shape = RoundedCornerShape(18.dp)
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressChange(true)
                        tryAwaitRelease()
                        onPressChange(false)
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) MidnightAsphalt else accent,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) MidnightAsphalt else TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun PauseOverlay(
    level: LevelConfig,
    lang: AppLanguage,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CarbonCard,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .border(1.5.dp, IgnitionSaffron.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (lang == AppLanguage.HI) "रुका हुआ" else "PAUSED",
                    style = MaterialTheme.typography.headlineLarge,
                    color = IgnitionSaffron
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${level.enTitle} • ${if (lang == AppLanguage.HI) level.chapter.hiName else level.chapter.enName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pause_resume_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = IgnitionSaffron, contentColor = MidnightAsphalt)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (lang == AppLanguage.HI) "जारी रखें" else "RESUME", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = NitroCyan)
                    Spacer(Modifier.width(8.dp))
                    Text(if (lang == AppLanguage.HI) "फिर से शुरू" else "RESTART", color = NitroCyan)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_exit_button")
                ) {
                    Icon(Icons.Rounded.Close, null, tint = RedlineCrimson)
                    Spacer(Modifier.width(8.dp))
                    Text(if (lang == AppLanguage.HI) "बाहर जाएं" else "EXIT TO WORLD", color = RedlineCrimson)
                }
            }
        }
    }
}
