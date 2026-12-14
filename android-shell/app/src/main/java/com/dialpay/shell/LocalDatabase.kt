package com.dialpay.shell

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.migration.Migration
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "history_entries")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipient: String,
    val amountPaise: Long,
    val completedAtMs: Long,
    val state: String,
    val statusText: String,
    val simLabel: String,
    val responseSummary: String,
)

@Entity(tableName = "saved_recipients")
data class RecipientEntity(
    @PrimaryKey val value: String,
    val nickname: String,
    val favorite: Boolean,
    val lastUsedMs: Long,
)

@Entity(
    tableName = "history_audit_events",
    indices = [Index("historyId")],
)
data class HistoryAuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val historyId: Long,
    val eventType: String,
    val message: String,
    val createdAtMs: Long,
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history_entries ORDER BY completedAtMs DESC LIMIT :limit")
    suspend fun list(limit: Int = 200): List<HistoryEntity>

    @Query("SELECT * FROM history_entries WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<HistoryEntity>)

    @Query("DELETE FROM history_entries")
    suspend fun clear()

    @Query("UPDATE history_entries SET state = :state, statusText = :statusText WHERE id = :id")
    suspend fun updateState(id: Long, state: String, statusText: String)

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

@Dao
interface HistoryAuditDao {
    @Query("SELECT * FROM history_audit_events WHERE historyId = :historyId ORDER BY createdAtMs DESC, id DESC")
    suspend fun listForHistory(historyId: Long): List<HistoryAuditEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: HistoryAuditEventEntity)

    @Query("DELETE FROM history_audit_events WHERE historyId = :historyId")
    suspend fun clearForHistory(historyId: Long)

    @Query("DELETE FROM history_audit_events")
    suspend fun clearAll()

    @Query("DELETE FROM history_audit_events WHERE historyId NOT IN (SELECT id FROM history_entries)")
    suspend fun deleteOrphans()
}

@Database(
    entities = [HistoryEntity::class, RecipientEntity::class, HistoryAuditEventEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class DialPayDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun recipientDao(): RecipientDao
    abstract fun historyAuditDao(): HistoryAuditDao

    companion object {
        @Volatile
        private var INSTANCE: DialPayDatabase? = null

        fun get(context: Context): DialPayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DialPayDatabase::class.java,
                    "dialpay_local.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build().also { INSTANCE = it }
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE history_entries ADD COLUMN state TEXT NOT NULL DEFAULT 'Unknown'")
                db.execSQL("ALTER TABLE history_entries ADD COLUMN simLabel TEXT NOT NULL DEFAULT 'Auto'")
                db.execSQL("ALTER TABLE history_entries ADD COLUMN responseSummary TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS history_audit_events (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "historyId INTEGER NOT NULL, " +
                        "eventType TEXT NOT NULL, " +
                        "message TEXT NOT NULL, " +
                        "createdAtMs INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_history_audit_events_historyId " +
                        "ON history_audit_events(historyId)"
                )
            }
        }
    }
}

