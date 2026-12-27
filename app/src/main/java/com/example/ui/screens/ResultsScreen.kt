package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.AppLanguage
import com.example.core.model.GameResult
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

@Composable
fun ResultsScreen(
    result: GameResult,
    lang: AppLanguage,
    hasNextLevel: Boolean,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onBackToWorld: () -> Unit
) {
    val accent = if (result.completed) VictoryEmerald else RedlineCrimson

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), MidnightAsphalt)))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = CarbonCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (result.completed) {
                        if (lang == AppLanguage.HI) "मिशन पूरा!" else "MISSION COMPLETE!"
                    } else {
                        if (lang == AppLanguage.HI) "मिशन अधूरा" else "RACE OVER"
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    color = accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = result.levelConfig.enTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(18.dp))

                // 3-star rating display
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (s in 1..3) {
                        Icon(
                            imageVector = if (s <= result.stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Star $s",
                            tint = if (s <= result.stars) TrophyGold else BorderHairline,
                            modifier = Modifier.size(if (s == 2) 56.dp else 44.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Summary grid
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MidnightAsphalt,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ResultRow(if (lang == AppLanguage.HI) "स्कोर" else "Score", "${result.score}", TrophyGold)
                        ResultRow(result.bonusStatLabel, result.bonusStatValue, NitroCyan)
                        ResultRow(if (lang == AppLanguage.HI) "XP मिला" else "XP Earned", "+${result.xpEarned} XP", NitroCyan)
                        ResultRow(if (lang == AppLanguage.HI) "कॉइन्स मिले" else "Coins Earned", "+${result.coinsEarned} ◈", TrophyGold)
                    }
                }

                Spacer(Modifier.height(22.dp))

                if (result.completed && hasNextLevel) {
                    Button(
                        onClick = onNextLevel,
                        colors = ButtonDefaults.buttonColors(containerColor = IgnitionSaffron, contentColor = MidnightAsphalt),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("results_next_level")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (lang == AppLanguage.HI) "अगला लेवल" else "NEXT LEVEL", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onReplay,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("results_replay")
                    ) {
                        Icon(Icons.Rounded.Refresh, null, tint = NitroCyan)
                        Spacer(Modifier.width(6.dp))
                        Text(if (lang == AppLanguage.HI) "फिर से" else "REPLAY", color = NitroCyan)
                    }
                    OutlinedButton(
                        onClick = onBackToWorld,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("results_back")
                    ) {
                        Text(if (lang == AppLanguage.HI) "वर्ल्ड्स" else "LEVELS", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold)
    }
}
