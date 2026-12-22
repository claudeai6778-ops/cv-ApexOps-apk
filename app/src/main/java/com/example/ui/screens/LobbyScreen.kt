package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.GameCatalog
import com.example.game.model.GameMode
import com.example.game.model.Loadout
import com.example.game.model.LocalCareerStats
import com.example.game.model.MapId
import com.example.game.model.NetworkMode
import com.example.ui.AppRoute
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalChip
import com.example.ui.components.TacticalPrimaryButton
import com.example.ui.components.WeaponPreviewCanvas
import com.example.ui.theme.AllyCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.random.Random

@Composable
fun LobbyScreen(
    stats: LocalCareerStats,
    activeLoadout: Loadout,
    networkMode: NetworkMode,
    selectedMap: MapId,
    selectedMode: GameMode,
    isSignedIn: Boolean,
    onSelectNetworkMode: (NetworkMode) -> Unit,
    onSelectMap: (MapId) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onDeploy: () -> Unit
) {
    val operator = GameCatalog.operatorById(activeLoadout.operatorId)
    val weapon = GameCatalog.weaponById(activeLoadout.primary.weaponId)

    val inf = rememberInfiniteTransition(label = "lobby_fx")
    val sparkPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "sparks"
    )
    val sparks = remember {
        val rng = Random(42)
        List(22) { Triple(rng.nextFloat(), rng.nextFloat(), 1.5f + rng.nextFloat() * 3.2f) }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // Full-bleed cinematic military hangar hero art
        Image(
            painter = painterResource(id = R.drawable.img_lobby_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Atmospheric directional vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBg.copy(alpha = 0.88f),
                            0.45f to ObsidianBg.copy(alpha = 0.56f),
                            1.0f to ObsidianBg.copy(alpha = 0.84f)
                        )
                    )
                )
        )

        // Floating ambient amber sparks
        Canvas(modifier = Modifier.fillMaxSize()) {
            for ((bx, by, rad) in sparks) {
                val px = ((bx + sparkPhase * 0.14f) % 1f) * size.width
                val py = ((by - sparkPhase * 0.36f + 1f) % 1f) * size.height
                drawCircle(
                    color = TacticalAmberBright.copy(alpha = 0.38f),
                    radius = rad,
                    center = Offset(px, py)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP BAR: Brand Title + Operator Rank & Stats + Quick Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(26.dp)
                                .background(TacticalAmber)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "APEX OPS",
                            style = MaterialTheme.typography.displaySmall,
                            color = TextPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = CutCornerShape(4.dp),
                            color = if (networkMode == NetworkMode.ONLINE) AllyCyan.copy(alpha = 0.22f) else TacticalAmber.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, if (networkMode == NetworkMode.ONLINE) AllyCyan else TacticalAmber)
                        ) {
                            Text(
                                text = if (networkMode == NetworkMode.ONLINE) "ONLINE MP" else "OFFLINE OPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (networkMode == NetworkMode.ONLINE) AllyCyan else TacticalAmberBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stats.callsign}  •  LVL ${stats.level}  •  K/D ${"%.2f".format(stats.kdRatio)}  •  WINS ${stats.wins}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                // Right top actions: XP bar + Settings
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(130.dp)) {
                        Text(
                            text = "XP ${stats.xpInCurrentLevel} / 1000",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalAmberBright
                        )
                        Spacer(Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { stats.levelProgress },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = TacticalAmber,
                            trackColor = SlateCard
                        )
                    }

                    TacticalCard(
                        onClick = { onNavigate(AppRoute.SETTINGS) },
                        modifier = Modifier.testTag("lobby_settings_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_settings), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }

            // CENTER: 3-column cinematic CODM lobby layout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT: Primary Navigation Rail (Loadout, Operators, Online MP)
                Column(
                    modifier = Modifier.width(185.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LobbyMenuTile(
                        title = stringResource(R.string.action_loadout),
                        subtitle = weapon.name,
                        icon = Icons.Default.Build,
                        accent = TacticalAmber,
                        testTag = "lobby_loadout_button",
                        onClick = { onNavigate(AppRoute.LOADOUT) }
                    )
                    LobbyMenuTile(
                        title = stringResource(R.string.action_operators),
                        subtitle = operator.callsign,
                        icon = Icons.Default.Groups,
                        accent = AllyCyan,
                        testTag = "lobby_operators_button",
                        onClick = { onNavigate(AppRoute.OPERATORS) }
                    )
                    LobbyMenuTile(
                        title = "MULTIPLAYER",
                        subtitle = if (isSignedIn) "Cloud Synced" else "Sign in Online",
                        icon = Icons.Default.Cloud,
                        accent = if (isSignedIn) Color(0xFF4ADE80) else AllyCyan,
                        testTag = "lobby_online_button",
                        onClick = { onNavigate(AppRoute.ONLINE_LOBBY) }
                    )
                }

                // CENTER: Featured Realistic Human Operator Showcase + Equipped Weapon Preview
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    TacticalCard(
                        selected = false,
                        accentColor = TacticalAmber,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = operator.portraitRes),
                                contentDescription = operator.callsign,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(240.dp)
                                    .align(Alignment.CenterStart),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                0.32f to ObsidianBg.copy(alpha = 0.68f),
                                                1.0f to ObsidianBg.copy(alpha = 0.96f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxWidth(0.62f)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.MilitaryTech, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(operator.specialtyTag, style = MaterialTheme.typography.labelSmall, color = TacticalAmberBright)
                                }
                                Text(operator.callsign, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                                Text(activeLoadout.name, style = MaterialTheme.typography.labelSmall, color = AllyCyan)
                                WeaponPreviewCanvas(
                                    build = activeLoadout.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(82.dp)
                                        .clip(CutCornerShape(6.dp))
                                        .background(Color(0xAA0C1119)),
                                    showBlueprintGrid = true
                                )
                                Text(
                                    text = "${weapon.name}  •  ${GameCatalog.attachmentById(activeLoadout.primary.opticId).shortCode} / ${GameCatalog.attachmentById(activeLoadout.primary.muzzleId).shortCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // RIGHT: Match Config Panel (Offline/Online toggle, Map, Mode)
                TacticalCard(
                    modifier = Modifier.width(248.dp).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("COMBAT MODE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                TacticalChip(
                                    text = "OFFLINE",
                                    selected = networkMode == NetworkMode.OFFLINE,
                                    onClick = { onSelectNetworkMode(NetworkMode.OFFLINE) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "mode_offline_chip"
                                )
                                TacticalChip(
                                    text = "ONLINE",
                                    selected = networkMode == NetworkMode.ONLINE,
                                    onClick = { onSelectNetworkMode(NetworkMode.ONLINE) },
                                    accentColor = AllyCyan,
                                    modifier = Modifier.weight(1f),
                                    testTag = "mode_online_chip"
                                )
                            }

                            Text("GAME MODE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                GameMode.entries.forEach { mode ->
                                    TacticalChip(
                                        text = mode.shortLabel,
                                        selected = selectedMode == mode,
                                        onClick = { onSelectMode(mode) },
                                        modifier = Modifier.weight(1f),
                                        testTag = "gamemode_${mode.name.lowercase()}"
                                    )
                                }
                            }

                            Text("ARENA MAP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                MapId.entries.forEach { map ->
                                    val isSel = selectedMap == map
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("map_${map.name.lowercase()}")
                                            .clickable { onSelectMap(map) },
                                        shape = CutCornerShape(5.dp),
                                        color = if (isSel) map.accentColor.copy(alpha = 0.22f) else ObsidianBg.copy(alpha = 0.65f),
                                        border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) map.accentColor else SteelBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(map.displayName, style = MaterialTheme.typography.labelMedium, color = if (isSel) map.accentColor else TextPrimary)
                                            Text(map.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        }
                                    }
                                }
                            }
                        }

                        // Primary DEPLOY CTA
                        TacticalPrimaryButton(
                            text = if (networkMode == NetworkMode.ONLINE) "ENTER ONLINE MP" else "DEPLOY  •  START",
                            onClick = onDeploy,
                            accent = if (networkMode == NetworkMode.ONLINE) AllyCyan else TacticalAmber,
                            accentEnd = if (networkMode == NetworkMode.ONLINE) Color(0xFF64E1FF) else TacticalAmberBright,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            testTag = "lobby_deploy_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyMenuTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    TacticalCard(
        onClick = onClick,
        accentColor = accent,
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CutCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }
}
