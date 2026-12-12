package com.example

import com.example.data.RecurringTransaction
import com.example.utils.MerchantCategoryRule
import com.example.utils.UpcomingDoneEntry
import com.example.utils.UpcomingReminderScheduler
import com.example.utils.UpcomingReminders
import com.example.utils.UpcomingSchedule
import com.example.utils.applyMerchantRulesToCategory
import com.example.utils.parseMerchantCategoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * Upcoming items' schedule math (UpcomingSchedule), their 9 AM reminder messages
 * (UpcomingReminders) and alarm timing (UpcomingReminderScheduler), and income-aware
 * Merchant -> Category rules.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpcomingAndMerchantRuleTest {

    private fun day(y: Int, m: Int, d: Int): Long = Calendar.getInstance().apply { clear(); set(y, m - 1, d) }.timeInMillis

    private fun item(frequency: String, start: Long, lastDone: Long = 0L) = RecurringTransaction(
        title = "Rent", amount = 18000.0, category = "RENT", type = "EXPENSE", frequency = frequency,
        startDate = start, endDate = if (frequency == UpcomingSchedule.ONCE) start else Long.MAX_VALUE,
        lastExecutedDate = lastDone, autoLog = false
    )

    @Test fun `monthly occurrences keep the day of month after a short month`() {
        val start = day(2027, 1, 31)
        assertEquals(day(2027, 2, 28), UpcomingSchedule.occurrence(start, "MONTHLY", 1))
        assertEquals(day(2027, 3, 31), UpcomingSchedule.occurrence(start, "MONTHLY", 2))
    }

    @Test fun `next due advances past the last occurrence marked done`() {
        val start = day(2027, 1, 15)
        assertEquals(start, UpcomingSchedule.nextDue(item("MONTHLY", start)))
        assertEquals(day(2027, 2, 15), UpcomingSchedule.nextDue(item("MONTHLY", start, lastDone = start)))
        assertEquals(day(2027, 1, 22), UpcomingSchedule.nextDue(item("WEEKLY", start, lastDone = start)))
    }

    @Test fun `one-time item has no next due once done`() {
        val start = day(2027, 3, 10)
        assertEquals(start, UpcomingSchedule.nextDue(item(UpcomingSchedule.ONCE, start)))
        assertNull(UpcomingSchedule.nextDue(item(UpcomingSchedule.ONCE, start, lastDone = start)))
    }

    @Test fun `undo rolls back to the previous occurrence or to none for the first`() {
        val start = day(2027, 1, 31)
        val rent = item("MONTHLY", start, lastDone = day(2027, 2, 28))
        assertEquals(start, UpcomingSchedule.previousDue(rent, day(2027, 2, 28)))
        assertEquals(0L, UpcomingSchedule.previousDue(rent, start))
    }

    @Test fun `undo is only offered for the latest completion of an item`() {
        val start = day(2027, 1, 15)
        val rent = item("MONTHLY", start, lastDone = day(2027, 2, 15)).copy(id = 7)
        fun entry(due: Long) = UpcomingDoneEntry(1L, 7, "Rent", 18000.0, "EXPENSE", "RENT", "MONTHLY", due, due)
        assertEquals(rent, UpcomingSchedule.undoableItem(entry(day(2027, 2, 15)), listOf(rent)))
        assertNull(UpcomingSchedule.undoableItem(entry(start), listOf(rent)))
    }

    @Test fun `undo still works for a completion restored from a backup`() {
        val start = day(2027, 1, 15)
        // A restore re-creates the item under a new id (12), so the entry's own item (7) is gone.
        val restored = item("MONTHLY", start, lastDone = day(2027, 2, 15)).copy(id = 12)
        fun entry(due: Long) = UpcomingDoneEntry(1L, 7, "Rent", 18000.0, "EXPENSE", "RENT", "MONTHLY", due, due)
        assertEquals(restored, UpcomingSchedule.undoableItem(entry(day(2027, 2, 15)), listOf(restored)))
        assertNull(UpcomingSchedule.undoableItem(entry(start), listOf(restored)))
    }

    private val rules = listOf(
        MerchantCategoryRule("acme*", "SALARY", "INCOME"),
        MerchantCategoryRule("acme*", "SHOPPING", "EXPENSE"),
        MerchantCategoryRule("swiggy", "FOOD", "EXPENSE")
    )

    @Test fun `income rule applies to incoming money only`() {
        assertEquals("SALARY", applyMerchantRulesToCategory("ACME Corp", "INCOME", rules))
        assertEquals("SHOPPING", applyMerchantRulesToCategory("ACME Corp", "EXPENSE", rules))
    }

    @Test fun `incoming money falls back to expense rules like before`() {
        assertEquals("FOOD", applyMerchantRulesToCategory("Swiggy refund", "INCOME", rules))
        assertNull(applyMerchantRulesToCategory("Unknown shop", "EXPENSE", rules))
    }

    @Test fun `rules saved without a type are expense rules`() {
        val parsed = parseMerchantCategoryRules(
            """[{"pattern":"zomato","category":"FOOD"},{"pattern":"zerodha*","category":"DIVIDEND","type":"INCOME"}]"""
        )
        assertEquals(
            listOf(MerchantCategoryRule("zomato", "FOOD", "EXPENSE"), MerchantCategoryRule("zerodha*", "DIVIDEND", "INCOME")),
            parsed
        )
    }

    private fun dueItem(id: Int, title: String, type: String, amount: Double, due: Long) = RecurringTransaction(
        id = id, title = title, amount = amount, category = "OTHERS", type = type, frequency = UpcomingSchedule.ONCE,
        startDate = due, endDate = due, autoLog = false
    )

    @Test fun `reminders run from 3 days before the due date through every overdue day`() {
        val now = day(2027, 3, 10) + 9 * 3_600_000L
        val items = listOf(4, 3, 2, 1, 0, -2).mapIndexed { i, offset -> dueItem(i + 1, "Bill $i", "EXPENSE", 500.0, day(2027, 3, 10 + offset)) }
        val reminders = UpcomingReminders.build(items, now, amountDecimalFormat(2, true))
        assertEquals(listOf(-2, 0, 1, 2, 3), reminders.map { it.daysUntilDue })
    }

    @Test fun `reminder messages match the preview and never contain dashes`() {
        val now = day(2027, 3, 10) + 9 * 3_600_000L
        val items = listOf(
            dueItem(1, "Rent", "EXPENSE", 18000.0, day(2027, 3, 13)),
            dueItem(2, "Broadband", "EXPENSE", 1499.0, day(2027, 3, 11)),
            dueItem(3, "Salary", "INCOME", 85000.0, day(2027, 3, 9)),
            dueItem(4, "Netflix", "EXPENSE", 649.0, day(2027, 3, 10))
        )
        val reminders = UpcomingReminders.build(items, now, amountDecimalFormat(2, true)).associateBy { it.itemTitle }
        assertEquals("Rent due in 3 days", reminders.getValue("Rent").title)
        assertEquals("₹18,000.00 is due on Sat, 13 Mar. Tap to view or mark it as paid.", reminders.getValue("Rent").text)
        assertEquals("Broadband due tomorrow", reminders.getValue("Broadband").title)
        assertEquals("₹1,499.00 is due tomorrow (Thu, 11 Mar). Tap to view or mark it as paid.", reminders.getValue("Broadband").text)
        assertEquals("Salary not received yet", reminders.getValue("Salary").title)
        assertEquals("₹85,000.00 was expected on Tue, 9 Mar (1 day ago). Tap to mark it as received.", reminders.getValue("Salary").text)
        assertEquals("Netflix: ₹649.00 due today", reminders.getValue("Netflix").summaryLine)
        assertEquals("Salary, Netflix and 2 more", UpcomingReminders.summaryText(reminders.values.sortedBy { it.daysUntilDue }))
        val allText = reminders.values.flatMap { listOf(it.title, it.text, it.summaryLine) }
        assertEquals(emptyList<String>(), allText.filter { it.contains("--") || it.contains("—") || it.contains("–") })
    }

    @Test fun `reminder alarm rings at the next 9 AM, the same day when set before 9`() {
        val hour = 3_600_000L
        assertEquals(day(2027, 3, 10) + 9 * hour, UpcomingReminderScheduler.nextRunAt(day(2027, 3, 10) + 9 * hour - 60_000L))
        assertEquals(day(2027, 3, 11) + 9 * hour, UpcomingReminderScheduler.nextRunAt(day(2027, 3, 10) + 9 * hour))
        assertEquals(day(2027, 3, 11) + 9 * hour, UpcomingReminderScheduler.nextRunAt(day(2027, 3, 10) + 22 * hour))
    }

    @Test fun `a missed 9 AM run is caught up only later that same day`() {
        val hour = 3_600_000L
        val tenAm = day(2027, 3, 10) + 10 * hour
        assertTrue(UpcomingReminderScheduler.missedTodaysRun(tenAm, "2027-03-09"))
        assertTrue(UpcomingReminderScheduler.missedTodaysRun(tenAm, ""))
        assertFalse(UpcomingReminderScheduler.missedTodaysRun(tenAm, "2027-03-10"))
        assertFalse(UpcomingReminderScheduler.missedTodaysRun(day(2027, 3, 10) + 8 * hour, "2027-03-09"))
        assertFalse(UpcomingReminderScheduler.missedTodaysRun(tenAm, null))
    }
}
