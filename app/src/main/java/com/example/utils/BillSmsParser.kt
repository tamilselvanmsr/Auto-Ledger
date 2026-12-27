package com.example.utils

import java.util.Calendar
import kotlin.math.abs

/** A bill that is due, as read from a bill or statement SMS. */
data class BillSms(
    val title: String,
    val amount: Double,
    val dueDate: Long,
    val bank: String?,
    val lastFour: String?,
    val isCard: Boolean
)

/** An announced debit ("Rs.649 will be debited on 26-01-2027 …"). */
data class DebitNotice(val amount: Double, val date: Long, val hubId: String?, val merchant: String?)

/**
 * "Your payment was received", from the biller. It can settle an Upcoming bill but is never a record:
 * the money left some bank or wallet, whose own SMS is the record (and may cover only part of the amount).
 */
data class PaymentConfirmation(
    val text: String,
    val amounts: List<Double>, // the bill, and sometimes the total with a fee
    val isCardPayment: Boolean,
    val bank: String?,
    val lastFour: String?
)

/** Reads the SMS about bills that SmsParser leaves out because they aren't transactions by themselves. */
object BillSmsParser {
    private const val MONTHS = "jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec"
    private const val DATE = "(?:([0-9]{1,2})[/-]([0-9]{1,2})[/-]([0-9]{4}|[0-9]{2})" +
        "|([0-9]{1,2})(?:st|nd|rd|th)?[\\s/-]*((?:$MONTHS)[a-z]*)[\\s,/-]*([0-9]{4}|[0-9]{2})" +
        "|((?:$MONTHS)[a-z]*)\\s+([0-9]{1,2})(?:st|nd|rd|th)?,?\\s+([0-9]{4})" +
        "|([0-9]{1,2})(?:st|nd|rd|th)?[\\s-]*((?:$MONTHS)[a-z]*))\\b(?!:[0-9])" // "15-Dec"; a time after it isn't its year

    private fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

    private val AMOUNT_REGEX = regex("(?:\\brs\\.?|\\binr\\b|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val DUE_DATE_REGEX = regex("\\b(?:due\\s*(?:date|on|by)|payable\\s+(?:by|on)|pay\\s+by|last\\s+date)\\s*(?:is\\s+|on\\s+|[:-]\\s*)?$DATE")
    private val DUE_IN_DAYS_REGEX = regex("\\bdue\\s+(?:in\\s+([0-9]{1,2})\\s+days?|(today)|(tomorrow))\\b")
    private val NOT_PAID_YET_REGEX = regex(
        "\\b(?:will|shall|to)\\s+be\\s+(?:auto[\\s-]?)?(?:debited|deducted|paid)\\b|\\bif\\s+(?:you\\s+have\\s+)?(?:already\\s+)?paid\\b"
    )
    private val MONEY_MOVED_REGEX = regex("\\b(?:debited|credited|deducted|received|withdrawn|spent|refunded|paid)\\b|\\bpayment\\b.{0,60}\\bsuccessful")
    private val MINIMUM_REGEX = regex("\\bmin(?:imum)?\\b")
    private val LAST_FOUR_REGEX = regex("(?:[x*]{2,}[\\s-]*|\\bending\\s+(?:with\\s+|in\\s+|at\\s+)?|\\bcard\\s+(?:no\\.?\\s*)?)([0-9]{4})\\b")
    private val BILLER_REGEXES = listOf(
        regex("^([a-z][a-z0-9 &.]{1,28}?)\\s+bill\\s*:"),
        regex("\\bbill\\s+(?:for|from)\\s+(?:your\\s+)?([a-z][a-z0-9 &.]{1,28}?)\\s*(?:\\b(?:has|is|of|for|a/c|account|no|number|dated|with)\\b|[(:,]|[0-9])"),
        regex("\\byour\\s+([a-z][a-z0-9 &.]{1,28}?)\\s+(?:bill|emi|premium)\\b")
    )
    private val NOTICE_REGEX = regex("\\b(?:will|shall)\\s+be\\s+(?:auto[\\s-]?)?(?:debited|deducted|charged)\\b")
    private val NOTICE_DATE_REGEX = regex("\\b(?:on|dated?)\\s*:?\\s*$DATE")
    private val HUB_ID_REGEX = regex("\\bsi[\\s-]?hub\\s*id\\s*:?\\s*([a-z0-9]+)")
    private val MERCHANT_REGEX = regex("\\bmerchant(?:\\s+name)?\\s*:\\s*([^,;:]+?)\\s*(?:[,;]|\\.\\s|\\.?$|\\bsi[\\s-]?hub\\b)")
    private val MANDATE_CANCELLED_REGEX = regex(
        "\\bmandate\\b.*\\b(?:has\\s+been|is|was)\\s+(?:successfully\\s+)?(?:cancell?ed|revoked|deactivated|deleted)\\b"
    )
    private val CONFIRMED_REGEX = regex(
        "\\bpayment\\b.{0,80}\\b(?:received|successful|successfully|credited|processed|completed)\\b|\\breceived\\b.{0,40}\\bpayment\\b"
    )
    private val TO_CREDIT_CARD_REGEX = regex("\\b(?:to|towards|for|on|in)\\s+(?:your\\s+|the\\s+)?(?:[a-z]+\\s+){0,3}credit\\s*card\\b")
    private val PAYMENT_FAILED_REGEX = regex("\\b(?:not\\s+(?:been\\s+)?received|failed|declined|reversed|unsuccessful|returned|bounced)\\b")

    private val BANK_NAMES = listOf(
        "sbi" to "SBI", "hdfc" to "HDFC", "icici" to "ICICI", "axis" to "AXIS", "kotak" to "KOTAK", "indusind" to "INDUS",
        "idfc" to "IDFC", "rbl" to "RBL", "yes bank" to "YES", "federal" to "FED", "standard chartered" to "SC",
        "citi(?:bank)?" to "CITI", "bob" to "BOB", "bank of baroda" to "BOB", "canara" to "CANARA", "union bank" to "UNION",
        "pnb" to "PNB", "indian bank" to "IND"
    ).map { (name, code) -> regex("\\b$name\\b") to code }

    private fun clean(body: String) = body.replace("\\s+".toRegex(), " ").trim()

    private fun isBusinessSender(sender: String?): Boolean {
        val header = sender?.trim()?.uppercase().orEmpty()
        return header.endsWith("-S") || header.endsWith("-T")
    }

    /** The bank named first in [text], as an [inferSmsBankCode] code. */
    private fun bankNamedIn(text: String): String? =
        BANK_NAMES.mapNotNull { (regex, code) -> regex.find(text)?.let { it.range.first to code } }.minByOrNull { it.first }?.second

    private fun bankOfSender(sender: String?, text: String): String? = inferSmsBankCode(sender, text).takeIf { it != "Bank" }

    private fun amount(match: MatchResult): Double? = match.groupValues[1].replace(",", "").toDoubleOrNull()?.takeIf { it > 0 }

    /** The bill described by an SMS with an amount and a due date, or null for anything else (payments included). */
    fun parseBill(body: String, sender: String?, smsTimestamp: Long = System.currentTimeMillis()): BillSms? {
        if (!isBusinessSender(sender)) return null
        val text = clean(body)
        val due = dateIn(DUE_DATE_REGEX, text, smsTimestamp) ?: dueInDays(text, smsTimestamp) ?: return null
        if (MONEY_MOVED_REGEX.containsMatchIn(NOT_PAID_YET_REGEX.replace(text, " "))) return null
        val amount = billAmount(text) ?: return null

        val lower = text.lowercase()
        val lastFour = LAST_FOUR_REGEX.find(text)?.groupValues?.get(1)
        // Named before the amount or with its number: a later "credit card" may be an advert ("cashback with Axis Bank Credit Card").
        val beforeAmount = lower.substring(0, AMOUNT_REGEX.find(text)?.range?.first ?: 0)
        val isCard = beforeAmount.contains("credit card") || (Regex("\\bcard\\b").containsMatchIn(lower) && !lower.contains("debit card") && lastFour != null)
        // An app such as CRED sends bills for any bank, so the bank named in the text comes first.
        val bank = bankNamedIn(text) ?: bankOfSender(sender, text)
        val title = when {
            isCard && lastFour != null -> listOfNotNull(bank?.let { smsDisplayBankName(it) }, "Credit Card ·$lastFour").joinToString(" ")
            isCard -> listOfNotNull(bank?.let { smsDisplayBankName(it) }, "Credit Card").joinToString(" ")
            else -> billerName(text, lower, bank) ?: return null
        }
        return BillSms(title, amount, due, bank, if (isCard) lastFour else null, isCard)
    }

    /** The total due: never the minimum due, and the one labelled "total" when there are several amounts. */
    private fun billAmount(text: String): Double? {
        val labelled = AMOUNT_REGEX.findAll(text).map { match ->
            // The label is the text between the previous number and this amount.
            text.substring(0, match.range.first).takeLast(40).takeLastWhile { !it.isDigit() }.lowercase() to match
        }.filter { (label, _) -> !MINIMUM_REGEX.containsMatchIn(label) }.toList()
        val chosen = labelled.firstOrNull { (label, _) -> label.contains("total") } ?: labelled.firstOrNull()
        return chosen?.let { amount(it.second) }
    }

    private fun billerName(text: String, lower: String, bank: String?): String? {
        val name = BILLER_REGEXES.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1)?.trim()?.trimEnd('.') }
            ?.takeIf { it.length >= 3 && it.lowercase() !in setOf("the", "last", "current", "monthly", "latest", "pending", "next") }
        if (name != null) return name.split(" ").joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } }
        return if (bank != null && Regex("\\bemi\\b").containsMatchIn(lower)) "${smsDisplayBankName(bank)} EMI" else null
    }

    /** An announced debit, used to keep an existing Upcoming bill's amount and date right. */
    fun parseDebitNotice(body: String, sender: String?, smsTimestamp: Long = System.currentTimeMillis()): DebitNotice? {
        if (!isBusinessSender(sender)) return null
        val text = clean(body)
        if (!NOTICE_REGEX.containsMatchIn(text)) return null
        val amount = AMOUNT_REGEX.find(text)?.let { amount(it) } ?: return null
        val date = dateIn(NOTICE_DATE_REGEX, text, smsTimestamp) ?: return null
        return DebitNotice(amount, date, HUB_ID_REGEX.find(text)?.groupValues?.get(1), MERCHANT_REGEX.find(text)?.groupValues?.get(1)?.trim())
    }

    /** "We have received payment of Rs.X … credited to your SBI Credit Card", "Your BESCOM bill payment of Rs.X is successful". */
    fun parseConfirmation(body: String, sender: String?): PaymentConfirmation? {
        if (!isBusinessSender(sender)) return null
        val text = clean(body)
        if (!CONFIRMED_REGEX.containsMatchIn(text) || PAYMENT_FAILED_REGEX.containsMatchIn(text) || SmsParser.isNeverATransaction(body)) return null
        // The available limit in a card's SMS isn't an amount that was paid.
        val amounts = AMOUNT_REGEX.findAll(text).filter { match ->
            !text.substring(0, match.range.first).takeLast(30).contains("limit", ignoreCase = true)
        }.mapNotNull { amount(it) }.toList()
        if (amounts.isEmpty()) return null
        val isCard = TO_CREDIT_CARD_REGEX.containsMatchIn(text)
        return PaymentConfirmation(
            text = text,
            amounts = amounts,
            isCardPayment = isCard,
            bank = if (isCard) bankOfSender(sender, text) ?: bankNamedIn(text) else null,
            lastFour = if (isCard) LAST_FOUR_REGEX.find(text)?.groupValues?.get(1) else null
        )
    }

    fun isMandateCancellation(body: String, sender: String?): Boolean = isBusinessSender(sender) && MANDATE_CANCELLED_REGEX.containsMatchIn(clean(body))

    fun hubIdIn(body: String): String? = HUB_ID_REGEX.find(clean(body))?.groupValues?.get(1)

    /** The due date of a reminder that only counts the days: "is due in 3 days", "due tomorrow". */
    private fun dueInDays(text: String, smsTimestamp: Long): Long? {
        val (count, today, tomorrow) = DUE_IN_DAYS_REGEX.find(text)?.destructured ?: return null
        val days = if (today.isNotEmpty()) 0 else if (tomorrow.isNotEmpty()) 1 else count.toInt()
        return Calendar.getInstance().apply { timeInMillis = UpcomingSchedule.startOfDay(smsTimestamp); add(Calendar.DAY_OF_YEAR, days) }.timeInMillis
    }

    /** The date found by [regex] (which ends in [DATE]), as the start of that day. Without a year, it's the one nearest to the SMS. */
    private fun dateIn(regex: Regex, text: String, smsTimestamp: Long): Long? {
        val g = regex.find(text)?.groupValues ?: return null
        fun monthOf(name: String) = MONTHS.split("|").indexOf(name.take(3).lowercase()) + 1
        val (day, month, year) = when {
            g[1].isNotEmpty() -> Triple(g[1].toInt(), g[2].toInt(), g[3].toInt())
            g[4].isNotEmpty() -> Triple(g[4].toInt(), monthOf(g[5]), g[6].toInt())
            g[7].isNotEmpty() -> Triple(g[8].toInt(), monthOf(g[7]), g[9].toInt())
            else -> Triple(g[10].toInt(), monthOf(g[11]), null)
        }
        if (day !in 1..31 || month !in 1..12) return null
        fun dayIn(y: Int) = Calendar.getInstance().apply { clear(); set(y, month - 1, day) }.timeInMillis
        if (year != null) return dayIn(if (year < 100) 2000 + year else year)
        val smsYear = Calendar.getInstance().apply { timeInMillis = smsTimestamp }.get(Calendar.YEAR)
        return (smsYear - 1..smsYear + 1).map { dayIn(it) }.minBy { abs(it - smsTimestamp) }
    }
}
