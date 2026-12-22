package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.model.AttachmentSlot
import com.example.game.model.GameCatalog
import com.example.game.model.Loadout
import com.example.game.model.WeaponBuild
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalChip
import com.example.ui.components.WeaponPreviewCanvas
import com.example.ui.components.WeaponStatBar
import com.example.ui.theme.AllyCyan
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LoadoutGunsmithScreen(
    loadouts: List<Loadout>,
    activeIndex: Int,
    onSelectLoadout: (Int) -> Unit,
    onUpdateLoadout: (Loadout) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val currentLoadout = loadouts.getOrElse(activeIndex) { GameCatalog.defaultLoadouts.first() }
    var editingSecondary by remember { mutableStateOf(false) }
    var selectedSlot by remember { mutableStateOf(AttachmentSlot.OPTIC) }

    val activeBuild = if (editingSecondary) currentLoadout.secondary else currentLoadout.primary
    val activeWeapon = GameCatalog.weaponById(activeBuild.weaponId)
    val baseBuild = WeaponBuild(weaponId = activeWeapon.id)
    val baseStats = GameCatalog.computeStats(baseBuild, currentLoadout.perkId)
    val stats = GameCatalog.computeStats(activeBuild, currentLoadout.perkId)

    fun applyBuild(newBuild: WeaponBuild) {
        val updated = if (editingSecondary) {
            currentLoadout.copy(secondary = newBuild)
        } else {
            currentLoadout.copy(primary = newBuild)
        }
        onUpdateLoadout(updated)
    }

    val weaponPool = remember(editingSecondary) {
        GameCatalog.weapons.filter { it.isSecondary == editingSecondary }
    }
    val availableSlots = remember(editingSecondary) {
        if (editingSecondary) {
            listOf(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC, AttachmentSlot.CAMO)
        } else {
            AttachmentSlot.entries
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(CharcoalSurface, ObsidianBg))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Bar: Back + Gunsmith Title + 3 Loadout Slot Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("gunsmith_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("GUNSMITH & LOADOUT", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    loadouts.forEach { slot ->
                        TacticalChip(
                            text = "${slot.slotIndex + 1}: ${slot.name}",
                            selected = slot.slotIndex == activeIndex,
                            onClick = { onSelectLoadout(slot.slotIndex) },
                            testTag = "loadout_slot_${slot.slotIndex}"
                        )
                    }
                }
            }

            // Main 3-Column Gunsmith Workspace
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // LEFT: Primary/Secondary Weapon Selector + Lethal/Perk
                TacticalCard(modifier = Modifier.width(205.dp).fillMaxHeight()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalChip(
                                text = "PRIMARY",
                                selected = !editingSecondary,
                                onClick = { editingSecondary = false },
                                modifier = Modifier.weight(1f),
                                testTag = "tab_primary"
                            )
                            TacticalChip(
                                text = "SIDEARM",
                                selected = editingSecondary,
                                onClick = {
                                    editingSecondary = true
                                    if (selectedSlot !in listOf(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC, AttachmentSlot.CAMO)) {
                                        selectedSlot = AttachmentSlot.MUZZLE
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "tab_secondary"
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(weaponPool, key = { it.id }) { w ->
                                val isSel = w.id == activeWeapon.id
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            applyBuild(
                                                WeaponBuild(
                                                    weaponId = w.id,
                                                    opticId = w.defaultOpticId
                                                )
                                            )
                                        },
                                    shape = CutCornerShape(5.dp),
                                    color = if (isSel) TacticalAmber.copy(alpha = 0.22f) else ObsidianBg.copy(alpha = 0.7f),
                                    border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) TacticalAmber else SteelBorder)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(w.weaponClass.label, style = MaterialTheme.typography.labelSmall, color = if (isSel) TacticalAmberBright else TextSecondary)
                                        Text(w.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    }
                                }
                            }
                        }

                        // Lethal & Perk Quick Row
                        Text("PERK", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(GameCatalog.perks) { perk ->
                                TacticalChip(
                                    text = perk.name.take(5),
                                    selected = currentLoadout.perkId == perk.id,
                                    onClick = { onUpdateLoadout(currentLoadout.copy(perkId = perk.id)) },
                                    accentColor = AllyCyan
                                )
                            }
                        }
                    }
                }

                // CENTER: Weapon Blueprint Preview + Stat Bars with Live Attachment Deltas
                TacticalCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(activeWeapon.weaponClass.label, style = MaterialTheme.typography.labelSmall, color = TacticalAmberBright)
                                Text(activeWeapon.name, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                            }
                            Text(
                                text = "MAG ${stats.magSize}/${stats.reserveAmmo}  •  ${stats.rpm.toInt()} RPM",
                                style = MaterialTheme.typography.labelSmall,
                                color = AllyCyan
                            )
                        }

                        WeaponPreviewCanvas(
                            build = activeBuild,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 8.dp)
                                .clip(CutCornerShape(6.dp))
                                .background(Color(0xFF0A0F17))
                        )

                        // 2-Column Compact Stat Bars
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                WeaponStatBar("DAMAGE", stats.statDamage, baseStats.statDamage)
                                WeaponStatBar("FIRE RATE", stats.statFireRate, baseStats.statFireRate)
                                WeaponStatBar("ACCURACY", stats.statAccuracy, baseStats.statAccuracy)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                WeaponStatBar("MOBILITY", stats.statMobility, baseStats.statMobility)
                                WeaponStatBar("RANGE", stats.statRange, baseStats.statRange)
                                WeaponStatBar("CONTROL", stats.statControl, baseStats.statControl)
                            }
                        }
                    }
                }

                // RIGHT: 5 Attachment Slots & Equippable Parts
                TacticalCard(modifier = Modifier.width(245.dp).fillMaxHeight()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("ATTACHMENTS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(availableSlots) { slot ->
                                TacticalChip(
                                    text = slot.label.take(4),
                                    selected = selectedSlot == slot,
                                    onClick = { selectedSlot = slot },
                                    testTag = "attach_slot_${slot.name.lowercase()}"
                                )
                            }
                        }

                        val currentEquippedId = when (selectedSlot) {
                            AttachmentSlot.MUZZLE -> activeBuild.muzzleId
                            AttachmentSlot.OPTIC -> activeBuild.opticId
                            AttachmentSlot.UNDERBARREL -> activeBuild.underbarrelId
                            AttachmentSlot.MAGAZINE -> activeBuild.magId
                            AttachmentSlot.CAMO -> activeBuild.camoId
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(GameCatalog.attachmentsForSlot(selectedSlot), key = { it.id }) { att ->
                                val equipped = att.id == currentEquippedId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("attach_${att.id}")
                                        .clickable {
                                            val updated = when (selectedSlot) {
                                                AttachmentSlot.MUZZLE -> activeBuild.copy(muzzleId = att.id)
                                                AttachmentSlot.OPTIC -> activeBuild.copy(opticId = att.id)
                                                AttachmentSlot.UNDERBARREL -> activeBuild.copy(underbarrelId = att.id)
                                                AttachmentSlot.MAGAZINE -> activeBuild.copy(magId = att.id)
                                                AttachmentSlot.CAMO -> activeBuild.copy(camoId = att.id)
                                            }
                                            applyBuild(updated)
                                        },
                                    shape = CutCornerShape(6.dp),
                                    color = if (equipped) TacticalAmber.copy(alpha = 0.22f) else ObsidianBg.copy(alpha = 0.65f),
                                    border = BorderStroke(if (equipped) 1.5.dp else 1.dp, if (equipped) TacticalAmber else SteelBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            if (att.primaryColor != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CutCornerShape(3.dp))
                                                        .background(att.primaryColor)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Column {
                                                Text(att.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                                val tag = buildString {
                                                    if (att.damageDelta != 0) append("DMG ${if (att.damageDelta > 0) "+" else ""}${att.damageDelta}  ")
                                                    if (att.accuracyDelta != 0) append("ACC ${if (att.accuracyDelta > 0) "+" else ""}${att.accuracyDelta}  ")
                                                    if (att.controlDelta != 0) append("CTRL ${if (att.controlDelta > 0) "+" else ""}${att.controlDelta}  ")
                                                    if (att.rangeDelta != 0) append("RNG ${if (att.rangeDelta > 0) "+" else ""}${att.rangeDelta}  ")
                                                    if (att.mobilityDelta != 0) append("MOB ${if (att.mobilityDelta > 0) "+" else ""}${att.mobilityDelta}")
                                                }.trim()
                                                if (tag.isNotEmpty()) {
                                                    Text(tag, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                } else if (att.isSuppressed) {
                                                    Text("Silenced audio & flash", style = MaterialTheme.typography.labelSmall, color = AllyCyan)
                                                } else if (selectedSlot == AttachmentSlot.CAMO) {
                                                    Text("Weapon finish", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                } else {
                                                    Text("Baseline config", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                }
                                            }
                                        }
                                        if (equipped) {
                                            Icon(Icons.Default.Check, contentDescription = "Equipped", tint = TacticalAmberBright, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Lethal selector strip
                        Text("LETHAL", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            GameCatalog.lethals.forEach { lethal ->
                                TacticalChip(
                                    text = lethal.name,
                                    selected = currentLoadout.lethalId == lethal.id,
                                    onClick = { onUpdateLoadout(currentLoadout.copy(lethalId = lethal.id)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
