package com.example

import com.example.data.Account
import com.example.data.TransactionEntry
import com.example.utils.computeWalletBalanceTimeline
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class WalletBalanceTimelineTest {

    private fun timestamp(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis

    @Test
    fun `timeline retains transfer and snapshot behavior across months`() {
        val accounts = listOf(
            Account(name = "Bank A", balance = 1_000.0, type = "BANK"),
            Account(name = "Bank B", balance = 100.0, type = "BANK")
        )
        val transactions = listOf(
            TransactionEntry(
                title = "Salary", amount = 200.0, category = "INCOME", type = "INCOME",
                timestamp = timestamp(2026, 1, 10), note = "[Acc: Bank A]"
            ),
            TransactionEntry(
                title = "Transfer", amount = 50.0, category = "TRANSFER", type = "TRANSFER",
                timestamp = timestamp(2026, 1, 20), note = "[Acc: Bank A][To: Bank B]"
            ),
            TransactionEntry(
                title = "Balance Sync", amount = 1_200.0, category = "ADJUST", type = "BALANCE_UPDATE",
                timestamp = timestamp(2026, 1, 25), note = "[Acc: Bank A]"
            ),
            TransactionEntry(
                title = "Groceries", amount = 100.0, category = "FOOD", type = "EXPENSE",
                timestamp = timestamp(2026, 2, 5), note = "[Acc: Bank A]"
            )
        )

        val timeline = computeWalletBalanceTimeline(accounts, transactions, listOf("2026-01", "2026-03"))
        val monthly = timeline.monthlyBalances

        assertEquals(1_100.0, monthly.getValue("2026-01").values.sumOf { it.opening }, 0.001)
        assertEquals(1_350.0, monthly.getValue("2026-01").values.sumOf { it.closing }, 0.001)
        assertEquals(1_250.0, monthly.getValue("2026-03").values.sumOf { it.opening }, 0.001)
        assertEquals(1_250.0, monthly.getValue("2026-03").values.sumOf { it.closing }, 0.001)

        assertEquals(1_100.0, timeline.endingBalances.getValue("Bank A"), 0.001)
        assertEquals(150.0, timeline.endingBalances.getValue("Bank B"), 0.001)
    }
}
