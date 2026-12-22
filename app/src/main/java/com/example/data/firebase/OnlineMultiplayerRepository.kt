package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.game.engine.LocalPlayerSyncPacket
import com.example.game.model.GameMode
import com.example.game.model.Loadout
import com.example.game.model.MapId
import com.example.game.model.TeamSide
import com.example.game.model.WeaponBuild
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Online multiplayer & cloud loadout repository using the named Enterprise Firestore database.
 * All mutations validate constraints up front and return Result<T> so callers never crash.
 */
class OnlineMultiplayerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing online multiplayer.")

    // --- Profile & Cloud Loadouts ---

    suspend fun ensureUserProfile(callsign: String, operatorId: String): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeCallsign = callsign.trim().ifBlank { "OPERATOR" }.take(20)
                val safeOp = operatorId.ifBlank { "op_ghost" }.take(32)
                val payload = mapOf(
                    "userId" to uid,
                    "callsign" to safeCallsign,
                    "operatorId" to safeOp,
                    "level" to 1L,
                    "xp" to 0L,
                    "kills" to 0L,
                    "deaths" to 0L,
                    "wins" to 0L,
                    "matches" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileAfterMatch(
        callsign: String,
        operatorId: String,
        killsAdded: Int,
        deathsAdded: Int,
        won: Boolean,
        xpEarned: Int
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            val existingXp = (snap.getLong("xp") ?: 0L) + xpEarned.coerceAtLeast(0)
            val newLevel = ((existingXp / 1000L) + 1L).coerceIn(1L, 500L)
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "callsign" to callsign.trim().ifBlank { "OPERATOR" }.take(20),
                        "operatorId" to operatorId.take(32),
                        "level" to newLevel,
                        "xp" to FieldValue.increment(xpEarned.toLong().coerceAtLeast(0L)),
                        "kills" to FieldValue.increment(killsAdded.toLong().coerceAtLeast(0L)),
                        "deaths" to FieldValue.increment(deathsAdded.toLong().coerceAtLeast(0L)),
                        "wins" to FieldValue.increment(if (won) 1L else 0L),
                        "matches" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ensureUserProfile(callsign, operatorId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeLoadouts(userId: String): Flow<List<Loadout>> = flow {
        val path = "users/$userId/loadouts"
        emitAll(
            db.collection("users").document(userId).collection("loadouts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LoadoutDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { doc -> doc.toDomain() }.sortedBy { it.slotIndex }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCloudLoadout(loadout: Loadout): Result<Unit> {
        var docPath = "users/unauthenticated/loadouts/slot_${loadout.slotIndex}"
        return try {
            val uid = requireUserId()
            val slot = loadout.slotIndex.coerceIn(0, 2)
            val ref = db.collection("users").document(uid).collection("loadouts").document("slot_$slot")
            docPath = ref.path
            val payload = mapOf(
                "slotIndex" to slot.toLong(),
                "name" to loadout.name.trim().ifBlank { "LOADOUT ${slot + 1}" }.take(24),
                "primaryWeaponId" to loadout.primary.weaponId.take(32),
                "primaryMuzzle" to loadout.primary.muzzleId.take(32),
                "primaryOptic" to loadout.primary.opticId.take(32),
                "primaryUnderbarrel" to loadout.primary.underbarrelId.take(32),
                "primaryMag" to loadout.primary.magId.take(32),
                "primaryCamo" to loadout.primary.camoId.take(32),
                "secondaryWeaponId" to loadout.secondary.weaponId.take(32),
                "secondaryMuzzle" to loadout.secondary.muzzleId.take(32),
                "secondaryOptic" to loadout.secondary.opticId.take(32),
                "secondaryCamo" to loadout.secondary.camoId.take(32),
                "operatorId" to loadout.operatorId.take(32),
                "lethalId" to loadout.lethalId.take(32),
                "perkId" to loadout.perkId.take(32),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Online Multiplayer Match Rooms ---

    fun observeWaitingRooms(userId: String): Flow<List<MatchRoomDoc>> =
        db.collection("match_rooms")
            .whereEqualTo("status", "WAITING")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    MatchRoomDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "match_rooms")
                }
                throw error
            }

    fun observeRoom(roomId: String, userId: String): Flow<MatchRoomDoc?> =
        db.collection("match_rooms").document(roomId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(MatchRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, "match_rooms/$roomId")
                }
                throw error
            }

    fun observeRoomPlayers(roomId: String, userId: String): Flow<List<RoomPlayerDoc>> =
        db.collection("match_rooms").document(roomId).collection("players")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    RoomPlayerDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "match_rooms/$roomId/players")
                }
                throw error
            }

    suspend fun createRoom(
        roomName: String,
        mapId: MapId,
        mode: GameMode,
        scoreLimit: Int,
        botsEnabled: Boolean,
        callsign: String,
        operatorId: String,
        weaponId: String
    ): Result<MatchRoomDoc> {
        var docPath = "match_rooms"
        return try {
            val uid = requireUserId()
            val code = generateRoomCode()
            val roomId = "room_$code"
            val roomRef = db.collection("match_rooms").document(roomId)
            docPath = roomRef.path
            val cleanName = roomName.trim().ifBlank { "${callsign.take(10)}'S LOBBY" }.take(32)
            val payload = mapOf(
                "roomCode" to code,
                "name" to cleanName,
                "hostUserId" to uid,
                "mapId" to mapId.name,
                "mode" to mode.name,
                "status" to "WAITING",
                "maxPlayers" to 8L,
                "scoreLimit" to scoreLimit.coerceIn(10, 50).toLong(),
                "alphaScore" to 0L,
                "bravoScore" to 0L,
                "memberUids" to listOf(uid),
                "botsEnabled" to botsEnabled,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()

            upsertPlayerState(
                roomId = roomId,
                callsign = callsign,
                team = TeamSide.ALPHA,
                operatorId = operatorId,
                weaponId = weaponId,
                memberUids = listOf(uid),
                sync = null
            )

            Result.success(
                MatchRoomDoc(
                    id = roomId,
                    roomCode = code,
                    name = cleanName,
                    hostUserId = uid,
                    mapId = mapId.name,
                    mode = mode.name,
                    status = "WAITING",
                    maxPlayers = 8L,
                    scoreLimit = scoreLimit.toLong(),
                    memberUids = listOf(uid),
                    botsEnabled = botsEnabled
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        callsign: String,
        operatorId: String,
        weaponId: String
    ): Result<MatchRoomDoc> {
        val cleanCode = rawCode.trim().uppercase().replace("ROOM_", "")
        val roomId = "room_$cleanCode"
        var docPath = "match_rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(cleanCode.matches(Regex("^[A-Z0-9]{4,8}$"))) { "Enter a valid 6-character room code." }
            val ref = db.collection("match_rooms").document(roomId)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) return Result.failure(IllegalArgumentException("Room $cleanCode not found."))
            val room = snap.toObject(MatchRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read room data."))
            if (room.status == "FINISHED") return Result.failure(IllegalStateException("This match has already ended."))

            val updatedMembers = if (uid in room.memberUids) room.memberUids else room.memberUids + uid
            if (uid !in room.memberUids) {
                ref.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val team = if (updatedMembers.indexOf(uid) % 2 == 0) TeamSide.ALPHA else TeamSide.BRAVO
            upsertPlayerState(
                roomId = roomId,
                callsign = callsign,
                team = team,
                operatorId = operatorId,
                weaponId = weaponId,
                memberUids = updatedMembers,
                sync = null
            )
            Result.success(room.copy(memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startRoomMatch(roomId: String): Result<Unit> {
        val path = "match_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("match_rooms").document(roomId).update(
                mapOf(
                    "status" to "PLAYING",
                    "alphaScore" to 0L,
                    "bravoScore" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomScore(roomId: String, alphaScore: Int, bravoScore: Int, finished: Boolean): Result<Unit> {
        val path = "match_rooms/$roomId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "alphaScore" to alphaScore.coerceIn(0, 100).toLong(),
                "bravoScore" to bravoScore.coerceIn(0, 100).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (finished) payload["status"] = "FINISHED"
            db.collection("match_rooms").document(roomId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String): Result<Unit> {
        val path = "match_rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("match_rooms").document(roomId)
            val snap = roomRef.get().await()
            if (snap.exists()) {
                val room = snap.toObject(MatchRoomDoc::class.java)
                val playerRef = roomRef.collection("players").document(uid)
                runCatching { playerRef.delete().await() }
                if (room != null && room.hostUserId == uid && room.memberUids.size <= 1) {
                    roomRef.delete().await()
                } else if (room != null && uid in room.memberUids && room.status != "FINISHED") {
                    roomRef.update(
                        mapOf(
                            "memberUids" to FieldValue.arrayRemove(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPlayerState(
        roomId: String,
        callsign: String,
        team: TeamSide,
        operatorId: String,
        weaponId: String,
        memberUids: List<String>,
        sync: LocalPlayerSyncPacket?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "match_rooms/$roomId/players/$uid"
        return try {
            val safeMembers = if (uid in memberUids) memberUids.take(8) else (memberUids + uid).take(8)
            val payload = mapOf(
                "userId" to uid,
                "callsign" to callsign.trim().ifBlank { "OPERATOR" }.take(20),
                "team" to team.name,
                "operatorId" to operatorId.take(32),
                "weaponId" to (sync?.weaponId ?: weaponId).take(32),
                "posX" to (sync?.posX?.toDouble() ?: 2.0).coerceIn(-100.0, 100.0),
                "posY" to (sync?.posY?.toDouble() ?: 2.0).coerceIn(-100.0, 100.0),
                "posZ" to (sync?.posZ?.toDouble() ?: 0.0).coerceIn(-10.0, 20.0),
                "yaw" to (sync?.yaw?.toDouble() ?: 0.0).coerceIn(-1000.0, 1000.0),
                "pitch" to (sync?.pitch?.toDouble() ?: 0.0).coerceIn(-3.14, 3.14),
                "hp" to (sync?.hp?.toLong() ?: 100L).coerceIn(0L, 100L),
                "alive" to (sync?.alive ?: true),
                "crouching" to (sync?.crouching ?: false),
                "sliding" to (sync?.sliding ?: false),
                "firing" to (sync?.firing ?: false),
                "kills" to (sync?.kills?.toLong() ?: 0L).coerceIn(0L, 500L),
                "deaths" to (sync?.deaths?.toLong() ?: 0L).coerceIn(0L, 500L),
                "score" to (sync?.score?.toLong() ?: 0L).coerceIn(0L, 50000L),
                "memberUids" to safeMembers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("match_rooms").document(roomId).collection("players").document(uid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    private fun LoadoutDoc.toDomain(): Loadout = Loadout(
        slotIndex = slotIndex.toInt().coerceIn(0, 2),
        name = name.ifBlank { "LOADOUT ${slotIndex + 1}" },
        primary = WeaponBuild(
            weaponId = primaryWeaponId,
            muzzleId = primaryMuzzle,
            opticId = primaryOptic,
            underbarrelId = primaryUnderbarrel,
            magId = primaryMag,
            camoId = primaryCamo
        ),
        secondary = WeaponBuild(
            weaponId = secondaryWeaponId,
            muzzleId = secondaryMuzzle,
            opticId = secondaryOptic,
            underbarrelId = "ub_none",
            magId = "mag_std",
            camoId = secondaryCamo
        ),
        operatorId = operatorId,
        lethalId = lethalId,
        perkId = perkId
    )
}
