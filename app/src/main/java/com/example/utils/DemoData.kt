package com.example.utils

import android.content.Context
import com.example.data.Account
import com.example.data.BudgetEntry
import com.example.data.FinanceDao
import com.example.data.RecurringTransaction
import com.example.data.TransactionEntry
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Sample accounts, budgets, records and Upcoming items for a fresh install, so the app isn't empty
 * before real data arrives. Everything seeded is remembered by id; the first SMS import (inbox scan
 * or a live SMS) or a backup restore removes it again: the sample records, budgets and Upcoming
 * items, and every sample account except the cash wallet, which stays with a zero balance.
 */
object DemoData {
    private const val PREFS = "finance_settings"
    private const val SEEDED = "demo_data_seeded"
    private const val ACTIVE = "demo_data_active"
    private const val TRANSACTION_IDS = "demo_transaction_ids"
    private const val BUDGET_IDS = "demo_budget_ids"
    private const val ACCOUNT_IDS = "demo_account_ids"
    private const val UPCOMING_IDS = "demo_upcoming_ids"
    private const val DAY_MS = 86_400_000L
    private val lock = Mutex()

    private const val CASH = "Cash Wallet"
    private const val BANK = "Savings Account"
    private const val CARD = "Credit Card"
    private const val WALLET = "Digital Wallet"

    private data class SampleAccount(val name: String, val type: String, val openingBalance: Double, val creditLimit: Double = 0.0)
    private data class SampleRecord(val title: String, val amount: Double, val category: String, val type: String, val account: String)

    /** An Upcoming bill or income, due [inDays] days after the install day or, when [dayOfNextMonth]
     *  is set, on that day of next month. */
    private data class SampleUpcoming(
        val title: String,
        val amount: Double,
        val category: String,
        val type: String,
        val frequency: String,
        val inDays: Int = 0,
        val dayOfNextMonth: Int = 0
    )

    private val accounts = listOf(
        SampleAccount(CASH, "CASH", 3000.0),
        SampleAccount(BANK, "BANK", 25000.0),
        SampleAccount(CARD, "CREDIT_CARD", 0.0, creditLimit = 50000.0),
        SampleAccount(WALLET, "WALLET", 1500.0)
    )

    private val budgets = listOf(
        "FOOD" to 6000.0, "GROCERIES" to 5000.0, "TRANSPORT" to 2500.0,
        "SHOPPING" to 4000.0, "BILLS" to 3500.0, "ENTERTAINMENT" to 1500.0
    )

    /** This month's records, oldest first. Rent, fuel and cafe have no budget on purpose, so the
     *  Budgets screen's "budgeted only" toggle has something to leave out. */
    private val records = listOf(
        SampleRecord("Salary", 65000.0, "SALARY", "INCOME", BANK),
        SampleRecord("House Rent", 15000.0, "RENT", "EXPENSE", BANK),
        SampleRecord("BigBasket", 2340.0, "GROCERIES", "EXPENSE", CARD),
        SampleRecord("Electricity Bill", 1840.0, "BILLS", "EXPENSE", BANK),
        SampleRecord("Swiggy", 486.0, "FOOD", "EXPENSE", WALLET),
        SampleRecord("Uber", 312.0, "TRANSPORT", "EXPENSE", WALLET),
        SampleRecord("HP Petrol Pump", 1500.0, "FUEL", "EXPENSE", CARD),
        SampleRecord("Amazon", 1299.0, "SHOPPING", "EXPENSE", CARD),
        SampleRecord("Netflix", 649.0, "ENTERTAINMENT", "EXPENSE", CARD),
        SampleRecord("Domino's Pizza", 649.0, "FOOD", "EXPENSE", CARD),
        SampleRecord("Cashback", 150.0, "CASHBACK", "INCOME", WALLET),
        SampleRecord("Vegetables", 260.0, "GROCERIES", "EXPENSE", CASH),
        SampleRecord("Starbucks", 420.0, "SOFT_HOT_DRINKS", "EXPENSE", CASH)
    )

    /** Two bills due within the week (so the Upcoming badge shows them), next month's salary and
     *  rent, and a yearly payment. */
    private val upcoming = listOf(
        SampleUpcoming("Credit Card Bill", 8750.0, "BILLS", "EXPENSE", "MONTHLY", inDays = 2),
        SampleUpcoming("Mobile Recharge", 299.0, "RECHARGE", "EXPENSE", "MONTHLY", inDays = 5),
        SampleUpcoming("Salary", 65000.0, "SALARY", "INCOME", "MONTHLY", dayOfNextMonth = 1),
        SampleUpcoming("House Rent", 15000.0, "RENT", "EXPENSE", "MONTHLY", dayOfNextMonth = 5),
        SampleUpcoming("Car Insurance", 8400.0, "INSURANCE", "EXPENSE", "YEARLY", inDays = 40)
    )

    /** Due dates (start of day) of the sample Upcoming items for an install at [now], in their order. */
    fun sampleUpcomingDueDates(now: Long): List<Long> = upcoming.map { sample ->
        Calendar.getInstance().apply {
            timeInMillis = UpcomingSchedule.startOfDay(now)
            if (sample.dayOfNextMonth > 0) {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, sample.dayOfNextMonth)
            } else {
                add(Calendar.DAY_OF_MONTH, sample.inDays)
            }
        }.timeInMillis
    }

    /**
     * [count] timestamps spread over the current month up to [now], oldest first: each record's day
     * moves through the month and its time through the day (9:30 AM to 7:30 PM), always before [now].
     */
    fun sampleTimestamps(now: Long, count: Int): List<Long> {
        val monthStart = monthStartOf(now)
        val daysSoFar = ((now - monthStart) / DAY_MS).toInt()
        val slots = (0 until count).map { i ->
            Calendar.getInstance().apply {
                timeInMillis = monthStart
                add(Calendar.DAY_OF_MONTH, daysSoFar * (i + 1) / (count + 1))
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 30)
                add(Calendar.MINUTE, i * 600 / count)
            }.timeInMillis
        }
        // Slots still ahead of the clock (later today) are spread evenly between the last past slot
        // (or the start of the month) and now instead, keeping the order.
        val past = slots.count { it < now }
        val from = if (past > 0) slots[past - 1] else monthStart
        val ahead = count - past
        return slots.take(past) + (1..ahead).map { k -> from + (now - from) * k / (ahead + 1) }
    }

    /** "[Acc: Name]" in a record's note, as written for manual entries and SMS imports. */
    fun accountOf(note: String?): String? {
        val start = note?.indexOf("[Acc: ")?.takeIf { it >= 0 } ?: return null
        val end = note.indexOf(']', start + 6)
        return if (end > start + 6) note.substring(start + 6, end) else null
    }

    private fun monthStartOf(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /**
     * Seeds the samples once, and only into a completely empty app (a fresh install); an app that
     * already has accounts, records, budgets or Upcoming items is left alone. Returns true when it seeded.
     */
    suspend fun seedIfFreshInstall(context: Context, dao: FinanceDao, now: Long = System.currentTimeMillis()): Boolean = lock.withLock {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(SEEDED, false)) return@withLock false
        prefs.edit().putBoolean(SEEDED, true).apply()
        if (dao.getAllAccountsOnce().isNotEmpty() || dao.getAllTransactionsOnce().isNotEmpty() || dao.getAllBudgetsOnce().isNotEmpty() ||
            dao.getAllRecurringTransactionsSync().isNotEmpty()
        ) {
            return@withLock false
        }
        val accountIds = accounts.map { sample ->
            val account = Account(name = sample.name, balance = 0.0, type = sample.type, creditLimit = sample.creditLimit)
            dao.insertAccount(account)
            account.id
        }
        val transactionIds = mutableListOf<Long>()
        // Opening balances as Add Account writes them, dated just before this month, so this
        // month's Analytics show only the sample activity while carried-over balances include them.
        val openingAt = monthStartOf(now) - 60 * 60_000L
        accounts.filter { it.openingBalance > 0.0 }.forEach { sample ->
            transactionIds += dao.insertTransactionReturningId(
                TransactionEntry(
                    title = "Opening Balance",
                    amount = sample.openingBalance,
                    category = "SALARY",
                    type = "INCOME",
                    timestamp = openingAt,
                    note = "Opening balance [Acc: ${sample.name}]"
                )
            )
        }
        sampleTimestamps(now, records.size).zip(records).forEach { (timestamp, record) ->
            transactionIds += dao.insertTransactionReturningId(
                TransactionEntry(
                    title = record.title,
                    amount = record.amount,
                    category = record.category,
                    type = record.type,
                    timestamp = timestamp,
                    note = "[Acc: ${record.account}]"
                )
            )
        }
        val monthYear = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(now))
        val budgetIds = budgets.map { (category, limit) ->
            dao.insertBudgetReturningId(BudgetEntry(category = category, amountLimit = limit, monthYear = monthYear))
        }
        // Stored the way the Upcoming editor saves them (see UpcomingSchedule).
        val upcomingIds = sampleUpcomingDueDates(now).zip(upcoming).map { (due, sample) ->
            dao.insertRecurringTransactionReturningId(
                RecurringTransaction(
                    title = sample.title,
                    amount = sample.amount,
                    category = sample.category,
                    type = sample.type,
                    frequency = sample.frequency,
                    startDate = due,
                    endDate = Long.MAX_VALUE,
                    autoLog = false
                )
            )
        }
        prefs.edit()
            .putBoolean(ACTIVE, true)
            .putString(TRANSACTION_IDS, transactionIds.joinToString(","))
            .putString(BUDGET_IDS, budgetIds.joinToString(","))
            .putString(ACCOUNT_IDS, accountIds.joinToString(","))
            .putString(UPCOMING_IDS, upcomingIds.joinToString(","))
            .apply()
        true
    }

    /**
     * Removes the samples once real data starts coming in: the sample records, budgets and Upcoming
     * items (with their reminders and Completed entries), and every sample account except the cash
     * wallet (kept with zero values). A sample account that has since got records of the user's own
     * is kept too, just with its sample values cleared. Returns true when there was something to clear.
     */
    suspend fun clearIfActive(context: Context, dao: FinanceDao): Boolean = lock.withLock {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(ACTIVE, false)) return@withLock false
        idsOf(prefs.getString(TRANSACTION_IDS, null)).forEach { dao.deleteTransactionById(it.toInt()) }
        idsOf(prefs.getString(BUDGET_IDS, null)).forEach { dao.deleteBudgetById(it.toInt()) }
        val upcomingIds = idsOf(prefs.getString(UPCOMING_IDS, null)).mapTo(mutableSetOf()) { it.toInt() }
        upcomingIds.forEach { id ->
            dao.deleteRecurringTransactionById(id)
            UpcomingReminders.cancel(context, id)
        }
        val sampleAccountIds = prefs.getString(ACCOUNT_IDS, null).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        val usedAccounts = dao.getAllTransactionsOnce().mapNotNullTo(mutableSetOf()) { accountOf(it.note) }
        val removed = mutableSetOf<String>()
        dao.getAllAccountsOnce().filter { it.id in sampleAccountIds }.forEach { account ->
            if (account.type == "CASH" || account.name in usedAccounts) {
                dao.updateAccount(account.copy(balance = 0.0, creditLimit = 0.0, availableLimit = 0.0))
            } else {
                dao.deleteAccountById(account.id)
                removed += account.name
            }
        }
        val editor = prefs.edit()
            .putBoolean(ACTIVE, false)
            .remove(TRANSACTION_IDS)
            .remove(BUDGET_IDS)
            .remove(ACCOUNT_IDS)
            .remove(UPCOMING_IDS)
        // Row ids are never reused, so Completed entries pointing at a sample item's id are the
        // ones made for that sample.
        if (upcomingIds.isNotEmpty()) {
            val history = UpcomingSchedule.parseHistory(prefs.getString(UpcomingSchedule.HISTORY_PREF_KEY, null))
            val kept = history.filter { it.itemId !in upcomingIds }
            if (kept.size != history.size) editor.putString(UpcomingSchedule.HISTORY_PREF_KEY, UpcomingSchedule.historyToJson(kept))
        }
        // Add Transaction preselects the last used account; don't leave it pointing at a removed one.
        val lastUsedAccount = prefs.getString("last_used_account", null)
        if (lastUsedAccount != null && lastUsedAccount in removed) editor.remove("last_used_account")
        editor.apply()
        true
    }

    private fun idsOf(stored: String?): List<Long> = stored.orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }

    /** True while the seeded samples are still there (before the first SMS import or a restore). */
    fun isActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ACTIVE, false)
}
