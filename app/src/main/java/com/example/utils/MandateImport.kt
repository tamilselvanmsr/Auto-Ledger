package com.example.utils

import android.content.Context
import com.example.data.Account
import com.example.data.ExpenseCategory
import com.example.data.FinanceDao
import com.example.data.RecurringTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

/** A recurring payment the user has just authorised, as read from the bank's e-mandate registration SMS. */
data class MandateRegistration(
    val merchant: String,
    val description: String?,
    val amount: Double,
    val frequency: String, // WEEKLY, MONTHLY or YEARLY
    val startDate: Long,
    val endDate: Long,
    val hubId: String?,
    val lastFour: String?,
    /** The SMS says the first payment is being taken now, so it isn't upcoming any more. */
    val firstPaymentTaken: Boolean
)

/**
 * Turns e-mandate registration SMS ("your payment e-Mandate … has been registered … Merchant: X,
 * Frequency: monthly, Start date: …") into Upcoming bills. No money has moved in such an SMS, so
 * SmsParser ignores it; each later debit arrives as its own SMS and is imported as a transaction.
 */
object MandateImport {
    private const val PREFS = "finance_settings"

    private const val AMOUNT = "(?:rs\\.?|inr|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    private const val DATE = "([0-9]{1,2})[/-]([0-9]{1,2})[/-]([0-9]{4}|[0-9]{2})\\b"

    private fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

    private val REGISTERED_REGEX = regex("mandate\\b.*\\b(?:has\\s+been|is|was)\\s+(?:successfully\\s+)?registered\\b")
    private val NOT_ACTIVE_REGEX = regex("\\b(?:revoked|cancell?ed|declined|rejected|failed|unsuccessful|not\\s+(?:been\\s+)?registered)\\b")
    private val MERCHANT_REGEX = regex("\\bmerchant(?:\\s+name)?\\s*:\\s*([^,;]+?)\\s*(?:[,;]|\\.\\s|\\.?$)")
    private val DESCRIPTION_REGEX = regex("\\bdescription\\s*:\\s*([^,;]+?)\\s*(?:[,;]|\\.\\s|\\.?$)")
    private val FREQUENCY_REGEX = regex("\\bfrequency\\s*:\\s*([a-z]+)")
    private val LIMIT_REGEX = regex("\\blimit(?:\\s+amount)?\\s*(?:\\([^)]*\\))?\\s*:?\\s*$AMOUNT")
    private val AUTHORISED_REGEX = regex("\\bauthori[sz]ed\\s+(?:a\\s+)?debit\\s+of\\s+$AMOUNT")
    private val FIRST_PAYMENT_REGEX = regex("\\bauthori[sz]ed\\b.{0,100}\\bfirst\\s+(?:trxn|txn|transaction|payment)\\b")
    private val START_REGEX = regex("\\bstart\\s*date\\s*:\\s*$DATE")
    private val END_REGEX = regex("\\bend\\s*date\\s*:\\s*$DATE")
    private val HUB_ID_REGEX = regex("\\bsi[\\s-]?hub\\s*id\\s*:\\s*([a-z0-9]+)")
    private val LAST_FOUR_REGEX = regex("\\b(?:ending(?:\\s+(?:with|in))?|card|a/c)\\s*[x*]*([0-9]{4})\\b")

    private val importLock = Mutex()

    /** Reads an e-mandate registration, or returns null for any other SMS and for frequencies Upcoming can't repeat. */
    fun parse(body: String, sender: String?, smsTimestamp: Long): MandateRegistration? {
        val header = sender?.trim()?.uppercase().orEmpty()
        if (!header.endsWith("-S") && !header.endsWith("-T")) return null
        val text = body.replace("\\s+".toRegex(), " ").trim()
        if (!REGISTERED_REGEX.containsMatchIn(text) || NOT_ACTIVE_REGEX.containsMatchIn(text)) return null
        if (inferSmsBankCode(sender, text) == "Bank") return null

        val merchant = firstGroup(MERCHANT_REGEX, text) ?: return null
        val frequency = when (firstGroup(FREQUENCY_REGEX, text)?.lowercase()) {
            "weekly" -> "WEEKLY"
            "monthly" -> "MONTHLY"
            "yearly", "annual", "annually" -> "YEARLY"
            else -> return null
        }
        // The limit is only a ceiling, so the amount actually authorised wins when the SMS gives it.
        val amount = amountOf(AUTHORISED_REGEX, text) ?: amountOf(LIMIT_REGEX, text) ?: return null
        val smsDay = UpcomingSchedule.startOfDay(smsTimestamp)
        val start = dateOf(START_REGEX, text) ?: smsDay
        return MandateRegistration(
            merchant = merchant,
            description = firstGroup(DESCRIPTION_REGEX, text),
            amount = amount,
            frequency = frequency,
            startDate = start,
            endDate = dateOf(END_REGEX, text) ?: Long.MAX_VALUE,
            hubId = firstGroup(HUB_ID_REGEX, text),
            lastFour = firstGroup(LAST_FOUR_REGEX, text),
            firstPaymentTaken = start <= smsDay && FIRST_PAYMENT_REGEX.containsMatchIn(text)
        )
    }

    /**
     * The Upcoming bill for [mandate], or null if it has already ended. Payments due before today
     * (an old SMS found by an inbox scan) count as done, and so does a first payment taken at registration.
     */
    fun toUpcomingItem(mandate: MandateRegistration, category: String, now: Long): RecurringTransaction? {
        val today = UpcomingSchedule.startOfDay(now)
        var done = if (mandate.firstPaymentTaken) mandate.startDate else 0L
        var index = 0
        var due = mandate.startDate
        while (due < today) {
            done = maxOf(done, due)
            index++
            due = UpcomingSchedule.occurrence(mandate.startDate, mandate.frequency, index)
        }
        val item = RecurringTransaction(
            title = mandate.merchant,
            amount = mandate.amount,
            category = category,
            type = "EXPENSE",
            frequency = mandate.frequency,
            startDate = mandate.startDate,
            endDate = mandate.endDate,
            lastExecutedDate = done,
            autoLog = false,
            note = listOfNotNull(
                mandate.description,
                mandate.lastFour?.let { "Card ending $it" },
                mandate.hubId?.let { "SI Hub ID $it" }
            ).joinToString(", ").ifBlank { null }
        )
        return item.takeIf { UpcomingSchedule.nextDue(it) != null }
    }

    /** Adds the bill described by an e-mandate registration SMS to Upcoming. Returns it, or null when nothing was added. */
    suspend fun importIfMandate(context: Context, dao: FinanceDao, body: String, sender: String, smsTimestamp: Long): RecurringTransaction? {
        val mandate = parse(body, sender, smsTimestamp) ?: return null
        return importLock.withLock {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val account = accountFor(mandate, body, sender, dao.getAllAccountsOnce())
            val blockedPatterns = prefs.getStringSet("sms_blocklist_patterns", emptySet()) ?: emptySet()
            val blockedIds = prefs.getStringSet("blocked_sms_account_ids", emptySet()) ?: emptySet()
            if (matchesSmsBlocklist(sender, blockedPatterns)) return@withLock null
            if (account != null && (isSmsTrackingBlocked(account, blockedIds) || matchesSmsBlocklist(account.name, blockedPatterns))) return@withLock null

            val key = mandate.hubId ?: "${mandate.merchant}|${mandate.amount}|${mandate.frequency}|${mandate.startDate}"
            val items = dao.getAllRecurringTransactionsSync()
            if (SmsBillKeys.isTaken(context, key, items)) return@withLock null

            val category = applyMerchantRulesToCategory(mandate.merchant, "EXPENSE", loadMerchantCategoryRules(context)) ?: ExpenseCategory.BILLS.name
            val planned = toUpcomingItem(mandate, category, System.currentTimeMillis()) ?: return@withLock null
            // Added again after a delete: what was already marked paid stays paid.
            val lastPaid = UpcomingSchedule.parseHistory(prefs.getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]"))
                .filter { it.title == planned.title && it.frequency == planned.frequency }.maxOfOrNull { it.dueDate } ?: 0L
            val item = planned.copy(lastExecutedDate = maxOf(planned.lastExecutedDate, lastPaid))
            DemoData.clearIfActive(context, dao)   // the first real SMS import replaces the sample data
            // A restored backup or a reinstall has the item but not the link to its SMS.
            val alreadyThere = items.any { existing ->
                val sameHubId = mandate.hubId != null && existing.note?.contains(mandate.hubId) == true
                val sameBill = existing.title.equals(item.title, ignoreCase = true) &&
                    existing.amount == item.amount && existing.frequency == item.frequency
                !existing.autoLog && (sameHubId || sameBill)
            }
            if (alreadyThere) return@withLock null
            val itemId = dao.insertRecurringTransactionReturningId(item)
            SmsBillKeys.link(context, key, itemId)
            item.copy(id = itemId.toInt())
        }
    }

    private fun accountFor(mandate: MandateRegistration, body: String, sender: String, accounts: List<Account>): Account? {
        val lastFour = mandate.lastFour ?: return null
        val candidates = accounts.filter { it.lastFour == lastFour || it.name.contains(lastFour) }
        val bank = inferSmsBankCode(sender, body)
        return candidates.firstOrNull { smsBankMatchesAccount(bank, it.name) } ?: candidates.singleOrNull()
    }

    private fun firstGroup(regex: Regex, text: String): String? = regex.find(text)?.groupValues?.get(1)?.trim()?.ifBlank { null }

    private fun amountOf(regex: Regex, text: String): Double? = firstGroup(regex, text)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }

    /** The dd/mm/yyyy date found by [regex], as the start of that day. */
    private fun dateOf(regex: Regex, text: String): Long? {
        val (day, month, year) = regex.find(text)?.destructured ?: return null
        if (day.toInt() !in 1..31 || month.toInt() !in 1..12) return null
        val fullYear = if (year.length == 2) 2000 + year.toInt() else year.toInt()
        return Calendar.getInstance().apply {
            clear()
            set(fullYear, month.toInt() - 1, day.toInt())
        }.timeInMillis
    }
}
