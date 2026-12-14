package com.dialpay.shell.bills

import android.content.Context
import com.dialpay.shell.BillEntity
import com.dialpay.shell.BillPaymentEventEntity
import com.dialpay.shell.DialPayDatabase
import kotlinx.coroutines.runBlocking

data class BillItem(
    val id: Long = 0,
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

data class BillPaymentRecord(
    val id: Long = 0,
    val billId: Long,
    val billTitle: String,
    val amountPaise: Long,
    val paidAtMs: Long,
    val dueAtMs: Long,
    val daysLate: Int,
    val wasRecurring: Boolean,
)

class BillStore(context: Context) {
    private val dao = DialPayDatabase.get(context).billDao()
    private val paymentDao = DialPayDatabase.get(context).billPaymentDao()

    fun listActive(): List<BillItem> {
        return runBlocking { dao.listActive().map { it.toModel() } }
    }

    fun findById(id: Long): BillItem? {
        return runBlocking { dao.findById(id)?.toModel() }
    }

    fun create(
        title: String,
        amountPaise: Long,
        dueAtMs: Long,
        repeatIntervalDays: Int,
        reminderLeadDays: Int,
        note: String,
        payeeHint: String,
    ): BillItem {
        val now = System.currentTimeMillis()
        return runBlocking {
            val id = dao.insert(
                BillEntity(
                    title = title.trim(),
                    amountPaise = amountPaise,
                    dueAtMs = dueAtMs,
                    repeatIntervalDays = repeatIntervalDays.coerceAtLeast(0),
                    reminderLeadDays = reminderLeadDays.coerceAtLeast(0),
                    note = note.trim(),
                    payeeHint = payeeHint.trim(),
                    active = true,
                    createdAtMs = now,
                    lastPaidAtMs = 0L,
                )
            )
            BillItem(
                id = id,
                title = title.trim(),
                amountPaise = amountPaise,
                dueAtMs = dueAtMs,
                repeatIntervalDays = repeatIntervalDays.coerceAtLeast(0),
                reminderLeadDays = reminderLeadDays.coerceAtLeast(0),
                note = note.trim(),
                payeeHint = payeeHint.trim(),
                active = true,
                createdAtMs = now,
                lastPaidAtMs = 0L,
            )
        }
    }

    fun update(
        id: Long,
        title: String,
        amountPaise: Long,
        dueAtMs: Long,
        repeatIntervalDays: Int,
        reminderLeadDays: Int,
        note: String,
        payeeHint: String,
    ): BillItem? {
        val existing = findById(id) ?: return null
        val updated = existing.copy(
            title = title.trim(),
            amountPaise = amountPaise,
            dueAtMs = dueAtMs,
            repeatIntervalDays = repeatIntervalDays.coerceAtLeast(0),
            reminderLeadDays = reminderLeadDays.coerceAtLeast(0),
            note = note.trim(),
            payeeHint = payeeHint.trim(),
            active = true,
        )
        runBlocking {
            dao.insert(updated.toEntity())
        }
        return updated
    }

    fun markPaid(id: Long): BillItem? {
        val bill = findById(id) ?: return null
        val paidAt = System.currentTimeMillis()
        val daysLate = ((paidAt - bill.dueAtMs) / MILLIS_PER_DAY).toInt().coerceAtLeast(0)
        val paymentRecord = BillPaymentEventEntity(
            billId = bill.id,
            billTitle = bill.title,
            amountPaise = bill.amountPaise,
            paidAtMs = paidAt,
            dueAtMs = bill.dueAtMs,
            daysLate = daysLate,
            wasRecurring = bill.repeatIntervalDays > 0,
        )
        return if (bill.repeatIntervalDays > 0) {
            val updated = bill.copy(
                dueAtMs = BillPlanner.nextDueFrom(bill.dueAtMs, bill.repeatIntervalDays),
                lastPaidAtMs = paidAt,
                active = true,
            )
            runBlocking {
                dao.insert(updated.toEntity())
                paymentDao.insert(paymentRecord)
            }
            updated
        } else {
            runBlocking {
                dao.deactivate(id)
                paymentDao.insert(paymentRecord)
            }
            bill.copy(active = false, lastPaidAtMs = paidAt)
        }
    }

    fun listPaymentHistory(limit: Int = 200): List<BillPaymentRecord> {
        return runBlocking {
            paymentDao.listRecent(limit).map { it.toModel() }
        }
    }

    fun snooze(id: Long, days: Int): BillItem? {
        val bill = findById(id) ?: return null
        val updated = bill.copy(dueAtMs = BillPlanner.dueAfterDays(days))
        runBlocking {
            dao.insert(updated.toEntity())
        }
        return updated
    }

    fun deactivate(id: Long) {
        runBlocking { dao.deactivate(id) }
    }

    fun delete(id: Long) {
        runBlocking { dao.delete(id) }
    }

    fun clear() {
        runBlocking {
            dao.clear()
            paymentDao.clear()
        }
    }

    private fun BillEntity.toModel(): BillItem {
        return BillItem(
            id = id,
            title = title,
            amountPaise = amountPaise,
            dueAtMs = dueAtMs,
            repeatIntervalDays = repeatIntervalDays,
            reminderLeadDays = reminderLeadDays,
            note = note,
            payeeHint = payeeHint,
            active = active,
            createdAtMs = createdAtMs,
            lastPaidAtMs = lastPaidAtMs,
        )
    }

    private fun BillItem.toEntity(): BillEntity {
        return BillEntity(
            id = id,
            title = title,
            amountPaise = amountPaise,
            dueAtMs = dueAtMs,
            repeatIntervalDays = repeatIntervalDays,
            reminderLeadDays = reminderLeadDays,
            note = note,
            payeeHint = payeeHint,
            active = active,
            createdAtMs = createdAtMs,
            lastPaidAtMs = lastPaidAtMs,
        )
    }

    private fun BillPaymentEventEntity.toModel(): BillPaymentRecord {
        return BillPaymentRecord(
            id = id,
            billId = billId,
            billTitle = billTitle,
            amountPaise = amountPaise,
            paidAtMs = paidAtMs,
            dueAtMs = dueAtMs,
            daysLate = daysLate,
            wasRecurring = wasRecurring,
        )
    }

    companion object {
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
    }
}

