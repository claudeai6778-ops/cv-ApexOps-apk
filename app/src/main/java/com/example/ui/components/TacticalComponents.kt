package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StatGreen
import com.example.ui.theme.StatRed
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TacticalCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = TacticalAmber,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = CutCornerShape(8.dp)
    val borderColor = if (selected) accentColor else SteelBorder.copy(alpha = 0.72f)
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = shape,
        color = SlateCard.copy(alpha = 0.90f),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (selected) 4.dp else 1.dp
    ) {
        content()
    }
}

@Composable
fun TacticalPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = TacticalAmber,
    accentEnd: Color = TacticalAmberBright,
    testTag: String = ""
) {
    val shape = CutCornerShape(8.dp)
    Box(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
            .clip(shape)
            .background(
                brush = if (enabled) {
                    Brush.horizontalGradient(listOf(accent, accentEnd))
                } else {
                    Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF475569)))
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) ObsidianBg else TextSecondary
        )
    }
}

@Composable
fun TacticalChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = TacticalAmber,
    testTag: String = ""
) {
    Surface(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick),
        shape = CutCornerShape(6.dp),
        color = if (selected) accentColor.copy(alpha = 0.22f) else SlateCard.copy(alpha = 0.85f),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else SteelBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accentColor else TextPrimary
            )
        }
    }
}

@Composable
fun WeaponStatBar(
    label: String,
    value: Int,
    baseValue: Int,
    modifier: Modifier = Modifier
) {
    val clampedVal = value.coerceIn(0, 100)
    val clampedBase = baseValue.coerceIn(0, 100)
    val delta = clampedVal - clampedBase
    val animFill by animateFloatAsState(
        targetValue = clampedVal / 100f,
        animationSpec = tween(220),
        label = "stat_$label"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$clampedVal",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                if (delta != 0) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (delta > 0) "+$delta" else "$delta",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (delta > 0) StatGreen else StatRed
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CutCornerShape(2.dp))
                .background(Color(0xFF0E131B))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animFill)
                    .fillMaxHeight()
                    .background(
                        when {
                            delta > 0 -> StatGreen
                            delta < 0 -> StatRed
                            else -> TacticalAmber
                        }
                    )
            )
        }
    }
}
