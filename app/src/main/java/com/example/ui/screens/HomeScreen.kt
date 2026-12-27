package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsScore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.catalog.WorldCatalog
import com.example.core.managers.ProgressionManager
import com.example.core.model.AppLanguage
import com.example.core.model.DailyMission
import com.example.core.model.GameWorld
import com.example.core.model.LevelConfig
import com.example.data.local.LevelProgressEntity
import com.example.data.remote.UserProfileDto
import com.example.ui.components.IslandPosterArt
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.GemAmethyst
import com.example.ui.theme.IgnitionSaffron
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.VictoryEmerald

@Composable
fun HomeScreen(
    profile: UserProfileDto,
    lang: AppLanguage,
    progressList: List<LevelProgressEntity>,
    dailyMissions: List<DailyMission>,
    continueLevel: LevelConfig,
    onContinuePlay: (LevelConfig) -> Unit,
    onOpenWorld: (GameWorld) -> Unit
) {
    val xpFraction = ProgressionManager.xpProgressFraction(profile.globalXp.toInt())
    val totalStarsEarned = progressList.sumOf { it.stars }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Player header + wallet bar
        item {
            PlayerHeaderCard(
                profile = profile,
                lang = lang,
                xpFraction = xpFraction,
                totalStars = totalStarsEarned
            )
        }

        // Continue Playing hero CTA
        item {
            ContinueHeroCard(
                level = continueLevel,
                lang = lang,
                onPlay = { onContinuePlay(continueLevel) }
            )
        }

        // Daily Missions strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = TrophyGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (lang == AppLanguage.HI) "दैनिक मिशन" else "DAILY MISSIONS",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(dailyMissions, key = { it.id }) { mission ->
                        DailyMissionChip(mission = mission, lang = lang)
                    }
                }
            }
        }

        // Section header: 5 Game Worlds
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (lang == AppLanguage.HI) "5 गेम वर्ल्ड्स" else "FIVE GAME WORLDS",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    "500 ${if (lang == AppLanguage.HI) "लेवल" else "Levels"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NitroCyan
                )
            }
        }

        // World cards
        items(GameWorld.entries, key = { it.id }) { world ->
            val worldProg = progressList.filter { it.worldId == world.id }
            val completedCount = worldProg.count { it.completed }
            val starsInWorld = worldProg.sumOf { it.stars }
            val mastery = ProgressionManager.masteryPercent(completedCount, starsInWorld)
            WorldCard(
                world = world,
                lang = lang,
                completedCount = completedCount,
                starsEarned = starsInWorld,
                masteryPercent = mastery,
                onClick = { onOpenWorld(world) }
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PlayerHeaderCard(
    profile: UserProfileDto,
    lang: AppLanguage,
    xpFraction: Float,
    totalStars: Int
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CarbonCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderHairline, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(IgnitionSaffron, NitroCyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = profile.displayName.take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MidnightAsphalt,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "LVL ${profile.globalLevel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = IgnitionSaffron,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Rounded.Star, null, tint = TrophyGold, modifier = Modifier.size(14.dp))
                            Text(
                                text = " $totalStars",
                                style = MaterialTheme.typography.labelMedium,
                                color = TrophyGold
                            )
                        }
                    }
                }

                // Wallet balances
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WalletChip(Icons.Rounded.MonetizationOn, "${profile.coins}", TrophyGold)
                    WalletChip(Icons.Rounded.Diamond, "${profile.gems}", GemAmethyst)
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { xpFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = IgnitionSaffron,
                trackColor = ElevatedCarbon
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (lang == AppLanguage.HI) "AK रेसिंग वर्ल्ड • AK इंफोटेक" else "AK RACING WORLD • AK INFOTEK",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    "${profile.globalXp} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = NitroCyan
                )
            }
        }
    }
}

@Composable
private fun WalletChip(icon: androidx.compose.ui.graphics.vector.ImageVector, amount: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = ElevatedCarbon,
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(amount, style = MaterialTheme.typography.labelMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ContinueHeroCard(
    level: LevelConfig,
    lang: AppLanguage,
    onPlay: () -> Unit
) {
    val world = GameWorld.fromId(level.worldId)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ElevatedCarbon,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, world.accent.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(world.accent.copy(alpha = 0.24f), CarbonCard)
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (lang == AppLanguage.HI) "जारी रखें • ${WorldCatalog.worldTitle(world, lang)}" else "CONTINUE • ${WorldCatalog.worldTitle(world, lang).uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = world.accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = level.enTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = if (lang == AppLanguage.HI) level.hiObjective else level.enObjective,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IgnitionSaffron, contentColor = MidnightAsphalt),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("continue_play_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (lang == AppLanguage.HI) "खेलें" else "PLAY", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DailyMissionChip(mission: DailyMission, lang: AppLanguage) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CarbonCard,
        modifier = Modifier
            .width(210.dp)
            .border(
                1.dp,
                if (mission.completed) VictoryEmerald.copy(alpha = 0.7f) else BorderHairline,
                RoundedCornerShape(16.dp)
            )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${mission.current}/${mission.target}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (mission.completed) VictoryEmerald else NitroCyan
                )
                if (mission.completed) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = VictoryEmerald, modifier = Modifier.size(18.dp))
                } else {
                    Text("+${mission.rewardCoins} ◈", style = MaterialTheme.typography.labelSmall, color = TrophyGold)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (lang == AppLanguage.HI) mission.hiTitle else mission.enTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { mission.current.toFloat() / mission.target.coerceAtLeast(1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (mission.completed) VictoryEmerald else IgnitionSaffron,
                trackColor = ElevatedCarbon
            )
        }
    }
}

@Composable
private fun WorldCard(
    world: GameWorld,
    lang: AppLanguage,
    completedCount: Int,
    starsEarned: Int,
    masteryPercent: Int,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CarbonCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, world.accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("world_card_${world.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            ) {
                val res = world.bannerRes
                if (res != null) {
                    val previewPainter = if (LocalInspectionMode.current) painterResource(res) else null
                    AsyncImage(
                        model = res,
                        contentDescription = WorldCatalog.worldTitle(world, lang),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    IslandPosterArt()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MidnightAsphalt.copy(alpha = 0.88f))
                            )
                        )
                )
                // World badge top-left
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MidnightAsphalt.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .border(1.dp, world.accent, RoundedCornerShape(50))
                ) {
                    Text(
                        text = "WORLD ${world.id}",
                        style = MaterialTheme.typography.labelSmall,
                        color = world.accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                // Title overlaid bottom-left
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = WorldCatalog.worldTitle(world, lang),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = WorldCatalog.worldSubtitle(world, lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // World mastery footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SportsScore, null, tint = VictoryEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("$completedCount/100", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, null, tint = TrophyGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("$starsEarned/300", style = MaterialTheme.typography.labelMedium, color = TrophyGold)
                    }
                }
                Text(
                    text = "$masteryPercent% ${if (lang == AppLanguage.HI) "मास्टरी" else "MASTERY"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = world.accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
