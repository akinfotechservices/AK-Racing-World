package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.core.catalog.LevelGenerator
import com.example.core.catalog.WorldCatalog
import com.example.core.model.AppLanguage
import com.example.core.model.DifficultyChapter
import com.example.core.model.GameWorld
import com.example.core.model.LevelConfig
import com.example.data.local.LevelProgressEntity
import com.example.ui.components.IslandPosterArt
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.VictoryEmerald

@Composable
fun LevelSelectScreen(
    world: GameWorld,
    lang: AppLanguage,
    progressList: List<LevelProgressEntity>,
    onBack: () -> Unit,
    onSelectLevel: (LevelConfig) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedChapter by remember { mutableStateOf(DifficultyChapter.BEGINNER) }
    val worldLevels = remember(world) { LevelGenerator.levelsForWorld(world.id) }
    val chapterLevels = remember(worldLevels, selectedChapter) {
        worldLevels.filter { it.chapter == selectedChapter }
    }
    val progressMap = remember(progressList) { progressList.associateBy { it.levelId } }
    val worldStars = remember(progressList, world) {
        progressList.filter { it.worldId == world.id }.sumOf { it.stars }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
    ) {
        // World hero header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
        ) {
            val res = world.bannerRes
            if (res != null) {
                val preview = if (LocalInspectionMode.current) painterResource(res) else null
                AsyncImage(
                    model = res,
                    contentDescription = WorldCatalog.worldTitle(world, lang),
                    placeholder = preview,
                    error = preview,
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
                            listOf(MidnightAsphalt.copy(alpha = 0.45f), MidnightAsphalt)
                        )
                    )
            )
            Surface(
                shape = CircleShape,
                color = MidnightAsphalt.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .border(1.dp, BorderHairline, CircleShape)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("level_select_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = WorldCatalog.worldTitle(world, lang),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Star, null, tint = TrophyGold, modifier = Modifier.size(16.dp))
                    Text("$worldStars / 300", style = MaterialTheme.typography.labelMedium, color = TrophyGold)
                    Text("•", color = TextSecondary)
                    Text("100 ${if (lang == AppLanguage.HI) "लेवल" else "Levels"}", style = MaterialTheme.typography.labelMedium, color = NitroCyan)
                }
            }
        }

        // 10 Difficulty chapter selector pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DifficultyChapter.entries) { chapter ->
                val isSelected = chapter == selectedChapter
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedChapter = chapter },
                    label = {
                        Text(
                            "${if (lang == AppLanguage.HI) chapter.hiName else chapter.enName} (${chapter.startLevel}-${chapter.endLevel})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = world.accent,
                        selectedLabelColor = MidnightAsphalt,
                        containerColor = CarbonCard,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = BorderHairline,
                        selectedBorderColor = world.accent
                    )
                )
            }
        }

        // Levels grid (10 per chapter)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(chapterLevels, key = { it.levelId }) { level ->
                val prog = progressMap[level.levelId]
                val prevCompleted = level.levelNumber == 1 ||
                    progressMap["w${level.worldId}_l${(level.levelNumber - 1).toString().padStart(3, '0')}"]?.completed == true
                // Unlocked if previous level completed OR level 1..5 are immediately open to try!
                val unlocked = level.levelNumber <= 5 || prevCompleted || worldStars >= level.requiredStarsInWorld
                val stars = prog?.stars ?: 0

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (unlocked) CarbonCard else CarbonCard.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            when {
                                stars == 3 -> TrophyGold.copy(alpha = 0.8f)
                                prog?.completed == true -> VictoryEmerald.copy(alpha = 0.6f)
                                unlocked -> BorderHairline
                                else -> BorderHairline.copy(alpha = 0.35f)
                            },
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(enabled = unlocked) { onSelectLevel(level) }
                        .testTag("level_tile_${level.levelId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LVL ${level.levelNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (unlocked) world.accent else TextMuted,
                                fontWeight = FontWeight.Bold
                            )
                            if (!unlocked) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = TextMuted, modifier = Modifier.size(16.dp))
                            } else {
                                Row {
                                    for (s in 1..3) {
                                        Icon(
                                            if (s <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = null,
                                            tint = if (s <= stars) TrophyGold else TextMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = level.enTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (unlocked) TextPrimary else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (lang == AppLanguage.HI) level.hiObjective else level.enObjective,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = level.weather.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = NitroCyan
                            )
                            Text(
                                text = "+${level.coinReward} ◈",
                                style = MaterialTheme.typography.labelSmall,
                                color = TrophyGold
                            )
                        }
                    }
                }
            }
        }
    }
}
