package com.example.data.remote

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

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
data class UserProfileDto(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val displayName: String = "Racer",
    val avatarCode: String = "helmet_saffron",
    val language: String = "en",
    val globalXp: Long = 0L,
    val globalLevel: Long = 1L,
    val coins: Long = 1500L,
    val gems: Long = 50L,
    val totalStars: Long = 0L,
    val totalWins: Long = 0L,
    val selectedVehicleId: String = "hw_swift",
    val ownedVehicleIds: List<String> = listOf("hw_swift", "st_pulse", "of_thar", "rl_jan", "is_dune"),
    val graphicsQuality: String = "HIGH",
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LevelProgressDto(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val levelId: String = "",
    val worldId: Long = 1L,
    val levelNumber: Long = 1L,
    val bestScore: Long = 0L,
    val stars: Long = 0L,
    val bestTimeMs: Long = 0L,
    val completed: Boolean = false,
    val attempts: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VehicleUpgradeDto(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val vehicleId: String = "",
    val engineLevel: Long = 1L,
    val handlingLevel: Long = 1L,
    val brakesLevel: Long = 1L,
    val boostLevel: Long = 1L,
    val selectedSkin: String = "stock",
    val unlocked: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntryDto(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val displayName: String = "Racer",
    val worldId: Long = 0L,
    val score: Long = 0L,
    val stars: Long = 0L,
    val globalLevel: Long = 1L,
    val vehicleId: String = "hw_swift",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AchievementDto(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val achievementId: String = "",
    val claimed: Boolean = false,
    @ServerTimestamp val unlockedAt: Timestamp? = null
)
