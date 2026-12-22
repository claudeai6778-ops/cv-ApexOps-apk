package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.game.model.GameCatalog
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalPrimaryButton
import com.example.ui.theme.AllyCyan
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OperatorsScreen(
    equippedOperatorId: String,
    onEquipOperator: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CharcoalSurface, ObsidianBg)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("operators_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Spacer(Modifier.width(6.dp))
                Text("OPERATORS ROSTER", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Spacer(Modifier.width(12.dp))
                Text("Select your tactical combat operator", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GameCatalog.operators.forEach { op ->
                    val isEquipped = op.id == equippedOperatorId
                    TacticalCard(
                        selected = isEquipped,
                        accentColor = if (isEquipped) TacticalAmber else AllyCyan,
                        onClick = { onEquipOperator(op.id) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("operator_${op.id}")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = op.portraitRes),
                                contentDescription = op.callsign,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                0.45f to ObsidianBg.copy(alpha = 0.28f),
                                                1.0f to ObsidianBg.copy(alpha = 0.96f)
                                            )
                                        )
                                    )
                            )

                            Surface(
                                shape = CutCornerShape(4.dp),
                                color = ObsidianBg.copy(alpha = 0.85f),
                                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                            ) {
                                Text(
                                    text = op.specialtyTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalAmberBright,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            if (isEquipped) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Equipped",
                                    tint = StatGreen,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(op.role, style = MaterialTheme.typography.labelSmall, color = AllyCyan)
                                Text(op.callsign, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                                Text(op.bio, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 2)
                                Spacer(Modifier.height(6.dp))
                                TacticalPrimaryButton(
                                    text = if (isEquipped) "EQUIPPED" else "EQUIP",
                                    onClick = { onEquipOperator(op.id) },
                                    accent = if (isEquipped) StatGreen else TacticalAmber,
                                    accentEnd = if (isEquipped) Color(0xFF86EFAC) else TacticalAmberBright,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
