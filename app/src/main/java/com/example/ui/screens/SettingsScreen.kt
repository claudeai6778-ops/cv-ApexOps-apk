package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.model.BotDifficulty
import com.example.game.model.CrosshairStyle
import com.example.game.model.GameCatalog
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.HudButtonLayout
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalChip
import com.example.ui.components.TacticalPrimaryButton
import com.example.ui.theme.AllyCyan
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

private enum class SettingsTab(val label: String) {
    CONTROLS("CONTROLS"),
    HUD_LAYOUT("HUD EDITOR"),
    GRAPHICS("GRAPHICS"),
    AUDIO("AUDIO & GAMEPLAY")
}

@Composable
fun SettingsScreen(
    settings: GameSettings,
    callsign: String,
    onUpdateSettings: (GameSettings) -> Unit,
    onUpdateCallsign: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var activeTab by remember { mutableStateOf(SettingsTab.CONTROLS) }
    var draftCallsign by remember(callsign) { mutableStateOf(callsign) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CharcoalSurface, ObsidianBg)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar + Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("SETTINGS", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsTab.entries.forEach { tab ->
                        TacticalChip(
                            text = tab.label,
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            testTag = "settings_tab_${tab.name.lowercase()}"
                        )
                    }
                }
            }

            // Tab Body
            TacticalCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (activeTab) {
                    SettingsTab.CONTROLS -> {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SettingsSlider(
                                    label = "HIP LOOK SENSITIVITY",
                                    value = settings.hipSensitivity,
                                    range = 0.35f..2.2f,
                                    display = "${"%.2f".format(settings.hipSensitivity)}x"
                                ) { onUpdateSettings(settings.copy(hipSensitivity = it)) }

                                SettingsSlider(
                                    label = "ADS / SCOPE SENSITIVITY",
                                    value = settings.adsSensitivity,
                                    range = 0.25f..1.6f,
                                    display = "${"%.2f".format(settings.adsSensitivity)}x"
                                ) { onUpdateSettings(settings.copy(adsSensitivity = it)) }

                                SettingsSlider(
                                    label = "JOYSTICK SIZE",
                                    value = settings.joystickScale,
                                    range = 0.75f..1.35f,
                                    display = "${(settings.joystickScale * 100).toInt()}%"
                                ) { onUpdateSettings(settings.copy(joystickScale = it)) }

                                SettingsSlider(
                                    label = "BUTTON SCALE",
                                    value = settings.buttonScale,
                                    range = 0.75f..1.35f,
                                    display = "${(settings.buttonScale * 100).toInt()}%"
                                ) { onUpdateSettings(settings.copy(buttonScale = it)) }

                                SettingsSlider(
                                    label = "HUD BUTTON OPACITY",
                                    value = settings.buttonOpacity,
                                    range = 0.35f..1.0f,
                                    display = "${(settings.buttonOpacity * 100).toInt()}%"
                                ) { onUpdateSettings(settings.copy(buttonOpacity = it)) }
                            }

                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SettingsToggle("AUTO SPRINT", "Sprint when pushing joystick forward", settings.autoSprint) {
                                    onUpdateSettings(settings.copy(autoSprint = it))
                                }
                                SettingsToggle("AIM ASSIST", "Subtle magnetic slowdown near targets", settings.aimAssist) {
                                    onUpdateSettings(settings.copy(aimAssist = it))
                                }
                                SettingsToggle("INVERT Y-AXIS", "Invert vertical camera look", settings.invertY) {
                                    onUpdateSettings(settings.copy(invertY = it))
                                }
                                SettingsToggle("SWAP FIRE & ADS", "Swap Fire and Scope button positions", settings.swapFireAds) {
                                    onUpdateSettings(settings.copy(swapFireAds = it))
                                }
                                Spacer(Modifier.height(4.dp))
                                TacticalPrimaryButton(
                                    text = "OPEN HUD DRAG EDITOR",
                                    onClick = { activeTab = SettingsTab.HUD_LAYOUT },
                                    accent = AllyCyan,
                                    accentEnd = Color(0xFF64E1FF),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    SettingsTab.HUD_LAYOUT -> {
                        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("DRAG ANY BUTTON TO CUSTOMIZE IN-GAME HUD LAYOUT", style = MaterialTheme.typography.labelMedium, color = TacticalAmberBright)
                                TacticalChip(
                                    text = "RESET DEFAULT",
                                    selected = false,
                                    onClick = { onUpdateSettings(settings.copy(hudLayout = HudButtonLayout())) },
                                    testTag = "hud_reset_button"
                                )
                            }
                            HudDragEditor(
                                layout = settings.hudLayout,
                                onChange = { onUpdateSettings(settings.copy(hudLayout = it)) },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            )
                        }
                    }

                    SettingsTab.GRAPHICS -> {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("GRAPHICS QUALITY PRESET", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    GraphicsQuality.entries.forEach { q ->
                                        TacticalChip(
                                            text = q.label,
                                            selected = settings.graphicsQuality == q,
                                            onClick = { onUpdateSettings(settings.copy(graphicsQuality = q)) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "gfx_${q.name.lowercase()}"
                                        )
                                    }
                                }

                                Text("TARGET FRAME RATE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    listOf(30, 45, 60).forEach { fps ->
                                        TacticalChip(
                                            text = "$fps FPS",
                                            selected = settings.targetFps == fps,
                                            onClick = { onUpdateSettings(settings.copy(targetFps = fps)) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                SettingsSlider(
                                    label = "FIELD OF VIEW (FOV)",
                                    value = settings.fovDegrees,
                                    range = 58f..95f,
                                    display = "${settings.fovDegrees.toInt()}°"
                                ) { onUpdateSettings(settings.copy(fovDegrees = it)) }

                                Text("CROSSHAIR STYLE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    CrosshairStyle.entries.forEach { style ->
                                        TacticalChip(
                                            text = style.label,
                                            selected = settings.crosshairStyle == style,
                                            onClick = { onUpdateSettings(settings.copy(crosshairStyle = style)) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("CROSSHAIR COLOR", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GameCatalog.crosshairColors.forEachIndexed { idx, col ->
                                        val isSel = settings.crosshairColorIndex == idx
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(if (isSel) col.copy(alpha = 0.25f) else Color.Transparent)
                                                .clickable { onUpdateSettings(settings.copy(crosshairColorIndex = idx)) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(col)
                                            )
                                        }
                                    }
                                }
                                SettingsToggle("VFX PARTICLES & SHELLS", "Tracers, wall sparks, smoke, brass shells", settings.showParticles) {
                                    onUpdateSettings(settings.copy(showParticles = it))
                                }
                                SettingsToggle("DYNAMIC MUZZLE LIGHTING", "Flash illuminates nearby walls & floors", settings.showMuzzleLight) {
                                    onUpdateSettings(settings.copy(showMuzzleLight = it))
                                }
                                SettingsToggle("SHOW FPS COUNTER", "Display live frame rate in HUD", settings.showFpsCounter) {
                                    onUpdateSettings(settings.copy(showFpsCounter = it))
                                }
                            }
                        }
                    }

                    SettingsTab.AUDIO -> {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SettingsSlider(
                                    label = "MASTER VOLUME",
                                    value = settings.masterVolume,
                                    range = 0f..1f,
                                    display = "${(settings.masterVolume * 100).toInt()}%"
                                ) { onUpdateSettings(settings.copy(masterVolume = it)) }

                                SettingsSlider(
                                    label = "COMBAT SFX VOLUME",
                                    value = settings.sfxVolume,
                                    range = 0f..1f,
                                    display = "${(settings.sfxVolume * 100).toInt()}%"
                                ) { onUpdateSettings(settings.copy(sfxVolume = it)) }

                                Text("OFFLINE BOT DIFFICULTY", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    BotDifficulty.entries.forEach { diff ->
                                        TacticalChip(
                                            text = diff.label,
                                            selected = settings.botDifficulty == diff,
                                            onClick = { onUpdateSettings(settings.copy(botDifficulty = diff)) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("OPERATOR CALLSIGN", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draftCallsign,
                                        onValueChange = { if (it.length <= 20) draftCallsign = it.uppercase() },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TacticalPrimaryButton(
                                        text = "SAVE",
                                        onClick = { onUpdateCallsign(draftCallsign) },
                                        modifier = Modifier.height(50.dp)
                                    )
                                }
                                SettingsToggle("HITMARKER AUDIO", "Play crisp tick & headshot dink SFX", settings.hitmarkerSound) {
                                    onUpdateSettings(settings.copy(hitmarkerSound = it))
                                }
                                SettingsToggle("HAPTIC FEEDBACK", "Vibrate subtly on gunfire & explosions", settings.hapticsEnabled) {
                                    onUpdateSettings(settings.copy(hapticsEnabled = it))
                                }
                                SettingsToggle("AUTO RELOAD", "Reload automatically when magazine empties", settings.autoReload) {
                                    onUpdateSettings(settings.copy(autoReload = it))
                                }
                                SettingsToggle("FLOATING DAMAGE NUMBERS", "Show hit & headshot damage popups", settings.showDamageNumbers) {
                                    onUpdateSettings(settings.copy(showDamageNumbers = it))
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
private fun SettingsSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(display, style = MaterialTheme.typography.labelMedium, color = TacticalAmberBright)
        }
        Slider(
            value = value.coerceIn(range),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = TacticalAmber,
                activeTrackColor = TacticalAmber,
                inactiveTrackColor = SteelBorder
            )
        )
    }
}

@Composable
private fun SettingsToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = CutCornerShape(6.dp),
        color = ObsidianBg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, SteelBorder.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBg,
                    checkedTrackColor = TacticalAmber
                )
            )
        }
    }
}

@Composable
private fun HudDragEditor(
    layout: HudButtonLayout,
    onChange: (HudButtonLayout) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .clip(CutCornerShape(8.dp))
            .background(Color(0xFF0A0E14))
    ) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val hPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        @Composable
        fun DraggableNode(label: String, fx: Float, fy: Float, color: Color, onMove: (Float, Float) -> Unit) {
            val sizePx = with(density) { 54.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (fx * wPx - sizePx / 2f).roundToInt(),
                            (fy * hPx - sizePx / 2f).roundToInt()
                        )
                    }
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.35f))
                    .pointerInput(fx, fy) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val nx = (fx + drag.x / wPx).coerceIn(0.06f, 0.94f)
                            val ny = (fy + drag.y / hPx).coerceIn(0.14f, 0.90f)
                            onMove(nx, ny)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, color),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }
        }

        DraggableNode("JOY", layout.joyX, layout.joyY, AllyCyan) { x, y -> onChange(layout.copy(joyX = x, joyY = y)) }
        DraggableNode("FIRE", layout.fireX, layout.fireY, TacticalAmber) { x, y -> onChange(layout.copy(fireX = x, fireY = y)) }
        DraggableNode("ADS", layout.adsX, layout.adsY, AllyCyan) { x, y -> onChange(layout.copy(adsX = x, adsY = y)) }
        DraggableNode("RLD", layout.reloadX, layout.reloadY, TextPrimary) { x, y -> onChange(layout.copy(reloadX = x, reloadY = y)) }
        DraggableNode("JMP", layout.jumpX, layout.jumpY, TextPrimary) { x, y -> onChange(layout.copy(jumpX = x, jumpY = y)) }
        DraggableNode("SLD", layout.crouchX, layout.crouchY, TextPrimary) { x, y -> onChange(layout.copy(crouchX = x, crouchY = y)) }
        DraggableNode("FRG", layout.grenadeX, layout.grenadeY, Color(0xFFFF7043)) { x, y -> onChange(layout.copy(grenadeX = x, grenadeY = y)) }
        DraggableNode("SWP", layout.swapX, layout.swapY, Color(0xFF94A3B8)) { x, y -> onChange(layout.copy(swapX = x, swapY = y)) }
    }
}
