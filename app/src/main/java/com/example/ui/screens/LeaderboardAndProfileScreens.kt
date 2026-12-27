package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.catalog.WorldCatalog
import com.example.core.model.AppLanguage
import com.example.core.model.GameWorld
import com.example.core.model.GraphicsQuality
import com.example.core.model.UiState
import com.example.data.local.AchievementEntity
import com.example.data.local.LevelProgressEntity
import com.example.data.local.TransactionEntity
import com.example.data.remote.LeaderboardEntryDto
import com.example.data.remote.UserProfileDto
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.GemAmethyst
import com.example.ui.theme.IgnitionSaffron
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.VictoryEmerald

@Composable
fun LeaderboardScreen(
    selectedWorldId: Int,
    lang: AppLanguage,
    currentUid: String,
    leaderboardState: UiState<List<LeaderboardEntryDto>>,
    onSelectWorld: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                if (lang == AppLanguage.HI) "ग्लोबल लीडरबोर्ड" else "GLOBAL LEADERBOARD",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                if (lang == AppLanguage.HI) "क्लाउड रैंकिंग • AK रेसिंग वर्ल्ड" else "Live cloud rankings across all five worlds",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedWorldId == 0,
                        onClick = { onSelectWorld(0) },
                        label = { Text(if (lang == AppLanguage.HI) "सभी" else "Global") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IgnitionSaffron,
                            selectedLabelColor = MidnightAsphalt,
                            containerColor = CarbonCard,
                            labelColor = TextSecondary
                        )
                    )
                }
                items(GameWorld.entries) { w ->
                    FilterChip(
                        selected = selectedWorldId == w.id,
                        onClick = { onSelectWorld(w.id) },
                        label = { Text(WorldCatalog.worldTitle(w, lang).split(" ").first()) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = w.accent,
                            selectedLabelColor = MidnightAsphalt,
                            containerColor = CarbonCard,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        when (leaderboardState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = IgnitionSaffron)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = CarbonCard, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(leaderboardState.message, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            is UiState.Success -> {
                if (leaderboardState.data.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CarbonCard,
                            modifier = Modifier.fillMaxWidth().border(1.dp, BorderHairline, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.EmojiEvents, null, tint = TrophyGold, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (lang == AppLanguage.HI) "पहली रैंक आपका इंतज़ार कर रही है!" else "Claim the #1 Spot!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    if (lang == AppLanguage.HI) "कोई भी मिशन पूरा करें और लीडरबोर्ड पर आएं।" else "Complete any mission to post your score on the live leaderboard.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(leaderboardState.data, key = { idx, item -> "${item.userId}_${idx}" }) { idx, entry ->
                        val isMe = entry.userId == currentUid
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isMe) ElevatedCarbon else CarbonCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isMe) NitroCyan else BorderHairline, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (idx) {
                                                    0 -> TrophyGold
                                                    1 -> NitroCyan
                                                    2 -> IgnitionSaffron
                                                    else -> BorderHairline
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "#${idx + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (idx < 3) MidnightAsphalt else TextPrimary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(entry.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text("LVL ${entry.globalLevel} • ${entry.stars}★", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                                Text("${entry.score}", style = MaterialTheme.typography.titleMedium, color = TrophyGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfileDto,
    lang: AppLanguage,
    progressList: List<LevelProgressEntity>,
    achievements: List<AchievementEntity>,
    transactions: List<TransactionEntity>,
    onClaimAchievement: (String) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onGraphicsChange: (GraphicsQuality) -> Unit,
    onSoundToggle: (Boolean) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onUpdateName: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var showNameDialog by remember { mutableStateOf(false) }
    var editedName by remember(profile.displayName) { mutableStateOf(profile.displayName) }

    val totalWins = progressList.count { it.completed }
    val totalStars = progressList.sumOf { it.stars }
    val claimedIds = remember(achievements) { achievements.filter { it.claimed }.map { it.achievementId }.toSet() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CarbonCard,
                modifier = Modifier.fillMaxWidth().border(1.dp, BorderHairline, RoundedCornerShape(22.dp))
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(IgnitionSaffron),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(profile.displayName.take(2).uppercase(), style = MaterialTheme.typography.titleLarge, color = MidnightAsphalt)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(profile.displayName, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                                Text("Global Level ${profile.globalLevel} • ${profile.globalXp} XP", style = MaterialTheme.typography.bodySmall, color = NitroCyan)
                            }
                        }
                        IconButton(onClick = { showNameDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Name", tint = TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        StatBadge("$totalWins", if (lang == AppLanguage.HI) "जीत" else "Wins", VictoryEmerald)
                        StatBadge("$totalStars", if (lang == AppLanguage.HI) "स्टार" else "Stars", TrophyGold)
                        StatBadge("${profile.ownedVehicleIds.size}/15", if (lang == AppLanguage.HI) "वाहन" else "Garage", NitroCyan)
                    }
                }
            }
        }

        // Settings section
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CarbonCard,
                modifier = Modifier.fillMaxWidth().border(1.dp, BorderHairline, RoundedCornerShape(20.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (lang == AppLanguage.HI) "सेटिंग्स और भाषा" else "SETTINGS & LOCALIZATION",
                        style = MaterialTheme.typography.titleMedium,
                        color = IgnitionSaffron
                    )
                    // Language chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { l ->
                            FilterChip(
                                selected = lang == l,
                                onClick = { onLanguageChange(l) },
                                label = { Text(l.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NitroCyan,
                                    selectedLabelColor = MidnightAsphalt
                                ),
                                modifier = Modifier.testTag("lang_${l.code}")
                            )
                        }
                    }
                    // Graphics quality
                    Text(if (lang == AppLanguage.HI) "ग्राफिक्स क्वालिटी" else "Graphics Quality", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val curQ = GraphicsQuality.fromRaw(profile.graphicsQuality)
                        GraphicsQuality.entries.forEach { q ->
                            FilterChip(
                                selected = curQ == q,
                                onClick = { onGraphicsChange(q) },
                                label = { Text(q.name) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (lang == AppLanguage.HI) "साउंड इफेक्ट्स" else "Sound Effects", color = TextPrimary)
                        Switch(checked = profile.soundEnabled, onCheckedChange = onSoundToggle)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (lang == AppLanguage.HI) "वाइब्रेशन / हैप्टिक्स" else "Haptic Feedback", color = TextPrimary)
                        Switch(checked = profile.hapticsEnabled, onCheckedChange = onHapticsToggle)
                    }
                }
            }
        }

        // Achievements section
        item {
            Text(
                if (lang == AppLanguage.HI) "उपलब्धियां" else "ACHIEVEMENTS",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
        }
        items(WorldCatalog.achievements, key = { it.id }) { ach ->
            val currentVal = when (ach.id) {
                "first_win" -> totalWins
                "star_10", "star_50" -> totalStars
                "hw_ace" -> progressList.count { it.worldId == 1 && it.completed }
                "st_king" -> progressList.count { it.worldId == 2 && it.completed }
                "of_boss" -> progressList.count { it.worldId == 3 && it.completed }
                "rl_pilot" -> progressList.count { it.worldId == 4 && it.completed }
                "is_hunter" -> progressList.count { it.worldId == 5 && it.completed }
                "collector_5" -> profile.ownedVehicleIds.size
                "level_10" -> profile.globalLevel.toInt()
                "all_worlds" -> (1..5).count { wid -> progressList.any { it.worldId == wid && it.completed } }
                else -> 0
            }
            val unlocked = currentVal >= ach.targetCount
            val claimed = claimedIds.contains(ach.id)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CarbonCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (unlocked && !claimed) TrophyGold else BorderHairline, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.HI) ach.hiTitle else ach.enTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(if (lang == AppLanguage.HI) ach.hiDesc else ach.enDesc, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("+${ach.rewardCoins}◈  +${ach.rewardGems}◆", style = MaterialTheme.typography.labelSmall, color = GemAmethyst)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (claimed) {
                        Icon(Icons.Rounded.Star, null, tint = VictoryEmerald)
                    } else if (unlocked) {
                        Button(
                            onClick = { onClaimAchievement(ach.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = TrophyGold, contentColor = MidnightAsphalt),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (lang == AppLanguage.HI) "लें" else "CLAIM")
                        }
                    } else {
                        Text("$currentVal/${ach.targetCount}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                }
            }
        }

        // Recent transactions
        if (transactions.isNotEmpty()) {
            item {
                Text(
                    if (lang == AppLanguage.HI) "लेन-देन इतिहास" else "REWARD LEDGER",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
            }
            items(transactions.take(6), key = { it.eventId }) { tx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CarbonCard, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tx.reason, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Text(
                        "${if (tx.delta >= 0) "+" else ""}${tx.delta} ◈",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (tx.delta >= 0) VictoryEmerald else RedlineCrimson
                    )
                }
            }
        }

        // Sign out button
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = RedlineCrimson)
                Spacer(Modifier.width(8.dp))
                Text(if (lang == AppLanguage.HI) "साइन आउट" else "SIGN OUT", color = RedlineCrimson)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = CarbonCard,
            title = { Text(if (lang == AppLanguage.HI) "रेसर नाम बदलें" else "Edit Racer Name", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { if (it.length <= 32) editedName = it },
                    singleLine = true,
                    label = { Text("Display Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateName(editedName)
                    showNameDialog = false
                }) { Text("Save", color = IgnitionSaffron) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun StatBadge(value: String, label: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
