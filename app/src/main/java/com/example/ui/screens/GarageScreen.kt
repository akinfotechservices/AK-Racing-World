package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.catalog.WorldCatalog
import com.example.core.managers.EconomyManager
import com.example.core.model.AppLanguage
import com.example.core.model.GameWorld
import com.example.core.model.VehicleDef
import com.example.data.local.VehicleUpgradeEntity
import com.example.data.remote.UserProfileDto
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
fun GarageScreen(
    profile: UserProfileDto,
    lang: AppLanguage,
    vehicleUpgrades: List<VehicleUpgradeEntity>,
    onPurchase: (VehicleDef) -> Unit,
    onEquip: (String) -> Unit,
    onUpgrade: (vehicleId: String, stat: String) -> Unit,
    onSelectSkin: (vehicleId: String, skinId: String, costGems: Int) -> Unit
) {
    var selectedWorldId by remember { mutableIntStateOf(1) }
    val world = GameWorld.fromId(selectedWorldId)
    val vehicles = remember(selectedWorldId) { WorldCatalog.vehiclesForWorld(selectedWorldId) }
    val upgradeMap = remember(vehicleUpgrades) { vehicleUpgrades.associateBy { it.vehicleId } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + wallet
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (lang == AppLanguage.HI) "यूनिफाइड गैराज" else "UNIFIED GARAGE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(50), color = CarbonCard) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MonetizationOn, null, tint = TrophyGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${profile.coins}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                    Surface(shape = RoundedCornerShape(50), color = CarbonCard) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Diamond, null, tint = GemAmethyst, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${profile.gems}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // World filter pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GameWorld.entries) { w ->
                    val active = w.id == selectedWorldId
                    FilterChip(
                        selected = active,
                        onClick = { selectedWorldId = w.id },
                        label = { Text(WorldCatalog.worldTitle(w, lang).split(" ").first(), style = MaterialTheme.typography.labelSmall) },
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

        // Vehicles for selected world
        items(vehicles, key = { it.id }) { vehicle ->
            val owned = profile.ownedVehicleIds.contains(vehicle.id) || vehicle.unlockCostCoins == 0
            val equipped = profile.selectedVehicleId == vehicle.id
            val upg = upgradeMap[vehicle.id] ?: VehicleUpgradeEntity(vehicleId = vehicle.id, unlocked = owned)
            val skin = WorldCatalog.findSkin(upg.selectedSkin)
            val previewBody = if (upg.selectedSkin != "stock") skin.bodyColor else Color(vehicle.primaryColorHex)
            val previewStripe = if (upg.selectedSkin != "stock") skin.stripeColor else Color(vehicle.accentColorHex)

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CarbonCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.5.dp,
                        if (equipped) IgnitionSaffron else BorderHairline,
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                if (lang == AppLanguage.HI) vehicle.hiName else vehicle.enName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                if (lang == AppLanguage.HI) vehicle.hiClass else vehicle.enClass,
                                style = MaterialTheme.typography.bodySmall,
                                color = world.accent
                            )
                        }
                        if (equipped) {
                            Surface(shape = RoundedCornerShape(50), color = IgnitionSaffron) {
                                Text(
                                    if (lang == AppLanguage.HI) "लैस" else "EQUIPPED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MidnightAsphalt,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else if (owned) {
                            Button(
                                onClick = { onEquip(vehicle.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = NitroCyan, contentColor = MidnightAsphalt),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (lang == AppLanguage.HI) "चुनें" else "EQUIP", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            Button(
                                onClick = { onPurchase(vehicle) },
                                colors = ButtonDefaults.buttonColors(containerColor = TrophyGold, contentColor = MidnightAsphalt),
                                modifier = Modifier.height(48.dp).testTag("buy_${vehicle.id}")
                            ) {
                                Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${vehicle.unlockCostCoins} ◈", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Stylized Vehicle Preview Canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(listOf(ElevatedCarbon, world.accent.copy(alpha = 0.2f), ElevatedCarbon)))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f + 6f
                            drawOval(Color.Black.copy(alpha = 0.4f), Offset(cx - 86f, cy + 16f), Size(172f, 18f))
                            drawRoundRect(previewBody, Offset(cx - 72f, cy - 22f), Size(144f, 40f), CornerRadius(14f, 14f))
                            drawRect(previewStripe, Offset(cx - 72f, cy - 4f), Size(144f, 8f))
                            drawRoundRect(Color(0xFF0A1424), Offset(cx - 32f, cy - 36f), Size(68f, 20f), CornerRadius(8f, 8f))
                            drawCircle(Color(0xFF0A0D12), 14f, Offset(cx - 42f, cy + 18f))
                            drawCircle(NitroCyan, 6f, Offset(cx - 42f, cy + 18f))
                            drawCircle(Color(0xFF0A0D12), 14f, Offset(cx + 42f, cy + 18f))
                            drawCircle(IgnitionSaffron, 6f, Offset(cx + 42f, cy + 18f))
                        }
                    }

                    // 4 Performance Upgrade Rows
                    StatUpgradeRow(
                        label = if (lang == AppLanguage.HI) "इंजन" else "Engine",
                        level = upg.engineLevel,
                        value = EconomyManager.effectiveStat(vehicle.baseSpeed, upg.engineLevel),
                        owned = owned,
                        accent = IgnitionSaffron
                    ) { onUpgrade(vehicle.id, "engine") }

                    StatUpgradeRow(
                        label = if (lang == AppLanguage.HI) "हैंडलिंग" else "Handling",
                        level = upg.handlingLevel,
                        value = EconomyManager.effectiveStat(vehicle.baseHandling, upg.handlingLevel),
                        owned = owned,
                        accent = NitroCyan
                    ) { onUpgrade(vehicle.id, "handling") }

                    StatUpgradeRow(
                        label = if (lang == AppLanguage.HI) "ब्रेक्स" else "Brakes",
                        level = upg.brakesLevel,
                        value = EconomyManager.effectiveStat(vehicle.baseBrakes, upg.brakesLevel),
                        owned = owned,
                        accent = VictoryEmerald
                    ) { onUpgrade(vehicle.id, "brakes") }

                    StatUpgradeRow(
                        label = if (lang == AppLanguage.HI) "बूस्ट" else "Boost",
                        level = upg.boostLevel,
                        value = EconomyManager.effectiveStat(vehicle.baseBoost, upg.boostLevel),
                        owned = owned,
                        accent = TrophyGold
                    ) { onUpgrade(vehicle.id, "boost") }

                    // Cosmetic Skins Row
                    if (owned) {
                        Text(
                            if (lang == AppLanguage.HI) "पेंट स्किन्स" else "COSMETIC SKINS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(WorldCatalog.skins, key = { it.id }) { sk ->
                                val selected = upg.selectedSkin == sk.id
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ElevatedCarbon,
                                    modifier = Modifier
                                        .border(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) NitroCyan else BorderHairline,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectSkin(vehicle.id, sk.id, sk.costGems) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(sk.bodyColor)
                                                .border(2.dp, sk.stripeColor, CircleShape)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (selected) "✓" else if (sk.costGems == 0) "Free" else "${sk.costGems}◆",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) NitroCyan else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatUpgradeRow(
    label: String,
    level: Int,
    value: Float,
    owned: Boolean,
    accent: Color,
    onUpgrade: () -> Unit
) {
    val cost = EconomyManager.upgradeCost(level)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "$label L$level",
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.width(86.dp)
        )
        LinearProgressIndicator(
            progress = { (value / 1.35f).coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = accent,
            trackColor = ElevatedCarbon
        )
        if (owned && level < 10) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ElevatedCarbon,
                modifier = Modifier
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onUpgrade)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, null, tint = accent, modifier = Modifier.size(14.dp))
                    Text("${cost}◈", style = MaterialTheme.typography.labelSmall, color = TrophyGold)
                }
            }
        } else if (level >= 10) {
            Icon(Icons.Rounded.Check, null, tint = VictoryEmerald, modifier = Modifier.size(18.dp))
        }
    }
}
