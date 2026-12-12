package com.example

import com.example.utils.DemoData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Dates of the sample records seeded on a fresh install (DemoData). */
class DemoDataTest {

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    @Test fun `sample records stay in the current month, before now and in order`() {
        // Mid-month, just after midnight on the 1st, before the first 9:30 slot, and a short month's last minutes.
        listOf(at(2026, 12, 13, 9, 59), at(2026, 12, 1, 0, 20), at(2026, 12, 1, 8, 0), at(2027, 2, 28, 23, 50)).forEach { now ->
            val monthStart = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val times = DemoData.sampleTimestamps(now, 13)
            assertEquals(13, times.size)
            assertTrue("all within the month and before now", times.all { it in monthStart until now })
            assertEquals("strictly increasing", times.distinct().sorted(), times)
        }
    }

    @Test fun `sample Upcoming items are due after the install day, next month's ones across a year end`() {
        // Order: Credit Card Bill (in 2 days), Mobile Recharge (5), Salary (1st of next month),
        // House Rent (5th of next month), Car Insurance (40).
        assertEquals(
            listOf(at(2027, 1, 2, 0, 0), at(2027, 1, 5, 0, 0), at(2027, 1, 1, 0, 0), at(2027, 1, 5, 0, 0), at(2027, 2, 9, 0, 0)),
            DemoData.sampleUpcomingDueDates(at(2026, 12, 31, 22, 15))
        )
        // The 31st: next month's dates come from the 1st, so they don't overflow into the month after.
        assertEquals(
            listOf(at(2027, 2, 1, 0, 0), at(2027, 2, 5, 0, 0)),
            DemoData.sampleUpcomingDueDates(at(2027, 1, 31, 9, 0)).subList(2, 4)
        )
    }
}
