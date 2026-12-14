package com.dialpay.shell.bills

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillViewModelTest {

    @Test
    fun submitBill_requires_title_and_amount() {
        val repo = FakeBillRepository()
        val vm = BillViewModel(repo)

        vm.setTitleInput("")
        vm.setAmountInput("100")
        assertEquals("Bill title is required", vm.submitBill())

        vm.setTitleInput("Electricity")
        vm.setAmountInput("bad")
        assertEquals("Enter valid amount", vm.submitBill())
    }

    @Test
    fun submitBill_adds_bill_and_sections() {
        val repo = FakeBillRepository()
        val vm = BillViewModel(repo)

        vm.setTitleInput("Electricity")
        vm.setAmountInput("500")
        vm.setDueInDaysInput("2")
        vm.setRepeatInterval(30)
        val message = vm.submitBill()

        assertEquals("Bill tracked locally", message)
        assertEquals(1, vm.uiState.value.bills.size)
        assertTrue(vm.sections().isNotEmpty())
    }

    @Test
    fun submitBill_updates_existing_bill_when_editing() {
        val repo = FakeBillRepository()
        val vm = BillViewModel(repo)

        vm.setTitleInput("Electricity")
        vm.setAmountInput("500")
        vm.submitBill()
        val existing = vm.uiState.value.bills.first()

        vm.beginEdit(existing, nowMs = 1_000L)
        vm.setTitleInput("Electricity updated")
        vm.setAmountInput("650")

        val message = vm.submitBill()

        assertEquals("Bill updated", message)
        assertEquals("Electricity updated", vm.uiState.value.bills.first().title)
    }

    @Test
    fun monthSections_groups_by_due_month_and_totals() {
        val repo = FakeBillRepository()
        repo.seed(
            BillItem(
                id = 1,
                title = "Rent",
                amountPaise = 100_000,
                dueAtMs = 1_000L,
                repeatIntervalDays = 30,
                reminderLeadDays = 1,
                note = "",
                payeeHint = "",
                active = true,
                createdAtMs = 1L,
                lastPaidAtMs = 0L,
            ),
            BillItem(
                id = 2,
                title = "Power",
                amountPaise = 30_000,
                dueAtMs = 2_000L,
                repeatIntervalDays = 0,
                reminderLeadDays = 1,
                note = "",
                payeeHint = "",
                active = true,
                createdAtMs = 1L,
                lastPaidAtMs = 0L,
            ),
        )

        val vm = BillViewModel(repo)
        val months = vm.monthSections()

        assertTrue(months.isNotEmpty())
        assertEquals(130_000L, months.sumOf { it.totalPaise })
    }

    @Test
    fun paymentInsights_reports_paid_metrics() {
        val repo = FakeBillRepository()
        repo.seedPayments(
            BillPaymentRecord(
                id = 1,
                billId = 1,
                billTitle = "Rent",
                amountPaise = 100_000,
                paidAtMs = 10_000L,
                dueAtMs = 9_000L,
                daysLate = 1,
                wasRecurring = true,
            ),
            BillPaymentRecord(
                id = 2,
                billId = 2,
                billTitle = "Power",
                amountPaise = 20_000,
                paidAtMs = 11_000L,
                dueAtMs = 11_000L,
                daysLate = 0,
                wasRecurring = false,
            ),
        )

        val vm = BillViewModel(repo)
        val insights = vm.paymentInsights(nowMs = 10_500L)

        assertEquals(2, insights.totalPayments)
        assertEquals(120_000L, insights.totalPaidPaise)
        assertEquals(1, insights.onTimePayments)
        assertEquals(1, insights.latePayments)
    }

    @Test
    fun paymentMonthSections_groups_paid_history() {
        val repo = FakeBillRepository()
        repo.seedPayments(
            BillPaymentRecord(
                id = 1,
                billId = 1,
                billTitle = "Rent",
                amountPaise = 80_000,
                paidAtMs = 1_000L,
                dueAtMs = 1_000L,
                daysLate = 0,
                wasRecurring = true,
            ),
            BillPaymentRecord(
                id = 2,
                billId = 2,
                billTitle = "Internet",
                amountPaise = 10_000,
                paidAtMs = 2_000L,
                dueAtMs = 2_000L,
                daysLate = 0,
                wasRecurring = false,
            ),
        )

        val vm = BillViewModel(repo)
        val sections = vm.paymentMonthSections()

        assertTrue(sections.isNotEmpty())
        assertEquals(90_000L, sections.sumOf { it.totalPaise })
    }

    @Test
    fun exportPaymentPreviewLines_includes_csv_header_and_rows() {
        val repo = FakeBillRepository()
        repo.seedPayments(
            BillPaymentRecord(
                id = 1,
                billId = 7,
                billTitle = "Water",
                amountPaise = 5_000,
                paidAtMs = 1_000L,
                dueAtMs = 900L,
                daysLate = 1,
                wasRecurring = true,
            )
        )

        val vm = BillViewModel(repo)
        val lines = vm.exportPaymentPreviewLines(limit = 10)

        assertTrue(lines.first().contains("bill_id"))
        assertTrue(lines.any { it.contains("\"Water\"") })
    }

    private class FakeBillRepository : BillRepository {
        private val bills = mutableListOf<BillItem>()
        private val payments = mutableListOf<BillPaymentRecord>()
        private var nextId = 1L

        fun seed(vararg items: BillItem) {
            bills.clear()
            bills.addAll(items)
            nextId = (items.maxOfOrNull { it.id } ?: 0L) + 1L
        }

        fun seedPayments(vararg items: BillPaymentRecord) {
            payments.clear()
            payments.addAll(items)
        }

        override fun listActive(): List<BillItem> = bills.filter { it.active }.toList()

        override fun listPaymentHistory(limit: Int): List<BillPaymentRecord> {
            return payments.sortedByDescending { it.paidAtMs }.take(limit)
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
            val bill = BillItem(
                id = nextId++,
                title = title,
                amountPaise = amountPaise,
                dueAtMs = BillPlanner.dueAfterDays(dueInDays, nowMs = 1_000L),
                repeatIntervalDays = repeatIntervalDays,
                reminderLeadDays = reminderLeadDays,
                note = note,
                payeeHint = payeeHint,
                active = true,
                createdAtMs = 1_000L,
                lastPaidAtMs = 0L,
            )
            bills += bill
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
            val index = bills.indexOfFirst { it.id == id }
            if (index < 0) return null
            val updated = bills[index].copy(
                title = title,
                amountPaise = amountPaise,
                dueAtMs = BillPlanner.dueAfterDays(dueInDays, nowMs = 1_000L),
                repeatIntervalDays = repeatIntervalDays,
                reminderLeadDays = reminderLeadDays,
                note = note,
                payeeHint = payeeHint,
            )
            bills[index] = updated
            return updated
        }

        override fun markPaid(id: Long): BillItem? {
            val index = bills.indexOfFirst { it.id == id }
            if (index < 0) return null
            val updated = bills[index].copy(active = false, lastPaidAtMs = 2_000L)
            bills[index] = updated
            payments += BillPaymentRecord(
                id = payments.size + 1L,
                billId = updated.id,
                billTitle = updated.title,
                amountPaise = updated.amountPaise,
                paidAtMs = 2_000L,
                dueAtMs = updated.dueAtMs,
                daysLate = 0,
                wasRecurring = updated.repeatIntervalDays > 0,
            )
            return updated
        }

        override fun snooze(id: Long, days: Int): BillItem? {
            val index = bills.indexOfFirst { it.id == id }
            if (index < 0) return null
            val updated = bills[index].copy(dueAtMs = BillPlanner.dueAfterDays(days, nowMs = 3_000L))
            bills[index] = updated
            return updated
        }

        override fun delete(id: Long) {
            bills.removeAll { it.id == id }
        }

        override fun clear() {
            bills.clear()
            payments.clear()
        }
    }
}

