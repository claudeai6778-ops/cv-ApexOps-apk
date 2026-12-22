package com.example.game.render

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.engine.CombatActor
import com.example.game.engine.FpsEngine
import com.example.game.model.CrosshairStyle
import com.example.game.model.GameCatalog
import com.example.game.model.GameMode
import com.example.game.model.WeaponClass
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    isFakeBoldText = true
}

/**
 * Full-screen landscape renderer drawn on top of Jetpack Compose Canvas:
 * 1. Raycasted 3D world framebuffer bitmap
 * 2. Depth-sorted articulated realistic human operators (properly Z-occluded by walls!)
 * 3. World VFX (bullet tracers, sparks, smoke, grenades, floating damage numbers)
 * 4. First-person weapon & tactical gloved hands viewmodel with visible Gunsmith attachments
 * 5. ADS optic scopes (Red Dot, Holo, 3x Tactical, 6x Sniper Mil-Dot)
 * 6. Dynamic crosshair, hitmarker, directional damage arcs, vignettes, and tactical radar
 */
fun DrawScope.drawFpsFrame(engine: FpsEngine) {
    val w = size.width
    val h = size.height
    if (w < 10f || h < 10f) return

    val p = engine.localPlayer
    val fov = engine.currentFovRadians()
    val planeScale = tan(fov * 0.5f)
    val dirX = cos(p.yaw)
    val dirY = sin(p.yaw)
    val planeX = -dirY * planeScale
    val planeY = dirX * planeScale
    val horizon = engine.horizonPixelY(h)
    val zBuf = engine.zBuffer
    val fbW = engine.fbWidth

    val shakeX = if (engine.screenShake > 0f) (sin(engine.frameVersion * 1.7f) * engine.screenShake * 11f) else 0f
    val shakeY = if (engine.screenShake > 0f) (cos(engine.frameVersion * 2.3f) * engine.screenShake * 9f) else 0f

    withTransform({
        translate(left = shakeX, top = shakeY)
        if (engine.slideTilt > 0.01f) {
            rotate(degrees = -5.5f * engine.slideTilt, pivot = Offset(w * 0.5f, h * 0.5f))
        }
    }) {
        // 1. 3D Textured World Bitmap
        drawImage(
            image = engine.worldBitmap.asImageBitmap(),
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(engine.worldBitmap.width, engine.worldBitmap.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(w.toInt(), h.toInt()),
            filterQuality = if (engine.settings.graphicsQuality.textureDetail >= 2) FilterQuality.Medium else FilterQuality.Low
        )

        // Helper: project 3D world point (wx, wy, wz) to screen coords + depth
        fun project(wx: Float, wy: Float, wz: Float): Triple<Float, Float, Float>? {
            val rx = wx - p.x
            val ry = wy - p.y
            val invDet = 1f / (planeX * dirY - dirX * planeY)
            val tx = invDet * (dirY * rx - dirX * ry)
            val ty = invDet * (-planeY * rx + planeX * ry)
            if (ty <= 0.14f) return null
            val sx = (w * 0.5f) * (1f + tx / ty)
            val eyeZ = engine.currentEyeHeight + p.z
            val sy = horizon - ((wz - eyeZ) / ty) * (h * 0.90f)
            return Triple(sx, sy, ty)
        }

        // 2. Depth-sorted realistic human operators
        val sortedActors = engine.actors
            .filter { it.id != p.id && (it.alive || it.deathAnim < 0.98f) }
            .mapNotNull { actor ->
                val proj = project(actor.x, actor.y, actor.z) ?: return@mapNotNull null
                val depth = proj.third
                val zIdx = ((proj.first / w) * fbW).toInt().coerceIn(0, fbW - 1)
                // Broad center occlusion check (also allow peeking shoulders)
                val zLeft = (zIdx - 4).coerceAtLeast(0)
                val zRight = (zIdx + 4).coerceAtMost(fbW - 1)
                val visible = depth < zBuf[zIdx] + 0.18f || depth < zBuf[zLeft] + 0.18f || depth < zBuf[zRight] + 0.18f
                if (!visible) return@mapNotNull null
                Triple(actor, proj, depth)
            }
            .sortedByDescending { it.third }

        for ((actor, proj, depth) in sortedActors) {
            drawHumanOperator(
                actor = actor,
                screenX = proj.first,
                footY = proj.second,
                depth = depth,
                viewH = h,
                isAlly = engine.gameMode == GameMode.TDM && actor.team == p.team,
                fogDensity = engine.map.fogDensity,
                fogColor = Color(engine.map.fogColor),
                showHealth = actor.alive && (actor.hp < actor.maxHp || depth < 12f)
            )
        }

        // 3. World VFX: Grenades, Tracers, Particles, Floating Damage
        for (g in engine.grenades) {
            val pr = project(g.x, g.y, g.z) ?: continue
            val zIdx = ((pr.first / w) * fbW).toInt().coerceIn(0, fbW - 1)
            if (pr.third > zBuf[zIdx] + 0.1f) continue
            val r = (h * 0.032f / pr.third).coerceIn(4f, 18f)
            // Body + blinking red danger beacon
            drawCircle(Color(0xFF2B332C), radius = r, center = Offset(pr.first, pr.second))
            val blink = sin(g.fuse * 24f) > 0f
            drawCircle(if (blink) Color(0xFFFF3D00) else Color(0xFFFFAB40), radius = r * 0.48f, center = Offset(pr.first, pr.second - r * 0.4f))
            drawCircle(Color(0x33FF5722), radius = r * 2.2f, center = Offset(pr.first, pr.second))
        }

        for (tr in engine.tracers) {
            val a = project(tr.startX, tr.startY, tr.startZ) ?: continue
            val b = project(tr.endX, tr.endY, tr.endZ) ?: continue
            val alpha = (tr.life / tr.maxLife).coerceIn(0f, 1f)
            drawLine(
                color = Color(tr.color).copy(alpha = alpha * 0.9f),
                start = Offset(a.first, a.second),
                end = Offset(b.first, b.second),
                strokeWidth = (3.6f * alpha).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
        }

        for (pt in engine.particles) {
            val pr = project(pt.x, pt.y, pt.z) ?: continue
            val zIdx = ((pr.first / w) * fbW).toInt().coerceIn(0, fbW - 1)
            if (pr.third > zBuf[zIdx] + 0.12f) continue
            val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val rad = (h * pt.size / pr.third).coerceIn(2f, if (pt.isSmoke) 65f else 18f)
            drawCircle(
                color = Color(pt.color).copy(alpha = alpha * (if (pt.isSmoke) 0.48f else 0.92f)),
                radius = rad,
                center = Offset(pr.first, pr.second)
            )
        }

        for (fd in engine.floatingDamages) {
            val pr = project(fd.worldX, fd.worldY, fd.worldZ + (1f - fd.life / fd.maxLife) * 0.35f) ?: continue
            val alpha = (fd.life / fd.maxLife).coerceIn(0f, 1f)
            textPaint.color = if (fd.headshot) {
                android.graphics.Color.argb((alpha * 255).toInt(), 255, 214, 64)
            } else {
                android.graphics.Color.argb((alpha * 255).toInt(), 255, 255, 255)
            }
            textPaint.textSize = if (fd.headshot) h * 0.044f else h * 0.034f
            drawContext.canvas.nativeCanvas.drawText(
                if (fd.headshot) "${fd.amount}!" else "${fd.amount}",
                pr.first,
                pr.second,
                textPaint
            )
        }
    }

    // 4. First-Person Brass Shell Casings
    for (sc in engine.shellCasings) {
        val sx = sc.screenX * w
        val sy = sc.screenY * h
        rotate(degrees = Math.toDegrees(sc.angle.toDouble()).toFloat(), pivot = Offset(sx, sy)) {
            drawRoundRect(
                color = Color(0xFFD9A441).copy(alpha = (sc.life / 0.55f).coerceIn(0f, 1f)),
                topLeft = Offset(sx - 9f, sy - 3.5f),
                size = Size(18f, 7f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }

    // 5. Sniper 6x / 3x Scope Full Overlay vs First-Person Gun Viewmodel
    val opticId = engine.activeBuild.opticId
    val showFullScope = engine.adsAmount > 0.72f && opticId == "optic_6x"

    if (showFullScope) {
        drawSniperScopeOverlay(w, h)
    } else if (p.alive) {
        drawFirstPersonWeapon(engine, w, h)
    }

    // 6. Dynamic Crosshair & Hitmarker
    if (!showFullScope && p.alive) {
        drawCrosshairAndHitmarker(engine, w, h)
    }

    // 7. Directional Damage Arcs & Screen Vignettes
    drawCombatVignettes(engine, w, h)

    // 8. Top-Left Tactical Radar Minimap
    drawRadarMinimap(engine, w, h)
}

/**
 * Draws an anatomically proportioned, articulated, CODM-style realistic human tactical operator
 * with helmet/NVG, skull/visor face, broad armored plate carrier, pouches, team chevrons,
 * articulated arms holding a rifle, knee-padded legs, run/strafe stride, flinch, and death collapse!
 */
private fun DrawScope.drawHumanOperator(
    actor: CombatActor,
    screenX: Float,
    footY: Float,
    depth: Float,
    viewH: Float,
    isAlly: Boolean,
    fogDensity: Float,
    fogColor: Color,
    showHealth: Boolean
) {
    val op = GameCatalog.operatorById(actor.operatorId)
    val baseHeight = (viewH * 0.88f / depth).coerceIn(18f, viewH * 1.4f)
    val crouchScale = if (actor.crouching) 0.76f else 1.0f
    val collapse = actor.deathAnim
    val bodyH = baseHeight * crouchScale * (1f - collapse * 0.62f)
    val bodyW = baseHeight * 0.34f
    val sway = if (actor.moveSpeed > 0.3f && actor.alive) sin(actor.stridePhase) * bodyW * 0.14f else 0f
    val bob = if (actor.moveSpeed > 0.3f && actor.alive) abs(cos(actor.stridePhase)) * bodyH * 0.03f else 0f

    val fogAmt = (1f - kotlin.math.exp(-depth * fogDensity * 0.85f)).coerceIn(0f, 0.72f)
    fun tint(hex: Int): Color {
        val c = Color(hex)
        return Color(
            red = c.red * (1f - fogAmt) + fogColor.red * fogAmt,
            green = c.green * (1f - fogAmt) + fogColor.green * fogAmt,
            blue = c.blue * (1f - fogAmt) + fogColor.blue * fogAmt,
            alpha = if (actor.alive) 1f else (1f - collapse * 0.65f).coerceAtLeast(0.15f)
        )
    }

    val teamAccent = if (isAlly) Color(0xFF29B6F6) else Color(0xFFEF5350)
    val hitTint = actor.hitFlinch > 0.2f
    val uniformCol = if (hitTint) Color(0xFFFFD6D6) else tint(op.uniformColor)
    val vestCol = if (hitTint) Color(0xFFFFB2B2) else tint(op.vestColor)
    val helmetCol = tint(op.helmetColor)
    val skinCol = tint(op.skinTone)
    val visorCol = tint(op.visorColor)
    val darkGear = tint(0xFF14181D.toInt())

    val cx = screenX + (if (actor.hitFlinch > 0.1f) bodyW * 0.12f * actor.hitFlinch else 0f)
    val feetY = footY + (if (collapse > 0f) baseHeight * 0.08f * collapse else 0f)

    // Grounded Contact Shadow
    drawOval(
        color = Color(0x66000000),
        topLeft = Offset(cx - bodyW * 0.75f, feetY - bodyH * 0.05f),
        size = Size(bodyW * 1.5f, (bodyH * 0.11f).coerceAtLeast(4f))
    )

    withTransform({
        if (collapse > 0.01f) {
            rotate(degrees = 78f * collapse, pivot = Offset(cx, feetY))
        }
    }) {
        val hipY = feetY - bodyH * 0.44f - bob
        val shoulderY = feetY - bodyH * 0.76f - bob
        val headCenterY = feetY - bodyH * 0.87f - bob
        val headR = (bodyW * 0.28f).coerceAtLeast(3f)

        // Legs + Tactical Boots + Kneepads with Run Stride Animation
        val legThick = (bodyW * 0.25f).coerceAtLeast(2.5f)
        val leftKneeX = cx - bodyW * 0.22f - sway * 0.5f
        val rightKneeX = cx + bodyW * 0.22f + sway * 0.5f
        val leftFootY = feetY - (if (actor.moveSpeed > 0.3f) maxOf(0f, sin(actor.stridePhase)) * bodyH * 0.08f else 0f)
        val rightFootY = feetY - (if (actor.moveSpeed > 0.3f) maxOf(0f, -sin(actor.stridePhase)) * bodyH * 0.08f else 0f)

        // Left Leg
        drawLine(uniformCol, Offset(cx - bodyW * 0.18f, hipY), Offset(leftKneeX, leftFootY), strokeWidth = legThick, cap = StrokeCap.Round)
        drawOval(darkGear, Offset(leftKneeX - legThick * 0.45f, (hipY + leftFootY) * 0.5f - legThick * 0.25f), Size(legThick * 0.9f, legThick * 0.55f)) // kneepad
        drawRoundRect(darkGear, Offset(leftKneeX - legThick * 0.55f, leftFootY - legThick * 0.32f), Size(legThick * 1.15f, legThick * 0.5f), CornerRadius(3f, 3f)) // boot

        // Right Leg
        drawLine(uniformCol, Offset(cx + bodyW * 0.18f, hipY), Offset(rightKneeX, rightFootY), strokeWidth = legThick, cap = StrokeCap.Round)
        drawOval(darkGear, Offset(rightKneeX - legThick * 0.45f, (hipY + rightFootY) * 0.5f - legThick * 0.25f), Size(legThick * 0.9f, legThick * 0.55f))
        drawRoundRect(darkGear, Offset(rightKneeX - legThick * 0.55f, rightFootY - legThick * 0.32f), Size(legThick * 1.15f, legThick * 0.5f), CornerRadius(3f, 3f))

        // Tactical Battle Belt
        drawRoundRect(darkGear, Offset(cx - bodyW * 0.42f, hipY - bodyH * 0.03f), Size(bodyW * 0.84f, bodyH * 0.065f), CornerRadius(2f, 2f))

        // Broad Armored Torso + Shoulders
        val torsoPath = Path().apply {
            moveTo(cx - bodyW * 0.56f, shoulderY + bodyH * 0.03f)
            lineTo(cx + bodyW * 0.56f, shoulderY + bodyH * 0.03f)
            lineTo(cx + bodyW * 0.40f, hipY)
            lineTo(cx - bodyW * 0.40f, hipY)
            close()
        }
        drawPath(torsoPath, uniformCol)

        // Armored Plate Carrier Vest + 3 Mag Pouches
        drawRoundRect(
            color = vestCol,
            topLeft = Offset(cx - bodyW * 0.36f, shoulderY + bodyH * 0.04f),
            size = Size(bodyW * 0.72f, (hipY - shoulderY) * 0.82f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        val pouchW = bodyW * 0.16f
        for (i in -1..1) {
            drawRoundRect(
                color = darkGear,
                topLeft = Offset(cx + i * (pouchW * 1.25f) - pouchW * 0.5f, hipY - bodyH * 0.14f),
                size = Size(pouchW, bodyH * 0.10f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
        // Subtle Shoulder Team Patches
        drawRect(teamAccent, Offset(cx - bodyW * 0.54f, shoulderY + bodyH * 0.06f), Size(bodyW * 0.10f, bodyH * 0.04f))
        drawRect(teamAccent, Offset(cx + bodyW * 0.44f, shoulderY + bodyH * 0.06f), Size(bodyW * 0.10f, bodyH * 0.04f))

        // Neck & Realistic Head
        drawRect(skinCol, Offset(cx - headR * 0.45f, shoulderY - headR * 0.3f), Size(headR * 0.9f, headR * 0.7f))
        drawCircle(skinCol, radius = headR * 0.88f, center = Offset(cx, headCenterY))

        // Operator Mask / Skull Balaclava / Respirator
        if (op.id == "op_ghost") {
            drawOval(darkGear, Offset(cx - headR * 0.82f, headCenterY - headR * 0.05f), Size(headR * 1.64f, headR * 0.95f))
            // Crisp skull jaw print
            drawOval(Color(0xFFE0E0E0).copy(alpha = 1f - fogAmt * 0.6f), Offset(cx - headR * 0.42f, headCenterY + headR * 0.25f), Size(headR * 0.84f, headR * 0.44f))
        } else if (op.id == "op_reaper") {
            // Respirator half mask
            drawOval(darkGear, Offset(cx - headR * 0.68f, headCenterY + headR * 0.05f), Size(headR * 1.36f, headR * 0.82f))
            drawCircle(Color(0xFF454E56), radius = headR * 0.28f, center = Offset(cx, headCenterY + headR * 0.46f))
        }

        // Tactical Goggles / Visor
        drawRoundRect(visorCol, Offset(cx - headR * 0.78f, headCenterY - headR * 0.36f), Size(headR * 1.56f, headR * 0.44f), CornerRadius(3f, 3f))
        drawLine(Color.White.copy(alpha = 0.42f), Offset(cx - headR * 0.55f, headCenterY - headR * 0.24f), Offset(cx + headR * 0.15f, headCenterY - headR * 0.24f), strokeWidth = (headR * 0.12f).coerceAtLeast(1f))

        // Ballistic Tactical Helmet + Comms Headset + NVG Mount
        drawArc(
            color = helmetCol,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cx - headR * 1.08f, headCenterY - headR * 1.24f),
            size = Size(headR * 2.16f, headR * 1.90f)
        )
        // Headset Earcups
        drawRoundRect(darkGear, Offset(cx - headR * 1.15f, headCenterY - headR * 0.28f), Size(headR * 0.32f, headR * 0.62f), CornerRadius(2f, 2f))
        drawRoundRect(darkGear, Offset(cx + headR * 0.83f, headCenterY - headR * 0.28f), Size(headR * 0.32f, headR * 0.62f), CornerRadius(2f, 2f))
        // NVG Bracket
        drawRect(darkGear, Offset(cx - headR * 0.24f, headCenterY - headR * 1.02f), Size(headR * 0.48f, headR * 0.45f))

        // Articulated Arms holding Tactical Rifle aimed forward
        val armThick = (bodyW * 0.18f).coerceAtLeast(2f)
        val gunY = shoulderY + bodyH * 0.16f
        val gunX = cx + bodyW * 0.12f
        drawLine(uniformCol, Offset(cx - bodyW * 0.50f, shoulderY + bodyH * 0.08f), Offset(gunX - bodyW * 0.08f, gunY + bodyH * 0.03f), strokeWidth = armThick, cap = StrokeCap.Round)
        drawLine(uniformCol, Offset(cx + bodyW * 0.50f, shoulderY + bodyH * 0.08f), Offset(gunX + bodyW * 0.12f, gunY + bodyH * 0.02f), strokeWidth = armThick, cap = StrokeCap.Round)

        // Enemy's Weapon Silhouette + Barrel
        drawRoundRect(Color(0xFF14181F), Offset(gunX - bodyW * 0.22f, gunY - bodyH * 0.035f), Size(bodyW * 0.62f, bodyH * 0.07f), CornerRadius(2f, 2f))
        drawCircle(Color(0xFF0A0C10), radius = (bodyW * 0.07f).coerceAtLeast(1.8f), center = Offset(gunX + bodyW * 0.18f, gunY))

        // Muzzle Flash Burst when firing!
        if (actor.muzzleFlashTimer > 0f && actor.alive) {
            val fr = (bodyW * 0.36f).coerceAtLeast(6f)
            drawCircle(Color(0x66FF9800), radius = fr * 1.55f, center = Offset(gunX + bodyW * 0.18f, gunY))
            drawCircle(Color(0xFFFFEB3B), radius = fr * 0.65f, center = Offset(gunX + bodyW * 0.18f, gunY))
            drawCircle(Color.White, radius = fr * 0.30f, center = Offset(gunX + bodyW * 0.18f, gunY))
        }

        // Team Marker Chevron & Health Bar
        if (showHealth) {
            val barW = (bodyW * 1.25f).coerceIn(28f, 76f)
            val barH = 5f
            val barTop = headCenterY - headR * 1.95f
            drawRect(Color(0xAA000000), Offset(cx - barW * 0.5f, barTop), Size(barW, barH))
            val pct = (actor.hp.toFloat() / actor.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            drawRect(teamAccent, Offset(cx - barW * 0.5f, barTop), Size(barW * pct, barH))

            // Diamond chevron above allies/enemies
            val chevY = barTop - 10f
            val chevPath = Path().apply {
                moveTo(cx, chevY + 7f)
                lineTo(cx - 6f, chevY)
                lineTo(cx + 6f, chevY)
                close()
            }
            drawPath(chevPath, teamAccent)
        }
    }
}

/**
 * Detailed animated first-person weapon & gloved tactical hands viewmodel.
 * Dynamically displays equipped Gunsmith attachments: Optic, Suppressor/Brake, Foregrip, Laser, Extended Mag, Camo!
 */
private fun DrawScope.drawFirstPersonWeapon(engine: FpsEngine, w: Float, h: Float) {
    val build = engine.activeBuild
    val wDef = GameCatalog.weaponById(build.weaponId)
    val camo = GameCatalog.attachmentById(build.camoId)
    val gunBaseColor = camo.primaryColor ?: Color(0xFF28303A)
    val gunAccent = camo.accentColor ?: Color(0xFF475569)
    val ads = engine.adsAmount
    val kick = engine.fireKick
    val reloadProg = if (engine.reloadTimer > 0f) (1f - engine.reloadTimer / engine.reloadDuration) else 0f
    val reloadDip = if (engine.reloadTimer > 0f) sin(reloadProg * PI.toFloat()) * h * 0.24f else 0f
    val swapDip = engine.swapAnim * h * 0.72f
    val bobX = cos(engine.walkBobPhase * 0.5f) * 14f * engine.walkBobAmount * (1f - ads * 0.85f)
    val bobY = abs(sin(engine.walkBobPhase * 0.5f)) * 11f * engine.walkBobAmount * (1f - ads * 0.85f)
    val sprintTilt = if (engine.sprinting) -20f else 0f

    // Center weapon smoothly into ADS
    val anchorX = w * (0.69f - ads * 0.19f) + bobX
    val anchorY = h * (0.81f + ads * 0.04f) + bobY + reloadDip + swapDip + kick * h * 0.045f

    val laserColor = engine.activeStats.laserColor
    if (laserColor != null && engine.reloadTimer <= 0f) {
        drawLine(
            color = laserColor.copy(alpha = 0.28f + ads * 0.2f),
            start = Offset(anchorX - w * 0.04f, anchorY - h * 0.10f),
            end = Offset(w * 0.5f, h * 0.5f),
            strokeWidth = 2.4f
        )
        drawCircle(laserColor, radius = 4.2f, center = Offset(w * 0.5f, h * 0.5f))
    }

    withTransform({
        translate(left = anchorX, top = anchorY)
        rotate(degrees = sprintTilt + (if (engine.reloadTimer > 0f) -18f * sin(reloadProg * PI.toFloat()) else 0f) + kick * -4.5f)
    }) {
        val scale = (if (wDef.weaponClass == WeaponClass.PISTOL) 0.78f else 1.0f) * (1f + ads * 0.18f)
        val gw = w * 0.28f * scale
        val gh = h * 0.28f * scale

        // Back / Receiver Body
        val bodyPath = Path().apply {
            moveTo(-gw * 0.42f, -gh * 0.46f)
            lineTo(gw * 0.30f, -gh * 0.40f)
            lineTo(gw * 0.38f, gh * 0.55f)
            lineTo(-gw * 0.24f, gh * 0.55f)
            close()
        }
        drawPath(bodyPath, gunBaseColor)
        drawPath(bodyPath, Color(0xFF0A0D12), style = Stroke(width = 3f))

        // Upper Rail & Receiver Accent
        drawRoundRect(
            color = gunAccent,
            topLeft = Offset(-gw * 0.38f, -gh * 0.48f),
            size = Size(gw * 0.68f, gh * 0.22f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        // Metallic sheen edge
        drawLine(Color.White.copy(alpha = 0.22f), Offset(-gw * 0.36f, -gh * 0.45f), Offset(gw * 0.26f, -gh * 0.41f), strokeWidth = 2.5f)

        // Barrel extending forward toward center crosshair
        val barrelLen = if (wDef.weaponClass == WeaponClass.SNIPER) gw * 0.64f else gw * 0.48f
        drawRoundRect(
            color = Color(0xFF1A2029),
            topLeft = Offset(-gw * 0.56f, -gh * 0.66f),
            size = Size(barrelLen * 0.6f, gh * 0.22f),
            cornerRadius = CornerRadius(5f, 5f)
        )

        // Muzzle Attachment visibly drawn!
        when (build.muzzleId) {
            "muzzle_supp", "muzzle_mono" -> {
                val suppLen = if (build.muzzleId == "muzzle_mono") gh * 0.32f else gh * 0.22f
                drawRoundRect(Color(0xFF111419), Offset(-gw * 0.62f, -gh * 0.72f - suppLen * 0.4f), Size(gw * 0.22f, suppLen), CornerRadius(6f, 6f))
            }
            "muzzle_brake" -> {
                drawRoundRect(gunAccent, Offset(-gw * 0.61f, -gh * 0.70f), Size(gw * 0.20f, gh * 0.14f), CornerRadius(2f, 2f))
            }
        }

        // Foregrip Attachment visibly drawn!
        if (build.underbarrelId == "ub_vert" || build.underbarrelId == "ub_angled") {
            drawRoundRect(Color(0xFF171C23), Offset(-gw * 0.26f, -gh * 0.24f), Size(gw * 0.12f, gh * 0.34f), CornerRadius(4f, 4f))
        }

        // Extended Mag Attachment visibly drops down during reload!
        val magDrop = if (engine.reloadTimer > 0f && reloadProg < 0.55f) sin(reloadProg / 0.55f * PI.toFloat()) * gh * 0.45f else 0f
        val magH = if (build.magId == "mag_ext") gh * 0.56f else gh * 0.38f
        drawRoundRect(Color(0xFF15191F), Offset(-gw * 0.16f, gh * 0.02f + magDrop), Size(gw * 0.14f, magH), CornerRadius(3f, 3f))

        // Optic Attachment visibly mounted on top rail!
        val opticY = -gh * 0.72f
        when (build.opticId) {
            "optic_reddot" -> {
                drawRoundRect(Color(0xFF11151B), Offset(-gw * 0.28f, opticY), Size(gw * 0.28f, gh * 0.24f), CornerRadius(6f, 6f), style = Stroke(width = 7f))
                drawRoundRect(Color(0x284ADE80), Offset(-gw * 0.28f, opticY), Size(gw * 0.28f, gh * 0.24f), CornerRadius(6f, 6f))
                drawCircle(Color(0xFFFF3D00), radius = 4.5f, center = Offset(-gw * 0.14f, opticY + gh * 0.12f))
            }
            "optic_holo" -> {
                drawRoundRect(Color(0xFF161C24), Offset(-gw * 0.32f, opticY - gh * 0.04f), Size(gw * 0.36f, gh * 0.28f), CornerRadius(5f, 5f), style = Stroke(width = 10f))
                drawCircle(Color(0xFFFF4D4D), radius = 12f, center = Offset(-gw * 0.14f, opticY + gh * 0.10f), style = Stroke(width = 2.2f))
                drawCircle(Color(0xFFFF4D4D), radius = 3f, center = Offset(-gw * 0.14f, opticY + gh * 0.10f))
            }
            "optic_3x" -> {
                drawCircle(Color(0xFF11151B), radius = gh * 0.22f, center = Offset(-gw * 0.14f, opticY + gh * 0.06f))
                drawCircle(Color(0x3329B6F6), radius = gh * 0.17f, center = Offset(-gw * 0.14f, opticY + gh * 0.06f))
                drawCircle(Color(0xFFFFCA28), radius = 3.5f, center = Offset(-gw * 0.14f, opticY + gh * 0.06f))
            }
            "optic_6x" -> {
                drawCircle(Color(0xFF0E1218), radius = gh * 0.26f, center = Offset(-gw * 0.14f, opticY + gh * 0.04f))
                drawCircle(Color(0xFF18222F), radius = gh * 0.20f, center = Offset(-gw * 0.14f, opticY + gh * 0.04f))
            }
            else -> {
                // Crisp Iron Sight Front Post
                drawRect(Color(0xFF14181F), Offset(-gw * 0.18f, -gh * 0.60f), Size(gw * 0.08f, gh * 0.14f))
                drawRect(Color(0xFF4ADE80), Offset(-gw * 0.155f, -gh * 0.62f), Size(gw * 0.03f, gh * 0.05f))
            }
        }

        // Gloved Tactical Hands gripping the weapon
        val gloveColor = Color(0xFF23272E)
        val gloveSeam = Color(0xFF3E4552)
        // Right firing hand
        drawRoundRect(gloveColor, Offset(gw * 0.04f, gh * 0.05f), Size(gw * 0.28f, gh * 0.42f), CornerRadius(14f, 14f))
        drawLine(gloveSeam, Offset(gw * 0.08f, gh * 0.18f), Offset(gw * 0.28f, gh * 0.18f), strokeWidth = 3f)
        // Left support forearm & hand
        drawRoundRect(gloveColor, Offset(-gw * 0.46f, gh * 0.12f), Size(gw * 0.26f, gh * 0.46f), CornerRadius(14f, 14f))

        // First-Person Muzzle Flash Burst
        if (engine.localPlayer.muzzleFlashTimer > 0f && !engine.activeStats.suppressed) {
            val fx = -gw * 0.48f
            val fy = -gh * 0.68f
            val fr = gw * 0.34f * (0.7f + kick * 0.4f)
            drawCircle(Color(0x66FF9800), radius = fr * 1.4f, center = Offset(fx, fy))
            val star = Path().apply {
                for (i in 0 until 8) {
                    val ang = i * (PI / 4.0) + engine.frameVersion * 0.4
                    val rad = if (i % 2 == 0) fr else fr * 0.36f
                    val px = fx + cos(ang).toFloat() * rad
                    val py = fy + sin(ang).toFloat() * rad
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(star, Color(0xFFFFE066))
            drawCircle(Color.White, radius = fr * 0.28f, center = Offset(fx, fy))
        }
    }
}

private fun DrawScope.drawSniperScopeOverlay(w: Float, h: Float) {
    val cx = w * 0.5f
    val cy = h * 0.5f
    val scopeR = h * 0.44f
    // Dark outer vignette mask using thick radial stroke + bars
    drawRect(Color(0xF5000000), Offset.Zero, Size(cx - scopeR, h))
    drawRect(Color(0xF5000000), Offset(cx + scopeR, 0f), Size(w - (cx + scopeR), h))
    drawCircle(
        color = Color(0xF5000000),
        radius = scopeR + h * 0.30f,
        center = Offset(cx, cy),
        style = Stroke(width = h * 0.60f)
    )
    drawCircle(Color(0xFF0A0D12), radius = scopeR, center = Offset(cx, cy), style = Stroke(width = 14f))
    drawCircle(Color(0x4464E1FF), radius = scopeR - 8f, center = Offset(cx, cy), style = Stroke(width = 2f))

    // Mil-dot crosshairs
    drawLine(Color(0xDD000000), Offset(cx - scopeR, cy), Offset(cx + scopeR, cy), strokeWidth = 2.6f)
    drawLine(Color(0xDD000000), Offset(cx, cy - scopeR), Offset(cx, cy + scopeR), strokeWidth = 2.6f)
    for (i in 1..4) {
        val off = i * (scopeR * 0.16f)
        drawLine(Color.Black, Offset(cx - off, cy - 6f), Offset(cx - off, cy + 6f), strokeWidth = 2f)
        drawLine(Color.Black, Offset(cx + off, cy - 6f), Offset(cx + off, cy + 6f), strokeWidth = 2f)
        drawLine(Color.Black, Offset(cx - 6f, cy + off), Offset(cx + 6f, cy + off), strokeWidth = 2f)
    }
    drawCircle(Color(0xFFFF3D00), radius = 4f, center = Offset(cx, cy))
}

private fun DrawScope.drawCrosshairAndHitmarker(engine: FpsEngine, w: Float, h: Float) {
    val cx = w * 0.5f
    val cy = h * 0.5f
    val colors = GameCatalog.crosshairColors
    val chColor = colors[engine.settings.crosshairColorIndex.coerceIn(colors.indices)]
    val alpha = (1f - engine.adsAmount * 0.72f).coerceAtLeast(0.28f)
    val gap = (10f + engine.crosshairBloom * 14f + (engine.localPlayer.moveSpeed * 1.4f)) * (1f - engine.adsAmount * 0.65f)
    val len = 13f

    when (engine.settings.crosshairStyle) {
        CrosshairStyle.CROSS -> {
            val c = chColor.copy(alpha = alpha)
            drawLine(c, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 2.8f, cap = StrokeCap.Round)
            drawLine(c, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 2.8f, cap = StrokeCap.Round)
            drawLine(c, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 2.8f, cap = StrokeCap.Round)
            drawLine(c, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 2.8f, cap = StrokeCap.Round)
            drawCircle(c, radius = 2.2f, center = Offset(cx, cy))
        }
        CrosshairStyle.DOT -> {
            drawCircle(chColor.copy(alpha = 0.95f), radius = 4.2f, center = Offset(cx, cy))
            drawCircle(Color(0x88000000), radius = 6.2f, center = Offset(cx, cy), style = Stroke(width = 1.6f))
        }
        CrosshairStyle.CHEVRON -> {
            val c = chColor.copy(alpha = alpha)
            drawLine(c, Offset(cx - 12f, cy + 10f), Offset(cx, cy - 2f), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(c, Offset(cx + 12f, cy + 10f), Offset(cx, cy - 2f), strokeWidth = 3f, cap = StrokeCap.Round)
        }
    }

    // Crisp CODM X Hitmarker (White = Hit, Amber = Headshot, Red = Kill)
    if (engine.hitmarkerTimer > 0f) {
        val hmColor = when {
            engine.hitmarkerKill -> Color(0xFFFF3D00)
            engine.hitmarkerHeadshot -> Color(0xFFFFCA28)
            else -> Color.White
        }.copy(alpha = (engine.hitmarkerTimer / 0.22f).coerceIn(0f, 1f))
        val inner = 8f
        val outer = if (engine.hitmarkerKill) 26f else 20f
        val sw = if (engine.hitmarkerKill) 4.2f else 3.2f
        drawLine(hmColor, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(hmColor, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(hmColor, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(hmColor, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawCombatVignettes(engine: FpsEngine, w: Float, h: Float) {
    val hpPct = engine.localPlayer.hp.toFloat() / engine.localPlayer.maxHp.coerceAtLeast(1)
    val lowHpPulse = if (hpPct < 0.35f && engine.localPlayer.alive) (1f - hpPct / 0.35f) * 0.55f else 0f
    val dmgAlpha = maxOf(engine.damageFlash * 0.55f, lowHpPulse)
    if (dmgAlpha > 0.02f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0xFFDC2626).copy(alpha = dmgAlpha)),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.62f
            ),
            size = Size(w, h)
        )
    }

    if (engine.killFlash > 0.02f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0xFFFFA726).copy(alpha = engine.killFlash * 0.25f)),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.65f
            ),
            size = Size(w, h)
        )
    }

    // Directional Damage Arcs showing where shot came from
    val cx = w * 0.5f
    val cy = h * 0.5f
    val arcR = h * 0.32f
    for (ind in engine.damageIndicators) {
        val alpha = (ind.life / ind.maxLife).coerceIn(0f, 1f)
        val deg = Math.toDegrees(ind.relativeAngle.toDouble()).toFloat() - 90f
        drawArc(
            color = Color(0xFFFF2D2D).copy(alpha = alpha * 0.9f),
            startAngle = deg - 22f,
            sweepAngle = 44f,
            useCenter = false,
            topLeft = Offset(cx - arcR, cy - arcR),
            size = Size(arcR * 2f, arcR * 2f),
            style = Stroke(width = 10f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawRadarMinimap(engine: FpsEngine, w: Float, h: Float) {
    val mapSize = (h * 0.23f).coerceIn(96f, 152f)
    val marginLeft = w * 0.025f
    val marginTop = h * 0.045f
    val cell = mapSize / engine.map.width

    // Radar backing
    drawRoundRect(
        color = Color(0xBB0A0D12),
        topLeft = Offset(marginLeft, marginTop),
        size = Size(mapSize, mapSize),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = Color(0x88334059),
        topLeft = Offset(marginLeft, marginTop),
        size = Size(mapSize, mapSize),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 2f)
    )

    // Arena walls
    for (gy in 0 until engine.map.height) {
        for (gx in 0 until engine.map.width) {
            if (engine.map.isSolid(gx, gy)) {
                drawRect(
                    color = Color(0xAA4A5568),
                    topLeft = Offset(marginLeft + gx * cell, marginTop + gy * cell),
                    size = Size(cell + 0.5f, cell + 0.5f)
                )
            }
        }
    }

    // Actors on radar (allies always shown; enemies shown when firing or close)
    val p = engine.localPlayer
    for (a in engine.actors) {
        if (!a.alive || a.id == p.id) continue
        val ally = engine.gameMode == GameMode.TDM && a.team == p.team
        val dist = hypot(a.x - p.x, a.y - p.y)
        val visible = ally || a.muzzleFlashTimer > 0f || dist < 6.5f
        if (!visible) continue
        drawCircle(
            color = if (ally) Color(0xFF29B6F6) else Color(0xFFEF5350),
            radius = if (ally) 4.2f else 4.8f,
            center = Offset(marginLeft + a.x * cell, marginTop + a.y * cell)
        )
    }

    // Local Player Arrow & View Cone
    val px = marginLeft + p.x * cell
    val py = marginTop + p.y * cell
    val coneLen = cell * 3.4f
    val conePath = Path().apply {
        moveTo(px, py)
        lineTo(px + cos(p.yaw - 0.52f) * coneLen, py + sin(p.yaw - 0.52f) * coneLen)
        lineTo(px + cos(p.yaw + 0.52f) * coneLen, py + sin(p.yaw + 0.52f) * coneLen)
        close()
    }
    drawPath(conePath, Color(0x38FFA726))
    drawCircle(Color(0xFFFFCA28), radius = 4.6f, center = Offset(px, py))
}
