package com.dialpay.shell.bills

interface BillRepository {
    fun listActive(): List<BillItem>
    fun listPaymentHistory(limit: Int = 200): List<BillPaymentRecord>

    fun create(
        title: String,
        amountPaise: Long,
        dueInDays: Int,
        repeatIntervalDays: Int,
        reminderLeadDays: Int,
        note: String,
        payeeHint: String,
    ): BillItem

    fun update(
        id: Long,
        title: String,
        amountPaise: Long,
        dueInDays: Int,
        repeatIntervalDays: Int,
        reminderLeadDays: Int,
        note: String,
        payeeHint: String,
    ): BillItem?

    fun markPaid(id: Long): BillItem?
    fun snooze(id: Long, days: Int): BillItem?
    fun delete(id: Long)
    fun clear()
}

class LocalBillRepository(
    private val store: BillStore,
    private val scheduler: BillReminderScheduler,
) : BillRepository {
    override fun listActive(): List<BillItem> = store.listActive()

    override fun listPaymentHistory(limit: Int): List<BillPaymentRecord> {
        return store.listPaymentHistory(limit)
    }

    override fun create(
        title: String,
        amountPaise: Long,
        dueInDays: Int,
        repeatIntervalDays: Int,
        reminderLeadDays: Int,
        note: String,
        payeeHint: String,
    ): BillItem {
        val bill = store.create(
            title = title,
            amountPaise = amountPaise,
            dueAtMs = BillPlanner.dueAfterDays(dueInDays),
            repeatIntervalDays = repeatIntervalDays,
            reminderLeadDays = reminderLeadDays,
            note = note,
            payeeHint = payeeHint,
        )
        scheduler.schedule(bill)
        return bill
    }

    override fun update(
        id: Long,
        title: String,
        amountPaise: Long,
        dueInDays: Int,
        repeatIntervalDays: Int,
        reminderLeadDays: Int,
        note: String,
        payeeHint: String,
    ): BillItem? {
        val updated = store.update(
            id = id,
            title = title,
            amountPaise = amountPaise,
            dueAtMs = BillPlanner.dueAfterDays(dueInDays),
            repeatIntervalDays = repeatIntervalDays,
            reminderLeadDays = reminderLeadDays,
            note = note,
            payeeHint = payeeHint,
        ) ?: return null
        scheduler.schedule(updated)
        return updated
    }

    override fun markPaid(id: Long): BillItem? {
        val updated = store.markPaid(id) ?: return null
        scheduler.cancel(id)
        if (updated.active) {
            scheduler.schedule(updated)
        }
        return updated
    }

    override fun snooze(id: Long, days: Int): BillItem? {
        val updated = store.snooze(id, days) ?: return null
        scheduler.schedule(updated)
        return updated
    }

    override fun delete(id: Long) {
        scheduler.cancel(id)
        store.delete(id)
    }

    override fun clear() {
        store.listActive().forEach { scheduler.cancel(it.id) }
        store.clear()
    }
}

