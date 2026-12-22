package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.model.BotDifficulty
import com.example.game.model.CrosshairStyle
import com.example.game.model.GameCatalog
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.HudButtonLayout
import com.example.game.model.Loadout
import com.example.game.model.LocalCareerStats
import com.example.game.model.WeaponBuild
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apexOpsDataStore by preferencesDataStore(name = "apex_ops_prefs")

class LocalPreferencesRepository(private val context: Context) {

    private object Keys {
        val hipSens = floatPreferencesKey("hip_sens")
        val adsSens = floatPreferencesKey("ads_sens")
        val joyScale = floatPreferencesKey("joy_scale")
        val btnScale = floatPreferencesKey("btn_scale")
        val btnOpacity = floatPreferencesKey("btn_opacity")
        val autoSprint = booleanPreferencesKey("auto_sprint")
        val aimAssist = booleanPreferencesKey("aim_assist")
        val invertY = booleanPreferencesKey("invert_y")
        val swapFireAds = booleanPreferencesKey("swap_fire_ads")
        val graphicsQuality = stringPreferencesKey("graphics_quality")
        val targetFps = intPreferencesKey("target_fps")
        val fovDegrees = floatPreferencesKey("fov_degrees")
        val showParticles = booleanPreferencesKey("show_particles")
        val showMuzzleLight = booleanPreferencesKey("show_muzzle_light")
        val showFpsCounter = booleanPreferencesKey("show_fps_counter")
        val crosshairStyle = stringPreferencesKey("crosshair_style")
        val crosshairColor = intPreferencesKey("crosshair_color")
        val masterVol = floatPreferencesKey("master_vol")
        val sfxVol = floatPreferencesKey("sfx_vol")
        val hitmarkerSound = booleanPreferencesKey("hitmarker_sound")
        val haptics = booleanPreferencesKey("haptics")
        val botDifficulty = stringPreferencesKey("bot_difficulty")
        val autoReload = booleanPreferencesKey("auto_reload")
        val showDamageNumbers = booleanPreferencesKey("show_damage_numbers")
        val hudLayoutStr = stringPreferencesKey("hud_layout_v1")

        val activeLoadoutIdx = intPreferencesKey("active_loadout_idx")
        val callsign = stringPreferencesKey("callsign")
        val xp = intPreferencesKey("career_xp")
        val kills = intPreferencesKey("career_kills")
        val deaths = intPreferencesKey("career_deaths")
        val wins = intPreferencesKey("career_wins")
        val matches = intPreferencesKey("career_matches")

        fun loadoutKey(slot: Int) = stringPreferencesKey("loadout_slot_$slot")
    }

    val settingsFlow: Flow<GameSettings> = context.apexOpsDataStore.data.map { prefs ->
        val gq = enumValues<GraphicsQuality>().firstOrNull { it.name == prefs[Keys.graphicsQuality] }
            ?: GraphicsQuality.HIGH
        val cs = enumValues<CrosshairStyle>().firstOrNull { it.name == prefs[Keys.crosshairStyle] }
            ?: CrosshairStyle.CROSS
        val bd = enumValues<BotDifficulty>().firstOrNull { it.name == prefs[Keys.botDifficulty] }
            ?: BotDifficulty.VETERAN
        val layout = decodeHudLayout(prefs[Keys.hudLayoutStr])

        GameSettings(
            hipSensitivity = prefs[Keys.hipSens] ?: 1.0f,
            adsSensitivity = prefs[Keys.adsSens] ?: 0.65f,
            joystickScale = prefs[Keys.joyScale] ?: 1.0f,
            buttonScale = prefs[Keys.btnScale] ?: 1.0f,
            buttonOpacity = prefs[Keys.btnOpacity] ?: 0.82f,
            autoSprint = prefs[Keys.autoSprint] ?: true,
            aimAssist = prefs[Keys.aimAssist] ?: true,
            invertY = prefs[Keys.invertY] ?: false,
            swapFireAds = prefs[Keys.swapFireAds] ?: false,
            hudLayout = layout,
            graphicsQuality = gq,
            targetFps = prefs[Keys.targetFps] ?: 60,
            fovDegrees = prefs[Keys.fovDegrees] ?: 72f,
            showParticles = prefs[Keys.showParticles] ?: true,
            showMuzzleLight = prefs[Keys.showMuzzleLight] ?: true,
            showFpsCounter = prefs[Keys.showFpsCounter] ?: true,
            crosshairStyle = cs,
            crosshairColorIndex = prefs[Keys.crosshairColor] ?: 0,
            masterVolume = prefs[Keys.masterVol] ?: 0.85f,
            sfxVolume = prefs[Keys.sfxVol] ?: 0.90f,
            hitmarkerSound = prefs[Keys.hitmarkerSound] ?: true,
            hapticsEnabled = prefs[Keys.haptics] ?: true,
            botDifficulty = bd,
            autoReload = prefs[Keys.autoReload] ?: true,
            showDamageNumbers = prefs[Keys.showDamageNumbers] ?: true
        )
    }

    val loadoutsFlow: Flow<List<Loadout>> = context.apexOpsDataStore.data.map { prefs ->
        GameCatalog.defaultLoadouts.mapIndexed { idx, defaultLoadout ->
            decodeLoadout(prefs[Keys.loadoutKey(idx)], defaultLoadout)
        }
    }

    val activeLoadoutIndexFlow: Flow<Int> = context.apexOpsDataStore.data.map { prefs ->
        (prefs[Keys.activeLoadoutIdx] ?: 0).coerceIn(0, 2)
    }

    val careerStatsFlow: Flow<LocalCareerStats> = context.apexOpsDataStore.data.map { prefs ->
        val totalXp = prefs[Keys.xp] ?: 0
        LocalCareerStats(
            callsign = prefs[Keys.callsign] ?: "GHOST-ACTUAL",
            level = (totalXp / 1000) + 1,
            xp = totalXp,
            kills = prefs[Keys.kills] ?: 0,
            deaths = prefs[Keys.deaths] ?: 0,
            wins = prefs[Keys.wins] ?: 0,
            matches = prefs[Keys.matches] ?: 0
        )
    }

    suspend fun saveSettings(settings: GameSettings) {
        context.apexOpsDataStore.edit { prefs ->
            prefs[Keys.hipSens] = settings.hipSensitivity
            prefs[Keys.adsSens] = settings.adsSensitivity
            prefs[Keys.joyScale] = settings.joystickScale
            prefs[Keys.btnScale] = settings.buttonScale
            prefs[Keys.btnOpacity] = settings.buttonOpacity
            prefs[Keys.autoSprint] = settings.autoSprint
            prefs[Keys.aimAssist] = settings.aimAssist
            prefs[Keys.invertY] = settings.invertY
            prefs[Keys.swapFireAds] = settings.swapFireAds
            prefs[Keys.hudLayoutStr] = encodeHudLayout(settings.hudLayout)
            prefs[Keys.graphicsQuality] = settings.graphicsQuality.name
            prefs[Keys.targetFps] = settings.targetFps
            prefs[Keys.fovDegrees] = settings.fovDegrees
            prefs[Keys.showParticles] = settings.showParticles
            prefs[Keys.showMuzzleLight] = settings.showMuzzleLight
            prefs[Keys.showFpsCounter] = settings.showFpsCounter
            prefs[Keys.crosshairStyle] = settings.crosshairStyle.name
            prefs[Keys.crosshairColor] = settings.crosshairColorIndex
            prefs[Keys.masterVol] = settings.masterVolume
            prefs[Keys.sfxVol] = settings.sfxVolume
            prefs[Keys.hitmarkerSound] = settings.hitmarkerSound
            prefs[Keys.haptics] = settings.hapticsEnabled
            prefs[Keys.botDifficulty] = settings.botDifficulty.name
            prefs[Keys.autoReload] = settings.autoReload
            prefs[Keys.showDamageNumbers] = settings.showDamageNumbers
        }
    }

    suspend fun saveLoadout(loadout: Loadout) {
        context.apexOpsDataStore.edit { prefs ->
            prefs[Keys.loadoutKey(loadout.slotIndex.coerceIn(0, 2))] = encodeLoadout(loadout)
        }
    }

    suspend fun setActiveLoadoutIndex(index: Int) {
        context.apexOpsDataStore.edit { prefs ->
            prefs[Keys.activeLoadoutIdx] = index.coerceIn(0, 2)
        }
    }

    suspend fun saveCallsign(name: String) {
        val clean = name.trim().take(20).ifEmpty { "GHOST-ACTUAL" }
        context.apexOpsDataStore.edit { prefs ->
            prefs[Keys.callsign] = clean
        }
    }

    suspend fun recordMatchResult(kills: Int, deaths: Int, won: Boolean, xpEarned: Int) {
        context.apexOpsDataStore.edit { prefs ->
            prefs[Keys.kills] = (prefs[Keys.kills] ?: 0) + kills
            prefs[Keys.deaths] = (prefs[Keys.deaths] ?: 0) + deaths
            prefs[Keys.wins] = (prefs[Keys.wins] ?: 0) + (if (won) 1 else 0)
            prefs[Keys.matches] = (prefs[Keys.matches] ?: 0) + 1
            prefs[Keys.xp] = (prefs[Keys.xp] ?: 0) + xpEarned
        }
    }

    private fun encodeHudLayout(l: HudButtonLayout): String =
        listOf(
            l.fireX, l.fireY, l.adsX, l.adsY, l.reloadX, l.reloadY,
            l.jumpX, l.jumpY, l.crouchX, l.crouchY, l.grenadeX, l.grenadeY,
            l.swapX, l.swapY, l.joyX, l.joyY
        ).joinToString(",")

    private fun decodeHudLayout(raw: String?): HudButtonLayout {
        if (raw.isNullOrBlank()) return HudButtonLayout()
        val parts = raw.split(",").mapNotNull { it.toFloatOrNull() }
        if (parts.size < 16) return HudButtonLayout()
        return HudButtonLayout(
            fireX = parts[0].coerceIn(0.08f, 0.94f),
            fireY = parts[1].coerceIn(0.16f, 0.92f),
            adsX = parts[2].coerceIn(0.08f, 0.94f),
            adsY = parts[3].coerceIn(0.16f, 0.92f),
            reloadX = parts[4].coerceIn(0.08f, 0.94f),
            reloadY = parts[5].coerceIn(0.16f, 0.92f),
            jumpX = parts[6].coerceIn(0.08f, 0.94f),
            jumpY = parts[7].coerceIn(0.16f, 0.92f),
            crouchX = parts[8].coerceIn(0.08f, 0.94f),
            crouchY = parts[9].coerceIn(0.16f, 0.92f),
            grenadeX = parts[10].coerceIn(0.08f, 0.94f),
            grenadeY = parts[11].coerceIn(0.16f, 0.92f),
            swapX = parts[12].coerceIn(0.08f, 0.94f),
            swapY = parts[13].coerceIn(0.16f, 0.92f),
            joyX = parts[14].coerceIn(0.08f, 0.50f),
            joyY = parts[15].coerceIn(0.24f, 0.90f)
        )
    }

    private fun encodeLoadout(l: Loadout): String = listOf(
        l.slotIndex.toString(),
        l.name.replace("|", ""),
        l.primary.weaponId, l.primary.muzzleId, l.primary.opticId, l.primary.underbarrelId, l.primary.magId, l.primary.camoId,
        l.secondary.weaponId, l.secondary.muzzleId, l.secondary.opticId, l.secondary.camoId,
        l.operatorId, l.lethalId, l.perkId
    ).joinToString("|")

    private fun decodeLoadout(raw: String?, fallback: Loadout): Loadout {
        if (raw.isNullOrBlank()) return fallback
        val p = raw.split("|")
        if (p.size < 15) return fallback
        return Loadout(
            slotIndex = p[0].toIntOrNull()?.coerceIn(0, 2) ?: fallback.slotIndex,
            name = p[1].ifBlank { fallback.name }.take(24),
            primary = WeaponBuild(
                weaponId = p[2],
                muzzleId = p[3],
                opticId = p[4],
                underbarrelId = p[5],
                magId = p[6],
                camoId = p[7]
            ),
            secondary = WeaponBuild(
                weaponId = p[8],
                muzzleId = p[9],
                opticId = p[10],
                underbarrelId = "ub_none",
                magId = "mag_std",
                camoId = p[11]
            ),
            operatorId = p[12],
            lethalId = p[13],
            perkId = p[14]
        )
    }
}
