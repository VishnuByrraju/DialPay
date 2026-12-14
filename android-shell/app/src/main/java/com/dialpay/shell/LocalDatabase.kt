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
    val category: String,
    val tagsCsv: String,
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

@Entity(
    tableName = "scheduled_reminders",
    indices = [Index("recipientValue")],
)
data class ScheduledReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipientValue: String,
    val recipientLabel: String,
    val note: String,
    val triggerAtMs: Long,
    val repeatIntervalDays: Int,
    val createdAtMs: Long,
    val active: Boolean,
)

@Entity(
    tableName = "bills",
    indices = [Index("dueAtMs"), Index("active")],
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amountPaise: Long,
    val dueAtMs: Long,
    val repeatIntervalDays: Int,
    val reminderLeadDays: Int,
    val note: String,
    val payeeHint: String,
    val active: Boolean,
    val createdAtMs: Long,
    val lastPaidAtMs: Long,
)

@Entity(
    tableName = "bill_payment_events",
    indices = [Index("billId"), Index("paidAtMs")],
)
data class BillPaymentEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val billTitle: String,
    val amountPaise: Long,
    val paidAtMs: Long,
    val dueAtMs: Long,
    val daysLate: Int,
    val wasRecurring: Boolean,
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

@Dao
interface ReminderDao {
    @Query("SELECT * FROM scheduled_reminders WHERE active = 1 ORDER BY triggerAtMs ASC")
    suspend fun listActive(): List<ScheduledReminderEntity>

    @Query("SELECT * FROM scheduled_reminders WHERE lower(recipientValue) = lower(:recipientValue) AND active = 1 LIMIT 1")
    suspend fun findActiveByRecipient(recipientValue: String): ScheduledReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ScheduledReminderEntity): Long

    @Query("UPDATE scheduled_reminders SET active = 0 WHERE lower(recipientValue) = lower(:recipientValue)")
    suspend fun deactivateByRecipient(recipientValue: String)

    @Query("UPDATE scheduled_reminders SET active = 0 WHERE id = :id")
    suspend fun deactivateById(id: Long)

    @Query("DELETE FROM scheduled_reminders")
    suspend fun clear()
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE active = 1 ORDER BY dueAtMs ASC")
    suspend fun listActive(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): BillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bill: BillEntity): Long

    @Query("UPDATE bills SET active = 0 WHERE id = :id")
    suspend fun deactivate(id: Long)

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM bills")
    suspend fun clear()
}

@Dao
interface BillPaymentDao {
    @Query("SELECT * FROM bill_payment_events ORDER BY paidAtMs DESC, id DESC LIMIT :limit")
    suspend fun listRecent(limit: Int = 200): List<BillPaymentEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: BillPaymentEventEntity): Long

    @Query("DELETE FROM bill_payment_events")
    suspend fun clear()
}

@Database(
    entities = [
        HistoryEntity::class,
        RecipientEntity::class,
        HistoryAuditEventEntity::class,
        ScheduledReminderEntity::class,
        BillEntity::class,
        BillPaymentEventEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class DialPayDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun recipientDao(): RecipientDao
    abstract fun historyAuditDao(): HistoryAuditDao
    abstract fun reminderDao(): ReminderDao
    abstract fun billDao(): BillDao
    abstract fun billPaymentDao(): BillPaymentDao

    companion object {
        @Volatile
        private var INSTANCE: DialPayDatabase? = null

        fun get(context: Context): DialPayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DialPayDatabase::class.java,
                    "dialpay_local.db",
                ).addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                )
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

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS scheduled_reminders (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "recipientValue TEXT NOT NULL, " +
                        "recipientLabel TEXT NOT NULL, " +
                        "note TEXT NOT NULL, " +
                        "triggerAtMs INTEGER NOT NULL, " +
                        "createdAtMs INTEGER NOT NULL, " +
                        "active INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_scheduled_reminders_recipientValue " +
                        "ON scheduled_reminders(recipientValue)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE scheduled_reminders " +
                        "ADD COLUMN repeatIntervalDays INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS bills (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "title TEXT NOT NULL, " +
                        "amountPaise INTEGER NOT NULL, " +
                        "dueAtMs INTEGER NOT NULL, " +
                        "repeatIntervalDays INTEGER NOT NULL, " +
                        "reminderLeadDays INTEGER NOT NULL, " +
                        "note TEXT NOT NULL, " +
                        "payeeHint TEXT NOT NULL, " +
                        "active INTEGER NOT NULL, " +
                        "createdAtMs INTEGER NOT NULL, " +
                        "lastPaidAtMs INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bills_dueAtMs ON bills(dueAtMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bills_active ON bills(active)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS bill_payment_events (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "billId INTEGER NOT NULL, " +
                        "billTitle TEXT NOT NULL, " +
                        "amountPaise INTEGER NOT NULL, " +
                        "paidAtMs INTEGER NOT NULL, " +
                        "dueAtMs INTEGER NOT NULL, " +
                        "daysLate INTEGER NOT NULL, " +
                        "wasRecurring INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_bill_payment_events_billId " +
                        "ON bill_payment_events(billId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_bill_payment_events_paidAtMs " +
                        "ON bill_payment_events(paidAtMs)"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE saved_recipients " +
                        "ADD COLUMN category TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE saved_recipients " +
                        "ADD COLUMN tagsCsv TEXT NOT NULL DEFAULT ''"
                )
            }
        }
    }
}

