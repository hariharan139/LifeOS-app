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

@Entity(tableName = "cached_tasks")
data class CachedTaskEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val notes: String,
    val category: String,
    val priority: String,
    val dueDateMillis: Long,
    val startTimeLabel: String,
    val recurrence: String,
    val completed: Boolean,
    val completedAtMillis: Long,
    val pendingSync: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_transactions")
data class CachedTransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val amount: Double,
    val type: String,
    val category: String,
    val notes: String,
    val dateMillis: Long,
    val recurring: Boolean,
    val pendingSync: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_habits")
data class CachedHabitEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val frequency: String,
    val targetPerWeek: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val completedDatesCsv: String,
    val category: String,
    val pendingSync: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_reminders")
data class CachedReminderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val notes: String,
    val category: String,
    val priority: String,
    val triggerAtMillis: Long,
    val recurrence: String,
    val completed: Boolean,
    val snoozedUntilMillis: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_sync_actions")
data class PendingSyncActionEntity(
    @PrimaryKey(autoGenerate = true) val queueId: Long = 0L,
    val userId: String,
    val entityType: String, // TASK, TRANSACTION, HABIT, REMINDER
    val entityId: String,
    val operation: String, // UPSERT, DELETE
    val payloadJson: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface LifeOSCacheDao {
    @Query("SELECT * FROM cached_tasks WHERE userId = :userId ORDER BY dueDateMillis ASC")
    fun observeTasks(userId: String): Flow<List<CachedTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<CachedTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: CachedTaskEntity)

    @Query("DELETE FROM cached_tasks WHERE userId = :userId AND id = :id")
    suspend fun deleteTask(userId: String, id: String)

    @Query("SELECT * FROM cached_transactions WHERE userId = :userId ORDER BY dateMillis DESC")
    fun observeTransactions(userId: String): Flow<List<CachedTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<CachedTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(item: CachedTransactionEntity)

    @Query("DELETE FROM cached_transactions WHERE userId = :userId AND id = :id")
    suspend fun deleteTransaction(userId: String, id: String)

    @Query("SELECT * FROM cached_habits WHERE userId = :userId ORDER BY title ASC")
    fun observeHabits(userId: String): Flow<List<CachedHabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabits(items: List<CachedHabitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(item: CachedHabitEntity)

    @Query("DELETE FROM cached_habits WHERE userId = :userId AND id = :id")
    suspend fun deleteHabit(userId: String, id: String)

    @Query("SELECT * FROM cached_reminders WHERE userId = :userId ORDER BY triggerAtMillis ASC")
    fun observeReminders(userId: String): Flow<List<CachedReminderEntity>>

    @Query("SELECT * FROM cached_reminders WHERE completed = 0 AND triggerAtMillis > :nowMillis")
    suspend fun getAllActiveFutureReminders(nowMillis: Long): List<CachedReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminders(items: List<CachedReminderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(item: CachedReminderEntity)

    @Query("DELETE FROM cached_reminders WHERE userId = :userId AND id = :id")
    suspend fun deleteReminder(userId: String, id: String)

    @Query("SELECT COUNT(*) FROM pending_sync_actions WHERE userId = :userId")
    fun observePendingSyncCount(userId: String): Flow<Int>

    @Query("SELECT * FROM pending_sync_actions WHERE userId = :userId ORDER BY queueId ASC")
    suspend fun getPendingSyncActions(userId: String): List<PendingSyncActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncAction(action: PendingSyncActionEntity)

    @Query("DELETE FROM pending_sync_actions WHERE queueId = :queueId")
    suspend fun removeSyncAction(queueId: Long)

    @Query("DELETE FROM cached_tasks WHERE userId = :userId")
    suspend fun clearUserTasks(userId: String)

    @Query("DELETE FROM cached_transactions WHERE userId = :userId")
    suspend fun clearUserTransactions(userId: String)

    @Query("DELETE FROM cached_habits WHERE userId = :userId")
    suspend fun clearUserHabits(userId: String)

    @Query("DELETE FROM cached_reminders WHERE userId = :userId")
    suspend fun clearUserReminders(userId: String)

    @Query("DELETE FROM pending_sync_actions WHERE userId = :userId")
    suspend fun clearUserSyncActions(userId: String)
}

@Database(
    entities = [
        CachedTaskEntity::class,
        CachedTransactionEntity::class,
        CachedHabitEntity::class,
        CachedReminderEntity::class,
        PendingSyncActionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LifeOSDatabase : RoomDatabase() {
    abstract fun cacheDao(): LifeOSCacheDao

    companion object {
        @Volatile
        private var INSTANCE: LifeOSDatabase? = null

        fun getInstance(context: Context): LifeOSDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeOSDatabase::class.java,
                    "lifeos_local_cache.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
