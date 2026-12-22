package com.example.game.engine

import com.example.game.model.TeamSide
import com.example.game.model.WeaponBuild

enum class ActorKind {
    LOCAL_PLAYER,
    BOT,
    REMOTE_PLAYER
}

class CombatActor(
    val id: String,
    val callsign: String,
    val kind: ActorKind,
    val team: TeamSide,
    var operatorId: String,
    var weaponId: String,
    var x: Float,
    var y: Float, // map Y (ground plane coordinate)
    var z: Float = 0f, // vertical height above floor (jump)
    var vz: Float = 0f,
    var yaw: Float = 0f, // radians
    var pitch: Float = 0f, // radians
    var hp: Int = 100,
    var maxHp: Int = 100,
    var alive: Boolean = true,
    var crouching: Boolean = false,
    var sliding: Boolean = false,
    var firing: Boolean = false,
    var fireTimer: Float = 0f,
    var respawnTimer: Float = 0f,
    var hitFlinch: Float = 0f,
    var deathAnim: Float = 0f, // 0..1 collapse progress
    var stridePhase: Float = 0f,
    var moveSpeed: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var kills: Int = 0,
    var deaths: Int = 0,
    var score: Int = 0,
    var lastHitById: String? = null,
    // AI fields
    var aiTargetX: Float = 9f,
    var aiTargetY: Float = 9f,
    var aiStrafeDir: Float = 1f,
    var aiStrafeTimer: Float = 1.2f,
    var aiBurstTimer: Float = 0f,
    var aiReactionTimer: Float = 0f,
    var aiVisibleTimer: Float = 0f,
    // Remote interpolation targets
    var targetX: Float = x,
    var targetY: Float = y,
    var targetZ: Float = z,
    var targetYaw: Float = yaw,
    var targetPitch: Float = pitch
)

class WorldTracer(
    val startX: Float,
    val startY: Float,
    val startZ: Float,
    val endX: Float,
    val endY: Float,
    val endZ: Float,
    val color: Int,
    var life: Float,
    val maxLife: Float
)

class WorldParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val color: Int,
    val size: Float,
    var life: Float,
    val maxLife: Float,
    val gravity: Float = 6.5f,
    val isSmoke: Boolean = false
)

class ShellCasing(
    var screenX: Float,
    var screenY: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var spin: Float,
    var life: Float
)

class GrenadeEntity(
    val ownerId: String,
    val ownerTeam: TeamSide,
    val lethalId: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var fuse: Float,
    val maxDamage: Float,
    val blastRadius: Float,
    var active: Boolean = true
)

data class FloatingDamage(
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val amount: Int,
    val headshot: Boolean,
    var life: Float,
    val maxLife: Float = 0.65f
)

data class KillFeedEntry(
    val id: Long,
    val killer: String,
    val victim: String,
    val weaponName: String,
    val headshot: Boolean,
    val killerTeam: TeamSide,
    val isLocalKiller: Boolean,
    val isLocalVictim: Boolean,
    var age: Float = 0f
)

data class MedalPopup(
    val id: Long,
    val title: String,
    val subtitle: String,
    val accentHex: Long,
    var age: Float = 0f
)

data class DamageIndicator(
    val relativeAngle: Float, // radians from player forward
    var life: Float,
    val maxLife: Float = 0.75f
)

data class RemotePlayerInput(
    val userId: String,
    val callsign: String,
    val team: TeamSide,
    val operatorId: String,
    val weaponId: String,
    val posX: Float,
    val posY: Float,
    val posZ: Float,
    val yaw: Float,
    val pitch: Float,
    val hp: Int,
    val alive: Boolean,
    val crouching: Boolean,
    val sliding: Boolean,
    val firing: Boolean,
    val kills: Int,
    val deaths: Int,
    val score: Int
)

data class LocalPlayerSyncPacket(
    val posX: Float,
    val posY: Float,
    val posZ: Float,
    val yaw: Float,
    val pitch: Float,
    val hp: Int,
    val alive: Boolean,
    val crouching: Boolean,
    val sliding: Boolean,
    val firing: Boolean,
    val weaponId: String,
    val kills: Int,
    val deaths: Int,
    val score: Int
)

data class ScoreboardRow(
    val id: String,
    val callsign: String,
    val team: TeamSide,
    val kills: Int,
    val deaths: Int,
    val score: Int,
    val isLocal: Boolean,
    val isBot: Boolean,
    val alive: Boolean
)

data class HudSnapshot(
    val hp: Int = 100,
    val maxHp: Int = 100,
    val alive: Boolean = true,
    val respawnRemaining: Float = 0f,
    val ammoInMag: Int = 30,
    val magCapacity: Int = 30,
    val reserveAmmo: Int = 120,
    val grenadesLeft: Int = 2,
    val reloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val adsActive: Boolean = false,
    val adsAmount: Float = 0f,
    val sprinting: Boolean = false,
    val crouching: Boolean = false,
    val sliding: Boolean = false,
    val usingSecondary: Boolean = false,
    val activeWeaponName: String = "M4A1 TACTICAL",
    val activeWeaponBuild: WeaponBuild? = null,
    val activeOpticId: String = "optic_reddot",
    val alphaScore: Int = 0,
    val bravoScore: Int = 0,
    val scoreLimit: Int = 25,
    val timeRemainingSec: Int = 240,
    val localKills: Int = 0,
    val localDeaths: Int = 0,
    val localScore: Int = 0,
    val killStreak: Int = 0,
    val fps: Int = 60,
    val killFeed: List<KillFeedEntry> = emptyList(),
    val activeMedal: MedalPopup? = null,
    val scoreboard: List<ScoreboardRow> = emptyList(),
    val matchFinished: Boolean = false,
    val victory: Boolean = false,
    val xpEarned: Int = 0
)
