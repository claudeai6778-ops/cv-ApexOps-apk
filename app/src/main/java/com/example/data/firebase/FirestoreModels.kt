package com.example.data.firebase

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "OPERATOR",
    val operatorId: String = "op_ghost",
    val level: Long = 1L,
    val xp: Long = 0L,
    val kills: Long = 0L,
    val deaths: Long = 0L,
    val wins: Long = 0L,
    val matches: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoadoutDoc(
    @DocumentId val id: String = "",
    val slotIndex: Long = 0L,
    val name: String = "ASSAULT OPS",
    val primaryWeaponId: String = "m4a1",
    val primaryMuzzle: String = "muzzle_std",
    val primaryOptic: String = "optic_reddot",
    val primaryUnderbarrel: String = "ub_none",
    val primaryMag: String = "mag_std",
    val primaryCamo: String = "camo_black",
    val secondaryWeaponId: String = "m1911",
    val secondaryMuzzle: String = "muzzle_std",
    val secondaryOptic: String = "optic_iron",
    val secondaryCamo: String = "camo_black",
    val operatorId: String = "op_ghost",
    val lethalId: String = "frag",
    val perkId: String = "fast_hands",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoomDoc(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val name: String = "",
    val hostUserId: String = "",
    val mapId: String = "KILLHOUSE",
    val mode: String = "TDM",
    val status: String = "WAITING",
    val maxPlayers: Long = 8L,
    val scoreLimit: Long = 25L,
    val alphaScore: Long = 0L,
    val bravoScore: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val botsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomPlayerDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "OPERATOR",
    val team: String = "ALPHA",
    val operatorId: String = "op_ghost",
    val weaponId: String = "m4a1",
    val posX: Double = 2.0,
    val posY: Double = 2.0,
    val posZ: Double = 0.0,
    val yaw: Double = 0.0,
    val pitch: Double = 0.0,
    val hp: Long = 100L,
    val alive: Boolean = true,
    val crouching: Boolean = false,
    val sliding: Boolean = false,
    val firing: Boolean = false,
    val kills: Long = 0L,
    val deaths: Long = 0L,
    val score: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)
