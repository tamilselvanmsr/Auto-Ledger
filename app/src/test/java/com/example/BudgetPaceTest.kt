package com.example

import com.example.utils.budgetPace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pace note under a budget's Daily Breakdown (Budgets → Category Details). */
class BudgetPaceTest {

    private fun expensePace(total: Double, day: Int, crossedOnDay: Int? = null, isPastMonth: Boolean = false) = budgetPace(
        isIncome = false, total = total, limit = 3100.0, day = day, daysInMonth = 31,
        isPastMonth = isPastMonth, isFutureMonth = false, crossedOnDay = crossedOnDay,
        dayLabel = { "$it Dec" }, money = { "₹" + it.toLong() }
    )

    @Test fun `spending faster than the budget allows warns when it will run out`() {
        // ₹200/day on day 10: ₹1,100 left lasts 6 more days, so it runs out on the 16th.
        val pace = expensePace(total = 2000.0, day = 10)!!
        assertTrue(pace.warning)
        assertEquals("At this pace (₹200/day), this budget runs out around 16 Dec.", pace.message)
    }

    @Test fun `spending within the budget says it lasts the month`() {
        // ₹50/day on day 10: ₹1,050 more by the 31st leaves ₹1,550.
        val pace = expensePace(total = 500.0, day = 10)!!
        assertFalse(pace.warning)
        assertEquals("At this pace (₹50/day), you'll stay within budget through 31 Dec, with about ₹1550 left.", pace.message)
    }

    @Test fun `a used-up budget says when it ran out`() {
        val pace = expensePace(total = 3400.0, day = 20, crossedOnDay = 18)!!
        assertTrue(pace.warning)
        assertEquals("This budget ran out on 18 Dec and is ₹300 over.", pace.message)
        assertFalse(expensePace(total = 1000.0, day = 31, isPastMonth = true)!!.warning)
    }

    @Test fun `no note for a month still to come`() {
        assertNull(
            budgetPace(false, 0.0, 3100.0, 1, 31, isPastMonth = false, isFutureMonth = true, crossedOnDay = null, dayLabel = { "" }, money = { "" })
        )
    }
}
