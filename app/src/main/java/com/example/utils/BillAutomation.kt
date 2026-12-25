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

/** What [BillAutomation.process] did: messages for the notification centre, and the card payments it recorded. */
class BillAutomationResult {
    val messages = mutableListOf<Pair<String, String>>()
    val imported = mutableListOf<TransactionEntry>()
}

/**
 * Keeps Upcoming up to date from SMS: adds bills and e-mandates, follows announced debits and
 * cancellations, and marks an item paid once its payment is recorded. Runs after the transaction
 * import, for one live SMS or a whole inbox scan, and gives the same result when run again.
 */
object BillAutomation {
    private const val PREFS = "finance_settings"
    private const val BILL_KEYS = "imported_bill_keys"
    private const val REJECTED = "rejected_bill_matches"
    private const val ASKED = "asked_bill_matches"
    private const val ASK_ID_BASE = 7_200_000
    private const val ASK_MAX_AGE_DAYS = 10
    private const val SAME_BILL_DAYS = 3
    private const val NOTICE_DAYS = 7
    private const val MAX_ROUNDS = 12

    const val ACTION_PAID = "com.example.action.BILL_PAID"
    const val ACTION_NOT_THIS = "com.example.action.BILL_NOT_THIS"
    const val EXTRA_ITEM = "item"
    const val EXTRA_DUE = "due"
    const val EXTRA_TX = "tx"
    const val EXTRA_TX_TIME = "txTime"

    private val lock = Mutex()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun storedSet(context: Context, key: String): Set<String> = prefs(context).getStringSet(key, emptySet())?.toSet() ?: emptySet()
    private fun addToSet(context: Context, key: String, value: String) = prefs(context).edit().putStringSet(key, storedSet(context, key) + value).apply()

    /** Forgets what was already added or answered, for a clean restore. */
    fun reset(context: Context) =
        prefs(context).edit().remove(BILL_KEYS).remove(REJECTED).remove(ASKED).remove(MandateImport.IMPORTED_PREF_KEY).apply()

    private fun matchKey(title: String, due: Long, txKey: String) = "$title|$due|$txKey"

    /** Remembers that the payment [txKey] isn't for this bill, so it isn't matched again. */
    fun reject(context: Context, title: String, due: Long, txKey: String) = addToSet(context, REJECTED, matchKey(title, due, txKey))

    private fun money(amount: Double) = "₹" + String.format(Locale.US, "%,.2f", amount)
    private fun day(millis: Long) = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))

    /** [since]: card payments from then on may be merged with the bank debit behind them. */
    suspend fun process(
        context: Context,
        dao: FinanceDao,
        messages: List<IncomingSms>,
        since: Long,
        now: Long = System.currentTimeMillis()
    ): BillAutomationResult = lock.withLock {
        val result = BillAutomationResult()
        val patterns = storedSet(context, "sms_blocklist_patterns")
        val seenBills = mutableListOf<BillSms>()
        val skipped = mutableListOf<SkippedSmsEntry>()

        // Oldest first: a bill before its payment, and a mandate before its cancellation.
        for (sms in messages.filter { !it.parsed }.sortedBy { it.timestamp }) {
            if (matchesSmsBlocklist(sms.sender, patterns)) continue
            val mentionsMandate = sms.body.contains("mandate", ignoreCase = true)
            if (mentionsMandate && MandateImport.parse(sms.body, sms.sender, sms.timestamp) != null) {
                MandateImport.importIfMandate(context, dao, sms.body, sms.sender, sms.timestamp)?.let {
                    result.messages += "Added to Upcoming" to "${it.title}: ${money(it.amount)}, from its e-mandate SMS."
                }
                continue
            }
            if (mentionsMandate && BillSmsParser.isMandateCancellation(sms.body, sms.sender)) {
                removeCancelledMandate(context, dao, sms, result, now)
                continue
            }
            val bill = BillSmsParser.parseBill(sms.body, sms.sender)
            if (bill != null) {
                seenBills += bill
                addBill(context, dao, bill, result, now)
                continue
            }
            val notice = BillSmsParser.parseDebitNotice(sms.body, sms.sender)
            if (notice != null) {
                applyDebitNotice(context, dao, notice, result, now)
                continue
            }
            val payment = BillSmsParser.parseCardPaymentWithoutNumber(sms.body, sms.sender)
            if (payment != null) {
                importCardPayment(context, dao, sms, payment, seenBills, result, skipped)
                continue
            }
            val reason = SkippedSms.reasonFor(sms.body, sms.sender) ?: continue
            if (dao.countTransactionsWithSmsBody(sms.body) == 0) skipped += SkippedSmsEntry(sms.sender, sms.body, sms.timestamp, reason)
        }
        SkippedSms.add(context, skipped)

        mergeCardPayments(dao, since, now, result)
        settleBills(context, dao, now, result)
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
        val same = dao.getAllRecurringTransactionsSync().firstOrNull { item ->
            item.note?.startsWith(BillMatcher.SMS_BILL_NOTE) == true && abs(UpcomingSchedule.daysUntil(item.startDate, bill.dueDate)) <= SAME_BILL_DAYS &&
                (if (bill.lastFour != null) BillMatcher.billedCardOf(item) == bill.lastFour else item.title.equals(bill.title, ignoreCase = true))
        }
        if (same != null) {
            if (UpcomingSchedule.nextDue(same) != null && !BillMatcher.sameAmount(same.amount, bill.amount)) {
                dao.updateRecurringTransaction(same.copy(amount = bill.amount))
                result.messages += "Bill updated" to "${same.title}: now ${money(bill.amount)}, due ${day(same.startDate)}."
            }
            return
        }
        val key = "${bill.lastFour ?: bill.title}|${bill.dueDate}"
        if (key in storedSet(context, BILL_KEYS)) return // added before, then deleted by the user
        DemoData.clearIfActive(context, dao)
        dao.insertRecurringTransaction(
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
        addToSet(context, BILL_KEYS, key)
        result.messages += "Added to Upcoming" to "${bill.title}: ${money(bill.amount)}, due ${day(bill.dueDate)}."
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
        result.messages += "Bill updated" to "${item.title}: ${money(notice.amount)} will be debited on ${day(notice.date)}."
    }

    private suspend fun removeCancelledMandate(context: Context, dao: FinanceDao, sms: IncomingSms, result: BillAutomationResult, now: Long) {
        val hubId = BillSmsParser.hubIdIn(sms.body)
        val items = dao.getAllRecurringTransactionsSync().filter { !it.autoLog && BillMatcher.hubIdOf(it) != null }
        val item = items.firstOrNull { hubId != null && BillMatcher.hubIdOf(it) == hubId }
        if (item != null) {
            dao.deleteRecurringTransactionById(item.id)
            UpcomingReminders.cancel(context, item.id)
            result.messages += "Removed from Upcoming" to "${item.title}: its e-mandate was cancelled."
        } else if (hubId == null && items.isNotEmpty() && now - sms.timestamp < BillMatcher.DAY_MS) {
            result.messages += "E-mandate cancelled" to "The SMS doesn't say which one. If its bill is in Upcoming, delete it there."
        }
    }

    // ── Card payments ─────────────────────────────────────────────────────────

    private suspend fun importCardPayment(
        context: Context,
        dao: FinanceDao,
        sms: IncomingSms,
        payment: CardPaymentSms,
        seenBills: List<BillSms>,
        result: BillAutomationResult,
        skipped: MutableList<SkippedSmsEntry>
    ) {
        if (dao.countTransactionsWithSmsBody(sms.body) > 0) return
        // The bill names the card: the same bank and amount, and paid in that bill's period.
        val fromScan = seenBills.filter { bill ->
            bill.isCard && (payment.bank == null || bill.bank == payment.bank) && BillMatcher.sameAmount(bill.amount, payment.amount) &&
                BillMatcher.isWithinCardWindow(sms.timestamp, bill.dueDate)
        }.mapNotNull { it.lastFour }
        val fromUpcoming = dao.getAllRecurringTransactionsSync().filter { item ->
            BillMatcher.sameAmount(item.amount, payment.amount) && BillMatcher.isWithinCardWindow(sms.timestamp, item.startDate) &&
                (payment.bank == null || smsBankMatchesAccount(payment.bank, item.title))
        }.mapNotNull { BillMatcher.billedCardOf(it) }
        val billed = (fromScan + fromUpcoming).distinct()

        val account = when {
            billed.size == 1 -> accountFor(dao, billed[0], payment.bank) ?: newCard(context, dao, billed[0], payment.bank)
            billed.isEmpty() && payment.bank != null ->
                dao.getAllAccountsOnce().singleOrNull { it.type == "CREDIT_CARD" && smsBankMatchesAccount(payment.bank, it.name) }
            else -> null
        }
        if (account == null) {
            skipped += SkippedSmsEntry(sms.sender, sms.body, sms.timestamp, "Couldn't tell which card was paid")
            return
        }
        if (isBlocked(context, account)) return
        val alreadyRecorded = dao.getTransactionsBetween(sms.timestamp - 3 * BillMatcher.DAY_MS, sms.timestamp + 3 * BillMatcher.DAY_MS)
            .any { BillMatcher.sameAmount(it.amount, payment.amount) && BillMatcher.isPaymentToCard(it, account.name) }
        if (alreadyRecorded) return

        val tx = TransactionEntry(
            title = "Credit Card Payment",
            amount = payment.amount,
            category = applyMerchantRulesToCategory("Credit Card Payment", "INCOME", loadMerchantCategoryRules(context)) ?: ExpenseCategory.INCOME_OTHERS.name,
            type = "INCOME",
            smsSender = sms.sender,
            smsBody = sms.body,
            timestamp = sms.timestamp,
            note = "[Acc: ${account.name}]"
        )
        dao.insertTransaction(tx)
        // Like any card payment, it frees up its own amount. The limit quoted in the SMS isn't used.
        val latestSync = dao.getLatestBalanceSyncTimestamp(account.name)
        if (account.creditLimit > 0 && (latestSync == null || sms.timestamp > latestSync)) {
            dao.updateAccountAvailableLimit(account.id, account.availableLimit + payment.amount)
        }
        result.imported += tx
        result.messages += "Card payment recorded" to "${account.name}: ${money(payment.amount)}."
    }

    private suspend fun accountFor(dao: FinanceDao, lastFour: String, bank: String?): Account? {
        val candidates = dao.getAllAccountsOnce().filter { it.lastFour == lastFour || it.name.contains(lastFour) }
        return candidates.firstOrNull { bank != null && smsBankMatchesAccount(bank, it.name) } ?: candidates.singleOrNull()
    }

    private suspend fun newCard(context: Context, dao: FinanceDao, lastFour: String, bank: String?): Account? {
        if (bank == null) return null
        val (type, name) = accountTypeAndLabelFor(SmsCardKind.CREDIT, smsDisplayBankName(bank), lastFour)
        val account = Account(name = name, balance = 0.0, type = type, lastFour = lastFour)
        if (isBlocked(context, account)) return null
        dao.insertAccount(account)
        return account
    }

    private fun isBlocked(context: Context, account: Account): Boolean =
        isSmsTrackingBlocked(account, storedSet(context, "blocked_sms_account_ids")) ||
            matchesSmsBlocklist(account.name, storedSet(context, "sms_blocklist_patterns"))

    /** Turns a card payment and the bank debit behind it into one transfer, so it isn't counted as spending too. */
    private suspend fun mergeCardPayments(dao: FinanceDao, since: Long, now: Long, result: BillAutomationResult) {
        val cards = dao.getAllAccountsOnce().filter { it.type == "CREDIT_CARD" }.associateBy { it.name }
        if (cards.isEmpty()) return
        val nearby = dao.getTransactionsBetween(since - 3 * BillMatcher.DAY_MS, now + BillMatcher.DAY_MS).toMutableList()
        nearby.filter { it.timestamp >= since && it.type == "INCOME" && it.getAccountName() in cards && BillMatcher.isPaymentToCard(it, it.getAccountName()) }
            .forEach { income ->
                val card = income.getAccountName()
                val debit = BillMatcher.debitBehindCardPayment(income, cards.getValue(card).lastFour, nearby, cards.keys) ?: return@forEach
                dao.replaceWithTransfer(BillMatcher.asCardTransfer(debit, income), income.id)
                nearby.remove(debit)
                result.messages += "Card payment merged" to "${money(debit.amount)} from ${debit.getAccountName()} to $card is now one transfer."
            }
    }

    // ── Marking paid ──────────────────────────────────────────────────────────

    private suspend fun settleBills(context: Context, dao: FinanceDao, now: Long, result: BillAutomationResult) {
        val rejected = storedSet(context, REJECTED)
        // More than one round, for a repeating item with several payments since it was last marked.
        for (round in 0 until MAX_ROUNDS) {
            val open = openItems(dao)
            if (open.isEmpty()) return
            val used = history(context).mapNotNullTo(mutableSetOf()) { it.paidBy }
            val transactions = dao.getTransactionsBetween(open.minOf { it.second } - 25 * BillMatcher.DAY_MS, now + BillMatcher.DAY_MS)
                .filter { BillMatcher.txKey(it) !in used }.sortedBy { it.timestamp }
            val claims = open.mapNotNull { (item, due) ->
                val card = BillMatcher.billedCardOf(item)?.let { accountFor(dao, it, null)?.name }
                fun allowed(tx: TransactionEntry) = matchKey(item.title, due, BillMatcher.txKey(tx)) !in rejected
                val certain = transactions.firstOrNull { BillMatcher.settles(it, item, due, card) && allowed(it) }
                if (certain == null) {
                    transactions.lastOrNull { BillMatcher.mightSettle(it, item, due, card) && allowed(it) }?.let { ask(context, item, due, it, now) }
                }
                certain?.let { Triple(item, due, it) }
            }
            if (claims.isEmpty()) return
            var marked = false
            claims.groupBy { BillMatcher.txKey(it.third) }.values.forEach { rivals ->
                val (item, due, tx) = rivals.minBy { it.second }
                if (rivals.size == 1) {
                    markPaid(context, dao, item, due, BillMatcher.txKey(tx), tx.timestamp)
                    result.messages += (if (item.type == "INCOME") "Marked as received" else "Marked as paid") to
                        "${item.title}: ${money(tx.amount)}, due ${day(due)}. You can undo it under Completed in Upcoming."
                    marked = true
                } else {
                    ask(context, item, due, tx, now)
                }
            }
            if (!marked) return
        }
    }

    private fun history(context: Context) = UpcomingSchedule.parseHistory(prefs(context).getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]"))

    private suspend fun markPaid(context: Context, dao: FinanceDao, item: RecurringTransaction, due: Long, txKey: String, paidAt: Long) {
        dao.updateRecurringTransaction(item.copy(lastExecutedDate = due))
        UpcomingReminders.cancel(context, item.id)
        val history = history(context)
        var entryId = System.currentTimeMillis()
        while (history.any { it.id == entryId }) entryId++
        val entry = UpcomingDoneEntry(
            id = entryId, itemId = item.id, title = item.title, amount = item.amount, type = item.type, category = item.category,
            frequency = item.frequency, dueDate = due, doneAt = paidAt, paidBy = txKey
        )
        val updated = (history + entry).sortedByDescending { it.doneAt }.take(UpcomingSchedule.HISTORY_LIMIT)
        prefs(context).edit().putString(UpcomingSchedule.HISTORY_PREF_KEY, UpcomingSchedule.historyToJson(updated)).apply()
    }

    /** Asks once, with a notification, whether the payment [tx] settles [item]. */
    private fun ask(context: Context, item: RecurringTransaction, due: Long, tx: TransactionEntry, now: Long) {
        val txKey = BillMatcher.txKey(tx)
        val key = matchKey(item.title, due, txKey)
        if (now - tx.timestamp > ASK_MAX_AGE_DAYS * BillMatcher.DAY_MS || key in storedSet(context, ASKED)) return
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
                    .putExtra(EXTRA_ITEM, item.id).putExtra(EXTRA_DUE, due).putExtra(EXTRA_TX, txKey).putExtra(EXTRA_TX_TIME, tx.timestamp),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val text = "A payment of ${money(tx.amount)} was recorded on ${day(tx.timestamp)}. " +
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
            markPaid(context, dao, item, due, txKey, intent.getLongExtra(EXTRA_TX_TIME, System.currentTimeMillis()))
        } else {
            reject(context, item.title, due, txKey)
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
            } catch (e: Exception) {
                Log.w("BillAutomation", "Bill answer failed: ${e.message}", e)
            } finally {
                pending.finish()
            }
        }
    }
}
