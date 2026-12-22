package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.game.model.GameCatalog
import com.example.game.model.WeaponBuild
import com.example.game.model.WeaponClass

/**
 * Interactive Gunsmith side-profile weapon preview.
 * Dynamically renders the distinct silhouette of each weapon PLUS all 5 equipped attachment slots!
 */
@Composable
fun WeaponPreviewCanvas(
    build: WeaponBuild,
    modifier: Modifier = Modifier,
    showBlueprintGrid: Boolean = true
) {
    val weapon = GameCatalog.weaponById(build.weaponId)
    val camo = GameCatalog.attachmentById(build.camoId)
    val ub = GameCatalog.attachmentById(build.underbarrelId)
    val primary = camo.primaryColor ?: Color(0xFF2B3440)
    val accent = camo.accentColor ?: Color(0xFF475569)
    val darkSteel = Color(0xFF14181F)
    val metalEdge = Color(0xFF94A3B8)

    val inf = rememberInfiniteTransition(label = "gun_shimmer")
    val shimmer by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer"
    )

    Canvas(
        modifier = modifier.semantics {
            contentDescription = "${weapon.name} with ${build.opticId} optic and ${build.muzzleId} muzzle"
        }
    ) {
        val w = size.width
        val h = size.height
        val cy = h * 0.50f

        if (showBlueprintGrid) {
            val step = (h / 6f).coerceAtLeast(18f)
            var gx = 0f
            while (gx < w) {
                drawLine(Color(0x16FFFFFF), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                gx += step
            }
            var gy = 0f
            while (gy < h) {
                drawLine(Color(0x16FFFFFF), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                gy += step
            }
            // Ambient spotlight behind weapon
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x33FFA726), Color.Transparent),
                    center = Offset(w * 0.52f, cy),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.52f, cy),
                radius = w * 0.42f
            )
        }

        val scale = if (weapon.weaponClass == WeaponClass.PISTOL) 0.72f else 1.0f
        val receiverW = w * 0.34f * scale
        val receiverH = h * 0.19f * scale
        val rx = w * 0.36f - (if (weapon.weaponClass == WeaponClass.PISTOL) w * 0.04f else 0f)
        val ry = cy - receiverH * 0.52f

        // 1. Stock (not on pistol)
        if (weapon.weaponClass != WeaponClass.PISTOL) {
            val stockLen = if (weapon.weaponClass == WeaponClass.SNIPER) w * 0.22f else w * 0.18f
            val stockPath = Path().apply {
                moveTo(rx, ry + receiverH * 0.14f)
                lineTo(rx - stockLen, ry + receiverH * 0.08f)
                lineTo(rx - stockLen, ry + receiverH * 1.15f)
                lineTo(rx - stockLen * 0.78f, ry + receiverH * 1.15f)
                lineTo(rx, ry + receiverH * 0.72f)
                close()
            }
            drawPath(stockPath, accent)
            drawPath(stockPath, darkSteel, style = Stroke(width = 2.4f))
        }

        // 2. Pistol Grip
        val gripPath = Path().apply {
            moveTo(rx + receiverW * 0.12f, ry + receiverH * 0.85f)
            lineTo(rx + receiverW * 0.26f, ry + receiverH * 0.85f)
            lineTo(rx + receiverW * 0.18f, ry + receiverH * 2.05f)
            lineTo(rx + receiverW * 0.02f, ry + receiverH * 1.98f)
            close()
        }
        drawPath(gripPath, darkSteel)

        // 3. Handguard & Barrel
        val hgLen = when (weapon.weaponClass) {
            WeaponClass.SNIPER -> w * 0.34f
            WeaponClass.SMG -> w * 0.16f
            WeaponClass.PISTOL -> w * 0.12f
            WeaponClass.SHOTGUN -> w * 0.28f
            else -> w * 0.23f
        }
        val hgStart = rx + receiverW * 0.88f
        drawRoundRect(
            color = accent,
            topLeft = Offset(hgStart, ry + receiverH * 0.14f),
            size = Size(hgLen * 0.65f, receiverH * 0.66f),
            cornerRadius = CornerRadius(5f, 5f)
        )
        // Barrel tube
        val barrelEnd = hgStart + hgLen
        drawRoundRect(
            color = darkSteel,
            topLeft = Offset(hgStart + hgLen * 0.45f, ry + receiverH * 0.24f),
            size = Size(hgLen * 0.55f, receiverH * 0.24f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        // 4. Muzzle Attachment
        when (build.muzzleId) {
            "muzzle_supp" -> {
                drawRoundRect(
                    color = Color(0xFF101318),
                    topLeft = Offset(barrelEnd - 2f, ry + receiverH * 0.14f),
                    size = Size(w * 0.085f, receiverH * 0.44f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
            }
            "muzzle_mono" -> {
                drawRoundRect(
                    color = Color(0xFF101318),
                    topLeft = Offset(barrelEnd - 2f, ry + receiverH * 0.10f),
                    size = Size(w * 0.115f, receiverH * 0.52f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawLine(Color(0xFFFFA726), Offset(barrelEnd + w * 0.02f, ry + receiverH * 0.16f), Offset(barrelEnd + w * 0.02f, ry + receiverH * 0.56f), strokeWidth = 2f)
            }
            "muzzle_brake" -> {
                drawRoundRect(
                    color = metalEdge,
                    topLeft = Offset(barrelEnd - 2f, ry + receiverH * 0.12f),
                    size = Size(w * 0.05f, receiverH * 0.48f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRect(darkSteel, Offset(barrelEnd + w * 0.01f, ry + receiverH * 0.18f), Size(4f, receiverH * 0.36f))
                drawRect(darkSteel, Offset(barrelEnd + w * 0.028f, ry + receiverH * 0.18f), Size(4f, receiverH * 0.36f))
            }
        }

        // 5. Magazine Attachment
        val magStart = rx + receiverW * 0.48f
        val magH = when (build.magId) {
            "mag_ext" -> receiverH * 1.95f
            "mag_fast" -> receiverH * 1.45f
            "mag_ap" -> receiverH * 1.25f
            else -> receiverH * 1.38f
        }
        val magColor = if (build.magId == "mag_ap") Color(0xFFB45309) else darkSteel
        val magPath = Path().apply {
            moveTo(magStart, ry + receiverH * 0.85f)
            lineTo(magStart + receiverW * 0.18f, ry + receiverH * 0.85f)
            lineTo(magStart + receiverW * 0.25f, ry + receiverH * 0.85f + magH)
            lineTo(magStart + receiverW * 0.06f, ry + receiverH * 0.85f + magH)
            close()
        }
        drawPath(magPath, magColor)
        if (build.magId == "mag_fast") {
            drawRoundRect(Color(0xFF29B6F6), Offset(magStart + receiverW * 0.05f, ry + receiverH * 0.85f + magH * 0.65f), Size(receiverW * 0.20f, 6f), CornerRadius(2f, 2f))
        }

        // 6. Underbarrel Attachment
        val ubX = hgStart + hgLen * 0.26f
        val ubY = ry + receiverH * 0.80f
        when (build.underbarrelId) {
            "ub_vert" -> {
                drawRoundRect(darkSteel, Offset(ubX, ubY), Size(receiverW * 0.11f, receiverH * 0.98f), CornerRadius(4f, 4f))
            }
            "ub_angled" -> {
                val p = Path().apply {
                    moveTo(ubX - 6f, ubY)
                    lineTo(ubX + receiverW * 0.22f, ubY)
                    lineTo(ubX + receiverW * 0.12f, ubY + receiverH * 0.56f)
                    lineTo(ubX - 2f, ubY + receiverH * 0.36f)
                    close()
                }
                drawPath(p, darkSteel)
            }
            "ub_laser" -> {
                val lc = ub.laserColor ?: Color(0xFF4ADE80)
                drawRoundRect(darkSteel, Offset(ubX, ubY - 2f), Size(receiverW * 0.16f, receiverH * 0.32f), CornerRadius(3f, 3f))
                drawLine(lc.copy(alpha = 0.65f), Offset(ubX + receiverW * 0.16f, ubY + receiverH * 0.14f), Offset(w * 0.98f, ubY + receiverH * 0.14f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            }
        }

        // 7. Main Receiver Body (with active Camo finish!)
        drawRoundRect(
            color = primary,
            topLeft = Offset(rx, ry),
            size = Size(receiverW, receiverH),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = Color(0xAA0A0D12),
            topLeft = Offset(rx, ry),
            size = Size(receiverW, receiverH),
            cornerRadius = CornerRadius(8f, 8f),
            style = Stroke(width = 2.6f)
        )
        // Top Picatinny Rail
        drawRect(darkSteel, Offset(rx + receiverW * 0.08f, ry - 5f), Size(receiverW * 0.78f, 7f))
        // Animated Specular Highlight across receiver
        val shineX = rx + shimmer * receiverW
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                startX = shineX - 30f,
                endX = shineX + 30f
            ),
            start = Offset(rx + 6f, ry + 5f),
            end = Offset(rx + receiverW - 6f, ry + 5f),
            strokeWidth = 3f
        )

        // 8. Optic Attachment mounted cleanly on top rail!
        val optX = rx + receiverW * 0.28f
        val optY = ry - 5f
        when (build.opticId) {
            "optic_reddot" -> {
                drawRoundRect(darkSteel, Offset(optX, optY - receiverH * 0.42f), Size(receiverW * 0.24f, receiverH * 0.44f), CornerRadius(5f, 5f))
                drawCircle(Color(0xFFFF3D00), radius = 4f, center = Offset(optX + receiverW * 0.12f, optY - receiverH * 0.20f))
            }
            "optic_holo" -> {
                drawRoundRect(darkSteel, Offset(optX - 4f, optY - receiverH * 0.50f), Size(receiverW * 0.32f, receiverH * 0.52f), CornerRadius(5f, 5f))
                drawRect(Color(0x3364E1FF), Offset(optX + 2f, optY - receiverH * 0.42f), Size(receiverW * 0.20f, receiverH * 0.32f))
                drawCircle(Color(0xFFFF5252), radius = 3.5f, center = Offset(optX + receiverW * 0.12f, optY - receiverH * 0.25f))
            }
            "optic_3x" -> {
                drawRoundRect(darkSteel, Offset(optX - 10f, optY - receiverH * 0.52f), Size(receiverW * 0.44f, receiverH * 0.36f), CornerRadius(6f, 6f))
                drawRect(accent, Offset(optX + 4f, optY - receiverH * 0.20f), Size(receiverW * 0.18f, receiverH * 0.22f))
                drawLine(Color(0xFF29B6F6), Offset(optX + receiverW * 0.34f - 10f, optY - receiverH * 0.50f), Offset(optX + receiverW * 0.34f - 10f, optY - receiverH * 0.18f), strokeWidth = 3f)
            }
            "optic_6x" -> {
                drawRoundRect(darkSteel, Offset(optX - 24f, optY - receiverH * 0.58f), Size(receiverW * 0.66f, receiverH * 0.38f), CornerRadius(6f, 6f))
                drawRoundRect(darkSteel, Offset(optX + receiverW * 0.32f - 10f, optY - receiverH * 0.66f), Size(receiverW * 0.16f, receiverH * 0.54f), CornerRadius(4f, 4f))
                drawRect(accent, Offset(optX + 2f, optY - receiverH * 0.22f), Size(receiverW * 0.26f, receiverH * 0.24f))
            }
            else -> {
                drawRect(darkSteel, Offset(optX, optY - receiverH * 0.24f), Size(8f, receiverH * 0.26f))
                drawRect(darkSteel, Offset(barrelEnd - 16f, ry - receiverH * 0.18f), Size(7f, receiverH * 0.34f))
            }
        }
    }
}
