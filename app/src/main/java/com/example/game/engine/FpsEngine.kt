package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.example.game.audio.SoundEngine
import com.example.game.model.ArenaMap
import com.example.game.model.ComputedWeaponStats
import com.example.game.model.GameCatalog
import com.example.game.model.GameMode
import com.example.game.model.GameSettings
import com.example.game.model.Loadout
import com.example.game.model.MapDefinitions
import com.example.game.model.MapId
import com.example.game.model.TeamSide
import com.example.game.model.WeaponBuild
import com.example.game.model.WeaponDef
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * High-performance FPS game engine combining:
 * - Textured software raycaster (IntArray framebuffer -> Bitmap) with floor/sky/fog/muzzle-light
 * - 1D Z-buffer for exact wall occlusion of articulated human operators & VFX
 * - Smooth FPS physics (strafe, auto-sprint, jump, crouch, tactical slide, recoil, ADS, reload, swap)
 * - Hitscan ballistics with headshot/body/limb hitboxes + attachment stat modifiers
 * - Parabolic bouncing frag/semtex grenades with explosion shockwaves
 * - Tactical AI bots (waypoints, LOS, strafe gunfights, difficulty scaling)
 * - Real-time online remote player interpolation & sync hooks
 */
class FpsEngine(
    val mapId: MapId,
    val gameMode: GameMode,
    val scoreLimit: Int,
    val loadout: Loadout,
    val localUserId: String,
    val localCallsign: String,
    val localTeam: TeamSide,
    val botsEnabled: Boolean,
    val isOnlineMatch: Boolean,
    private val soundEngine: SoundEngine,
    private val onScoreChanged: ((alpha: Int, bravo: Int, finished: Boolean) -> Unit)? = null,
    private val onHapticEvent: ((heavy: Boolean) -> Unit)? = null
) {
    val map: ArenaMap = MapDefinitions.mapById(mapId)
    val textures = TextureAtlas(mapId)
    private val rng = Random(System.nanoTime())

    var settings: GameSettings = GameSettings()
        set(value) {
            val resChanged = field.graphicsQuality != value.graphicsQuality
            field = value
            if (resChanged) allocateFramebuffer()
        }

    // Raycaster framebuffer
    var fbWidth: Int = 448
        private set
    var fbHeight: Int = 252
        private set
    private var pixels = IntArray(fbWidth * fbHeight)
    var zBuffer = FloatArray(fbWidth)
        private set
    var worldBitmap: Bitmap = Bitmap.createBitmap(fbWidth, fbHeight, Bitmap.Config.ARGB_8888)
        private set

    // Input state (set by Compose touch layers)
    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f // +1 forward, -1 back
    @Volatile var fireHeld: Boolean = false
    @Volatile var adsWanted: Boolean = false

    // Actors
    val actors = mutableListOf<CombatActor>()
    lateinit var localPlayer: CombatActor
        private set

    // Weapons runtime state
    var usingSecondary: Boolean = false
        private set
    var primaryMag: Int = 30
    var primaryReserve: Int = 120
    var secondaryMag: Int = 12
    var secondaryReserve: Int = 60
    var grenadesLeft: Int = 2

    val activeBuild: WeaponBuild
        get() = if (usingSecondary) loadout.secondary else loadout.primary
    val activeWeaponDef: WeaponDef
        get() = GameCatalog.weaponById(activeBuild.weaponId)
    val activeStats: ComputedWeaponStats
        get() = GameCatalog.computeStats(activeBuild, loadout.perkId)

    // Animation state (read by ArenaCanvasRenderer)
    var adsAmount: Float = 0f
        private set
    var reloadTimer: Float = 0f
        private set
    var reloadDuration: Float = 1.6f
        private set
    private var reloadStagePlayed: Int = 0
    var swapAnim: Float = 0f // > 0 drawing weapon
        private set
    var fireKick: Float = 0f
        private set
    var muzzleLight: Float = 0f
        private set
    var screenShake: Float = 0f
        private set
    var walkBobPhase: Float = 0f
        private set
    var walkBobAmount: Float = 0f
        private set
    var slideTimer: Float = 0f
        private set
    var slideDirX: Float = 0f
    var slideDirY: Float = 0f
    var slideTilt: Float = 0f
        private set
    var hitmarkerTimer: Float = 0f
        private set
    var hitmarkerHeadshot: Boolean = false
        private set
    var hitmarkerKill: Boolean = false
        private set
    var damageFlash: Float = 0f
        private set
    var killFlash: Float = 0f
        private set
    var sprinting: Boolean = false
        private set
    var crosshairBloom: Float = 0f
        private set

    private var fireCooldown: Float = 0f
    private var semiAutoLocked: Boolean = false
    private var footstepTimer: Float = 0f
    private var healthRegenDelay: Float = 0f
    private var recoilPitchRecover: Float = 0f
    private var currentKillStreak: Int = 0
    private var multiKillCount: Int = 0
    private var multiKillTimer: Float = 0f
    private var firstBloodClaimed: Boolean = false
    private var nextEventId: Long = 1L

    // Match state
    var alphaScore: Int = 0
    var bravoScore: Int = 0
    var timeRemainingSec: Float = 240f
    var matchFinished: Boolean = false
        private set
    var victory: Boolean = false
        private set
    var xpEarned: Int = 0
        private set

    // VFX lists
    val tracers = mutableListOf<WorldTracer>()
    val particles = mutableListOf<WorldParticle>()
    val shellCasings = mutableListOf<ShellCasing>()
    val grenades = mutableListOf<GrenadeEntity>()
    val floatingDamages = mutableListOf<FloatingDamage>()
    val damageIndicators = mutableListOf<DamageIndicator>()
    val killFeed = mutableListOf<KillFeedEntry>()
    var activeMedal: MedalPopup? = null
        private set

    // FPS tracking
    private var fpsAccum = 0f
    private var fpsFrames = 0
    var currentFps: Int = 60
        private set

    // Player radius for smooth wall sliding
    private val playerRadius = 0.28f
    private val eyeStand = 0.56f
    private val eyeCrouch = 0.34f
    private val eyeSlide = 0.26f
    var currentEyeHeight: Float = eyeStand
        private set

    var frameVersion: Long = 0L
        private set

    init {
        allocateFramebuffer()
        initMatch()
    }

    private fun allocateFramebuffer() {
        fbWidth = settings.graphicsQuality.renderWidth
        fbHeight = settings.graphicsQuality.renderHeight
        pixels = IntArray(fbWidth * fbHeight)
        zBuffer = FloatArray(fbWidth)
        worldBitmap = Bitmap.createBitmap(fbWidth, fbHeight, Bitmap.Config.ARGB_8888)
    }

    private fun initMatch() {
        actors.clear()
        val pStats = GameCatalog.computeStats(loadout.primary, loadout.perkId)
        val sStats = GameCatalog.computeStats(loadout.secondary, loadout.perkId)
        primaryMag = pStats.magSize
        primaryReserve = pStats.reserveAmmo
        secondaryMag = sStats.magSize
        secondaryReserve = sStats.reserveAmmo
        grenadesLeft = 2

        val spawn = pickSpawn(localTeam)
        val startYaw = atan2(9.0f - spawn.y, 9.0f - spawn.x)
        localPlayer = CombatActor(
            id = localUserId,
            callsign = localCallsign,
            kind = ActorKind.LOCAL_PLAYER,
            team = localTeam,
            operatorId = loadout.operatorId,
            weaponId = loadout.primary.weaponId,
            x = spawn.x,
            y = spawn.y,
            yaw = startYaw
        )
        actors.add(localPlayer)

        if (botsEnabled) {
            spawnBots()
        }
    }

    private fun spawnBots() {
        val botCallsigns = listOf(
            "VIPER-2", "RAVEN-4", "NOMAD-6", "SHADOW-1",
            "HAWK-8", "SPECTRE-3", "FALCON-5", "JACKAL-9"
        )
        val opIds = GameCatalog.operators.map { it.id }
        val weaponIds = listOf("m4a1", "ak47", "mp5", "r870", "l96")
        val allyCount = if (gameMode == GameMode.TDM && !isOnlineMatch) 2 else 0
        val enemyCount = if (gameMode == GameMode.FFA) 6 else if (isOnlineMatch) 3 else 4

        var idx = 0
        repeat(allyCount) {
            val sp = pickSpawn(localTeam)
            val wp = map.waypoints.random(rng)
            actors.add(
                CombatActor(
                    id = "bot_ally_$idx",
                    callsign = botCallsigns[idx % botCallsigns.size],
                    kind = ActorKind.BOT,
                    team = localTeam,
                    operatorId = opIds[idx % opIds.size],
                    weaponId = weaponIds[idx % weaponIds.size],
                    x = sp.x,
                    y = sp.y,
                    yaw = atan2(wp.y - sp.y, wp.x - sp.x),
                    aiTargetX = wp.x,
                    aiTargetY = wp.y
                )
            )
            idx++
        }
        val enemyTeam = if (localTeam == TeamSide.ALPHA) TeamSide.BRAVO else TeamSide.ALPHA
        repeat(enemyCount) {
            val sp = pickSpawn(enemyTeam)
            val wp = map.waypoints.random(rng)
            actors.add(
                CombatActor(
                    id = "bot_enemy_$idx",
                    callsign = botCallsigns[idx % botCallsigns.size],
                    kind = ActorKind.BOT,
                    team = enemyTeam,
                    operatorId = opIds[idx % opIds.size],
                    weaponId = weaponIds[(idx + 1) % weaponIds.size],
                    x = sp.x,
                    y = sp.y,
                    yaw = atan2(wp.y - sp.y, wp.x - sp.x),
                    aiTargetX = wp.x,
                    aiTargetY = wp.y
                )
            )
            idx++
        }
    }

    private fun pickSpawn(team: TeamSide): com.example.game.model.Vec2 {
        val list = if (gameMode == GameMode.FFA) {
            map.alphaSpawns + map.bravoSpawns
        } else if (team == TeamSide.ALPHA) {
            map.alphaSpawns
        } else {
            map.bravoSpawns
        }
        // Choose spawn farthest from living enemies when possible
        var best = list.random(rng)
        var bestMinDist = -1f
        for (cand in list) {
            var minDist = 99f
            for (a in actors) {
                if (!a.alive || a.team == team && gameMode == GameMode.TDM) continue
                val d = hypot(a.x - cand.x, a.y - cand.y)
                if (d < minDist) minDist = d
            }
            val jitter = rng.nextFloat() * 0.5f
            if (minDist + jitter > bestMinDist) {
                bestMinDist = minDist + jitter
                best = cand
            }
        }
        return best
    }

    fun applyLookDelta(dx: Float, dy: Float) {
        if (matchFinished || !localPlayer.alive) return
        val sens = if (adsAmount > 0.35f) settings.adsSensitivity else settings.hipSensitivity
        val zoomDamp = 1f / (1f + adsAmount * (activeStats.adsZoom - 1f) * 0.55f)
        val scale = 0.0046f * sens * zoomDamp
        localPlayer.yaw += dx * scale
        val pitchSign = if (settings.invertY) 1f else -1f
        localPlayer.pitch = (localPlayer.pitch + dy * scale * pitchSign).coerceIn(-0.62f, 0.62f)
    }

    fun triggerJump() {
        if (matchFinished || !localPlayer.alive) return
        if (localPlayer.z <= 0.02f) {
            localPlayer.vz = 3.85f
            localPlayer.crouching = false
            slideTimer = 0f
            soundEngine.playFootstep()
        }
    }

    fun triggerCrouchOrSlide() {
        if (matchFinished || !localPlayer.alive) return
        if (sprinting && slideTimer <= 0f && localPlayer.z <= 0.05f) {
            // CODM Tactical Slide!
            slideTimer = 0.58f
            slideDirX = cos(localPlayer.yaw)
            slideDirY = sin(localPlayer.yaw)
            localPlayer.crouching = true
            localPlayer.sliding = true
            soundEngine.playFootstep()
            spawnBurstParticles(
                localPlayer.x - slideDirX * 0.3f,
                localPlayer.y - slideDirY * 0.3f,
                0.08f,
                count = 7,
                color = map.fogColor,
                smoke = true
            )
        } else {
            localPlayer.crouching = !localPlayer.crouching
            if (!localPlayer.crouching) localPlayer.sliding = false
        }
    }

    fun triggerReload() {
        if (matchFinished || !localPlayer.alive || reloadTimer > 0f) return
        val curMag = if (usingSecondary) secondaryMag else primaryMag
        val curRes = if (usingSecondary) secondaryReserve else primaryReserve
        val maxMag = activeStats.magSize
        if (curMag >= maxMag || curRes <= 0) return
        reloadDuration = activeStats.reloadSeconds
        reloadTimer = reloadDuration
        reloadStagePlayed = 0
        adsWanted = false
        soundEngine.playReloadOut()
    }

    fun triggerSwapWeapon() {
        if (matchFinished || !localPlayer.alive || swapAnim > 0.1f) return
        usingSecondary = !usingSecondary
        localPlayer.weaponId = activeBuild.weaponId
        reloadTimer = 0f
        adsAmount = 0f
        swapAnim = 0.32f
        soundEngine.playReloadRack()
    }

    fun triggerThrowGrenade() {
        if (matchFinished || !localPlayer.alive || grenadesLeft <= 0) return
        grenadesLeft--
        val lethal = GameCatalog.lethalById(loadout.lethalId)
        val dx = cos(localPlayer.yaw) * cos(localPlayer.pitch)
        val dy = sin(localPlayer.yaw) * cos(localPlayer.pitch)
        val dz = sin(localPlayer.pitch) * 0.8f + 0.36f
        val speed = 10.6f
        grenades.add(
            GrenadeEntity(
                ownerId = localPlayer.id,
                ownerTeam = localPlayer.team,
                lethalId = lethal.id,
                x = localPlayer.x + dx * 0.45f,
                y = localPlayer.y + dy * 0.45f,
                z = currentEyeHeight + 0.05f,
                vx = dx * speed,
                vy = dy * speed,
                vz = dz * speed,
                fuse = lethal.fuseSeconds,
                maxDamage = lethal.maxDamage,
                blastRadius = lethal.blastRadius
            )
        )
        soundEngine.playGrenadeThrow()
        onHapticEvent?.invoke(false)
    }

    fun setFireReleased() {
        fireHeld = false
        semiAutoLocked = false
        localPlayer.firing = false
    }

    fun syncRemotePlayers(remoteList: List<RemotePlayerInput>) {
        val seenIds = mutableSetOf<String>()
        for (rp in remoteList) {
            if (rp.userId == localPlayer.id) continue
            seenIds.add(rp.userId)
            val existing = actors.firstOrNull { it.id == rp.userId }
            if (existing == null) {
                actors.add(
                    CombatActor(
                        id = rp.userId,
                        callsign = rp.callsign,
                        kind = ActorKind.REMOTE_PLAYER,
                        team = rp.team,
                        operatorId = rp.operatorId,
                        weaponId = rp.weaponId,
                        x = rp.posX,
                        y = rp.posY,
                        z = rp.posZ,
                        yaw = rp.yaw,
                        pitch = rp.pitch,
                        hp = rp.hp,
                        alive = rp.alive,
                        crouching = rp.crouching,
                        sliding = rp.sliding,
                        firing = rp.firing,
                        kills = rp.kills,
                        deaths = rp.deaths,
                        score = rp.score
                    )
                )
            } else {
                existing.operatorId = rp.operatorId
                existing.weaponId = rp.weaponId
                existing.targetX = rp.posX
                existing.targetY = rp.posY
                existing.targetZ = rp.posZ
                existing.targetYaw = rp.yaw
                existing.targetPitch = rp.pitch
                existing.hp = rp.hp
                if (!rp.alive && existing.alive) existing.deathAnim = 0f
                existing.alive = rp.alive
                existing.crouching = rp.crouching
                existing.sliding = rp.sliding
                if (rp.firing && !existing.firing) {
                    existing.muzzleFlashTimer = 0.08f
                    val dist = hypot(existing.x - localPlayer.x, existing.y - localPlayer.y)
                    val w = GameCatalog.weaponById(existing.weaponId)
                    soundEngine.playGunshot(w.weaponClass, false, (1f - dist / 24f).coerceIn(0.15f, 0.7f))
                }
                existing.firing = rp.firing
                existing.kills = rp.kills
                existing.deaths = rp.deaths
                existing.score = rp.score
            }
        }
        actors.removeAll { it.kind == ActorKind.REMOTE_PLAYER && it.id !in seenIds }
    }

    fun buildLocalSyncPacket(): LocalPlayerSyncPacket = LocalPlayerSyncPacket(
        posX = localPlayer.x,
        posY = localPlayer.y,
        posZ = localPlayer.z,
        yaw = localPlayer.yaw,
        pitch = localPlayer.pitch,
        hp = localPlayer.hp,
        alive = localPlayer.alive,
        crouching = localPlayer.crouching,
        sliding = localPlayer.sliding,
        firing = localPlayer.firing,
        weaponId = localPlayer.weaponId,
        kills = localPlayer.kills,
        deaths = localPlayer.deaths,
        score = localPlayer.score
    )

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)

        // FPS tracker
        fpsAccum += dt
        fpsFrames++
        if (fpsAccum >= 0.4f) {
            currentFps = (fpsFrames / fpsAccum).toInt().coerceIn(1, 120)
            fpsAccum = 0f
            fpsFrames = 0
        }

        if (!matchFinished) {
            timeRemainingSec = (timeRemainingSec - dt).coerceAtLeast(0f)
            if (timeRemainingSec <= 0f) {
                finishMatch()
            }
        }

        updateLocalPlayer(dt)
        updateBotsAndRemotes(dt)
        updateGrenades(dt)
        updateVfx(dt)
        renderWorld()
        frameVersion++
    }

    private fun updateLocalPlayer(dt: Float) {
        val p = localPlayer
        // Decay timers
        fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        fireKick = (fireKick - dt * 6.5f).coerceAtLeast(0f)
        muzzleLight = (muzzleLight - dt * 11f).coerceAtLeast(0f)
        screenShake = (screenShake - dt * 5.2f).coerceAtLeast(0f)
        hitmarkerTimer = (hitmarkerTimer - dt).coerceAtLeast(0f)
        damageFlash = (damageFlash - dt * 2.4f).coerceAtLeast(0f)
        killFlash = (killFlash - dt * 2.6f).coerceAtLeast(0f)
        swapAnim = (swapAnim - dt).coerceAtLeast(0f)
        crosshairBloom = (crosshairBloom - dt * 3.8f).coerceAtLeast(0f)
        p.muzzleFlashTimer = (p.muzzleFlashTimer - dt).coerceAtLeast(0f)

        if (multiKillTimer > 0f) {
            multiKillTimer -= dt
            if (multiKillTimer <= 0f) multiKillCount = 0
        }

        if (recoilPitchRecover > 0f && !fireHeld) {
            val recover = min(recoilPitchRecover, dt * 0.28f)
            p.pitch = (p.pitch - recover).coerceIn(-0.62f, 0.62f)
            recoilPitchRecover -= recover
        }

        if (!p.alive) {
            p.firing = false
            p.respawnTimer -= dt
            adsAmount = (adsAmount - dt * 8f).coerceAtLeast(0f)
            p.deathAnim = (p.deathAnim + dt * 2.2f).coerceAtMost(1f)
            if (p.respawnTimer <= 0f && !matchFinished) {
                respawnActor(p)
                grenadesLeft = max(grenadesLeft, 1)
                val ps = GameCatalog.computeStats(loadout.primary, loadout.perkId)
                primaryMag = ps.magSize
                primaryReserve = ps.reserveAmmo
            }
            return
        }

        // Smooth health regen out of combat (CODM style)
        if (p.hp < p.maxHp) {
            healthRegenDelay -= dt
            if (healthRegenDelay <= 0f) {
                p.hp = (p.hp + (dt * 22f).toInt().coerceAtLeast(1)).coerceAtMost(p.maxHp)
            }
        }

        // ADS transition
        val adsTarget = if (adsWanted && reloadTimer <= 0f && !matchFinished) 1f else 0f
        val adsSpeed = 1f / activeStats.adsTimeSeconds
        adsAmount = if (adsAmount < adsTarget) {
            (adsAmount + dt * adsSpeed).coerceAtMost(adsTarget)
        } else {
            (adsAmount - dt * adsSpeed * 1.15f).coerceAtLeast(adsTarget)
        }

        // Reload progression with multi-stage audio
        if (reloadTimer > 0f) {
            reloadTimer -= dt
            val prog = 1f - (reloadTimer / reloadDuration).coerceIn(0f, 1f)
            if (prog >= 0.45f && reloadStagePlayed == 0) {
                soundEngine.playReloadIn()
                reloadStagePlayed = 1
            } else if (prog >= 0.80f && reloadStagePlayed == 1) {
                soundEngine.playReloadRack()
                reloadStagePlayed = 2
            }
            if (reloadTimer <= 0f) {
                finishReload()
            }
        }

        // Movement calculation
        val stats = activeStats
        val forwardX = cos(p.yaw)
        val forwardY = sin(p.yaw)
        val rightX = -sin(p.yaw)
        val rightY = cos(p.yaw)

        val rawMag = hypot(moveInputX, moveInputY).coerceAtMost(1f)
        sprinting = settings.autoSprint && moveInputY > 0.78f && adsAmount < 0.2f && !p.crouching && !fireHeld && slideTimer <= 0f

        val baseSpeed = when {
            slideTimer > 0f -> 6.8f
            p.crouching -> 2.35f
            adsAmount > 0.4f -> 2.55f
            sprinting -> 5.05f
            else -> 3.65f
        } * stats.moveSpeedFactor

        var vx = 0f
        var vy = 0f
        if (slideTimer > 0f) {
            slideTimer -= dt
            val decay = (slideTimer / 0.58f).coerceIn(0.35f, 1f)
            vx = slideDirX * baseSpeed * decay
            vy = slideDirY * baseSpeed * decay
            slideTilt = (slideTilt + dt * 10f).coerceAtMost(1f)
            if (slideTimer <= 0f) {
                p.sliding = false
                p.crouching = false
            }
        } else {
            slideTilt = (slideTilt - dt * 10f).coerceAtLeast(0f)
            if (rawMag > 0.08f && !matchFinished) {
                vx = (forwardX * moveInputY + rightX * moveInputX) * baseSpeed
                vy = (forwardY * moveInputY + rightY * moveInputX) * baseSpeed
            }
        }

        moveWithCollisions(p, vx * dt, vy * dt)
        p.moveSpeed = hypot(vx, vy)

        // Vertical jump physics
        if (p.z > 0f || p.vz != 0f) {
            p.z += p.vz * dt
            p.vz -= 12.6f * dt
            if (p.z <= 0f) {
                p.z = 0f
                p.vz = 0f
                soundEngine.playFootstep()
            }
        }

        // Smooth eye height interpolation
        val targetEye = when {
            p.sliding -> eyeSlide
            p.crouching -> eyeCrouch
            else -> eyeStand
        }
        currentEyeHeight += (targetEye - currentEyeHeight) * (dt * 12f).coerceAtMost(1f)

        // Walk/sprint bob & footsteps
        if (p.moveSpeed > 0.4f && p.z <= 0.05f && !p.sliding) {
            val freq = if (sprinting) 12.5f else 8.8f
            walkBobPhase += dt * freq
            walkBobAmount = (walkBobAmount + dt * 6f).coerceAtMost(1f)
            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                soundEngine.playFootstep()
                footstepTimer = if (sprinting) 0.30f else 0.44f
            }
        } else {
            walkBobAmount = (walkBobAmount - dt * 6f).coerceAtLeast(0f)
        }

        // Subtle Aim Assist when near reticle
        if (settings.aimAssist && !matchFinished && (fireHeld || adsAmount > 0.25f)) {
            applyAimAssist(dt)
        }

        // Firing
        val wDef = activeWeaponDef
        p.firing = fireHeld && !matchFinished && reloadTimer <= 0f && swapAnim <= 0.05f
        if (p.firing && fireCooldown <= 0f) {
            if (wDef.automatic || !semiAutoLocked) {
                fireLocalWeapon()
                if (!wDef.automatic) semiAutoLocked = true
            }
        }
    }

    private fun applyAimAssist(dt: Float) {
        val p = localPlayer
        var bestAngleDiff = 0.095f
        var bestActor: CombatActor? = null
        for (a in actors) {
            if (a.id == p.id || !a.alive || (gameMode == GameMode.TDM && a.team == p.team)) continue
            val dx = a.x - p.x
            val dy = a.y - p.y
            val dist = hypot(dx, dy)
            if (dist > 22f || dist < 0.8f) continue
            val angTo = atan2(dy, dx)
            val diff = normalizeAngle(angTo - p.yaw)
            if (abs(diff) < bestAngleDiff && hasLineOfSight(p.x, p.y, a.x, a.y)) {
                bestAngleDiff = abs(diff)
                bestActor = a
            }
        }
        if (bestActor != null) {
            val angTo = atan2(bestActor.y - p.y, bestActor.x - p.x)
            val diff = normalizeAngle(angTo - p.yaw)
            p.yaw += diff * (dt * 3.2f).coerceAtMost(0.35f)
        }
    }

    private fun finishReload() {
        val maxMag = activeStats.magSize
        if (usingSecondary) {
            val needed = maxMag - secondaryMag
            val take = min(needed, secondaryReserve)
            secondaryMag += take
            secondaryReserve -= take
        } else {
            val needed = maxMag - primaryMag
            val take = min(needed, primaryReserve)
            primaryMag += take
            primaryReserve -= take
        }
    }

    private fun fireLocalWeapon() {
        val curMag = if (usingSecondary) secondaryMag else primaryMag
        if (curMag <= 0) {
            if (settings.autoReload) triggerReload()
            return
        }
        if (usingSecondary) secondaryMag-- else primaryMag--

        val wDef = activeWeaponDef
        val stats = activeStats
        val p = localPlayer

        fireCooldown = 60f / stats.rpm
        fireKick = 1.0f
        muzzleLight = if (stats.suppressed) 0.35f else 1.0f
        screenShake = (screenShake + stats.recoil * 14f).coerceAtMost(0.85f)
        p.muzzleFlashTimer = if (stats.suppressed) 0.03f else 0.065f
        crosshairBloom = (crosshairBloom + 0.35f).coerceAtMost(1.0f)

        // Slight vertical recoil kick
        val recoilAmt = stats.recoil * (if (adsAmount > 0.5f) 0.55f else 1.0f) * (if (p.crouching) 0.78f else 1.0f)
        p.pitch = (p.pitch + recoilAmt).coerceIn(-0.62f, 0.62f)
        recoilPitchRecover = (recoilPitchRecover + recoilAmt * 0.72f).coerceAtMost(0.22f)

        soundEngine.playGunshot(wDef.weaponClass, stats.suppressed, 1.0f)
        onHapticEvent?.invoke(wDef.weaponClass == com.example.game.model.WeaponClass.SHOTGUN || wDef.weaponClass == com.example.game.model.WeaponClass.SNIPER)

        // Eject spinning brass shell casing on screen
        if (settings.showParticles && settings.graphicsQuality.particlesEnabled) {
            shellCasings.add(
                ShellCasing(
                    screenX = 0.62f - adsAmount * 0.08f,
                    screenY = 0.62f + adsAmount * 0.05f,
                    vx = 0.42f + rng.nextFloat() * 0.25f,
                    vy = -(0.35f + rng.nextFloat() * 0.25f),
                    angle = rng.nextFloat() * 6.28f,
                    spin = 12f + rng.nextFloat() * 14f,
                    life = 0.55f
                )
            )
        }

        val spreadMult = (1f - adsAmount * 0.78f).coerceAtLeast(0.10f) * (if (p.crouching) 0.78f else 1.0f)
        val effSpread = stats.spread * spreadMult + (p.moveSpeed * 0.004f * (1f - adsAmount * 0.7f))

        var anyHit = false
        var anyHeadshot = false
        var anyKill = false

        repeat(wDef.pelletsPerShot) {
            val yawOffset = (rng.nextFloat() - 0.5f) * 2f * effSpread
            val pitchOffset = (rng.nextFloat() - 0.5f) * 2f * effSpread
            val shotYaw = p.yaw + yawOffset
            val shotPitch = p.pitch + pitchOffset

            val hit = castBulletRay(
                shooter = p,
                yaw = shotYaw,
                pitch = shotPitch,
                maxDist = stats.range,
                baseDamage = stats.damage,
                weaponName = wDef.name
            )
            if (hit.hitActor) {
                anyHit = true
                if (hit.headshot) anyHeadshot = true
                if (hit.killed) anyKill = true
            }
        }

        if (anyHit) {
            hitmarkerTimer = if (anyKill) 0.34f else 0.18f
            hitmarkerHeadshot = anyHeadshot
            hitmarkerKill = anyKill
            if (anyKill) {
                killFlash = 0.85f
                soundEngine.playKill()
            } else {
                soundEngine.playHitmarker(anyHeadshot)
            }
        }

        val newMag = if (usingSecondary) secondaryMag else primaryMag
        if (newMag <= 0 && settings.autoReload) {
            triggerReload()
        }
    }

    private data class BulletResult(val hitActor: Boolean, val headshot: Boolean, val killed: Boolean)

    private fun castBulletRay(
        shooter: CombatActor,
        yaw: Float,
        pitch: Float,
        maxDist: Float,
        baseDamage: Float,
        weaponName: String
    ): BulletResult {
        val dirX = cos(yaw)
        val dirY = sin(yaw)
        val wallDist = castWallDistance(shooter.x, shooter.y, dirX, dirY, maxDist)
        val startZ = if (shooter.id == localPlayer.id) currentEyeHeight + shooter.z else (if (shooter.crouching) 0.38f else 0.56f) + shooter.z

        var closestActor: CombatActor? = null
        var closestDist = wallDist
        var isHeadshot = false

        for (target in actors) {
            if (target.id == shooter.id || !target.alive) continue
            if (gameMode == GameMode.TDM && target.team == shooter.team) continue

            val toX = target.x - shooter.x
            val toY = target.y - shooter.y
            val proj = toX * dirX + toY * dirY
            if (proj <= 0.15f || proj >= closestDist) continue

            val perpSq = (toX * toX + toY * toY) - proj * proj
            val hitRadius = if (shooter.kind == ActorKind.LOCAL_PLAYER) 0.36f else 0.28f
            if (perpSq <= hitRadius * hitRadius) {
                // Vertical hitbox evaluation (Head vs Torso vs Legs)
                val rayZ = startZ + sin(pitch) * proj
                val targetHeight = if (target.crouching) 0.58f else 0.86f
                val targetTop = target.z + targetHeight
                val targetBot = target.z - 0.08f
                if (rayZ in targetBot..(targetTop + 0.18f)) {
                    closestDist = proj
                    closestActor = target
                    isHeadshot = rayZ >= target.z + targetHeight * 0.72f
                }
            }
        }

        val endX = shooter.x + dirX * closestDist
        val endY = shooter.y + dirY * closestDist
        val endZ = (startZ + sin(pitch) * closestDist).coerceIn(0.05f, 1.4f)

        // Tracer VFX
        if (settings.showParticles) {
            val tracerColor = when {
                shooter.kind == ActorKind.LOCAL_PLAYER -> 0xFFFFDF88.toInt()
                shooter.team == localPlayer.team -> 0xFF64E1FF.toInt()
                else -> 0xFFFF7A5A.toInt()
            }
            tracers.add(
                WorldTracer(
                    startX = shooter.x + dirX * 0.35f,
                    startY = shooter.y + dirY * 0.35f,
                    startZ = startZ - 0.08f,
                    endX = endX,
                    endY = endY,
                    endZ = endZ,
                    color = tracerColor,
                    life = 0.09f,
                    maxLife = 0.09f
                )
            )
        }

        if (closestActor != null) {
            val distFalloff = (1f - (closestDist / (maxDist * 1.35f))).coerceIn(0.45f, 1.0f)
            val zoneMult = if (isHeadshot) 2.0f else 1.0f
            val finalDmg = (baseDamage * distFalloff * zoneMult).toInt().coerceAtLeast(6)

            val killed = applyDamage(closestActor, finalDmg, shooter, weaponName, isHeadshot)
            if (settings.showParticles && settings.graphicsQuality.particlesEnabled) {
                spawnBurstParticles(endX, endY, endZ, count = if (isHeadshot) 10 else 6, color = if (isHeadshot) 0xFFFFCA28.toInt() else 0xFFEF5350.toInt())
            }
            if (shooter.id == localPlayer.id && settings.showDamageNumbers) {
                floatingDamages.add(
                    FloatingDamage(endX, endY, endZ + 0.14f, finalDmg, isHeadshot, life = 0.65f)
                )
            }
            return BulletResult(true, isHeadshot, killed)
        } else {
            // Wall spark impact VFX
            if (settings.showParticles && settings.graphicsQuality.particlesEnabled && closestDist < maxDist) {
                spawnBurstParticles(endX - dirX * 0.06f, endY - dirY * 0.06f, endZ, count = 5, color = 0xFFFFB74D.toInt())
                spawnBurstParticles(endX - dirX * 0.08f, endY - dirY * 0.08f, endZ, count = 2, color = map.fogColor, smoke = true)
            }
            return BulletResult(false, false, false)
        }
    }

    private fun applyDamage(
        target: CombatActor,
        amount: Int,
        attacker: CombatActor?,
        weaponName: String,
        headshot: Boolean
    ): Boolean {
        if (!target.alive) return false
        target.hp = (target.hp - amount).coerceAtLeast(0)
        target.hitFlinch = 1.0f
        target.lastHitById = attacker?.id

        if (target.id == localPlayer.id) {
            damageFlash = (damageFlash + 0.65f).coerceAtMost(1.0f)
            healthRegenDelay = 3.2f
            screenShake = (screenShake + 0.35f).coerceAtMost(0.9f)
            if (attacker != null) {
                val angToAttacker = atan2(attacker.y - localPlayer.y, attacker.x - localPlayer.x)
                damageIndicators.add(DamageIndicator(normalizeAngle(angToAttacker - localPlayer.yaw), 0.85f))
            }
            onHapticEvent?.invoke(false)
        }

        if (target.hp <= 0) {
            target.alive = false
            target.deathAnim = 0f
            target.respawnTimer = if (target.id == localPlayer.id) 2.5f else 3.2f
            target.deaths++
            if (target.id == localPlayer.id) currentKillStreak = 0

            if (attacker != null && attacker.id != target.id) {
                attacker.kills++
                attacker.score += if (headshot) 150 else 100
                if (gameMode == GameMode.TDM) {
                    if (attacker.team == TeamSide.ALPHA) alphaScore++ else bravoScore++
                } else {
                    if (attacker.id == localPlayer.id) {
                        alphaScore = max(alphaScore, attacker.kills)
                    } else {
                        bravoScore = max(bravoScore, attacker.kills)
                    }
                }

                if (attacker.id == localPlayer.id) {
                    currentKillStreak++
                    multiKillCount++
                    multiKillTimer = 4.0f
                    awardMedals(headshot)
                }

                addKillFeed(attacker, target, weaponName, headshot)
                checkScoreLimit()
            }
            return true
        }
        return false
    }

    private fun awardMedals(headshot: Boolean) {
        val medal = when {
            !firstBloodClaimed -> {
                firstBloodClaimed = true
                MedalPopup(nextEventId++, "FIRST BLOOD", "+100 BONUS XP", 0xFFEF5350)
            }
            multiKillCount >= 3 -> MedalPopup(nextEventId++, "TRIPLE KILL", "RELENTLESS!", 0xFFFFCA28)
            multiKillCount == 2 -> MedalPopup(nextEventId++, "DOUBLE KILL", "CLEAN SWEEP", 0xFFFFA726)
            currentKillStreak == 5 -> MedalPopup(nextEventId++, "BLOODTHIRSTY", "5 KILL STREAK", 0xFFFF5252)
            headshot -> MedalPopup(nextEventId++, "HEADSHOT", "2.0X PRECISION", 0xFFFFD54F)
            else -> null
        }
        if (medal != null) activeMedal = medal
    }

    private fun addKillFeed(killer: CombatActor, victim: CombatActor, weaponName: String, headshot: Boolean) {
        killFeed.add(
            0,
            KillFeedEntry(
                id = nextEventId++,
                killer = killer.callsign,
                victim = victim.callsign,
                weaponName = weaponName,
                headshot = headshot,
                killerTeam = killer.team,
                isLocalKiller = killer.id == localPlayer.id,
                isLocalVictim = victim.id == localPlayer.id
            )
        )
        while (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
    }

    private fun checkScoreLimit() {
        val finished = alphaScore >= scoreLimit || bravoScore >= scoreLimit
        if (finished && !matchFinished) {
            finishMatch()
        } else if (isOnlineMatch) {
            onScoreChanged?.invoke(alphaScore, bravoScore, false)
        }
    }

    private fun finishMatch() {
        if (matchFinished) return
        matchFinished = true
        fireHeld = false
        localPlayer.firing = false
        victory = if (gameMode == GameMode.TDM) {
            if (localTeam == TeamSide.ALPHA) alphaScore >= bravoScore else bravoScore >= alphaScore
        } else {
            val top = actors.maxByOrNull { it.kills }
            top?.id == localPlayer.id
        }
        val perkMult = GameCatalog.perkById(loadout.perkId).xpBonus
        xpEarned = ((localPlayer.kills * 85 + (if (victory) 250 else 90) + 60) * perkMult).toInt()
        onScoreChanged?.invoke(alphaScore, bravoScore, true)
    }

    private fun respawnActor(actor: CombatActor) {
        val sp = pickSpawn(actor.team)
        actor.x = sp.x
        actor.y = sp.y
        actor.z = 0f
        actor.vz = 0f
        actor.hp = actor.maxHp
        actor.alive = true
        actor.crouching = false
        actor.sliding = false
        actor.hitFlinch = 0f
        actor.deathAnim = 0f
        actor.yaw = atan2(9.0f - sp.y, 9.0f - sp.x)
        if (actor.id == localPlayer.id) {
            reloadTimer = 0f
            damageFlash = 0f
        }
    }

    private fun updateBotsAndRemotes(dt: Float) {
        val diff = settings.botDifficulty
        for (a in actors) {
            if (a.id == localPlayer.id) continue
            a.hitFlinch = (a.hitFlinch - dt * 4.5f).coerceAtLeast(0f)
            a.muzzleFlashTimer = (a.muzzleFlashTimer - dt).coerceAtLeast(0f)

            if (a.kind == ActorKind.REMOTE_PLAYER) {
                val lerp = (dt * 12f).coerceAtMost(1f)
                a.x += (a.targetX - a.x) * lerp
                a.y += (a.targetY - a.y) * lerp
                a.z += (a.targetZ - a.z) * lerp
                a.yaw += normalizeAngle(a.targetYaw - a.yaw) * lerp
                a.pitch += (a.targetPitch - a.pitch) * lerp
                a.moveSpeed = hypot(a.targetX - a.x, a.targetY - a.y) / dt
                if (a.moveSpeed > 0.25f) a.stridePhase += dt * 10f
                if (!a.alive) a.deathAnim = (a.deathAnim + dt * 2.5f).coerceAtMost(1f)
                continue
            }

            // Bot AI
            if (!a.alive) {
                a.firing = false
                a.respawnTimer -= dt
                a.deathAnim = (a.deathAnim + dt * 2.2f).coerceAtMost(1f)
                if (a.respawnTimer <= 0f && !matchFinished) respawnActor(a)
                continue
            }

            if (matchFinished) {
                a.firing = false
                continue
            }

            a.fireTimer = (a.fireTimer - dt).coerceAtLeast(0f)
            a.aiStrafeTimer -= dt
            if (a.aiStrafeTimer <= 0f) {
                a.aiStrafeDir = if (rng.nextBoolean()) 1f else -1f
                a.aiStrafeTimer = 0.8f + rng.nextFloat() * 1.4f
            }

            // Find closest visible enemy
            var target: CombatActor? = null
            var bestDist = 17.5f
            for (other in actors) {
                if (other.id == a.id || !other.alive) continue
                if (gameMode == GameMode.TDM && other.team == a.team) continue
                val d = hypot(other.x - a.x, other.y - a.y)
                if (d < bestDist && hasLineOfSight(a.x, a.y, other.x, other.y)) {
                    bestDist = d
                    target = other
                }
            }

            if (target != null) {
                val ang = atan2(target.y - a.y, target.x - a.x)
                a.yaw += normalizeAngle(ang - a.yaw) * (dt * 7.5f).coerceAtMost(1f)
                a.aiVisibleTimer += dt

                // Tactical strafe combat
                val strafeAngle = ang + (Math.PI.toFloat() / 2f) * a.aiStrafeDir
                val desiredApproach = if (bestDist > 7.5f) 0.5f else if (bestDist < 3.0f) -0.5f else 0f
                val spd = 2.65f * diff.moveSpeedScale
                val vx = (cos(strafeAngle) * 0.85f + cos(ang) * desiredApproach) * spd
                val vy = (sin(strafeAngle) * 0.85f + sin(ang) * desiredApproach) * spd
                moveWithCollisions(a, vx * dt, vy * dt)
                a.moveSpeed = hypot(vx, vy)
                a.stridePhase += dt * 9.5f

                // Engage if reaction elapsed
                if (a.aiVisibleTimer >= diff.reactionSeconds && abs(normalizeAngle(ang - a.yaw)) < 0.35f) {
                    a.firing = true
                    if (a.fireTimer <= 0f) {
                        val wDef = GameCatalog.weaponById(a.weaponId)
                        a.fireTimer = (60f / wDef.roundsPerMinute) / (diff.fireRateScale * 0.55f)
                        a.muzzleFlashTimer = 0.065f
                        val distToLocal = hypot(a.x - localPlayer.x, a.y - localPlayer.y)
                        soundEngine.playGunshot(wDef.weaponClass, false, (1f - distToLocal / 22f).coerceIn(0.10f, 0.52f))

                        val spread = (1f - diff.accuracy) * 0.24f
                        val shotYaw = a.yaw + (rng.nextFloat() - 0.5f) * 2f * spread
                        val shotPitch = (rng.nextFloat() - 0.5f) * 0.12f
                        castBulletRay(a, shotYaw, shotPitch, wDef.baseRange * 0.85f, wDef.baseDamage * 0.34f, wDef.name)
                    }
                } else {
                    a.firing = false
                }
            } else {
                a.firing = false
                a.aiVisibleTimer = 0f
                // Patrol toward waypoint
                val dwp = hypot(a.aiTargetX - a.x, a.aiTargetY - a.y)
                if (dwp < 1.1f) {
                    val wp = map.waypoints.random(rng)
                    a.aiTargetX = wp.x
                    a.aiTargetY = wp.y
                }
                val ang = atan2(a.aiTargetY - a.y, a.aiTargetX - a.x)
                a.yaw += normalizeAngle(ang - a.yaw) * (dt * 5.0f).coerceAtMost(1f)
                val spd = 2.85f * diff.moveSpeedScale
                val moved = moveWithCollisions(a, cos(ang) * spd * dt, sin(ang) * spd * dt)
                if (!moved) {
                    val wp = map.waypoints.random(rng)
                    a.aiTargetX = wp.x
                    a.aiTargetY = wp.y
                }
                a.moveSpeed = spd
                a.stridePhase += dt * 9.0f
            }
        }
    }

    private fun updateGrenades(dt: Float) {
        val it = grenades.iterator()
        while (it.hasNext()) {
            val g = it.next()
            g.fuse -= dt
            val nx = g.x + g.vx * dt
            val ny = g.y + g.vy * dt
            if (map.isSolid(nx.toInt(), g.y.toInt())) {
                g.vx = -g.vx * 0.52f
                soundEngine.playGrenadeBounce()
            } else {
                g.x = nx
            }
            if (map.isSolid(g.x.toInt(), ny.toInt())) {
                g.vy = -g.vy * 0.52f
                soundEngine.playGrenadeBounce()
            } else {
                g.y = ny
            }
            g.z += g.vz * dt
            g.vz -= 13.5f * dt
            if (g.z <= 0.08f) {
                g.z = 0.08f
                if (abs(g.vz) > 1.2f) {
                    g.vz = -g.vz * 0.42f
                    g.vx *= 0.72f
                    g.vy *= 0.72f
                    soundEngine.playGrenadeBounce()
                } else {
                    g.vz = 0f
                    g.vx *= 0.85f
                    g.vy *= 0.85f
                }
            }

            if (g.fuse <= 0f) {
                explodeGrenade(g)
                it.remove()
            }
        }
    }

    private fun explodeGrenade(g: GrenadeEntity) {
        val distToLocal = hypot(g.x - localPlayer.x, g.y - localPlayer.y)
        soundEngine.playExplosion((1f - distToLocal / 20f).coerceIn(0.28f, 1.0f))
        if (distToLocal < g.blastRadius * 1.4f) {
            screenShake = (screenShake + 0.9f * (1f - distToLocal / (g.blastRadius * 1.5f))).coerceAtMost(1.0f)
            onHapticEvent?.invoke(true)
        }
        if (settings.showParticles) {
            spawnBurstParticles(g.x, g.y, 0.25f, count = 24, color = 0xFFFF9800.toInt())
            spawnBurstParticles(g.x, g.y, 0.35f, count = 12, color = 0xFF3E3E42.toInt(), smoke = true)
        }
        val owner = actors.firstOrNull { it.id == g.ownerId }
        for (a in actors) {
            if (!a.alive) continue
            if (gameMode == GameMode.TDM && a.team == g.ownerTeam && a.id != g.ownerId) continue
            val d = hypot(a.x - g.x, a.y - g.y)
            if (d <= g.blastRadius && hasLineOfSight(g.x, g.y, a.x, a.y)) {
                val dmg = (g.maxDamage * (1f - d / g.blastRadius)).toInt().coerceAtLeast(18)
                val killed = applyDamage(a, dmg, owner, "M67 FRAG", false)
                if (owner?.id == localPlayer.id && a.id != localPlayer.id) {
                    hitmarkerTimer = if (killed) 0.35f else 0.22f
                    hitmarkerKill = killed
                    if (killed) soundEngine.playKill() else soundEngine.playHitmarker(false)
                }
            }
        }
    }

    private fun spawnBurstParticles(
        x: Float,
        y: Float,
        z: Float,
        count: Int,
        color: Int,
        smoke: Boolean = false
    ) {
        if (particles.size > 160) return
        repeat(count) {
            val ang = rng.nextFloat() * 6.283f
            val spd = if (smoke) 0.4f + rng.nextFloat() * 1.2f else 1.5f + rng.nextFloat() * 4.5f
            val life = if (smoke) 0.55f + rng.nextFloat() * 0.4f else 0.20f + rng.nextFloat() * 0.22f
            particles.add(
                WorldParticle(
                    x = x,
                    y = y,
                    z = z,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd,
                    vz = if (smoke) 0.8f + rng.nextFloat() * 1.2f else 1.2f + rng.nextFloat() * 3.0f,
                    color = color,
                    size = if (smoke) 0.22f + rng.nextFloat() * 0.14f else 0.045f + rng.nextFloat() * 0.03f,
                    life = life,
                    maxLife = life,
                    gravity = if (smoke) -0.8f else 7.8f,
                    isSmoke = smoke
                )
            )
        }
    }

    private fun updateVfx(dt: Float) {
        tracers.removeAll { it.life -= dt; it.life <= 0f }
        particles.removeAll {
            it.x += it.vx * dt
            it.y += it.vy * dt
            it.z = (it.z + it.vz * dt).coerceAtLeast(0.03f)
            it.vz -= it.gravity * dt
            it.life -= dt
            it.life <= 0f
        }
        shellCasings.removeAll {
            it.screenX += it.vx * dt
            it.screenY += it.vy * dt
            it.vy += 1.65f * dt
            it.angle += it.spin * dt
            it.life -= dt
            it.life <= 0f
        }
        floatingDamages.removeAll {
            it.life -= dt
            it.life <= 0f
        }
        damageIndicators.removeAll {
            it.life -= dt
            it.life <= 0f
        }
        killFeed.removeAll { it.age += dt; it.age > 5.0f }
        activeMedal?.let {
            it.age += dt
            if (it.age > 2.1f) activeMedal = null
        }
    }

    private fun moveWithCollisions(actor: CombatActor, dx: Float, dy: Float): Boolean {
        var moved = false
        val nx = actor.x + dx
        if (!collides(nx, actor.y)) {
            actor.x = nx
            moved = true
        }
        val ny = actor.y + dy
        if (!collides(actor.x, ny)) {
            actor.y = ny
            moved = true
        }
        return moved
    }

    private fun collides(x: Float, y: Float): Boolean {
        val r = playerRadius
        return map.isSolid((x - r).toInt(), (y - r).toInt()) ||
            map.isSolid((x + r).toInt(), (y - r).toInt()) ||
            map.isSolid((x - r).toInt(), (y + r).toInt()) ||
            map.isSolid((x + r).toInt(), (y + r).toInt())
    }

    fun hasLineOfSight(x1: Float, y1: Float, x2: Float, y2: Float): Boolean {
        val dx = x2 - x1
        val dy = y2 - y1
        val dist = hypot(dx, dy)
        if (dist < 0.05f) return true
        return castWallDistance(x1, y1, dx / dist, dy / dist, dist) >= dist - 0.1f
    }

    private fun castWallDistance(ox: Float, oy: Float, dirX: Float, dirY: Float, maxDist: Float): Float {
        var mapX = ox.toInt()
        var mapY = oy.toInt()
        val deltaX = if (abs(dirX) < 1e-6f) 1e6f else abs(1f / dirX)
        val deltaY = if (abs(dirY) < 1e-6f) 1e6f else abs(1f / dirY)
        val stepX: Int
        var sideDistX: Float
        if (dirX < 0) {
            stepX = -1
            sideDistX = (ox - mapX) * deltaX
        } else {
            stepX = 1
            sideDistX = (mapX + 1f - ox) * deltaX
        }
        val stepY: Int
        var sideDistY: Float
        if (dirY < 0) {
            stepY = -1
            sideDistY = (oy - mapY) * deltaY
        } else {
            stepY = 1
            sideDistY = (mapY + 1f - oy) * deltaY
        }

        var dist = 0f
        while (dist < maxDist) {
            if (sideDistX < sideDistY) {
                dist = sideDistX
                sideDistX += deltaX
                mapX += stepX
            } else {
                dist = sideDistY
                sideDistY += deltaY
                mapY += stepY
            }
            if (map.isSolid(mapX, mapY)) return dist.coerceAtMost(maxDist)
        }
        return maxDist
    }

    fun currentFovRadians(): Float {
        val baseRad = Math.toRadians(settings.fovDegrees.toDouble()).toFloat()
        val zoom = 1f + adsAmount * (activeStats.adsZoom - 1f)
        return (baseRad / zoom).coerceIn(0.32f, 1.85f)
    }

    fun horizonPixelY(viewH: Float): Float {
        val p = localPlayer
        val bobY = sin(walkBobPhase) * 0.015f * walkBobAmount * (1f - adsAmount * 0.7f)
        val deathDrop = if (!p.alive) -0.18f * p.deathAnim else 0f
        val pitchShift = (p.pitch + bobY + deathDrop) * viewH * 0.72f
        return viewH * 0.5f + pitchShift
    }

    private fun renderWorld() {
        val w = fbWidth
        val h = fbHeight
        val px = pixels
        val p = localPlayer
        val fov = currentFovRadians()
        val planeScale = kotlin.math.tan(fov * 0.5f)
        val dirX = cos(p.yaw)
        val dirY = sin(p.yaw)
        val planeX = -dirY * planeScale
        val planeY = dirX * planeScale

        val bobY = sin(walkBobPhase) * 0.015f * walkBobAmount * (1f - adsAmount * 0.7f)
        val deathDrop = if (!p.alive) -0.18f * p.deathAnim else 0f
        val horizon = (h * 0.5f + (p.pitch + bobY + deathDrop) * h * 0.72f).toInt()
        val texSize = textures.size
        val floorTex = textures.floor

        val skyTopR = Color.red(map.skyTopColor)
        val skyTopG = Color.green(map.skyTopColor)
        val skyTopB = Color.blue(map.skyTopColor)
        val skyBotR = Color.red(map.skyBottomColor)
        val skyBotG = Color.green(map.skyBottomColor)
        val skyBotB = Color.blue(map.skyBottomColor)
        val fogR = Color.red(map.fogColor)
        val fogG = Color.green(map.fogColor)
        val fogB = Color.blue(map.fogColor)
        val ceilR = Color.red(map.ceilingColor)
        val ceilG = Color.green(map.ceilingColor)
        val ceilB = Color.blue(map.ceilingColor)

        val lightFlash = if (settings.showMuzzleLight && settings.graphicsQuality.dynamicLight) muzzleLight * 0.55f else 0f
        val ambient = map.ambientLight
        val eyeZ = (currentEyeHeight + p.z).coerceAtLeast(0.18f)

        // 1. Sky / Ceiling & Textured Floor Scanlines
        val rayDirX0 = dirX - planeX
        val rayDirY0 = dirY - planeY
        val rayDirX1 = dirX + planeX
        val rayDirY1 = dirY + planeY
        val posZBase = eyeZ * h * 0.85f
        val drawFloorTex = settings.graphicsQuality.textureDetail >= 1

        for (y in 0 until h) {
            val rowOff = y * w
            if (y < horizon) {
                if (map.isOutdoor) {
                    val t = (y.toFloat() / horizon.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val r = (skyTopR + (skyBotR - skyTopR) * t).toInt()
                    val g = (skyTopG + (skyBotG - skyTopG) * t).toInt()
                    val b = (skyTopB + (skyBotB - skyTopB) * t).toInt()
                    val c = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    px.fill(c, rowOff, rowOff + w)
                } else {
                    val pDist = ((horizon - y).toFloat() / horizon.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val shade = 0.55f + 0.45f * pDist
                    val r = (ceilR * shade + fogR * (1f - shade)).toInt().coerceIn(0, 255)
                    val g = (ceilG * shade + fogG * (1f - shade)).toInt().coerceIn(0, 255)
                    val b = (ceilB * shade + fogB * (1f - shade)).toInt().coerceIn(0, 255)
                    val c = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    px.fill(c, rowOff, rowOff + w)
                }
            } else {
                val pDist = (y - horizon).coerceAtLeast(1)
                val rowDistance = (posZBase / pDist).coerceAtMost(32f)
                val fog = (1f - kotlin.math.exp(-rowDistance * map.fogDensity * 1.1f)).coerceIn(0f, 0.94f)
                val invFog = 1f - fog

                if (!drawFloorTex) {
                    val fR = ((Color.red(map.floorColorA) * invFog + fogR * fog)).toInt().coerceIn(0, 255)
                    val fG = ((Color.green(map.floorColorA) * invFog + fogG * fog)).toInt().coerceIn(0, 255)
                    val fB = ((Color.blue(map.floorColorA) * invFog + fogB * fog)).toInt().coerceIn(0, 255)
                    val c = (0xFF shl 24) or (fR shl 16) or (fG shl 8) or fB
                    px.fill(c, rowOff, rowOff + w)
                } else {
                    val floorStepX = rowDistance * (rayDirX1 - rayDirX0) / w
                    val floorStepY = rowDistance * (rayDirY1 - rayDirY0) / w
                    var fx = p.x + rowDistance * rayDirX0
                    var fy = p.y + rowDistance * rayDirY0
                    val dynLight = (ambient + if (rowDistance < 6f) lightFlash * (1f - rowDistance / 6f) else 0f) * invFog
                    val baseFogR = fogR * fog
                    val baseFogG = fogG * fog
                    val baseFogB = fogB * fog

                    for (x in 0 until w) {
                        val tx = ((fx * texSize).toInt()) and 63
                        val ty = ((fy * texSize).toInt()) and 63
                        val tc = floorTex[(ty shl 6) + tx]
                        val r = (((tc ushr 16) and 0xFF) * dynLight + baseFogR).toInt().coerceIn(0, 255)
                        val g = (((tc ushr 8) and 0xFF) * dynLight + baseFogG).toInt().coerceIn(0, 255)
                        val b = ((tc and 0xFF) * dynLight + baseFogB).toInt().coerceIn(0, 255)
                        px[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        fx += floorStepX
                        fy += floorStepY
                    }
                }
            }
        }

        // 2. Textured Vertical Wall Strips via DDA Raycasting
        val zBuf = zBuffer
        for (x in 0 until w) {
            val cameraX = 2f * x / w - 1f
            val rDirX = dirX + planeX * cameraX
            val rDirY = dirY + planeY * cameraX

            var mapX = p.x.toInt()
            var mapY = p.y.toInt()
            val deltaDistX = if (abs(rDirX) < 1e-6f) 1e6f else abs(1f / rDirX)
            val deltaDistY = if (abs(rDirY) < 1e-6f) 1e6f else abs(1f / rDirY)

            val stepX: Int
            var sideDistX: Float
            if (rDirX < 0) {
                stepX = -1
                sideDistX = (p.x - mapX) * deltaDistX
            } else {
                stepX = 1
                sideDistX = (mapX + 1f - p.x) * deltaDistX
            }
            val stepY: Int
            var sideDistY: Float
            if (rDirY < 0) {
                stepY = -1
                sideDistY = (p.y - mapY) * deltaDistY
            } else {
                stepY = 1
                sideDistY = (mapY + 1f - p.y) * deltaDistY
            }

            var hit = false
            var side = 0
            var wallType = 1
            var steps = 0
            while (!hit && steps < 38) {
                if (sideDistX < sideDistY) {
                    sideDistX += deltaDistX
                    mapX += stepX
                    side = 0
                } else {
                    sideDistY += deltaDistY
                    mapY += stepY
                    side = 1
                }
                val wt = map.wallAt(mapX, mapY)
                if (wt > 0) {
                    hit = true
                    wallType = wt
                }
                steps++
            }

            val perpWallDist = (if (side == 0) sideDistX - deltaDistX else sideDistY - deltaDistY).coerceAtLeast(0.12f)
            zBuf[x] = perpWallDist

            // Compute wall projection height accounting for player eye height / jump
            val wallScreenH = (h * 0.96f / perpWallDist).toInt().coerceAtLeast(1)
            val eyeShift = ((eyeZ - 0.5f) * wallScreenH).toInt()
            val rawStart = horizon - wallScreenH / 2 + eyeShift
            val rawEnd = rawStart + wallScreenH
            val drawStart = rawStart.coerceIn(0, h - 1)
            val drawEnd = rawEnd.coerceIn(0, h - 1)

            var wallX = if (side == 0) p.y + perpWallDist * rDirY else p.x + perpWallDist * rDirX
            wallX -= floor(wallX)
            var texX = (wallX * texSize).toInt().coerceIn(0, 63)
            if (side == 0 && rDirX > 0) texX = 63 - texX
            if (side == 1 && rDirY < 0) texX = 63 - texX

            val wallTex = textures.walls[(wallType - 1).coerceIn(0, 3)]
            val sideShade = if (side == 1) 0.78f else 1.0f
            val fog = (1f - kotlin.math.exp(-perpWallDist * map.fogDensity)).coerceIn(0f, 0.92f)
            val invFog = 1f - fog
            val localLight = ambient * sideShade + if (perpWallDist < 7.5f) lightFlash * (1f - perpWallDist / 7.5f) else 0f
            val lightMul = localLight * invFog
            val baseFogR = fogR * fog
            val baseFogG = fogG * fog
            val baseFogB = fogB * fog

            val stepTex = texSize.toFloat() / wallScreenH
            var texPos = (drawStart - rawStart) * stepTex

            for (y in drawStart..drawEnd) {
                val texY = (texPos.toInt()) and 63
                texPos += stepTex
                val tc = wallTex[(texY shl 6) + texX]
                val r = (((tc ushr 16) and 0xFF) * lightMul + baseFogR).toInt().coerceIn(0, 255)
                val g = (((tc ushr 8) and 0xFF) * lightMul + baseFogG).toInt().coerceIn(0, 255)
                val b = ((tc and 0xFF) * lightMul + baseFogB).toInt().coerceIn(0, 255)
                px[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        worldBitmap.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun normalizeAngle(a: Float): Float {
        var r = a
        while (r > Math.PI) r -= (2 * Math.PI).toFloat()
        while (r < -Math.PI) r += (2 * Math.PI).toFloat()
        return r
    }

    fun buildHudSnapshot(): HudSnapshot = HudSnapshot(
        hp = localPlayer.hp,
        maxHp = localPlayer.maxHp,
        alive = localPlayer.alive,
        respawnRemaining = localPlayer.respawnTimer.coerceAtLeast(0f),
        ammoInMag = if (usingSecondary) secondaryMag else primaryMag,
        magCapacity = activeStats.magSize,
        reserveAmmo = if (usingSecondary) secondaryReserve else primaryReserve,
        grenadesLeft = grenadesLeft,
        reloading = reloadTimer > 0f,
        reloadProgress = if (reloadTimer > 0f) (1f - reloadTimer / reloadDuration).coerceIn(0f, 1f) else 0f,
        adsActive = adsWanted,
        adsAmount = adsAmount,
        sprinting = sprinting,
        crouching = localPlayer.crouching,
        sliding = localPlayer.sliding,
        usingSecondary = usingSecondary,
        activeWeaponName = activeWeaponDef.name,
        activeWeaponBuild = activeBuild,
        activeOpticId = activeBuild.opticId,
        alphaScore = alphaScore,
        bravoScore = bravoScore,
        scoreLimit = scoreLimit,
        timeRemainingSec = timeRemainingSec.toInt(),
        localKills = localPlayer.kills,
        localDeaths = localPlayer.deaths,
        localScore = localPlayer.score,
        killStreak = currentKillStreak,
        fps = currentFps,
        killFeed = killFeed.toList(),
        activeMedal = activeMedal,
        scoreboard = actors
            .map {
                ScoreboardRow(
                    id = it.id,
                    callsign = it.callsign,
                    team = it.team,
                    kills = it.kills,
                    deaths = it.deaths,
                    score = it.score,
                    isLocal = it.id == localPlayer.id,
                    isBot = it.kind == ActorKind.BOT,
                    alive = it.alive
                )
            }
            .sortedWith(compareByDescending<ScoreboardRow> { it.kills }.thenByDescending { it.score }),
        matchFinished = matchFinished,
        victory = victory,
        xpEarned = xpEarned
    )
}
