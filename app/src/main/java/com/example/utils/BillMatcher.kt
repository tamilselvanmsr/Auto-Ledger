package com.example.utils

import com.example.data.RecurringTransaction
import com.example.data.TransactionEntry
import kotlin.math.abs

/** Decides which recorded payment settles which Upcoming item. No storage and no Android, only the rules. */
object BillMatcher {
    const val DAY_MS = 24 * 60 * 60 * 1000L
    const val SMS_BILL_NOTE = "From SMS"

    /** A card bill comes out about 20 days before it's due. An earlier payment belongs to the bill before it. */
    private const val CARD_DAYS_BEFORE = 21
    private const val DAYS_AFTER_DUE = 10
    private const val PAYEE_DAYS = 5
    private const val WEEKLY_DAYS = 3
    private const val NAMED_DAYS_BEFORE = 15

    /** Due dates this close together are the same bill: each app that sends it may count a little differently. */
    const val SAME_BILL_DAYS = 3

    /** How far a named bill's payment may be from the billed amount: a discount, cashback or a late fee. */
    private const val NEAR_AMOUNT = 0.20
    private const val CARD_PAYMENT_TITLE = "Credit Card Payment"

    /** Words in a bill's name that don't say whose bill it is. */
    private val GENERIC_WORDS = setOf("bill", "bills", "payment", "pay", "monthly", "card", "credit", "due", "the", "for", "and", "ltd", "limited", "pvt")

    private val CARD_NOTE_REGEX = Regex("\\bCard ending ([0-9]{4})\\b")
    private val HUB_NOTE_REGEX = Regex("\\bSI Hub ID ([A-Za-z0-9]+)")
    private val CARD_BILL_PAYEE_REGEX = Regex("\\bcred\\b|\\bcred\\s*club|\\bbbps\\b|\\bbilldesk\\b|\\bcredit\\s*card\\b", RegexOption.IGNORE_CASE)

    fun hubIdOf(item: RecurringTransaction): String? = HUB_NOTE_REGEX.find(item.note.orEmpty())?.groupValues?.get(1)

    /** The card a bill from SMS is for. A mandate also names a card, but only as the one it's charged to. */
    fun billedCardOf(item: RecurringTransaction): String? =
        if (item.note?.startsWith(SMS_BILL_NOTE) == true) CARD_NOTE_REGEX.find(item.note)?.groupValues?.get(1) else null

    /** Payment apps, gateways and bare transfers: a payment to one of them doesn't say whose bill it was. */
    private val PAYMENT_APP_REGEX = Regex(
        "\\b(?:paytm|phone\\s?pe|g\\s?pay|google\\s?pay|amazon\\s?pay|bhim|cred|bbps|bill\\s?desk|razorpay|payu|cashfree|cc\\s?avenue|juspay|mobikwik|" +
            "freecharge|tata\\s?neu|merchant store|upi|imps|neft)\\b", RegexOption.IGNORE_CASE
    )
    private val CARD_TITLE_REGEX = Regex("\\b(?:cards?|cc)\\b", RegexOption.IGNORE_CASE)
    private val OTHER_CARD_REGEX = Regex("\\b(?:gift|debit|sim|metro|travel)\\b", RegexOption.IGNORE_CASE)

    /** A credit card's bill: one from SMS, or one added by hand with a name such as "HDFC card" or "SBI CC". */
    fun isCardBill(item: RecurringTransaction): Boolean = item.type == "EXPENSE" &&
        (billedCardOf(item) != null || (CARD_TITLE_REGEX.containsMatchIn(item.title) && !OTHER_CARD_REGEX.containsMatchIn(item.title)))

    /** Whether [item] was added from a bill or e-mandate SMS. */
    fun isFromSms(item: RecurringTransaction): Boolean = isSmsBill(item) || hubIdOf(item) != null

    fun txKey(tx: TransactionEntry): String = "${tx.amount}|${tx.timestamp}"

    fun sameAmount(a: Double, b: Double) = abs(a - b) < 0.01

    fun isWithinCardWindow(timestamp: Long, due: Long): Boolean =
        UpcomingSchedule.daysUntil(due, timestamp) in -DAYS_AFTER_DUE..CARD_DAYS_BEFORE

    /** Whether two payee names are the same business: "Anthropic" and "Anthropicclaudesub". */
    fun samePayee(a: String, b: String): Boolean {
        val x = a.lowercase().filter { it.isLetterOrDigit() }
        val y = b.lowercase().filter { it.isLetterOrDigit() }
        return minOf(x.length, y.length) >= 4 && (x.contains(y) || y.contains(x))
    }

    /** A payment to the credit card [cardAccount], recorded as such or already merged into a transfer. */
    fun isPaymentToCard(tx: TransactionEntry, cardAccount: String): Boolean = when (tx.type) {
        "INCOME" -> tx.title == CARD_PAYMENT_TITLE && tx.getAccountName() == cardAccount
        "TRANSFER" -> tx.note?.contains("[To: $cardAccount]") == true
        else -> false
    }

    /** True when [tx] certainly settles [item]'s occurrence due on [due]. */
    fun settles(tx: TransactionEntry, item: RecurringTransaction, due: Long, cardAccount: String?): Boolean {
        val days = UpcomingSchedule.daysUntil(due, tx.timestamp) // positive = paid before the due date
        val weekly = item.frequency == "WEEKLY"
        val hubId = hubIdOf(item)
        if (hubId != null && tx.type == "EXPENSE" && tx.smsBody?.contains(hubId) == true) {
            return if (weekly) abs(days) <= WEEKLY_DAYS else days in -DAYS_AFTER_DUE..PAYEE_DAYS
        }
        if (!sameAmount(tx.amount, item.amount)) return false
        if (billedCardOf(item) != null) return cardAccount != null && isPaymentToCard(tx, cardAccount) && isWithinCardWindow(tx.timestamp, due)
        return tx.type == item.type && samePayee(tx.title, item.title) && when {
            weekly -> abs(days) <= WEEKLY_DAYS
            isSmsBill(item) -> days in -DAYS_AFTER_DUE..CARD_DAYS_BEFORE
            else -> abs(days) <= PAYEE_DAYS
        }
    }

    /**
     * Whether [tx] paid [item]'s occurrence due on [due], going by the amount alone. A bill paid by UPI or in an app often
     * names only "ecom@axisb". The exact amount with paise settles it; a round amount, or another name, has to be asked about.
     */
    fun paidByAmount(tx: TransactionEntry, item: RecurringTransaction, due: Long): Answer {
        if (tx.type != "EXPENSE" || item.type != "EXPENSE" || !sameAmount(tx.amount, item.amount)) return Answer.NO
        if (billedCardOf(item) != null || hubIdOf(item) != null || !isInPeriod(item, due, tx.timestamp)) return Answer.NO
        val nobodyElse = '@' in tx.title || PAYMENT_APP_REGEX.containsMatchIn(tx.title) || billerWords(tx.title).any { it in billerWords(item.title) }
        val hasPaise = !sameAmount(tx.amount, Math.rint(tx.amount))
        return if (nobodyElse && hasPaise) Answer.PAID else if (nobodyElse || hasPaise) Answer.ASK else Answer.NO
    }

    /** Whether a payment at [timestamp] is in time for [item]'s occurrence due on [due], and not for the one before or after. */
    private fun isInPeriod(item: RecurringTransaction, due: Long, timestamp: Long): Boolean {
        val days = UpcomingSchedule.daysUntil(due, timestamp)
        return when {
            item.frequency == "WEEKLY" -> abs(days) <= WEEKLY_DAYS
            isSmsBill(item) -> days in -DAYS_AFTER_DUE..CARD_DAYS_BEFORE
            else -> days in -DAYS_AFTER_DUE..NAMED_DAYS_BEFORE
        }
    }

    /** Whether [bill], just read from its SMS, is [item], which the user added by hand. A repeating one may have it paid already. */
    fun isAddedByHand(item: RecurringTransaction, bill: BillSms): Boolean {
        if (bill.isCard || item.autoLog || item.type != "EXPENSE" || isFromSms(item)) return false
        val own = billerWords(item.title)
        val billed = billerWords(bill.title)
        if (own.isEmpty() || billed.isEmpty()) return false
        // "Airtel" may be another bill than "Airtel Broadband", unless the amount is the same too.
        if (own != billed && !(sameAmount(item.amount, bill.amount) && (own.containsAll(billed) || billed.containsAll(own)))) return false
        return listOfNotNull(UpcomingSchedule.nextDue(item), item.lastExecutedDate.takeIf { it > 0L })
            .any { abs(UpcomingSchedule.daysUntil(it, bill.dueDate)) <= SAME_BILL_DAYS }
    }

    private fun isSmsBill(item: RecurringTransaction) = item.note?.startsWith(SMS_BILL_NOTE) == true

    /** NEAR = paid too, but not exactly the billed amount. */
    enum class Answer { PAID, NEAR, ASK, NO }

    /** Whether the biller's confirmation [payment], received at [timestamp], settles [item]'s occurrence due on [due]. */
    fun confirms(payment: PaymentConfirmation, timestamp: Long, item: RecurringTransaction, due: Long): Answer {
        if (item.type != "EXPENSE") return Answer.NO
        val sameAmount = payment.amounts.any { sameAmount(it, item.amount) }
        val card = billedCardOf(item)
        if (payment.isCardPayment) {
            if (card == null || !isWithinCardWindow(timestamp, due)) return Answer.NO
            if (payment.lastFour != null && payment.lastFour != card) return Answer.NO
            if (payment.bank != null && !smsBankMatchesAccount(payment.bank, item.title)) return Answer.NO
            return if (sameAmount) Answer.PAID else Answer.ASK
        }
        if (card != null) return Answer.NO
        if (!isInPeriod(item, due, timestamp)) return Answer.NO
        // "BESCOM bill" and "Airtel Black" have to be named in the SMS, as whole words.
        val name = billerWords(item.title)
        val named = name.count { it in words(payment.text) }
        return when {
            named == 0 -> Answer.NO
            named == name.size -> when {
                sameAmount -> Answer.PAID
                nearAmount(payment, item) != null -> Answer.NEAR
                else -> Answer.ASK
            }
            else -> if (sameAmount) Answer.ASK else Answer.NO
        }
    }

    /** The confirmed amount closest to [item]'s, if it's close enough to be the same bill. */
    fun nearAmount(payment: PaymentConfirmation, item: RecurringTransaction): Double? =
        payment.amounts.minByOrNull { abs(it - item.amount) }?.takeIf { abs(it - item.amount) <= item.amount * NEAR_AMOUNT }

    /** The words of a bill's or payee's name that say who it is. */
    private fun billerWords(title: String): Set<String> = words(title).filterTo(mutableSetOf()) { it.length >= 3 && it !in GENERIC_WORDS }

    private fun words(text: String): Set<String> = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filterTo(mutableSetOf()) { it.isNotEmpty() }

    /** True when [tx] paid the right card in the right period but not the billed amount, e.g. the minimum due. */
    fun mightSettle(tx: TransactionEntry, item: RecurringTransaction, due: Long, cardAccount: String?): Boolean =
        billedCardOf(item) != null && cardAccount != null && isPaymentToCard(tx, cardAccount) && isWithinCardWindow(tx.timestamp, due) &&
            !sameAmount(tx.amount, item.amount)

    /** The one bank debit behind the card payment [income], or null when there's none or more than one could be it. */
    fun debitBehindCardPayment(income: TransactionEntry, lastFour: String?, others: List<TransactionEntry>, creditCards: Set<String>): TransactionEntry? =
        others.filter { tx ->
            tx.type == "EXPENSE" && sameAmount(tx.amount, income.amount) && abs(tx.timestamp - income.timestamp) <= 3 * DAY_MS &&
                tx.getAccountName() !in creditCards && run {
                    val text = "${tx.title} ${tx.smsBody.orEmpty()}"
                    CARD_BILL_PAYEE_REGEX.containsMatchIn(text) || (lastFour != null && Regex("(?<![0-9])$lastFour(?![0-9])").containsMatchIn(text))
                }
        }.singleOrNull()

    /** [debit] turned into a transfer to [income]'s card. The tag keeps the card's SMS from being imported again by a rescan. */
    fun asCardTransfer(debit: TransactionEntry, income: TransactionEntry): TransactionEntry = asTransfer(debit, income, "$CARD_PAYMENT_REF${income.timestamp}")

    /** [debit] turned into a transfer to [income]'s account. */
    fun asTransfer(debit: TransactionEntry, income: TransactionEntry, incomeReference: String?): TransactionEntry {
        val note = if (debit.note?.contains("[Acc: ") == true) debit.note else "${debit.note.orEmpty()}[Acc: ${debit.getAccountName()}]"
        return debit.copy(
            type = "TRANSFER",
            category = "TRANSFER",
            note = "$note[To: ${income.getAccountName()}][T:A]" + incomeReference?.let { "[IncRef: $it]" }.orEmpty()
        )
    }

    private val TO_ACCOUNT_REGEX =
        Regex("\\btransfer(?:red)?\\s+to\\s+[^.;]{0,40}?\\b(?:a/c|ac|acct|account)\\s*(?:no\\.?\\s*)?[x*]*([0-9]{3,4})\\b", RegexOption.IGNORE_CASE)

    /** The last digits of the account that the debit [tx] went to, from "debited … for transfer to My HDF Ac x1234". */
    fun transferTarget(tx: TransactionEntry): String? = if (tx.type == "EXPENSE") TO_ACCOUNT_REGEX.find(tx.smsBody.orEmpty())?.groupValues?.get(1) else null

    /** The one credit in [account] that [debit] arrived as, or null when there's none or more than one could be it. */
    fun creditOf(debit: TransactionEntry, account: String, others: List<TransactionEntry>): TransactionEntry? = others.filter { tx ->
        tx.type == "INCOME" && sameAmount(tx.amount, debit.amount) && tx.getAccountName() == account && abs(tx.timestamp - debit.timestamp) < TRANSFER_WINDOW_MS
    }.singleOrNull()

    /** The import takes a credit this close to its transfer for the same one (see isDuplicateImportedTransaction). */
    private const val TRANSFER_WINDOW_MS = 4 * 60 * 60 * 1000L

    const val CARD_PAYMENT_REF = "CCP"
}
