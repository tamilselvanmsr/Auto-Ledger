package com.example.utils

import kotlin.math.ceil

/** The note under a budget's Daily Breakdown; a [warning] one gets a warning sign. */
data class BudgetPace(val warning: Boolean, val message: String)

/**
 * When, at the average per day so far, an expense budget runs out (or that it lasts the month), or an
 * income target is reached; null when there's nothing to say (no limit, or a month still to come).
 *
 * [day] is the day of the month being shown (its last day for a past month), [crossedOnDay] the day the
 * running total first reached [limit], if it has, and [dayLabel] names a day of that month ("24 Dec").
 */
fun budgetPace(
    isIncome: Boolean,
    total: Double,
    limit: Double,
    day: Int,
    daysInMonth: Int,
    isPastMonth: Boolean,
    isFutureMonth: Boolean,
    crossedOnDay: Int?,
    dayLabel: (Int) -> String,
    money: (Double) -> String
): BudgetPace? {
    if (limit <= 0.0 || isFutureMonth || day <= 0 || daysInMonth <= 0) return null
    val left = limit - total
    val daysAfterToday = daysInMonth - day
    val average = total / day
    // The day the running total would reach the limit, carrying on at the average so far.
    val reachedOn = if (average > 0.0 && left > 0.0) day + ceil(left / average).toInt() else null
    return if (!isIncome) {
        when {
            crossedOnDay != null ->
                BudgetPace(true, "This budget ran out on ${dayLabel(crossedOnDay)}" + if (left < 0) " and is ${money(-left)} over." else ".")
            isPastMonth -> BudgetPace(false, "Stayed within budget, with ${money(left)} left.")
            reachedOn == null -> BudgetPace(false, "Nothing spent yet. Up to ${money(limit / daysInMonth)} a day keeps you within budget.")
            reachedOn <= daysInMonth -> BudgetPace(
                true,
                "At this pace (${money(average)}/day), this budget runs out around ${dayLabel(reachedOn)}."
            )
            else -> BudgetPace(
                false,
                "At this pace (${money(average)}/day), you'll stay within budget through ${dayLabel(daysInMonth)}, " +
                    "with about ${money(left - average * daysAfterToday)} left."
            )
        }
    } else {
        when {
            crossedOnDay != null ->
                BudgetPace(false, "Target reached on ${dayLabel(crossedOnDay)}" + if (left < 0) ", ${money(-left)} above it." else ".")
            isPastMonth -> BudgetPace(true, "Fell short of the target by ${money(left)}.")
            reachedOn == null -> BudgetPace(false, "Nothing received yet this month.")
            reachedOn <= daysInMonth -> BudgetPace(false, "At this pace, you'll reach the target around ${dayLabel(reachedOn)}.")
            else -> BudgetPace(true, "At this pace, you'll be about ${money(left - average * daysAfterToday)} short of the target at the end of the month.")
        }
    }
}
