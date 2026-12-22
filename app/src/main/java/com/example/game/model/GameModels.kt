package com.example.game.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class NetworkMode(val label: String) {
    OFFLINE("OFFLINE"),
    ONLINE("ONLINE")
}

enum class GameMode(val label: String, val shortLabel: String, val defaultScoreLimit: Int) {
    TDM("TEAM DEATHMATCH", "TDM", 25),
    FFA("FREE-FOR-ALL", "FFA", 15)
}

enum class MapId(
    val displayName: String,
    val subtitle: String,
    val accentColor: Color
) {
    KILLHOUSE("KILLHOUSE", "Warehouse CQB Arena", Color(0xFFFFA726)),
    OUTPOST("OUTPOST", "Desert Tactical Compound", Color(0xFFE0B46B)),
    NIGHT_DOCK("NIGHT DOCK", "Rainy Harbor Terminal", Color(0xFF29B6F6))
}

enum class TeamSide {
    ALPHA,
    BRAVO
}

enum class GraphicsQuality(
    val label: String,
    val renderWidth: Int,
    val renderHeight: Int,
    val particlesEnabled: Boolean,
    val dynamicLight: Boolean,
    val textureDetail: Int
) {
    LOW("LOW", 280, 158, false, false, 0),
    MEDIUM("MEDIUM", 368, 207, true, false, 1),
    HIGH("HIGH", 448, 252, true, true, 1),
    ULTRA("ULTRA", 544, 306, true, true, 2)
}

enum class CrosshairStyle(val label: String) {
    CROSS("CROSS"),
    DOT("DOT"),
    CHEVRON("CHEVRON")
}

enum class BotDifficulty(
    val label: String,
    val accuracy: Float,
    val reactionSeconds: Float,
    val fireRateScale: Float,
    val moveSpeedScale: Float
) {
    ROOKIE("ROOKIE", 0.30f, 0.72f, 0.65f, 0.85f),
    VETERAN("VETERAN", 0.52f, 0.44f, 0.88f, 1.0f),
    ELITE("ELITE", 0.74f, 0.25f, 1.10f, 1.15f)
}

enum class WeaponClass(val label: String) {
    AR("ASSAULT"),
    SMG("SMG"),
    SHOTGUN("SHOTGUN"),
    SNIPER("SNIPER"),
    PISTOL("SIDEARM")
}

enum class AttachmentSlot(val label: String) {
    MUZZLE("MUZZLE"),
    OPTIC("OPTIC"),
    UNDERBARREL("UNDERBARREL"),
    MAGAZINE("MAGAZINE"),
    CAMO("CAMO")
}

data class OperatorDef(
    val id: String,
    val callsign: String,
    val role: String,
    val bio: String,
    @DrawableRes val portraitRes: Int,
    val helmetColor: Int,
    val vestColor: Int,
    val uniformColor: Int,
    val skinTone: Int,
    val visorColor: Int,
    val specialtyTag: String
)

data class AttachmentDef(
    val id: String,
    val slot: AttachmentSlot,
    val name: String,
    val shortCode: String,
    val damageDelta: Int = 0,
    val fireRateDelta: Int = 0,
    val accuracyDelta: Int = 0,
    val mobilityDelta: Int = 0,
    val rangeDelta: Int = 0,
    val controlDelta: Int = 0,
    val adsZoomMultiplier: Float = 1.0f,
    val magBonus: Int = 0,
    val reloadScale: Float = 1.0f,
    val spreadScale: Float = 1.0f,
    val recoilScale: Float = 1.0f,
    val isSuppressed: Boolean = false,
    val laserColor: Color? = null,
    val primaryColor: Color? = null,
    val accentColor: Color? = null
)

data class WeaponDef(
    val id: String,
    val name: String,
    val weaponClass: WeaponClass,
    val isSecondary: Boolean,
    val baseDamage: Float,
    val roundsPerMinute: Float,
    val baseMagSize: Int,
    val reserveMags: Int,
    val reloadSeconds: Float,
    val pelletsPerShot: Int,
    val baseSpread: Float,
    val baseRecoil: Float,
    val baseRange: Float,
    val adsTimeSeconds: Float,
    val moveSpeedFactor: Float,
    val automatic: Boolean,
    val defaultOpticId: String,
    val statDamage: Int,
    val statFireRate: Int,
    val statAccuracy: Int,
    val statMobility: Int,
    val statRange: Int,
    val statControl: Int
)

data class LethalDef(
    val id: String,
    val name: String,
    val description: String,
    val blastRadius: Float,
    val maxDamage: Float,
    val fuseSeconds: Float
)

data class PerkDef(
    val id: String,
    val name: String,
    val description: String,
    val speedBonus: Float = 1.0f,
    val reloadBonus: Float = 1.0f,
    val xpBonus: Float = 1.0f
)

data class WeaponBuild(
    val weaponId: String,
    val muzzleId: String = "muzzle_std",
    val opticId: String = "optic_iron",
    val underbarrelId: String = "ub_none",
    val magId: String = "mag_std",
    val camoId: String = "camo_black"
)

data class Loadout(
    val slotIndex: Int,
    val name: String,
    val primary: WeaponBuild,
    val secondary: WeaponBuild,
    val operatorId: String,
    val lethalId: String,
    val perkId: String
)

data class ComputedWeaponStats(
    val damage: Float,
    val rpm: Float,
    val magSize: Int,
    val reserveAmmo: Int,
    val reloadSeconds: Float,
    val spread: Float,
    val recoil: Float,
    val range: Float,
    val adsTimeSeconds: Float,
    val adsZoom: Float,
    val moveSpeedFactor: Float,
    val suppressed: Boolean,
    val laserColor: Color?,
    val statDamage: Int,
    val statFireRate: Int,
    val statAccuracy: Int,
    val statMobility: Int,
    val statRange: Int,
    val statControl: Int
)

data class HudButtonLayout(
    val fireX: Float = 0.87f,
    val fireY: Float = 0.72f,
    val adsX: Float = 0.76f,
    val adsY: Float = 0.56f,
    val reloadX: Float = 0.73f,
    val reloadY: Float = 0.82f,
    val jumpX: Float = 0.92f,
    val jumpY: Float = 0.44f,
    val crouchX: Float = 0.84f,
    val crouchY: Float = 0.88f,
    val grenadeX: Float = 0.64f,
    val grenadeY: Float = 0.82f,
    val swapX: Float = 0.54f,
    val swapY: Float = 0.88f,
    val joyX: Float = 0.14f,
    val joyY: Float = 0.73f
)

data class GameSettings(
    // Controls
    val hipSensitivity: Float = 1.0f,
    val adsSensitivity: Float = 0.65f,
    val joystickScale: Float = 1.0f,
    val buttonScale: Float = 1.0f,
    val buttonOpacity: Float = 0.82f,
    val autoSprint: Boolean = true,
    val aimAssist: Boolean = true,
    val invertY: Boolean = false,
    val swapFireAds: Boolean = false,
    val hudLayout: HudButtonLayout = HudButtonLayout(),
    // Graphics
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val targetFps: Int = 60,
    val fovDegrees: Float = 72f,
    val showParticles: Boolean = true,
    val showMuzzleLight: Boolean = true,
    val showFpsCounter: Boolean = true,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.CROSS,
    val crosshairColorIndex: Int = 0,
    // Audio & Gameplay
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.9f,
    val hitmarkerSound: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val botDifficulty: BotDifficulty = BotDifficulty.VETERAN,
    val autoReload: Boolean = true,
    val showDamageNumbers: Boolean = true
)

data class LocalCareerStats(
    val callsign: String = "GHOST-ACTUAL",
    val level: Int = 1,
    val xp: Int = 0,
    val kills: Int = 0,
    val deaths: Int = 0,
    val wins: Int = 0,
    val matches: Int = 0
) {
    val kdRatio: Float
        get() = if (deaths <= 0) kills.toFloat() else kills.toFloat() / deaths.toFloat()

    val xpInCurrentLevel: Int
        get() = xp % 1000

    val levelProgress: Float
        get() = xpInCurrentLevel / 1000f
}

object GameCatalog {
    val crosshairColors = listOf(
        Color(0xFF4ADE80), // Tactical Green
        Color(0xFFFFCA28), // Amber
        Color(0xFF64E1FF), // Cyan
        Color(0xFFFFFFFF), // White
        Color(0xFFFF5252)  // Crimson
    )

    val operators = listOf(
        OperatorDef(
            id = "op_ghost",
            callsign = "GHOST-7",
            role = "RECON ASSAULT",
            bio = "Former Task Force marksman specializing in night CQB breaches and suppressed engagements.",
            portraitRes = R.drawable.img_operator_ghost,
            helmetColor = 0xFF282E34.toInt(),
            vestColor = 0xFF343E32.toInt(),
            uniformColor = 0xFF23292D.toInt(),
            skinTone = 0xFFC59B7B.toInt(),
            visorColor = 0xFF182026.toInt(),
            specialtyTag = "STEALTH OPS"
        ),
        OperatorDef(
            id = "op_valkyrie",
            callsign = "VALKYRIE",
            role = "TACTICAL LEAD",
            bio = "Airborne field commander equipped with high-band comms gear and agile urban plate armor.",
            portraitRes = R.drawable.img_operator_valkyrie,
            helmetColor = 0xFF222A32.toInt(),
            vestColor = 0xFF2D3944.toInt(),
            uniformColor = 0xFF415262.toInt(),
            skinTone = 0xFFD2A487.toInt(),
            visorColor = 0xFF29B6F6.toInt(),
            specialtyTag = "AGILE CMD"
        ),
        OperatorDef(
            id = "op_reaper",
            callsign = "REAPER-9",
            role = "HEAVY BREACHER",
            bio = "Desert-theater assault specialist armored with heavy Kevlar pauldrons and respirator rig.",
            portraitRes = R.drawable.img_operator_reaper,
            helmetColor = 0xFF7D6B4F.toInt(),
            vestColor = 0xFF6C5B42.toInt(),
            uniformColor = 0xFF8C7A5C.toInt(),
            skinTone = 0xFFBA8D6E.toInt(),
            visorColor = 0xFFD48F2E.toInt(),
            specialtyTag = "ARMORED"
        )
    )

    val weapons = listOf(
        WeaponDef(
            id = "m4a1",
            name = "M4A1 TACTICAL",
            weaponClass = WeaponClass.AR,
            isSecondary = false,
            baseDamage = 26f,
            roundsPerMinute = 700f,
            baseMagSize = 30,
            reserveMags = 4,
            reloadSeconds = 1.65f,
            pelletsPerShot = 1,
            baseSpread = 0.022f,
            baseRecoil = 0.016f,
            baseRange = 28f,
            adsTimeSeconds = 0.16f,
            moveSpeedFactor = 0.96f,
            automatic = true,
            defaultOpticId = "optic_reddot",
            statDamage = 62,
            statFireRate = 70,
            statAccuracy = 72,
            statMobility = 66,
            statRange = 64,
            statControl = 70
        ),
        WeaponDef(
            id = "ak47",
            name = "AK-47 VANGUARD",
            weaponClass = WeaponClass.AR,
            isSecondary = false,
            baseDamage = 35f,
            roundsPerMinute = 560f,
            baseMagSize = 30,
            reserveMags = 4,
            reloadSeconds = 1.95f,
            pelletsPerShot = 1,
            baseSpread = 0.029f,
            baseRecoil = 0.028f,
            baseRange = 30f,
            adsTimeSeconds = 0.19f,
            moveSpeedFactor = 0.92f,
            automatic = true,
            defaultOpticId = "optic_iron",
            statDamage = 78,
            statFireRate = 55,
            statAccuracy = 58,
            statMobility = 58,
            statRange = 70,
            statControl = 50
        ),
        WeaponDef(
            id = "mp5",
            name = "MP5 SPECTRE",
            weaponClass = WeaponClass.SMG,
            isSecondary = false,
            baseDamage = 21f,
            roundsPerMinute = 860f,
            baseMagSize = 32,
            reserveMags = 5,
            reloadSeconds = 1.35f,
            pelletsPerShot = 1,
            baseSpread = 0.032f,
            baseRecoil = 0.013f,
            baseRange = 19f,
            adsTimeSeconds = 0.12f,
            moveSpeedFactor = 1.07f,
            automatic = true,
            defaultOpticId = "optic_reddot",
            statDamage = 52,
            statFireRate = 88,
            statAccuracy = 60,
            statMobility = 88,
            statRange = 46,
            statControl = 76
        ),
        WeaponDef(
            id = "r870",
            name = "R870 BREACHER",
            weaponClass = WeaponClass.SHOTGUN,
            isSecondary = false,
            baseDamage = 19f,
            roundsPerMinute = 95f,
            baseMagSize = 8,
            reserveMags = 5,
            reloadSeconds = 2.0f,
            pelletsPerShot = 6,
            baseSpread = 0.088f,
            baseRecoil = 0.055f,
            baseRange = 13f,
            adsTimeSeconds = 0.18f,
            moveSpeedFactor = 0.95f,
            automatic = false,
            defaultOpticId = "optic_iron",
            statDamage = 92,
            statFireRate = 28,
            statAccuracy = 38,
            statMobility = 64,
            statRange = 28,
            statControl = 42
        ),
        WeaponDef(
            id = "l96",
            name = "L96 PHANTOM",
            weaponClass = WeaponClass.SNIPER,
            isSecondary = false,
            baseDamage = 88f,
            roundsPerMinute = 52f,
            baseMagSize = 6,
            reserveMags = 5,
            reloadSeconds = 2.25f,
            pelletsPerShot = 1,
            baseSpread = 0.040f,
            baseRecoil = 0.068f,
            baseRange = 48f,
            adsTimeSeconds = 0.28f,
            moveSpeedFactor = 0.86f,
            automatic = false,
            defaultOpticId = "optic_6x",
            statDamage = 98,
            statFireRate = 22,
            statAccuracy = 94,
            statMobility = 42,
            statRange = 98,
            statControl = 48
        ),
        WeaponDef(
            id = "m1911",
            name = "M1911 VIPER",
            weaponClass = WeaponClass.PISTOL,
            isSecondary = true,
            baseDamage = 28f,
            roundsPerMinute = 340f,
            baseMagSize = 12,
            reserveMags = 5,
            reloadSeconds = 1.1f,
            pelletsPerShot = 1,
            baseSpread = 0.025f,
            baseRecoil = 0.020f,
            baseRange = 18f,
            adsTimeSeconds = 0.10f,
            moveSpeedFactor = 1.09f,
            automatic = false,
            defaultOpticId = "optic_iron",
            statDamage = 58,
            statFireRate = 48,
            statAccuracy = 68,
            statMobility = 95,
            statRange = 42,
            statControl = 72
        )
    )

    val attachments = listOf(
        // Muzzles
        AttachmentDef("muzzle_std", AttachmentSlot.MUZZLE, "Standard Barrel", "STD"),
        AttachmentDef(
            "muzzle_supp", AttachmentSlot.MUZZLE, "Tactical Suppressor", "SUPP",
            damageDelta = -3, accuracyDelta = 5, mobilityDelta = -2, rangeDelta = 4, controlDelta = 6,
            spreadScale = 0.90f, recoilScale = 0.92f, isSuppressed = true
        ),
        AttachmentDef(
            "muzzle_brake", AttachmentSlot.MUZZLE, "Muzzle Brake", "BRK",
            accuracyDelta = 4, controlDelta = 12, mobilityDelta = -2,
            spreadScale = 0.92f, recoilScale = 0.72f
        ),
        AttachmentDef(
            "muzzle_mono", AttachmentSlot.MUZZLE, "Monolithic Suppressor", "MONO",
            rangeDelta = 14, accuracyDelta = 6, mobilityDelta = -5, controlDelta = 4,
            spreadScale = 0.88f, isSuppressed = true
        ),
        // Optics
        AttachmentDef("optic_iron", AttachmentSlot.OPTIC, "Iron Sights", "IRON", adsZoomMultiplier = 1.18f),
        AttachmentDef(
            "optic_reddot", AttachmentSlot.OPTIC, "Red Dot Reflex", "RDS",
            accuracyDelta = 6, controlDelta = 3, adsZoomMultiplier = 1.38f, spreadScale = 0.94f
        ),
        AttachmentDef(
            "optic_holo", AttachmentSlot.OPTIC, "Holographic Sight", "HOLO",
            accuracyDelta = 8, rangeDelta = 3, mobilityDelta = -2, adsZoomMultiplier = 1.55f, spreadScale = 0.90f
        ),
        AttachmentDef(
            "optic_3x", AttachmentSlot.OPTIC, "3x Tactical Scope", "3X",
            accuracyDelta = 12, rangeDelta = 10, mobilityDelta = -6, adsZoomMultiplier = 2.15f, spreadScale = 0.82f
        ),
        AttachmentDef(
            "optic_6x", AttachmentSlot.OPTIC, "6x Sniper Scope", "6X",
            accuracyDelta = 18, rangeDelta = 16, mobilityDelta = -10, adsZoomMultiplier = 3.25f, spreadScale = 0.65f
        ),
        // Underbarrels
        AttachmentDef("ub_none", AttachmentSlot.UNDERBARREL, "No Underbarrel", "NONE"),
        AttachmentDef(
            "ub_vert", AttachmentSlot.UNDERBARREL, "Vertical Foregrip", "VGRP",
            controlDelta = 14, accuracyDelta = 5, mobilityDelta = -3,
            recoilScale = 0.74f, spreadScale = 0.92f
        ),
        AttachmentDef(
            "ub_angled", AttachmentSlot.UNDERBARREL, "Angled Grip", "AGRP",
            mobilityDelta = 8, controlDelta = 5, adsZoomMultiplier = 1.0f, recoilScale = 0.90f
        ),
        AttachmentDef(
            "ub_laser", AttachmentSlot.UNDERBARREL, "OWC Tactical Laser", "LSR",
            accuracyDelta = 10, mobilityDelta = 6,
            spreadScale = 0.76f, laserColor = Color(0xFF4ADE80)
        ),
        // Magazines
        AttachmentDef("mag_std", AttachmentSlot.MAGAZINE, "Standard Mag", "STD"),
        AttachmentDef(
            "mag_ext", AttachmentSlot.MAGAZINE, "Extended Mag", "EXT",
            mobilityDelta = -4, magBonus = 12, reloadScale = 1.12f
        ),
        AttachmentDef(
            "mag_fast", AttachmentSlot.MAGAZINE, "Fast Reload Mag", "FAST",
            mobilityDelta = 4, reloadScale = 0.72f
        ),
        AttachmentDef(
            "mag_ap", AttachmentSlot.MAGAZINE, "Armor-Piercing Mag", "AP",
            damageDelta = 10, rangeDelta = 8, controlDelta = -4, magBonus = -4
        ),
        // Camos
        AttachmentDef(
            "camo_black", AttachmentSlot.CAMO, "Tactical Black", "BLK",
            primaryColor = Color(0xFF28303A), accentColor = Color(0xFF475569)
        ),
        AttachmentDef(
            "camo_desert", AttachmentSlot.CAMO, "Desert Tan", "TAN",
            primaryColor = Color(0xFFB39567), accentColor = Color(0xFF7D6544)
        ),
        AttachmentDef(
            "camo_arctic", AttachmentSlot.CAMO, "Arctic Urban", "ARC",
            primaryColor = Color(0xFFCBD5E1), accentColor = Color(0xFF475569)
        ),
        AttachmentDef(
            "camo_crimson", AttachmentSlot.CAMO, "Crimson SpecOps", "CRM",
            primaryColor = Color(0xFF8B1E24), accentColor = Color(0xFF1F242D)
        ),
        AttachmentDef(
            "camo_gold", AttachmentSlot.CAMO, "Gold Elite", "GLD",
            primaryColor = Color(0xFFD4A017), accentColor = Color(0xFF23272E)
        )
    )

    val lethals = listOf(
        LethalDef("frag", "M67 FRAG", "High-explosive fragmentation grenade.", 5.2f, 115f, 1.85f),
        LethalDef("semtex", "STICKY SEMTEX", "Shorter fuse high-damage breach charge.", 4.6f, 130f, 1.25f)
    )

    val perks = listOf(
        PerkDef("lightweight", "LIGHTWEIGHT", "+10% sprint & strafe mobility.", speedBonus = 1.10f),
        PerkDef("fast_hands", "FAST HANDS", "+25% faster tactical reloads.", reloadBonus = 0.75f),
        PerkDef("hardline", "HARDLINE", "+25% bonus XP earned per match.", xpBonus = 1.25f)
    )

    val defaultLoadouts: List<Loadout> = listOf(
        Loadout(
            slotIndex = 0,
            name = "ASSAULT OPS",
            primary = WeaponBuild("m4a1", "muzzle_supp", "optic_reddot", "ub_vert", "mag_ext", "camo_black"),
            secondary = WeaponBuild("m1911", "muzzle_supp", "optic_iron", "ub_none", "mag_fast", "camo_black"),
            operatorId = "op_ghost",
            lethalId = "frag",
            perkId = "fast_hands"
        ),
        Loadout(
            slotIndex = 1,
            name = "RUSHER SMG",
            primary = WeaponBuild("mp5", "muzzle_brake", "optic_holo", "ub_laser", "mag_fast", "camo_crimson"),
            secondary = WeaponBuild("m1911", "muzzle_std", "optic_iron", "ub_none", "mag_std", "camo_black"),
            operatorId = "op_valkyrie",
            lethalId = "semtex",
            perkId = "lightweight"
        ),
        Loadout(
            slotIndex = 2,
            name = "LONGSHOT",
            primary = WeaponBuild("l96", "muzzle_mono", "optic_6x", "ub_angled", "mag_ap", "camo_gold"),
            secondary = WeaponBuild("m1911", "muzzle_brake", "optic_reddot", "ub_none", "mag_ext", "camo_desert"),
            operatorId = "op_reaper",
            lethalId = "frag",
            perkId = "hardline"
        )
    )

    fun weaponById(id: String): WeaponDef = weapons.firstOrNull { it.id == id } ?: weapons.first()
    fun operatorById(id: String): OperatorDef = operators.firstOrNull { it.id == id } ?: operators.first()
    fun attachmentById(id: String): AttachmentDef = attachments.firstOrNull { it.id == id } ?: attachments.first()
    fun lethalById(id: String): LethalDef = lethals.firstOrNull { it.id == id } ?: lethals.first()
    fun perkById(id: String): PerkDef = perks.firstOrNull { it.id == id } ?: perks.first()

    fun attachmentsForSlot(slot: AttachmentSlot): List<AttachmentDef> =
        attachments.filter { it.slot == slot }

    fun computeStats(build: WeaponBuild, perkId: String = ""): ComputedWeaponStats {
        val w = weaponById(build.weaponId)
        val muzzle = attachmentById(build.muzzleId)
        val optic = attachmentById(build.opticId)
        val ub = attachmentById(build.underbarrelId)
        val mag = attachmentById(build.magId)
        val perk = perkById(perkId)

        val parts = listOf(muzzle, optic, ub, mag)
        val dDmg = parts.sumOf { it.damageDelta }
        val dFr = parts.sumOf { it.fireRateDelta }
        val dAcc = parts.sumOf { it.accuracyDelta }
        val dMob = parts.sumOf { it.mobilityDelta }
        val dRng = parts.sumOf { it.rangeDelta }
        val dCtrl = parts.sumOf { it.controlDelta }

        val spreadMult = parts.fold(1f) { acc, a -> acc * a.spreadScale }
        val recoilMult = parts.fold(1f) { acc, a -> acc * a.recoilScale }
        val magScaleBonus = if (w.weaponClass == WeaponClass.SHOTGUN || w.weaponClass == WeaponClass.SNIPER) {
            (mag.magBonus / 4).coerceIn(-2, 4)
        } else {
            mag.magBonus
        }
        val finalMag = (w.baseMagSize + magScaleBonus).coerceAtLeast(4)
        val dmgMult = 1f + (dDmg * 0.015f)
        val rngMult = 1f + (dRng * 0.015f)
        val adsMult = if (ub.id == "ub_angled") 0.80f else if (optic.id == "optic_6x") 1.15f else 1.0f

        return ComputedWeaponStats(
            damage = (w.baseDamage * dmgMult).coerceAtLeast(8f),
            rpm = w.roundsPerMinute,
            magSize = finalMag,
            reserveAmmo = finalMag * w.reserveMags,
            reloadSeconds = (w.reloadSeconds * mag.reloadScale * perk.reloadBonus).coerceIn(0.65f, 3.2f),
            spread = (w.baseSpread * spreadMult).coerceIn(0.004f, 0.14f),
            recoil = (w.baseRecoil * recoilMult).coerceIn(0.005f, 0.09f),
            range = (w.baseRange * rngMult).coerceAtLeast(10f),
            adsTimeSeconds = (w.adsTimeSeconds * adsMult).coerceIn(0.07f, 0.42f),
            adsZoom = optic.adsZoomMultiplier,
            moveSpeedFactor = (w.moveSpeedFactor + dMob * 0.005f) * perk.speedBonus,
            suppressed = muzzle.isSuppressed,
            laserColor = ub.laserColor,
            statDamage = (w.statDamage + dDmg).coerceIn(5, 100),
            statFireRate = (w.statFireRate + dFr).coerceIn(5, 100),
            statAccuracy = (w.statAccuracy + dAcc).coerceIn(5, 100),
            statMobility = (w.statMobility + dMob).coerceIn(5, 100),
            statRange = (w.statRange + dRng).coerceIn(5, 100),
            statControl = (w.statControl + dCtrl).coerceIn(5, 100)
        )
    }
}
