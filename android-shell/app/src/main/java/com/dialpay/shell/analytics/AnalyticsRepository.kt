package com.dialpay.shell.analytics

import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.bills.BillItem
import com.dialpay.shell.bills.BillRepository
import com.dialpay.shell.history.HistoryRepository

interface AnalyticsRepository {
    fun history(): List<HistoryEntry>
    fun activeBills(): List<BillItem>
}

class LocalAnalyticsRepository(
    private val historyRepository: HistoryRepository,
    private val billRepository: BillRepository,
) : AnalyticsRepository {
    override fun history(): List<HistoryEntry> = historyRepository.list()

    override fun activeBills(): List<BillItem> = billRepository.listActive()
}

