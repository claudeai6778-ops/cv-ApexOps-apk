package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.engine.FpsEngine
import com.example.game.engine.HudSnapshot
import com.example.game.model.GameSettings
import com.example.game.render.drawFpsFrame
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalChip
import com.example.ui.components.TacticalPrimaryButton
import com.example.ui.theme.AllyCyan
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.HudBacking
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun GameMatchScreen(
    engine: FpsEngine,
    settings: GameSettings,
    onOpenSettings: () -> Unit,
    onMatchFinished: (kills: Int, deaths: Int, won: Boolean, xpEarned: Int) -> Unit,
    onRestart: () -> Unit,
    onLeaveMatch: () -> Unit
) {
    var paused by remember { mutableStateOf(false) }
    var showScoreboard by remember { mutableStateOf(false) }
    var hud by remember(engine) { mutableStateOf(engine.buildHudSnapshot()) }
    var frameTick by remember { mutableLongStateOf(0L) }

    BackHandler {
        if (!hud.matchFinished) paused = !paused else onLeaveMatch()
    }

    // Smooth 60fps simulation loop respecting Target FPS setting
    LaunchedEffect(engine, paused) {
        var lastNanos = 0L
        var accum = 0f
        var hudAccum = 0f
        while (!paused) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                lastNanos = now
                accum += dt
                val minStep = 1f / settings.targetFps.coerceIn(30, 60)
                if (accum >= minStep * 0.92f) {
                    engine.step(accum)
                    accum = 0f
                    frameTick = engine.frameVersion
                }
                hudAccum += dt
                if (hudAccum >= 0.06f) {
                    val snap = engine.buildHudSnapshot()
                    hud = snap
                    hudAccum = 0f
                    if (snap.matchFinished) {
                        onMatchFinished(snap.localKills, snap.localDeaths, snap.victory, snap.xpEarned)
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val hPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // 1. Live 3D FPS World Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine, paused) {
                    if (paused) return@pointerInput
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            engine.applyLookDelta(dragAmount.x, dragAmount.y)
                        }
                    )
                }
        ) {
            // Read frameTick so Compose redraws on every simulation frame
            if (frameTick >= 0L) {
                drawFpsFrame(engine)
            }
        }

        // 2. Top-Center Match Score & Timer Header
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Surface(
                shape = CutCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp),
                color = HudBacking,
                border = BorderStroke(1.dp, SteelBorder.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clickable { showScoreboard = !showScoreboard }
                    .testTag("match_scoreboard_trigger")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("${hud.alphaScore}", style = MaterialTheme.typography.titleLarge, color = AllyCyan)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val mins = hud.timeRemainingSec / 60
                        val secs = hud.timeRemainingSec % 60
                        Text(
                            text = "%d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${engine.gameMode.shortLabel} • ${hud.scoreLimit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text("${hud.bravoScore}", style = MaterialTheme.typography.titleLarge, color = EnemyCrimson)
                }
            }

            // Top-Right: FPS badge + Pause + Killfeed
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = 6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (settings.showFpsCounter) {
                        Surface(
                            shape = CutCornerShape(4.dp),
                            color = HudBacking
                        ) {
                            Text(
                                text = "${hud.fps} FPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.fps >= 45) StatGreen else TacticalAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CutCornerShape(6.dp),
                        color = HudBacking,
                        border = BorderStroke(1.dp, SteelBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("match_pause_button")
                            .clickable { paused = !paused }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause", tint = TextPrimary, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                // Live Killfeed
                hud.killFeed.take(3).forEach { entry ->
                    Surface(
                        shape = CutCornerShape(4.dp),
                        color = if (entry.isLocalKiller) TacticalAmber.copy(alpha = 0.25f) else HudBacking,
                        border = BorderStroke(0.5.dp, if (entry.isLocalKiller) TacticalAmber else SteelBorder.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "${entry.killer}  ${if (entry.headshot) "⌖" else "▸"}  ${entry.victim}",
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                entry.isLocalKiller -> TacticalAmberBright
                                entry.isLocalVictim -> EnemyCrimson
                                else -> TextPrimary
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Center Medal Popup Banner
            AnimatedVisibility(
                visible = hud.activeMedal != null && !hud.matchFinished,
                enter = fadeIn() + scaleIn(initialScale = 0.72f),
                exit = fadeOut() + scaleOut(targetScale = 1.15f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            ) {
                hud.activeMedal?.let { medal ->
                    Surface(
                        shape = CutCornerShape(8.dp),
                        color = ObsidianBg.copy(alpha = 0.85f),
                        border = BorderStroke(1.5.dp, Color(medal.accentHex))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(medal.title, style = MaterialTheme.typography.titleLarge, color = Color(medal.accentHex))
                            Text(medal.subtitle, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
            }

            // Bottom-Center: HP Bar & Ammo Counter
            Surface(
                shape = CutCornerShape(6.dp),
                color = HudBacking,
                border = BorderStroke(1.dp, SteelBorder.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(modifier = Modifier.width(108.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("HP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("${hud.hp}", style = MaterialTheme.typography.labelMedium, color = if (hud.hp > 35) StatGreen else EnemyCrimson)
                        }
                        LinearProgressIndicator(
                            progress = { (hud.hp / hud.maxHp.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = if (hud.hp > 35) StatGreen else EnemyCrimson,
                            trackColor = ObsidianBg
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (hud.reloading) "RELOADING" else "${hud.ammoInMag} / ${hud.reserveAmmo}",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (hud.ammoInMag <= 5 && !hud.reloading) EnemyCrimson else TacticalAmberBright
                        )
                        Text(hud.activeWeaponName, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        // 3. Customizable Multi-Touch FPS Controls Layer
        if (!paused && !hud.matchFinished) {
            val layout = settings.hudLayout
            val opacity = settings.buttonOpacity.coerceIn(0.35f, 1f)
            val btnScale = settings.buttonScale.coerceIn(0.75f, 1.35f)
            val joySize = (118f * settings.joystickScale).dp

            // Virtual Movement Joystick
            VirtualJoystick(
                modifier = Modifier
                    .offset {
                        val sPx = with(density) { joySize.toPx() }
                        IntOffset(
                            (layout.joyX * wPx - sPx / 2f).roundToInt(),
                            (layout.joyY * hPx - sPx / 2f).roundToInt()
                        )
                    }
                    .size(joySize)
                    .alpha(opacity),
                onMove = { mx, my ->
                    engine.moveInputX = mx
                    engine.moveInputY = my
                }
            )

            // Respect Swap Fire/ADS setting
            val fireX = if (settings.swapFireAds) layout.adsX else layout.fireX
            val fireY = if (settings.swapFireAds) layout.adsY else layout.fireY
            val adsX = if (settings.swapFireAds) layout.fireX else layout.adsX
            val adsY = if (settings.swapFireAds) layout.fireY else layout.adsY

            // FIRE Button (Hold for full-auto, tap for semi-auto!)
            val fireDp = (74f * btnScale).dp
            HoldActionButton(
                fx = fireX, fy = fireY, wPx = wPx, hPx = hPx,
                sizeDp = fireDp,
                icon = Icons.Default.GpsFixed,
                label = "FIRE",
                contentDesc = "Fire weapon",
                accent = TacticalAmber,
                filled = true,
                opacity = opacity,
                testTag = "hud_fire_button",
                onDown = { engine.fireHeld = true },
                onUp = { engine.setFireReleased() }
            )

            // ADS / SCOPE Button (Tap to toggle zoom)
            val adsDp = (58f * btnScale).dp
            TapActionButton(
                fx = adsX, fy = adsY, wPx = wPx, hPx = hPx,
                sizeDp = adsDp,
                icon = Icons.Default.CenterFocusStrong,
                label = if (hud.adsActive) "HIP" else "ADS",
                contentDesc = "Aim down sights",
                accent = if (hud.adsActive) AllyCyan else TextPrimary,
                opacity = opacity,
                testTag = "hud_ads_button",
                onClick = { engine.adsWanted = !engine.adsWanted }
            )

            // RELOAD Button with Circular Progress Indicator
            val rldDp = (52f * btnScale).dp
            Box(
                modifier = Modifier
                    .offset {
                        val sPx = with(density) { rldDp.toPx() }
                        IntOffset((layout.reloadX * wPx - sPx / 2f).roundToInt(), (layout.reloadY * hPx - sPx / 2f).roundToInt())
                    }
                    .size(rldDp)
                    .alpha(opacity)
                    .clip(CircleShape)
                    .background(HudBacking)
                    .testTag("hud_reload_button")
                    .clickable { engine.triggerReload() },
                contentAlignment = Alignment.Center
            ) {
                if (hud.reloading) {
                    CircularProgressIndicator(
                        progress = { hud.reloadProgress },
                        color = TacticalAmberBright,
                        trackColor = SteelBorder,
                        strokeWidth = 3.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.dp, SteelBorder), modifier = Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = TextPrimary, modifier = Modifier.size(22.dp))
                    }
                }
            }

            // JUMP Button
            TapActionButton(
                fx = layout.jumpX, fy = layout.jumpY, wPx = wPx, hPx = hPx,
                sizeDp = (52f * btnScale).dp,
                icon = Icons.Default.ArrowUpward,
                label = "JMP",
                contentDesc = "Jump",
                accent = TextPrimary,
                opacity = opacity,
                testTag = "hud_jump_button",
                onClick = { engine.triggerJump() }
            )

            // CROUCH / TACTICAL SLIDE Button
            TapActionButton(
                fx = layout.crouchX, fy = layout.crouchY, wPx = wPx, hPx = hPx,
                sizeDp = (52f * btnScale).dp,
                icon = Icons.Default.DirectionsRun,
                label = if (hud.sprinting) "SLD" else if (hud.crouching) "UP" else "CRC",
                contentDesc = "Crouch or slide",
                accent = if (hud.sliding || hud.crouching) TacticalAmber else TextPrimary,
                opacity = opacity,
                testTag = "hud_crouch_button",
                onClick = { engine.triggerCrouchOrSlide() }
            )

            // GRENADE Button
            TapActionButton(
                fx = layout.grenadeX, fy = layout.grenadeY, wPx = wPx, hPx = hPx,
                sizeDp = (50f * btnScale).dp,
                icon = Icons.Default.LocalFireDepartment,
                label = "×${hud.grenadesLeft}",
                contentDesc = "Throw grenade",
                accent = if (hud.grenadesLeft > 0) Color(0xFFFF7043) else TextSecondary,
                opacity = opacity,
                testTag = "hud_grenade_button",
                onClick = { engine.triggerThrowGrenade() }
            )

            // SWAP WEAPON Button
            TapActionButton(
                fx = layout.swapX, fy = layout.swapY, wPx = wPx, hPx = hPx,
                sizeDp = (48f * btnScale).dp,
                icon = Icons.Default.SwapHoriz,
                label = if (hud.usingSecondary) "PRI" else "SEC",
                contentDesc = "Swap weapon",
                accent = TextPrimary,
                opacity = opacity,
                testTag = "hud_swap_button",
                onClick = { engine.triggerSwapWeapon() }
            )
        }

        // 4. Respawn Overlay
        if (!hud.alive && !hud.matchFinished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x881A0505)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ELIMINATED", style = MaterialTheme.typography.displaySmall, color = EnemyCrimson)
                    Spacer(Modifier.height(6.dp))
                    Text("REDEPLOYING IN ${"%.1f".format(hud.respawnRemaining)}s", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
            }
        }

        // 5. Quick Scoreboard Overlay
        if (showScoreboard && !paused && !hud.matchFinished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA0A0D12))
                    .clickable { showScoreboard = false },
                contentAlignment = Alignment.Center
            ) {
                TacticalCard(modifier = Modifier.width(460.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SCOREBOARD  (${engine.gameMode.label})", style = MaterialTheme.typography.titleLarge, color = TacticalAmberBright)
                        hud.scoreboard.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (row.isLocal) TacticalAmber.copy(alpha = 0.16f) else Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${row.callsign}${if (row.isBot) " [BOT]" else ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (row.team.name == "ALPHA") AllyCyan else EnemyCrimson
                                )
                                Text("K ${row.kills}  /  D ${row.deaths}  •  ${row.score}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // 6. Pause Overlay
        if (paused && !hud.matchFinished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC0A0D12)),
                contentAlignment = Alignment.Center
            ) {
                TacticalCard(modifier = Modifier.width(340.dp)) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("MATCH PAUSED", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        TacticalPrimaryButton(
                            text = "RESUME",
                            onClick = { paused = false },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_resume_button"
                        )
                        TacticalChip(
                            text = "SETTINGS & CONTROLS",
                            selected = false,
                            onClick = onOpenSettings,
                            accentColor = AllyCyan,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TacticalChip(
                            text = "LEAVE MATCH",
                            selected = false,
                            onClick = onLeaveMatch,
                            accentColor = EnemyCrimson,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_leave_button"
                        )
                    }
                }
            }
        }

        // 7. Match Victory / Defeat Summary Overlay
        if (hud.matchFinished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (hud.victory) Color(0xCC0A1D29) else Color(0xCC240B0B),
                                Color(0xEE0A0D12)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                TacticalCard(
                    accentColor = if (hud.victory) TacticalAmber else EnemyCrimson,
                    modifier = Modifier.width(480.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (hud.victory) "VICTORY" else "DEFEAT",
                            style = MaterialTheme.typography.displayLarge,
                            color = if (hud.victory) TacticalAmberBright else EnemyCrimson
                        )
                        Text(
                            text = "SCORE ${hud.alphaScore} - ${hud.bravoScore}  •  KILLS ${hud.localKills}  •  DEATHS ${hud.localDeaths}  •  +${hud.xpEarned} XP",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            hud.scoreboard.take(5).forEach { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (row.isLocal) TacticalAmber.copy(alpha = 0.16f) else Color.Transparent)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(row.callsign, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                    Text("${row.kills} K  /  ${row.deaths} D", style = MaterialTheme.typography.labelSmall, color = AllyCyan)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalChip(
                                text = "LOBBY",
                                selected = false,
                                onClick = onLeaveMatch,
                                modifier = Modifier.weight(1f),
                                testTag = "summary_lobby_button"
                            )
                            TacticalPrimaryButton(
                                text = "PLAY AGAIN",
                                onClick = onRestart,
                                modifier = Modifier.weight(1f),
                                testTag = "summary_play_again_button"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, drag ->
                        change.consume()
                        val maxR = size.width * 0.36f
                        val next = knobOffset + drag
                        val dist = hypot(next.x, next.y)
                        knobOffset = if (dist > maxR && dist > 0f) {
                            Offset(next.x / dist * maxR, next.y / dist * maxR)
                        } else next
                        onMove(knobOffset.x / maxR, -knobOffset.y / maxR)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.width * 0.44f
            drawCircle(Color(0x550A0D12), radius = r, center = c)
            drawCircle(Color(0x99FFFFFF), radius = r, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f))
            drawCircle(Color(0x44FFA726), radius = r * 0.38f, center = c + knobOffset)
            drawCircle(Color(0xCCFFFFFF), radius = r * 0.30f, center = c + knobOffset)
        }
    }
}

@Composable
private fun HoldActionButton(
    fx: Float, fy: Float, wPx: Float, hPx: Float,
    sizeDp: androidx.compose.ui.unit.Dp,
    icon: ImageVector,
    label: String,
    contentDesc: String,
    accent: Color,
    filled: Boolean,
    opacity: Float,
    testTag: String,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    val density = LocalDensity.current
    val sPx = with(density) { sizeDp.toPx() }
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .offset { IntOffset((fx * wPx - sPx / 2f).roundToInt(), (fy * hPx - sPx / 2f).roundToInt()) }
            .size(sizeDp)
            .alpha(if (pressed) 1f else opacity)
            .clip(CircleShape)
            .background(if (filled) accent.copy(alpha = if (pressed) 0.92f else 0.72f) else HudBacking)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onDown()
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                            onUp()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(2.dp, if (filled) Color.White else accent), modifier = Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(icon, contentDescription = null, tint = if (filled) ObsidianBg else accent, modifier = Modifier.size(26.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = if (filled) ObsidianBg else TextPrimary)
            }
        }
    }
}

@Composable
private fun TapActionButton(
    fx: Float, fy: Float, wPx: Float, hPx: Float,
    sizeDp: androidx.compose.ui.unit.Dp,
    icon: ImageVector,
    label: String,
    contentDesc: String,
    accent: Color,
    opacity: Float,
    testTag: String,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val sPx = with(density) { sizeDp.toPx() }

    Box(
        modifier = Modifier
            .offset { IntOffset((fx * wPx - sPx / 2f).roundToInt(), (fy * hPx - sPx / 2f).roundToInt()) }
            .size(sizeDp)
            .alpha(opacity)
            .clip(CircleShape)
            .background(HudBacking)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.5.dp, accent.copy(alpha = 0.85f)), modifier = Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
        }
    }
}
