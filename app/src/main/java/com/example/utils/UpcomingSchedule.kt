package com.example.utils

import com.example.data.RecurringTransaction
import java.text.DecimalFormat
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * "Upcoming" items are planned income/expenses (bills, subscriptions, expected salary) kept as
 * [RecurringTransaction] rows with `autoLog = false`. FinanceViewModel.checkAndLogRecurringTransactions
 * skips such rows, so they never become real transactions and never affect any balance, Records,
 * Analytics or Budgets. Field meaning for these rows:
 *  - startDate        = due date of the first occurrence (start of that day)
 *  - frequency        = [ONCE], WEEKLY, MONTHLY or YEARLY
 *  - endDate          = startDate for [ONCE] items, Long.MAX_VALUE (no end) for repeating ones
 *  - lastExecutedDate = due date of the latest occurrence marked done (0 = none yet)
 */
object UpcomingSchedule {
    const val ONCE = "ONCE"
    val FREQUENCIES = listOf(ONCE, "WEEKLY", "MONTHLY", "YEARLY")
    const val HISTORY_PREF_KEY = "upcoming_completed_json"
    const val HISTORY_LIMIT = 300
    private const val MAX_STEPS = 10_000

    /** Due date of occurrence number [index], always counted from [startDate] rather than from
     *  the previous occurrence — so a monthly item due on the 31st falls on Feb 28/29 and is
     *  back on the 31st in March instead of drifting to the 28th for good. */
    fun occurrence(startDate: Long, frequency: String, index: Int): Long {
        if (index <= 0 || frequency == ONCE) return startDate
        val cal = Calendar.getInstance().apply { timeInMillis = startDate }
        when (frequency) {
            "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, index)
            "MONTHLY" -> cal.add(Calendar.MONTH, index)
            "YEARLY" -> cal.add(Calendar.YEAR, index)
            else -> cal.add(Calendar.DAY_OF_YEAR, index)
        }
        return cal.timeInMillis
    }

    /** The next due date not yet marked done, or null once a one-time item is done. */
    fun nextDue(item: RecurringTransaction): Long? {
        if (item.frequency == ONCE) return if (item.lastExecutedDate >= item.startDate) null else item.startDate
        var index = 0
        var due = item.startDate
        while (due <= item.lastExecutedDate && index < MAX_STEPS) {
            index++
            due = occurrence(item.startDate, item.frequency, index)
        }
        return if (due > item.endDate) null else due
    }

    /** The occurrence right before [due] — what "Undo" rolls an item back to — or 0 if [due] is its first. */
    fun previousDue(item: RecurringTransaction, due: Long): Long {
        if (item.frequency == ONCE) return 0L
        var index = 0
        var previous = 0L
        var current = item.startDate
        while (current < due && index < MAX_STEPS) {
            previous = current
            index++
            current = occurrence(item.startDate, item.frequency, index)
        }
        return previous
    }

    /** The item a Completed [entry] belongs to, if it still exists and [entry] is still its latest
     *  completion (only then can "Undo" roll it back; an edit restarts the schedule instead). A
     *  restored backup brings the items back under new ids, so when the entry's own item is gone,
     *  it's the item with the same title and type whose latest completion is this entry. */
    fun undoableItem(entry: UpcomingDoneEntry, items: List<RecurringTransaction>): RecurringTransaction? {
        val sameTitle = items.filter { !it.autoLog && it.title == entry.title }
        sameTitle.firstOrNull { it.id == entry.itemId }?.let { own -> return own.takeIf { it.lastExecutedDate == entry.dueDate } }
        return sameTitle.firstOrNull { it.type == entry.type && it.lastExecutedDate == entry.dueDate }
    }

    /** "Paid ₹487.64 for a bill of ₹587.64 (₹100.00 less)", or null when [paid] is what was billed. */
    fun amountDifferenceNote(paid: Double, billed: Double, income: Boolean, fmt: DecimalFormat): String? {
        val difference = paid - billed
        if (abs(difference) < 0.01) return null
        val change = "${fmt.format(abs(difference))} ${if (difference < 0) "less" else "more"}"
        return if (income) "Received ${fmt.format(paid)} instead of ${fmt.format(billed)} ($change)"
        else "Paid ${fmt.format(paid)} for a bill of ${fmt.format(billed)} ($change)"
    }

    /** Start of the local day containing [millis] — due dates are stored as whole days. */
    fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Days from the day containing [now] to [due] (0 = today, negative = overdue), rounded rather than
     *  truncated so a 23 or 25 hour daylight-saving day still counts as one day. */
    fun daysUntil(due: Long, now: Long): Int = ((startOfDay(due) - startOfDay(now)) / 86_400_000.0).roundToInt()

    /** The Repeats column of the Excel and PDF reports. */
    fun repeatsLabel(frequency: String): String = when (frequency) {
        "WEEKLY" -> "Weekly"
        "MONTHLY" -> "Monthly"
        "YEARLY" -> "Yearly"
        else -> "Once"
    }

    /** The Status column of the reports: "Overdue by 3 days", "Due today", "Expected in 5 days"… */
    fun statusLabel(type: String, days: Int): String {
        fun dayCount(n: Int) = if (n == 1) "1 day" else "$n days"
        val income = type == "INCOME"
        return when {
            days < 0 -> if (income) "Late by ${dayCount(-days)}" else "Overdue by ${dayCount(-days)}"
            days == 0 -> if (income) "Expected today" else "Due today"
            days == 1 -> if (income) "Expected tomorrow" else "Due tomorrow"
            else -> if (income) "Expected in ${dayCount(days)}" else "Due in ${dayCount(days)}"
        }
    }

    fun recurringToJson(items: List<RecurringTransaction>): org.json.JSONArray = org.json.JSONArray().apply {
        items.forEach { r ->
            put(org.json.JSONObject().apply {
                put("title", r.title); put("amount", r.amount); put("category", r.category); put("type", r.type)
                put("frequency", r.frequency); put("startDate", r.startDate); put("endDate", r.endDate)
                put("lastExecutedDate", r.lastExecutedDate); put("autoLog", r.autoLog)
                put("note", r.note ?: org.json.JSONObject.NULL)
            })
        }
    }

    /** Rebuilds a backed-up row (with a fresh id), or null if it's malformed. */
    fun recurringFromJson(obj: org.json.JSONObject?): RecurringTransaction? {
        if (obj == null) return null
        val title = obj.optString("title", "")
        val amount = obj.optDouble("amount", 0.0)
        if (title.isBlank() || amount.isNaN() || amount <= 0.0 || !obj.has("startDate")) return null
        val startDate = obj.optLong("startDate")
        return RecurringTransaction(
            title = title,
            amount = amount,
            category = obj.optString("category", "OTHERS"),
            type = obj.optString("type", "EXPENSE"),
            frequency = obj.optString("frequency", ONCE),
            startDate = startDate,
            endDate = obj.optLong("endDate", Long.MAX_VALUE),
            lastExecutedDate = obj.optLong("lastExecutedDate", 0L),
            autoLog = obj.optBoolean("autoLog", false),
            note = if (obj.isNull("note")) null else obj.optString("note").ifBlank { null }
        )
    }

    fun parseHistory(json: String?): List<UpcomingDoneEntry> = try {
        val arr = org.json.JSONArray(json ?: "[]")
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            UpcomingDoneEntry(
                id = o.optLong("id"),
                itemId = o.optInt("itemId"),
                title = o.optString("title", ""),
                amount = o.optDouble("amount", 0.0),
                type = o.optString("type", "EXPENSE"),
                category = o.optString("category", "OTHERS"),
                frequency = o.optString("frequency", ONCE),
                dueDate = o.optLong("dueDate"),
                doneAt = o.optLong("doneAt"),
                paidBy = if (o.isNull("paidBy")) null else o.optString("paidBy").ifBlank { null },
                note = if (o.isNull("note")) null else o.optString("note").ifBlank { null },
                billedAmount = if (o.isNull("billedAmount")) null else o.optDouble("billedAmount").takeIf { it > 0.0 }
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun historyToJson(entries: List<UpcomingDoneEntry>): String = org.json.JSONArray().apply {
        entries.forEach { e ->
            put(org.json.JSONObject().apply {
                put("id", e.id); put("itemId", e.itemId); put("title", e.title); put("amount", e.amount)
                put("type", e.type); put("category", e.category); put("frequency", e.frequency)
                put("dueDate", e.dueDate); put("doneAt", e.doneAt)
                e.paidBy?.let { put("paidBy", it) }
                e.note?.let { put("note", it) }
                e.billedAmount?.let { put("billedAmount", it) }
            })
        }
    }.toString()
}

/** One occurrence marked done, shown in the Upcoming screen's Completed tab. The item's details
 *  are copied in so the entry still reads correctly after the item is edited or deleted. */
data class UpcomingDoneEntry(
    val id: Long,
    val itemId: Int,
    val title: String,
    val amount: Double,
    val type: String,
    val category: String,
    val frequency: String,
    val dueDate: Long,
    val doneAt: Long,
    val paidBy: String? = null, // the payment that settled it (BillMatcher.txKey) when it was marked from an SMS
    val note: String? = null, // the item's note at that time
    val billedAmount: Double? = null // what the item asked for, when marked from an SMS; [amount] is what was paid
)
