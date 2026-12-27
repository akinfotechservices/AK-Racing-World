package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.catalog.WorldCatalog
import com.example.core.managers.EconomyManager
import com.example.core.managers.ProgressionManager
import com.example.core.model.AppLanguage
import com.example.core.model.GameResult
import com.example.core.model.GraphicsQuality
import com.example.core.model.VehicleDef
import com.example.data.local.AchievementEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LevelProgressEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.VehicleUpgradeEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Unified offline-first + Cloud Firestore repository for AK Racing World.
 * Always initializes Firestore using R.string.firestore_database_id (never parameterless).
 */
class GameRepository(
    context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val localDb: AppDatabase = AppDatabase.getDatabase(context.applicationContext)
) {
    private val auth = Firebase.auth
    private val dao = localDb.gameDao()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // ---- Local reactive streams (offline-ready!) ----
    val localProgress: Flow<List<LevelProgressEntity>> = dao.observeAllProgress()
    val localVehicles: Flow<List<VehicleUpgradeEntity>> = dao.observeAllVehicles()
    val localTransactions: Flow<List<TransactionEntity>> = dao.observeRecentTransactions()
    val localAchievements: Flow<List<AchievementEntity>> = dao.observeAllAchievements()

    // ---- Cloud Firestore reactive streams ----
    fun observeUserProfile(): Flow<UserProfileDto?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(worldId: Int): Flow<List<LeaderboardEntryDto>> = flow {
        val uid = requireUserId()
        val path = "leaderboards"
        emitAll(
            db.collection("leaderboards")
                .whereEqualTo("worldId", worldId)
                .orderBy("score", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LeaderboardEntryDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // ---- Bootstrap user profile & sync cloud -> local ----
    suspend fun ensureUserProfileExists(defaultDisplayName: String): Result<UserProfileDto> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            val profile = if (!snap.exists()) {
                val safeName = defaultDisplayName.trim().ifEmpty { "AK Racer" }.take(40)
                val starterOwned = listOf("hw_swift", "st_pulse", "of_thar", "rl_jan", "is_dune")
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarCode" to "helmet_saffron",
                    "language" to "en",
                    "globalXp" to 0L,
                    "globalLevel" to 1L,
                    "coins" to 1500L,
                    "gems" to 50L,
                    "totalStars" to 0L,
                    "totalWins" to 0L,
                    "selectedVehicleId" to "hw_swift",
                    "ownedVehicleIds" to starterOwned,
                    "graphicsQuality" to "HIGH",
                    "soundEnabled" to true,
                    "hapticsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                // Seed local starter vehicles
                starterOwned.forEach { vid ->
                    dao.upsertVehicle(VehicleUpgradeEntity(vehicleId = vid, unlocked = true, syncedToCloud = true))
                }
                UserProfileDto(
                    userId = uid,
                    displayName = safeName,
                    ownedVehicleIds = starterOwned
                )
            } else {
                snap.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfileDto(userId = uid)
            }

            // Ensure starter vehicles exist locally
            profile.ownedVehicleIds.forEach { vid ->
                if (dao.getVehicle(vid) == null) {
                    dao.upsertVehicle(VehicleUpgradeEntity(vehicleId = vid, unlocked = true, syncedToCloud = true))
                }
            }

            // Pull cloud progress down to local cache
            syncCloudToLocal(uid)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            // Seed starter vehicles offline even if network unavailable
            listOf("hw_swift", "st_pulse", "of_thar", "rl_jan", "is_dune").forEach { vid ->
                if (dao.getVehicle(vid) == null) {
                    dao.upsertVehicle(VehicleUpgradeEntity(vehicleId = vid, unlocked = true, syncedToCloud = false))
                }
            }
            Result.failure(e)
        }
    }

    private suspend fun syncCloudToLocal(uid: String) {
        try {
            val progSnap = db.collection("users").document(uid).collection("progress").get().await()
            progSnap.toObjects(LevelProgressDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .forEach { dto ->
                    val existing = dao.getProgress(dto.levelId)
                    if (existing == null || dto.bestScore > existing.bestScore || dto.stars > existing.stars) {
                        dao.upsertProgress(
                            LevelProgressEntity(
                                levelId = dto.levelId,
                                worldId = dto.worldId.toInt(),
                                levelNumber = dto.levelNumber.toInt(),
                                bestScore = dto.bestScore.toInt(),
                                stars = dto.stars.toInt(),
                                bestTimeMs = dto.bestTimeMs,
                                completed = dto.completed,
                                attempts = dto.attempts.toInt().coerceAtLeast(1),
                                syncedToCloud = true
                            )
                        )
                    }
                }
            val vehSnap = db.collection("users").document(uid).collection("vehicles").get().await()
            vehSnap.toObjects(VehicleUpgradeDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .forEach { dto ->
                    val local = dao.getVehicle(dto.vehicleId)
                    if (local == null || dto.engineLevel > local.engineLevel || dto.handlingLevel > local.handlingLevel) {
                        dao.upsertVehicle(
                            VehicleUpgradeEntity(
                                vehicleId = dto.vehicleId,
                                engineLevel = dto.engineLevel.toInt().coerceIn(1, 10),
                                handlingLevel = dto.handlingLevel.toInt().coerceIn(1, 10),
                                brakesLevel = dto.brakesLevel.toInt().coerceIn(1, 10),
                                boostLevel = dto.boostLevel.toInt().coerceIn(1, 10),
                                selectedSkin = dto.selectedSkin,
                                unlocked = dto.unlocked,
                                syncedToCloud = true
                            )
                        )
                    }
                }
            val achSnap = db.collection("users").document(uid).collection("achievements").get().await()
            achSnap.toObjects(AchievementDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .forEach { dto ->
                    dao.upsertAchievement(
                        AchievementEntity(
                            achievementId = dto.achievementId,
                            claimed = dto.claimed,
                            syncedToCloud = true
                        )
                    )
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid/sync")
        }
    }

    // ---- Record Level Result (offline-first + idempotent reward + cloud sync + leaderboard) ----
    suspend fun recordGameResult(
        result: GameResult,
        currentProfile: UserProfileDto,
        allProgressNow: List<LevelProgressEntity>,
        equippedVehicleId: String
    ): Result<Unit> {
        val level = result.levelConfig
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/progress/${level.levelId}"
        return try {
            // Idempotent event check prevents duplicate rewards
            if (dao.hasTransaction(result.eventId)) {
                return Result.success(Unit)
            }

            val existing = dao.getProgress(level.levelId)
            val newBestScore = maxOf(existing?.bestScore ?: 0, result.score).coerceIn(0, 500000)
            val newStars = maxOf(existing?.stars ?: 0, result.stars).coerceIn(0, 3)
            val newBestTime = if (result.completed) {
                if ((existing?.bestTimeMs ?: 0L) <= 0L) result.elapsedMs else minOf(existing!!.bestTimeMs, result.elapsedMs)
            } else {
                existing?.bestTimeMs ?: 0L
            }
            val newCompleted = (existing?.completed == true) || result.completed
            val newAttempts = (existing?.attempts ?: 0) + 1

            dao.upsertProgress(
                LevelProgressEntity(
                    levelId = level.levelId,
                    worldId = level.worldId,
                    levelNumber = level.levelNumber,
                    bestScore = newBestScore,
                    stars = newStars,
                    bestTimeMs = newBestTime,
                    completed = newCompleted,
                    attempts = newAttempts,
                    syncedToCloud = false
                )
            )

            // Record idempotent transaction locally
            dao.insertTransaction(
                TransactionEntity(
                    eventId = result.eventId,
                    currency = "COINS",
                    delta = result.coinsEarned,
                    reason = "Level ${level.levelId} (${result.stars}★)",
                    worldId = level.worldId,
                    levelId = level.levelId,
                    syncedToCloud = false
                )
            )

            // Compute aggregate stats
            val updatedMap = allProgressNow.associateBy { it.levelId }.toMutableMap()
            updatedMap[level.levelId] = LevelProgressEntity(
                level.levelId, level.worldId, level.levelNumber,
                newBestScore, newStars, newBestTime, newCompleted, newAttempts
            )
            val totalStars = updatedMap.values.sumOf { it.stars }.coerceAtMost(1500)
            val totalWins = updatedMap.values.count { it.completed }
            val worldScoreSum = updatedMap.values.filter { it.worldId == level.worldId }.sumOf { it.bestScore }.coerceAtMost(5000000)
            val globalScoreSum = updatedMap.values.sumOf { it.bestScore }.coerceAtMost(5000000)

            val newXp = (currentProfile.globalXp + result.xpEarned).coerceIn(0L, 100000000L)
            val newLevel = ProgressionManager.calculateGlobalLevel(newXp.toInt()).toLong()
            val newCoins = (currentProfile.coins + result.coinsEarned).coerceIn(0L, 100000000L)

            val uid = requireUserId()
            // 1. Write progress doc
            val progRef = db.collection("users").document(uid).collection("progress").document(level.levelId)
            docPath = progRef.path
            val progSnap = progRef.get().await()
            if (!progSnap.exists()) {
                progRef.set(
                    mapOf(
                        "userId" to uid,
                        "levelId" to level.levelId,
                        "worldId" to level.worldId,
                        "levelNumber" to level.levelNumber,
                        "bestScore" to newBestScore,
                        "stars" to newStars,
                        "bestTimeMs" to newBestTime,
                        "completed" to newCompleted,
                        "attempts" to newAttempts,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                progRef.update(
                    mapOf(
                        "bestScore" to newBestScore,
                        "stars" to newStars,
                        "bestTimeMs" to newBestTime,
                        "completed" to newCompleted,
                        "attempts" to newAttempts,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 2. Write immutable transaction ledger doc
            val safeEventId = result.eventId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(100)
            val txRef = db.collection("users").document(uid).collection("transactions").document(safeEventId)
            txRef.set(
                mapOf(
                    "userId" to uid,
                    "eventId" to safeEventId,
                    "currency" to "COINS",
                    "delta" to result.coinsEarned,
                    "reason" to "Level ${level.levelId}".take(80),
                    "worldId" to level.worldId,
                    "levelId" to level.levelId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 3. Partial update user profile
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "globalXp" to newXp,
                    "globalLevel" to newLevel,
                    "coins" to newCoins,
                    "totalStars" to totalStars,
                    "totalWins" to totalWins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 4. Update leaderboard entries (world-specific & global worldId=0)
            upsertLeaderboardEntry(uid, currentProfile.displayName, level.worldId, worldScoreSum, totalStars, newLevel.toInt(), equippedVehicleId)
            upsertLeaderboardEntry(uid, currentProfile.displayName, 0, globalScoreSum, totalStars, newLevel.toInt(), equippedVehicleId)

            // Mark synced locally
            dao.upsertProgress(
                LevelProgressEntity(
                    levelId = level.levelId,
                    worldId = level.worldId,
                    levelNumber = level.levelNumber,
                    bestScore = newBestScore,
                    stars = newStars,
                    bestTimeMs = newBestTime,
                    completed = newCompleted,
                    attempts = newAttempts,
                    syncedToCloud = true
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun upsertLeaderboardEntry(
        uid: String,
        displayName: String,
        worldId: Int,
        score: Int,
        stars: Int,
        globalLevel: Int,
        vehicleId: String
    ) {
        val entryId = "${worldId}_$uid"
        val ref = db.collection("leaderboards").document(entryId)
        val snap = ref.get().await()
        val safeName = displayName.trim().ifEmpty { "Racer" }.take(40)
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "worldId" to worldId,
                    "score" to score.coerceIn(0, 5000000),
                    "stars" to stars.coerceIn(0, 1500),
                    "globalLevel" to globalLevel.coerceIn(1, 100),
                    "vehicleId" to vehicleId.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "displayName" to safeName,
                    "score" to score.coerceIn(0, 5000000),
                    "stars" to stars.coerceIn(0, 1500),
                    "globalLevel" to globalLevel.coerceIn(1, 100),
                    "vehicleId" to vehicleId.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // ---- Garage: Purchase / Equip / Upgrade / Skin ----
    suspend fun purchaseVehicle(vehicle: VehicleDef, profile: UserProfileDto): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            if (profile.ownedVehicleIds.contains(vehicle.id)) return Result.success(Unit)
            if (profile.coins < vehicle.unlockCostCoins) {
                return Result.failure(IllegalStateException("Not enough coins"))
            }
            val newOwned = (profile.ownedVehicleIds + vehicle.id).distinct().take(50)
            val newCoins = (profile.coins - vehicle.unlockCostCoins).coerceAtLeast(0L)
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "coins" to newCoins,
                    "ownedVehicleIds" to newOwned,
                    "selectedVehicleId" to vehicle.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val entity = VehicleUpgradeEntity(vehicleId = vehicle.id, unlocked = true, syncedToCloud = true)
            dao.upsertVehicle(entity)
            upsertCloudVehicle(uid, entity)

            val eventId = "veh_${vehicle.id}_${UUID.randomUUID().toString().take(8)}"
            dao.insertTransaction(
                TransactionEntity(eventId, "COINS", -vehicle.unlockCostCoins, "Unlocked ${vehicle.enName}", vehicle.worldId, "", true)
            )
            db.collection("users").document(uid).collection("transactions").document(eventId).set(
                mapOf(
                    "userId" to uid,
                    "eventId" to eventId,
                    "currency" to "COINS",
                    "delta" to -vehicle.unlockCostCoins,
                    "reason" to "Unlock ${vehicle.enName}".take(80),
                    "worldId" to vehicle.worldId,
                    "levelId" to "",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upgradeVehicleStat(
        vehicleId: String,
        stat: String,
        profile: UserProfileDto
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            val cur = dao.getVehicle(vehicleId) ?: VehicleUpgradeEntity(vehicleId = vehicleId, unlocked = true)
            val curLvl = when (stat) {
                "engine" -> cur.engineLevel
                "handling" -> cur.handlingLevel
                "brakes" -> cur.brakesLevel
                else -> cur.boostLevel
            }
            if (curLvl >= 10) return Result.failure(IllegalStateException("Already at max level"))
            val cost = EconomyManager.upgradeCost(curLvl)
            if (profile.coins < cost) return Result.failure(IllegalStateException("Not enough coins"))

            val updated = when (stat) {
                "engine" -> cur.copy(engineLevel = curLvl + 1, syncedToCloud = false)
                "handling" -> cur.copy(handlingLevel = curLvl + 1, syncedToCloud = false)
                "brakes" -> cur.copy(brakesLevel = curLvl + 1, syncedToCloud = false)
                else -> cur.copy(boostLevel = curLvl + 1, syncedToCloud = false)
            }
            dao.upsertVehicle(updated)
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to (profile.coins - cost).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            upsertCloudVehicle(uid, updated)
            dao.upsertVehicle(updated.copy(syncedToCloud = true))

            val eventId = "upg_${vehicleId}_${stat}_${UUID.randomUUID().toString().take(8)}"
            dao.insertTransaction(TransactionEntity(eventId, "COINS", -cost, "Upgrade $stat L${curLvl + 1}", 0, "", true))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun selectSkin(vehicleId: String, skinId: String, costGems: Int, profile: UserProfileDto): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            val cur = dao.getVehicle(vehicleId) ?: VehicleUpgradeEntity(vehicleId = vehicleId, unlocked = true)
            if (costGems > 0 && cur.selectedSkin != skinId && profile.gems < costGems) {
                return Result.failure(IllegalStateException("Not enough gems"))
            }
            val updated = cur.copy(selectedSkin = skinId, syncedToCloud = true)
            dao.upsertVehicle(updated)
            upsertCloudVehicle(uid, updated)
            if (costGems > 0 && cur.selectedSkin != skinId) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "gems" to (profile.gems - costGems).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun equipVehicle(vehicleId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "selectedVehicleId" to vehicleId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimAchievement(achievementId: String, profile: UserProfileDto): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/achievements/$achievementId"
        return try {
            val uid = requireUserId()
            val def = WorldCatalog.achievements.firstOrNull { it.id == achievementId }
                ?: return Result.failure(IllegalArgumentException("Unknown achievement"))
            val existing = dao.getAchievement(achievementId)
            if (existing?.claimed == true) return Result.success(Unit)

            dao.upsertAchievement(AchievementEntity(achievementId, claimed = true, syncedToCloud = true))
            val ref = db.collection("users").document(uid).collection("achievements").document(achievementId)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "achievementId" to achievementId,
                        "claimed" to true,
                        "unlockedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(mapOf("claimed" to true)).await()
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to (profile.coins + def.rewardCoins),
                    "gems" to (profile.gems + def.rewardGems),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        language: AppLanguage? = null,
        graphicsQuality: GraphicsQuality? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        displayName: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            language?.let { updates["language"] = it.code }
            graphicsQuality?.let { updates["graphicsQuality"] = it.name }
            soundEnabled?.let { updates["soundEnabled"] = it }
            hapticsEnabled?.let { updates["hapticsEnabled"] = it }
            displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it.take(40) }
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun upsertCloudVehicle(uid: String, entity: VehicleUpgradeEntity) {
        val ref = db.collection("users").document(uid).collection("vehicles").document(entity.vehicleId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "vehicleId" to entity.vehicleId,
                    "engineLevel" to entity.engineLevel,
                    "handlingLevel" to entity.handlingLevel,
                    "brakesLevel" to entity.brakesLevel,
                    "boostLevel" to entity.boostLevel,
                    "selectedSkin" to entity.selectedSkin,
                    "unlocked" to entity.unlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "engineLevel" to entity.engineLevel,
                    "handlingLevel" to entity.handlingLevel,
                    "brakesLevel" to entity.brakesLevel,
                    "boostLevel" to entity.boostLevel,
                    "selectedSkin" to entity.selectedSkin,
                    "unlocked" to entity.unlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun clearLocalCache() {
        dao.clearProgress()
        dao.clearVehicles()
        dao.clearTransactions()
        dao.clearAchievements()
    }
}
