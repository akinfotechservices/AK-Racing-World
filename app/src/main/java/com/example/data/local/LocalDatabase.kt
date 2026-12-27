package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "level_progress")
data class LevelProgressEntity(
    @PrimaryKey val levelId: String,
    val worldId: Int,
    val levelNumber: Int,
    val bestScore: Int,
    val stars: Int,
    val bestTimeMs: Long,
    val completed: Boolean,
    val attempts: Int,
    val syncedToCloud: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "vehicle_upgrades")
data class VehicleUpgradeEntity(
    @PrimaryKey val vehicleId: String,
    val engineLevel: Int = 1,
    val handlingLevel: Int = 1,
    val brakesLevel: Int = 1,
    val boostLevel: Int = 1,
    val selectedSkin: String = "stock",
    val unlocked: Boolean = false,
    val syncedToCloud: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val eventId: String,
    val currency: String,
    val delta: Int,
    val reason: String,
    val worldId: Int,
    val levelId: String,
    val syncedToCloud: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val achievementId: String,
    val claimed: Boolean = false,
    val syncedToCloud: Boolean = false,
    val unlockedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface LocalGameDao {
    @Query("SELECT * FROM level_progress ORDER BY worldId, levelNumber")
    fun observeAllProgress(): Flow<List<LevelProgressEntity>>

    @Query("SELECT * FROM level_progress WHERE levelId = :levelId LIMIT 1")
    suspend fun getProgress(levelId: String): LevelProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: LevelProgressEntity)

    @Query("SELECT * FROM vehicle_upgrades")
    fun observeAllVehicles(): Flow<List<VehicleUpgradeEntity>>

    @Query("SELECT * FROM vehicle_upgrades WHERE vehicleId = :vehicleId LIMIT 1")
    suspend fun getVehicle(vehicleId: String): VehicleUpgradeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicle(entity: VehicleUpgradeEntity)

    @Query("SELECT * FROM transactions ORDER BY createdAtMs DESC LIMIT 50")
    fun observeRecentTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE eventId = :eventId)")
    suspend fun hasTransaction(eventId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(entity: TransactionEntity): Long

    @Query("SELECT * FROM achievements")
    fun observeAllAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements WHERE achievementId = :id LIMIT 1")
    suspend fun getAchievement(id: String): AchievementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievement(entity: AchievementEntity)

    @Query("SELECT * FROM level_progress WHERE syncedToCloud = 0")
    suspend fun getPendingProgress(): List<LevelProgressEntity>

    @Query("SELECT * FROM vehicle_upgrades WHERE syncedToCloud = 0")
    suspend fun getPendingVehicles(): List<VehicleUpgradeEntity>

    @Query("SELECT * FROM transactions WHERE syncedToCloud = 0")
    suspend fun getPendingTransactions(): List<TransactionEntity>

    @Query("DELETE FROM level_progress")
    suspend fun clearProgress()

    @Query("DELETE FROM vehicle_upgrades")
    suspend fun clearVehicles()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM achievements")
    suspend fun clearAchievements()
}

@Database(
    entities = [
        LevelProgressEntity::class,
        VehicleUpgradeEntity::class,
        TransactionEntity::class,
        AchievementEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): LocalGameDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ak_racing_world_offline.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
