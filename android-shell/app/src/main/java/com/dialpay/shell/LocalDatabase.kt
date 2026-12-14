package com.dialpay.shell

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

@Entity(tableName = "history_entries")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipient: String,
    val amountPaise: Long,
    val completedAtMs: Long,
    val statusText: String,
)

@Entity(tableName = "saved_recipients")
data class RecipientEntity(
    @PrimaryKey val value: String,
    val nickname: String,
    val favorite: Boolean,
    val lastUsedMs: Long,
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history_entries ORDER BY completedAtMs DESC LIMIT :limit")
    suspend fun list(limit: Int = 200): List<HistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<HistoryEntity>)

    @Query("DELETE FROM history_entries")
    suspend fun clear()

    @Query(
        "DELETE FROM history_entries WHERE id NOT IN " +
            "(SELECT id FROM history_entries ORDER BY completedAtMs DESC LIMIT :keep)"
    )
    suspend fun trimTo(keep: Int)
}

@Dao
interface RecipientDao {
    @Query("SELECT * FROM saved_recipients ORDER BY favorite DESC, lastUsedMs DESC")
    suspend fun list(): List<RecipientEntity>

    @Query("SELECT * FROM saved_recipients WHERE lower(value) = lower(:value) LIMIT 1")
    suspend fun find(value: String): RecipientEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecipientEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<RecipientEntity>)

    @Query("DELETE FROM saved_recipients WHERE lower(value) = lower(:value)")
    suspend fun delete(value: String)

    @Query("DELETE FROM saved_recipients")
    suspend fun clear()
}

@Database(
    entities = [HistoryEntity::class, RecipientEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DialPayDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun recipientDao(): RecipientDao

    companion object {
        @Volatile
        private var INSTANCE: DialPayDatabase? = null

        fun get(context: Context): DialPayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DialPayDatabase::class.java,
                    "dialpay_local.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

