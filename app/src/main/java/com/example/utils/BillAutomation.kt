package com.example.utils

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.Account
import com.example.data.ExpenseCategory
import com.example.data.FinanceDao
import com.example.data.FinanceDatabase
import com.example.data.RecurringTransaction
import com.example.data.TransactionEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** An SMS handed over after the transaction import; [parsed] = SmsParser recognised it. */
data class IncomingSms(val body: String, val sender: String, val timestamp: Long, val parsed: Boolean)

/** What [BillAutomation.process] did, as title and message pairs for the notification centre. */
class BillAutomationResult {
    val messages = mutableListOf<Pair<String, String>>()
}

/** A payment that may settle an Upcoming item: a record, or a biller's confirmation SMS. */
private data class Evidence(val key: String, val amount: Double, val timestamp: Long)

/** An open Upcoming item and the recorded payment [tx] that settles it; [named] = the payment also names it. */
private class Claim(val item: RecurringTransaction, val due: Long, val tx: TransactionEntry, val named: Boolean)

/**
 * Keeps Upcoming up to date from SMS: adds bills and e-mandates, follows announced debits and
 * cancellations, and marks an item paid once its payment is recorded or the biller confirms it. Runs
 * after the transaction import, for one live SMS or a whole inbox scan, and gives the same result when
 * run again. It never creates a record: SmsParser does that, and only for SMS that name an account.
 */
object BillAutomation {
    private const val PREFS = "finance_settings"
    private const val UNDONE = "rejected_bill_matches"      // moved back with Undo: left alone until the next manual scan
    private const val NOT_THIS = "not_this_bill_matches"    // answered "Not this": never matched again
    private const val ASKED = "asked_bill_matches"
    private const val ASK_ID_BASE = 7_200_000
    private const val ASK_MAX_AGE_DAYS = 10
    private const val ASK_MAX_AGE_DAYS_SCAN = 45
    private const val NOTICE_DAYS = 7
    private const val MAX_ROUNDS = 12

    /** Keys of the Upcoming rows shown as NEW until the Upcoming screen is closed. */
    const val NEW_ROWS_PREF_KEY = "new_upcoming_rows"

    const val ACTION_PAID = "com.example.action.BILL_PAID"
    const val ACTION_NOT_THIS = "com.example.action.BILL_NOT_THIS"
    const val EXTRA_ITEM = "item"
    const val EXTRA_DUE = "due"
    const val EXTRA_TX = "tx"
    const val EXTRA_TX_TIME = "txTime"
    const val EXTRA_TX_AMOUNT = "txAmount"

    private val lock = Mutex()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun storedSet(context: Context, key: String): Set<String> = prefs(context).getStringSet(key, emptySet())?.toSet() ?: emptySet()
    private fun addToSet(context: Context, key: String, value: String) = prefs(context).edit().putStringSet(key, storedSet(context, key) + value).apply()

    /** Forgets what was already added or answered, for a clean restore. */
    fun reset(context: Context) {
        SmsBillKeys.reset(context)
        prefs(context).edit().remove(UNDONE).remove(NOT_THIS).remove(ASKED).remove(NEW_ROWS_PREF_KEY).apply()
    }

    private fun matchKey(title: String, due: Long, txKey: String) = "$title|$due|$txKey"

    /** Remembers that this bill was moved back with Undo, so it isn't marked again before the user scans the inbox. */
    fun undone(context: Context, title: String, due: Long, txKey: String) = addToSet(context, UNDONE, matchKey(title, due, txKey))

    private fun ruledOut(context: Context) = storedSet(context, UNDONE) + storedSet(context, NOT_THIS)

    fun itemRowKey(itemId: Int) = "item-$itemId"
    fun doneRowKey(entryId: Long) = "done-$entryId"
    fun newRows(context: Context): Set<String> = storedSet(context, NEW_ROWS_PREF_KEY)
    fun clearNewRows(context: Context) = prefs(context).edit().remove(NEW_ROWS_PREF_KEY).apply()
    fun markNew(context: Context, rowKey: String) = addToSet(context, NEW_ROWS_PREF_KEY, rowKey)

    private fun money(amount: Double) = "₹" + String.format(Locale.US, "%,.2f", amount)
    private fun day(millis: Long) = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))

    /**
     * [since]: card payments from then on may be merged with the bank debit behind them.
     * [manualScan]: the user pressed Scan Inbox, so bills moved back with Undo are matched again and
     * unanswered questions are asked again.
     */
    suspend fun process(
        context: Context,
        dao: FinanceDao,
        messages: List<IncomingSms>,
        since: Long,
        now: Long = System.currentTimeMillis(),
        manualScan: Boolean = false
    ): BillAutomationResult = lock.withLock {
        if (manualScan) prefs(context).edit().remove(UNDONE).remove(ASKED).apply()
        val askDays = if (manualScan) ASK_MAX_AGE_DAYS_SCAN else ASK_MAX_AGE_DAYS
        val result = BillAutomationResult()
        val patterns = storedSet(context, "sms_blocklist_patterns")
        val confirmations = mutableListOf<Pair<PaymentConfirmation, IncomingSms>>()
        val skipped = mutableListOf<SkippedSmsEntry>()

        // Oldest first: a bill before its payment, and a mandate before its cancellation.
        for (sms in messages.filter { !it.parsed }.sortedBy { it.timestamp }) {
            if (matchesSmsBlocklist(sms.sender, patterns)) continue
            val mentionsMandate = sms.body.contains("mandate", ignoreCase = true)
            if (mentionsMandate && MandateImport.parse(sms.body, sms.sender, sms.timestamp) != null) {
                MandateImport.importIfMandate(context, dao, sms.body, sms.sender, sms.timestamp)?.let {
                    markNew(context, itemRowKey(it.id))
                    result.messages += "Added to Upcoming" to "${it.title}\n${money(it.amount)}, from its e-mandate SMS"
                }
                continue
            }
            if (mentionsMandate && BillSmsParser.isMandateCancellation(sms.body, sms.sender)) {
                removeCancelledMandate(context, dao, sms, result, now)
                continue
            }
            val bill = BillSmsParser.parseBill(sms.body, sms.sender, sms.timestamp)
            if (bill != null) {
                addBill(context, dao, bill, result, now)
                continue
            }
            val notice = BillSmsParser.parseDebitNotice(sms.body, sms.sender, sms.timestamp)
            if (notice != null) {
                applyDebitNotice(context, dao, notice, result, now)
                continue
            }
            BillSmsParser.parseConfirmation(sms.body, sms.sender)?.let { confirmations += it to sms }
            val reason = SkippedSms.reasonFor(sms.body, sms.sender) ?: continue
            if (dao.countTransactionsWithSmsBody(sms.body) == 0) skipped += SkippedSmsEntry(sms.sender, sms.body, sms.timestamp, reason)
        }
        SkippedSms.add(context, skipped)

        mergeCardPayments(dao, since, now, result)
        mergeOwnTransfers(dao, since, now, result)
        settleBills(context, dao, now, askDays, result)
        settleConfirmedBills(context, dao, confirmations, now, askDays, result)
        result
    }

    // ── Bills, notices and mandates ───────────────────────────────────────────

    private suspend fun openItems(dao: FinanceDao): List<Pair<RecurringTransaction, Long>> =
        dao.getAllRecurringTransactionsSync().filter { !it.autoLog }.mapNotNull { item -> UpcomingSchedule.nextDue(item)?.let { item to it } }

    private suspend fun addBill(context: Context, dao: FinanceDao, bill: BillSms, result: BillAutomationResult, now: Long) {
        if (UpcomingSchedule.daysUntil(bill.dueDate, now) < 0) return // an old bill found by a scan
        if (bill.lastFour != null) {
            val account = accountFor(dao, bill.lastFour, bill.bank)
            if (account != null && isBlocked(context, account)) return
        }
        // The bank and an app such as CRED both send the same bill, sometimes a day apart.
        val items = dao.getAllRecurringTransactionsSync()
        fun isDueThen(due: Long) = abs(UpcomingSchedule.daysUntil(due, bill.dueDate)) <= BillMatcher.SAME_BILL_DAYS
        val same = items.firstOrNull { item ->
            item.note?.startsWith(BillMatcher.SMS_BILL_NOTE) == true && isDueThen(item.startDate) &&
                (if (bill.lastFour != null) BillMatcher.billedCardOf(item) == bill.lastFour else item.title.equals(bill.title, ignoreCase = true))
        } ?: items.firstOrNull { BillMatcher.isAddedByHand(it, bill) }
        if (same != null) {
            val due = UpcomingSchedule.nextDue(same)
            if (due != null && isDueThen(due) && !BillMatcher.sameAmount(same.amount, bill.amount)) {
                dao.updateRecurringTransaction(same.copy(amount = bill.amount))
                markNew(context, itemRowKey(same.id))
                result.messages += "Bill updated" to "${same.title}\nNow ${money(bill.amount)}, due ${day(due)}"
            }
            return
        }
        val key = SmsBillKeys.billKey(bill.lastFour ?: bill.title, bill.dueDate)
        if (SmsBillKeys.isTaken(context, key, items)) return // still there but edited, or not wanted
        if (history(context).any { it.title == bill.title && it.dueDate == bill.dueDate }) return // paid, then deleted
        DemoData.clearIfActive(context, dao)
        val itemId = dao.insertRecurringTransactionReturningId(
            RecurringTransaction(
                title = bill.title,
                amount = bill.amount,
                category = applyMerchantRulesToCategory(bill.title, "EXPENSE", loadMerchantCategoryRules(context)) ?: ExpenseCategory.BILLS.name,
                type = "EXPENSE",
                frequency = UpcomingSchedule.ONCE,
                startDate = bill.dueDate,
                endDate = bill.dueDate,
                autoLog = false,
                note = listOfNotNull(BillMatcher.SMS_BILL_NOTE, bill.lastFour?.let { "Card ending $it" }).joinToString(", ")
            )
        )
        SmsBillKeys.link(context, key, itemId)
        markNew(context, itemRowKey(itemId.toInt()))
        result.messages += "Added to Upcoming" to "${bill.title}\n${money(bill.amount)}, due ${day(bill.dueDate)}"
    }

    private suspend fun applyDebitNotice(context: Context, dao: FinanceDao, notice: DebitNotice, result: BillAutomationResult, now: Long) {
        if (UpcomingSchedule.daysUntil(notice.date, now) < 0) return
        val near = openItems(dao).filter { (item, due) -> item.type == "EXPENSE" && abs(UpcomingSchedule.daysUntil(due, notice.date)) <= NOTICE_DAYS }
        val (item, due) = near.singleOrNull { (item, _) -> notice.hubId != null && BillMatcher.hubIdOf(item) == notice.hubId }
            ?: near.singleOrNull { (item, _) -> notice.merchant != null && BillMatcher.samePayee(item.title, notice.merchant) }
            ?: return
        val dateMoved = due != notice.date
        if (!dateMoved && BillMatcher.sameAmount(item.amount, notice.amount)) return
        val updated = item.copy(amount = notice.amount)
        dao.updateRecurringTransaction(
            // The schedule restarts from the announced date, as when the user edits the due date.
            if (!dateMoved) updated else updated.copy(
                startDate = notice.date,
                endDate = if (item.frequency == UpcomingSchedule.ONCE) notice.date else item.endDate,
                lastExecutedDate = 0L
            )
        )
        UpcomingReminders.cancel(context, item.id)
        markNew(context, itemRowKey(item.id))
        result.messages += "Bill updated" to "${item.title}\n${money(notice.amount)} will be debited on ${day(notice.date)}"
    }

    private suspend fun removeCancelledMandate(context: Context, dao: FinanceDao, sms: IncomingSms, result: BillAutomationResult, now: Long) {
        val hubId = BillSmsParser.hubIdIn(sms.body)
        if (hubId != null) SmsBillKeys.neverAgain(context, hubId) // its registration SMS may still be in the inbox
        val items = dao.getAllRecurringTransactionsSync().filter { !it.autoLog && BillMatcher.hubIdOf(it) != null }
        val item = items.firstOrNull { hubId != null && BillMatcher.hubIdOf(it) == hubId }
        if (item != null) {
            dao.deleteRecurringTransactionById(item.id)
            UpcomingReminders.cancel(context, item.id)
            result.messages += "Removed from Upcoming" to "${item.title}\nIts e-mandate was cancelled"
        } else if (hubId == null && items.isNotEmpty() && now - sms.timestamp < BillMatcher.DAY_MS) {
            result.messages += "E-mandate cancelled" to "The SMS doesn't say which one. If its bill is in Upcoming, delete it there."
        }
    }

    // ── Card payments ─────────────────────────────────────────────────────────

    private suspend fun accountFor(dao: FinanceDao, lastFour: String, bank: String?): Account? {
        val candidates = dao.getAllAccountsOnce().filter { it.lastFour == lastFour || it.name.contains(lastFour) }
        return candidates.firstOrNull { bank != null && smsBankMatchesAccount(bank, it.name) } ?: candidates.singleOrNull()
    }

    private fun isBlocked(context: Context, account: Account): Boolean =
        isSmsTrackingBlocked(account, storedSet(context, "blocked_sms_account_ids")) ||
            matchesSmsBlocklist(account.name, storedSet(context, "sms_blocklist_patterns"))

    /** Turns a card payment and the bank debit behind it into one transfer, so it isn't counted as spending too. */
    private suspend fun mergeCardPayments(dao: FinanceDao, since: Long, now: Long, result: BillAutomationResult) {
        val cards = dao.getAllAccountsOnce().filter { it.type == "CREDIT_CARD" }.associateBy { it.name }
        if (cards.isEmpty()) return
        val nearby = dao.getTransactionsBetween(since - 3 * BillMatcher.DAY_MS, now + BillMatcher.DAY_MS).toMutableList()
        // Only when the card's own SMS names the card.
        nearby.filter { it.timestamp >= since && it.type == "INCOME" && it.smsBody?.let { body -> SmsParser.hasAccountReference(body) } == true }
            .filter { it.getAccountName() in cards && BillMatcher.isPaymentToCard(it, it.getAccountName()) }
            .forEach { income ->
                val card = income.getAccountName()
                val debit = BillMatcher.debitBehindCardPayment(income, cards.getValue(card).lastFour, nearby, cards.keys) ?: return@forEach
                dao.replaceWithTransfer(BillMatcher.asCardTransfer(debit, income), income.id)
                nearby.remove(debit)
                result.messages += "Card payment merged" to "${debit.getAccountName()} to $card\n${money(debit.amount)} is now one transfer"
            }
    }

    /** Turns a debit "for transfer to" another of the user's accounts and the credit there into one transfer, so it counts as neither. */
    private suspend fun mergeOwnTransfers(dao: FinanceDao, since: Long, now: Long, result: BillAutomationResult) {
        val nearby = dao.getTransactionsBetween(since - BillMatcher.DAY_MS, now + BillMatcher.DAY_MS).toMutableList()
        val accounts = dao.getAllAccountsOnce()
        nearby.filter { it.timestamp >= since }.forEach { debit ->
            val lastFour = BillMatcher.transferTarget(debit) ?: return@forEach
            val account = accounts.filter { it.lastFour?.endsWith(lastFour) == true && it.name != debit.getAccountName() }.singleOrNull() ?: return@forEach
            val credit = BillMatcher.creditOf(debit, account.name, nearby) ?: return@forEach
            dao.replaceWithTransfer(BillMatcher.asTransfer(debit, credit, SmsParser.getReferenceNumber(credit.smsBody)), credit.id)
            nearby.remove(credit)
            result.messages += "Transfer merged" to "${debit.getAccountName()} to ${account.name}\n${money(debit.amount)} is now one transfer"
        }
    }

    // ── Marking paid ──────────────────────────────────────────────────────────

    private suspend fun settleBills(context: Context, dao: FinanceDao, now: Long, askDays: Int, result: BillAutomationResult) {
        val ruledOut = ruledOut(context)
        // More than one round, for a repeating item with several payments since it was last marked.
        for (round in 0 until MAX_ROUNDS) {
            val open = openItems(dao)
            if (open.isEmpty()) return
            val used = history(context).mapNotNullTo(mutableSetOf()) { it.paidBy }
            val transactions = dao.getTransactionsBetween(open.minOf { it.second } - 25 * BillMatcher.DAY_MS, now + BillMatcher.DAY_MS)
                .filter { BillMatcher.txKey(it) !in used }.sortedBy { it.timestamp }
            val claims = mutableListOf<Claim>()
            val questions = mutableListOf<Claim>()
            open.forEach { (item, due) ->
                val card = BillMatcher.billedCardOf(item)?.let { accountFor(dao, it, null)?.name }
                val possible = transactions.filter { matchKey(item.title, due, BillMatcher.txKey(it)) !in ruledOut }
                val named = possible.firstOrNull { BillMatcher.settles(it, item, due, card) }
                val certain = named ?: possible.firstOrNull { BillMatcher.paidByAmount(it, item, due) == BillMatcher.Answer.PAID }
                if (certain != null) claims += Claim(item, due, certain, named != null)
                else possible.filter { BillMatcher.mightSettle(it, item, due, card) || BillMatcher.paidByAmount(it, item, due) == BillMatcher.Answer.ASK }
                    .mapTo(questions) { Claim(item, due, it, named = false) }
            }
            var marked = false
            claims.groupBy { BillMatcher.txKey(it.tx) }.values.forEach { all ->
                // A bill that the payment names comes before one that only has the same amount.
                val rivals = all.filter { it.named }.ifEmpty { all }
                val claim = rivals.minBy { it.due }
                if (rivals.size == 1) {
                    markPaid(context, dao, claim.item, claim.due, BillMatcher.txKey(claim.tx), claim.tx.timestamp, claim.tx.amount)
                    result.messages += (if (claim.item.type == "INCOME") "Marked as received" else "Marked as paid") to
                        paidText(claim.item, claim.due, claim.tx.amount)
                    marked = true
                } else {
                    ask(context, claim.item, claim.due, evidenceOf(claim.tx), now, askDays)
                }
            }
            if (!marked) {
                // Only about payments that no bill has claimed, and the latest one for each bill.
                val claimed = claims.map { BillMatcher.txKey(it.tx) }.toSet()
                questions.filter { BillMatcher.txKey(it.tx) !in claimed }.groupBy { it.item.id }.values.map { it.last() }
                    .forEach { ask(context, it.item, it.due, evidenceOf(it.tx), now, askDays) }
                return
            }
        }
    }

    private fun paidText(item: RecurringTransaction, due: Long, paid: Double): String {
        val billed = if (BillMatcher.sameAmount(paid, item.amount)) "" else " of ${money(item.amount)}"
        return "${item.title}\n${money(paid)}$billed, due ${day(due)}"
    }

    private fun evidenceOf(tx: TransactionEntry) = Evidence(BillMatcher.txKey(tx), tx.amount, tx.timestamp)

    /** Marks the bills that a biller's own SMS says are paid: a card bill by bank and amount, any other by name and amount. */
    private suspend fun settleConfirmedBills(
        context: Context,
        dao: FinanceDao,
        confirmations: List<Pair<PaymentConfirmation, IncomingSms>>,
        now: Long,
        askDays: Int,
        result: BillAutomationResult
    ) {
        val ruledOut = ruledOut(context)
        // Exact amounts first, so that a payment of nearly the same amount can't take their bill.
        for (exactOnly in listOf(true, false)) for ((payment, sms) in confirmations) {
            // By day, because the same SMS has a slightly different time when it arrives and in the inbox.
            val key = "sms|${sms.body.hashCode()}|${UpcomingSchedule.startOfDay(sms.timestamp)}"
            if (history(context).any { it.paidBy == key }) continue
            val answers = openItems(dao).filter { (item, due) -> matchKey(item.title, due, key) !in ruledOut }
                .groupBy { (item, due) -> BillMatcher.confirms(payment, sms.timestamp, item, due) }
            val exact = answers[BillMatcher.Answer.PAID].orEmpty()
            if (exactOnly && exact.size != 1) continue
            val paid = exact.ifEmpty { answers[BillMatcher.Answer.NEAR].orEmpty() }
            val (item, due) = paid.ifEmpty { answers[BillMatcher.Answer.ASK].orEmpty() }.minByOrNull { it.second } ?: continue
            if (paid.size == 1) {
                val amount = if (exact.isEmpty()) BillMatcher.nearAmount(payment, item) ?: item.amount else item.amount
                markPaid(context, dao, item, due, key, sms.timestamp, amount)
                result.messages += "Marked as paid" to paidText(item, due, amount)
            } else {
                ask(context, item, due, Evidence(key, payment.amounts.first(), sms.timestamp), now, askDays)
            }
        }
    }

    private fun history(context: Context) = UpcomingSchedule.parseHistory(prefs(context).getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]"))

    private suspend fun markPaid(
        context: Context,
        dao: FinanceDao,
        item: RecurringTransaction,
        due: Long,
        txKey: String,
        paidAt: Long,
        amount: Double = item.amount
    ) {
        dao.updateRecurringTransaction(item.copy(lastExecutedDate = due))
        UpcomingReminders.cancel(context, item.id)
        NotificationManagerCompat.from(context).cancel(ASK_ID_BASE + item.id) // the biller's SMS can answer the question
        val history = history(context)
        var entryId = System.currentTimeMillis()
        while (history.any { it.id == entryId }) entryId++
        val entry = UpcomingDoneEntry(
            id = entryId, itemId = item.id, title = item.title, amount = amount, type = item.type, category = item.category,
            frequency = item.frequency, dueDate = due, doneAt = paidAt, paidBy = txKey,
            note = item.note, billedAmount = item.amount
        )
        val updated = (history + entry).sortedByDescending { it.doneAt }.take(UpcomingSchedule.HISTORY_LIMIT)
        prefs(context).edit().putString(UpcomingSchedule.HISTORY_PREF_KEY, UpcomingSchedule.historyToJson(updated)).apply()
        markNew(context, doneRowKey(entryId))
    }

    /** Asks once, with a notification, whether [payment] settles [item]. */
    private fun ask(context: Context, item: RecurringTransaction, due: Long, payment: Evidence, now: Long, maxAgeDays: Int) {
        val key = matchKey(item.title, due, payment.key)
        if (now - payment.timestamp > maxAgeDays * BillMatcher.DAY_MS || key in storedSet(context, ASKED)) return
        try {
            UpcomingReminders.ensureChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            fun action(name: String, code: Int) = PendingIntent.getBroadcast(
                context, item.id * 2 + code,
                Intent(context, BillActionReceiver::class.java).setAction(name)
                    .putExtra(EXTRA_ITEM, item.id).putExtra(EXTRA_DUE, due).putExtra(EXTRA_TX, payment.key).putExtra(EXTRA_TX_TIME, payment.timestamp)
                    .putExtra(EXTRA_TX_AMOUNT, payment.amount),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val text = "A payment of ${money(payment.amount)} was made on ${day(payment.timestamp)}. " +
                "Does it settle ${item.title}, ${money(item.amount)}, due ${day(due)}?"
            val notification = NotificationCompat.Builder(context, UpcomingReminders.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Is this bill paid?")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(UpcomingReminders.openUpcomingIntent(context))
                .addAction(0, "Mark paid", action(ACTION_PAID, 0))
                .addAction(0, "Not this", action(ACTION_NOT_THIS, 1))
                .build()
            NotificationManagerCompat.from(context).notify(ASK_ID_BASE + item.id, notification)
            addToSet(context, ASKED, key)
        } catch (e: Exception) {
            Log.w("BillAutomation", "Couldn't ask about a bill: ${e.message}", e)
        }
    }

    /** The answer to [ask]. */
    suspend fun answer(context: Context, intent: Intent) = lock.withLock {
        val itemId = intent.getIntExtra(EXTRA_ITEM, -1)
        val due = intent.getLongExtra(EXTRA_DUE, 0L)
        val txKey = intent.getStringExtra(EXTRA_TX) ?: return@withLock
        NotificationManagerCompat.from(context).cancel(ASK_ID_BASE + itemId)
        val dao = FinanceDatabase.getDatabase(context).financeDao()
        // Nothing to do if it was marked, edited or deleted in the meantime.
        val item = dao.getAllRecurringTransactionsSync().firstOrNull { it.id == itemId && UpcomingSchedule.nextDue(it) == due } ?: return@withLock
        if (intent.action == ACTION_PAID) {
            val paidAt = intent.getLongExtra(EXTRA_TX_TIME, System.currentTimeMillis())
            markPaid(context, dao, item, due, txKey, paidAt, intent.getDoubleExtra(EXTRA_TX_AMOUNT, item.amount))
        } else {
            addToSet(context, NOT_THIS, matchKey(item.title, due, txKey))
        }
    }
}

/** Handles "Mark paid" and "Not this" on the "Is this bill paid?" notification. */
class BillActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BillAutomation.answer(appContext, intent)
                com.example.widget.Widgets.update(appContext)
            } catch (e: Exception) {
                Log.w("BillAutomation", "Bill answer failed: ${e.message}", e)
            } finally {
                pending.finish()
            }
        }
    }
}
