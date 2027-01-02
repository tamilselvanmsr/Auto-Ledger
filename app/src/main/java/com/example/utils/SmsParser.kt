package com.example.utils

import android.util.Log
import com.example.data.ExpenseCategory
import java.util.regex.Pattern

data class SmsParsingResult(
    val title: String,
    val amount: Double,
    val category: ExpenseCategory,
    val type: String, // EXPENSE or INCOME
    val accountRef: String? = null, // Linked account ending/identifier e.g. "4321"
    val sender: String? = null,     // Source of transfer
    val receiver: String? = null,    // Destination of transfer
    val parsedTimestamp: Long? = null,
    val availableLimit: Double? = null, // Parsed available credit limit from CC SMS
    val totalCreditLimit: Double? = null, // Parsed total credit limit from CC Summary SMS
    val isBalanceUpdate: Boolean = false, // True when SMS is a bank balance notification
    val availableBalance: Double? = null,  // Parsed actual account balance from bank balance SMS
    val allBalancePairs: List<Pair<String, Double>> = emptyList() // All (accountRef-digits, balance) pairs for multi-account balance SMS
)

object SmsParser {
    private const val TAG = "SmsParser"

    // parseOffline() runs a 12-step pipeline. Private helpers below handle each concern:
    //   1  Header validation   — only -S / -T senders allowed
    //   2  Hard exclusions     — OTP, beneficiary ack, bill-due, requests, money-not-moved notices, balance expiry
    //   3  Balance-update      — early-exit for balance-notification SMS
    //   4  Special wallets     — Apay, NeuCoins, EPFO (no standard last-4 ref)
    //   5  Soft validation     — bypassable filters (promo, reminder, utility check)
    //   6  Transaction keyword — at least one active transactional word required
    //   7  Amount extraction
    //   8  Transaction type    — INCOME or EXPENSE
    //   9  Account reference   — last 3–4 digits of account/card
    //  10  Timestamp
    //  11  Special types       — CC ACK, CC bill payment
    //  12  Payee / title

    fun parseOffline(
        body: String,
        senderId: String?,
        smsTimestamp: Long? = null,
        bypassExclusionFilter: Boolean = false
    ): SmsParsingResult? {
        val cleanBody = body.replace("\\s+".toRegex(), " ").trim()
        val lowerBody = cleanBody.lowercase()
        Log.d(TAG, "Parsing: '$cleanBody' from '$senderId'")

        // 1. Header — only verified -S / -T senders (TRAI DLT transactional format)
        if (senderId.isNullOrBlank()) {
            Log.d(TAG, "Excluded: sender is null/blank"); return null
        }
        val upper = senderId.trim().uppercase()
        if (!upper.endsWith("-S") && !upper.endsWith("-T")) {
            Log.d(TAG, "Excluded: sender '$senderId' is not -S/-T"); return null
        }

        // 2. Hard exclusions (non-bypassable)
        if (isOtpSms(lowerBody))            { Log.d(TAG, "Excluded: OTP"); return null }
        if (isBeneficiaryAck(lowerBody))    { Log.d(TAG, "Excluded: beneficiary ack"); return null }
        // CC Summary must be routed before bill-due check (it contains "outstanding" text)
        if (lowerBody.contains("credit card") && (lowerBody.contains("total outstanding balance") ||
                lowerBody.contains("outstanding balance") || lowerBody.contains("outstanding bal"))) {
            return tryParseBalanceUpdate(cleanBody, lowerBody, senderId, smsTimestamp)
        }
        // Before the wallets below: some of CRED's senders are a wallet's, and its bill would become an expense.
        if (BillSmsParser.parseBill(body, senderId, smsTimestamp ?: System.currentTimeMillis()) != null) { Log.d(TAG, "Excluded: a bill, handled by BillAutomation"); return null }
        if (isBillDueSms(lowerBody))        { Log.d(TAG, "Excluded: bill-due"); return null }
        if (isPaymentRequestSms(lowerBody)) { Log.d(TAG, "Excluded: payment request"); return null }
        if (isUnconfirmedMoneyNotice(lowerBody)) { Log.d(TAG, "Excluded: no money has moved (AutoPay/scheduled notice)"); return null }
        // "Balance expire" is meant to catch reminder spam like "your points will expire,
        // use them now" — but plenty of REAL wallet-credit SMS (e.g. Zomato Money, gift
        // cards, promo balance) also mention an expiry date as routine T&C text right next
        // to the actual transaction ("Rs.7.14 added to Zomato Money... This balance expires
        // on 21 Aug 2026."). Only treat it as a pure reminder (and exclude) when the message
        // has no actual transaction action alongside it.
        if (lowerBody.contains("balance expire") && !lowerBody.contains("added") && !hasTransactionKeywords(lowerBody)) {
            Log.d(TAG, "Excluded: balance expiry"); return null
        }
        // Telecom/DTH "your plan/recharge has expired, recharge now to activate/continue"
        // reminders — these are prompts to make a FUTURE recharge, not a confirmation that
        // one happened, but they often carry a bare amount (the suggested plan price) and a
        // sender ID that can collide with a wallet's own code (e.g. Jio's reminder gateway
        // vs. "JIOPAY"), letting them slip through the wallet parsers below as a fake
        // transaction. A genuine recharge SUCCESS SMS always pairs "recharge" with an actual
        // debit/credit verb, so excluding whenever "expired" appears without one is safe.
        if (lowerBody.contains("recharge") && (lowerBody.contains("expired") || lowerBody.contains("has expire")) &&
            !hasTransactionKeywords(lowerBody)) {
            Log.d(TAG, "Excluded: recharge/plan expiry reminder"); return null
        }

        // 3. Balance-update early-exit
        tryParseBalanceUpdate(cleanBody, lowerBody, senderId, smsTimestamp)?.let { return it }

        // 4. Special wallets (no standard last-4 account ref)
        parseIndianWallet(cleanBody, lowerBody, upper, smsTimestamp)?.let { return it }
        parseEpfoContribution(cleanBody, lowerBody, smsTimestamp)?.let { return it }
        parseGenericWalletCredit(cleanBody, lowerBody, smsTimestamp)?.let { return it }

        // 5. Soft validation (bypassable)
        if (!bypassExclusionFilter) {
            if (!SmsFilterUtility.isValidTransactionSms(body)) { Log.d(TAG, "Excluded: SmsFilterUtility"); return null }
            if (isPromoOrReminderSms(lowerBody)) { Log.d(TAG, "Excluded: promo/reminder"); return null }
        }

        // 6. Transaction keywords
        if (!hasTransactionKeywords(lowerBody)) { Log.d(TAG, "Excluded: no transactional keywords"); return null }

        // 7. Amount
        val amount = extractAmount(lowerBody) ?: run { Log.d(TAG, "Excluded: no amount"); return null }

        // 8. Type — check explicit EXPENSE signals FIRST so credit-card "spent on" SMS
        //    can never be mis-classified as INCOME even if the body mentions "credit"
        val type = inferType(lowerBody)

        // 9. Account reference (last 3–4 digits)
        val last4Digits = extractAccountRef(lowerBody) ?: run { Log.d(TAG, "Excluded: no account ref"); return null }
        // Deliberately do NOT fall back to a generic "Bank" account when the sender header
        // doesn't map to a known bank/card issuer. Some unknown wallet/promotional senders
        // happen to contain a bare 4-digit number plus an amount and a transactional-sounding
        // word (credited/debited/etc.), which would otherwise get silently imported as a
        // "Bank-1234" transaction with no real bank behind it. If we can't identify the
        // actual issuer, the safest behavior is to exclude the SMS rather than guess.
        val bankName = inferSmsBankCode(senderId, cleanBody)
        if (bankName.isBlank() || bankName.length <= 1 || bankName == "Bank") {
            Log.d(TAG, "Excluded: could not identify a bank/card issuer for this SMS"); return null
        }
        val accountRef = "$bankName-$last4Digits"

        // 10. Timestamp
        val parsedTime = extractTimestampFromSms(cleanBody, smsTimestamp)

        // 11. Special transaction types
        if (lowerBody.contains("was credited to your card") ||
            (lowerBody.contains("online payment") && lowerBody.contains("vide ref") && lowerBody.contains("card"))) {
            return SmsParsingResult(
                title = "CC Payment ACK", amount = amount, category = ExpenseCategory.DEBT,
                type = "DUPLICATE", accountRef = last4Digits,
                sender = accountRef, receiver = "CC Payment ACK", parsedTimestamp = parsedTime
            )
        }
        if (lowerBody.contains("credit card") && (lowerBody.contains("received towards") ||
                lowerBody.contains("towards your credit card") ||
                (lowerBody.contains("payment") && lowerBody.contains("received") && lowerBody.contains("card")))) {
            val availLimit = Pattern.compile(
                "(?:available|avl|avail)\\s*(?:credit\\s*)?(?:limit|bal|balance)\\s+(?:is\\s+)?(?:rs\\.?\\s*|inr\\s*)?([0-9,]+(?:\\.[0-9]{1,2})?)",
                Pattern.CASE_INSENSITIVE
            ).let { pat -> val m = pat.matcher(cleanBody); if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null }
            return SmsParsingResult(
                title = "Credit Card Payment", amount = amount, category = ExpenseCategory.INCOME_OTHERS,
                type = "INCOME", accountRef = last4Digits,
                sender = accountRef, receiver = "Credit Card Payment",
                parsedTimestamp = parsedTime, availableLimit = availLimit
            )
        }

        // 12. Payee / title
        val title = extractPayeeTitle(cleanBody, lowerBody, body, type, bankName)
        // Extract appended available balance for ALL transaction types (income, expense, transfer).
        // Banks phrase this many different ways — "Avl Bal Rs.X", "Available Balance Rs.X",
        // "Your available balance IS INR X" (extra filler word), "Bal: INR X" (bare, no
        // avl/available qualifier), "Avl Bal: INR X" (colon before the amount). The
        // avl/available prefix and the word "is" are now optional, and an optional colon is
        // allowed right before the currency token, to cover all of the above.
        val avlBalance = Pattern.compile(
            "(?:avl|avail\\.?|available)?\\s*\\bbal(?:ance)?\\b\\s*(?:is)?\\s*:?\\s*(?:inr|rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        ).let { pat -> val m = pat.matcher(cleanBody); if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null }

        return SmsParsingResult(
            title = title,
            amount = amount,
            category = inferCategory(type, title, lowerBody, amount),
            type = type,
            accountRef = last4Digits,
            sender = if (type == "EXPENSE") accountRef else title,
            receiver = if (type == "EXPENSE") title else accountRef,
            parsedTimestamp = parsedTime,
            availableBalance = avlBalance
        )
    }

    private fun inferType(lowerBody: String): String = when {
        lowerBody.contains("debited") ||
        lowerBody.contains("spent on") ||
        lowerBody.contains("charged to") ||
        lowerBody.contains("withdrawn") ||
        lowerBody.contains("deducted") -> "EXPENSE"
        lowerBody.contains("credited") ||
        lowerBody.contains("received") ||
        lowerBody.contains("deposited") ||
        lowerBody.contains("salary") ||
        lowerBody.contains("added to your wallet") ||
        lowerBody.contains("refund") -> "INCOME"
        else -> "EXPENSE"
    }

    /** An SMS that never reports the user's own completed payment: an OTP, a bill, a request, an announced debit… */
    fun isNeverATransaction(body: String): Boolean {
        val lower = body.replace("\\s+".toRegex(), " ").trim().lowercase()
        return isOtpSms(lower) || isBeneficiaryAck(lower) || isBillDueSms(lower) || isPaymentRequestSms(lower) || isUnconfirmedMoneyNotice(lower)
    }

    /** Whether [body] names an account or card by its last digits. */
    fun hasAccountReference(body: String): Boolean = extractAccountRef(body.replace("\\s+".toRegex(), " ").trim().lowercase()) != null

    /**
     * Reads an SMS the user chose to import although the filter skipped it. The user picks the account,
     * so the bank needn't be known. Null without an amount or an account number.
     */
    fun parseSkipped(body: String, senderId: String, smsTimestamp: Long): SmsParsingResult? {
        val cleanBody = body.replace("\\s+".toRegex(), " ").trim()
        val lowerBody = cleanBody.lowercase()
        val amount = extractAmount(lowerBody) ?: return null
        val accountRef = extractAccountRef(lowerBody) ?: return null
        val type = inferType(lowerBody)
        val title = extractPayeeTitle(cleanBody, lowerBody, body, type, inferSmsBankCode(senderId, cleanBody))
        return SmsParsingResult(
            title = title,
            amount = amount,
            category = inferCategory(type, title, lowerBody, amount),
            type = type,
            accountRef = accountRef,
            parsedTimestamp = extractTimestampFromSms(cleanBody, smsTimestamp)
        )
    }

    // ─── Exclusion helpers ────────────────────────────────────────────────────────

    private fun isOtpSms(lower: String) =
        lower.contains("otp") || lower.contains("one time password") ||
        lower.contains("verification code") || lower.contains("code is") ||
        lower.contains("do not share") || lower.contains("code to verify") ||
        lower.contains("secure code") || lower.contains("use code")

    // Rejects bank-side NEFT/IMPS/RTGS credit confirmations sent to the sender.
    // The user's debit is already recorded; parsing this would create a phantom credit.
    private fun isBeneficiaryAck(lower: String) =
        (lower.contains("credited to beneficiary") || lower.contains("creditied to beneficiary") ||
         lower.contains("credit to beneficiary") || lower.contains("to beneficiary ac") ||
         lower.contains("to beneficiary a/c")) &&
        (lower.contains("neft") || lower.contains("imps") || lower.contains("rtgs"))

    private fun isBillDueSms(lower: String) =
        lower.contains("is due on") ||
        (lower.contains("due on") && !lower.contains("credited") && !lower.contains("debited") && !lower.contains("received")) ||
        (lower.contains("due by") && !lower.contains("credited") && !lower.contains("debited")) ||
        lower.contains("total amt due") ||         // "total amount due" covered by "amount due"
        lower.contains("minimum amt due") ||       // "minimum amount due" covered by "amount due"
        lower.contains("min amt due") || lower.contains("statement due") ||
        lower.contains("stmt due") || lower.contains("amount due") ||
        lower.contains("due amount") || lower.contains("due :") || lower.contains("due:")

    private fun isPaymentRequestSms(lower: String) =
        lower.contains("requesting money") ||
        lower.contains("requested money") || lower.contains("request to pay") ||
        lower.contains("pay using link") || lower.contains("collect request") ||
        lower.contains("has requested") || lower.contains("requested to pay")

    // ─── Strict check: has money actually moved? ─────────────────────────────────
    // Banks also text about money that hasn't moved: AutoPay and standing-instruction alerts
    // ("…Rs.32638 will be deducted from your A/C 9553 on 18/DEC/2026. Ignore if paid"), pre-debit
    // and scheduled-debit notices, announced refunds, and AutoPay set-up, change or failure
    // messages. They carry an amount, an account and a transaction word, so without this check
    // they'd be imported as an expense or income.

    /** A debit or credit that is only announced ("will be deducted", "to be debited", "is scheduled"). */
    private val ANNOUNCED_MONEY_REGEX = Regex(
        "\\b(?:will|shall|would)\\s+(?:now\\s+)?(?:be|get)\\s+(?:auto[\\s-]?)?(?:debited|deducted|charged|paid|processed|presented|" +
            "collected|executed|transferred|credited|refunded|deposited|reversed)\\b" +
            "|\\b(?:will|shall)\\s+(?:auto[\\s-]?)?(?:debit|deduct|charge|collect)\\b" +
            "|\\bto\\s+be\\s+(?:auto[\\s-]?)?(?:debited|deducted|charged|paid|processed|presented|executed|credited)\\b" +
            "|\\b(?:is|are|has\\s+been)\\s+scheduled\\b|\\bscheduled\\s+(?:for\\s+)?(?:auto[\\s-]?)?(?:debit|deduction|payment)\\b" +
            "|\\bdue\\s+for\\s+(?:auto[\\s-]?)?(?:debit|deduction|payment)\\b"
    )

    /** Reminder wording that a completed transaction never needs. */
    private val REMINDER_WORDING_REGEX = Regex(
        "\\bignore\\s+(?:this\\s+(?:message|msg|sms|alert|reminder)\\s+)?if\\s+(?:you\\s+have\\s+)?(?:already\\s+)?(?:paid|done|made)\\b" +
            "|\\bif\\s+(?:you\\s+have\\s+)?(?:already\\s+)?paid\\b" +
            "|\\b(?:maintain|ensure|keep)\\s+(?:a\\s+)?(?:sufficient|adequate|enough)\\s+(?:balance|funds)\\b" +
            "|\\bpre[\\s-]?debit\\b|\\badvance\\s+(?:debit\\s+)?(?:intimation|notice|notification)\\b" +
            "|\\bupcoming\\s+(?:auto[\\s-]?pay|debit|deduction|payment|transaction|emi|bill)\\b" +
            // Average / minimum balance alerts: "Avg. bal. maintained as on 10-DEC-26: Rs 3055.48 Avoid
            // non-maintenance charges by maintaining Avg. bal. of Rs 5000" (the amount is a balance, not money moved).
            "|\\b(?:avg\\.?|average)\\s*(?:monthly\\s+|quarterly\\s+)?bal(?:ance)?\\.?\\s+(?:maintained|as\\s+on)\\b" +
            "|\\bmaintain(?:ing)?\\s+(?:an?\\s+|the\\s+)?(?:avg\\.?|average|minimum|min\\.?)\\s*(?:monthly\\s+|quarterly\\s+)?bal(?:ance)?\\b" +
            "|\\bavoid\\s+(?:non[\\s-]?maintenance\\s+)?charges\\b"
    )

    /** AutoPay, standing instruction, e-mandate / e-NACH and auto-debit messages. */
    private val AUTOPAY_REGEX = Regex(
        "\\bauto[\\s-]?pay\\b|\\bauto[\\s-]?debit\\b|\\bstanding\\s+instruction|\\be[\\s-]?mandate\\b|\\be[\\s-]?nach\\b"
    )

    /** Money that moved: a past-tense transaction verb, or the transaction reported as done. */
    private val COMPLETED_MONEY_REGEX = Regex(
        "\\b(?:debited|deducted|spent|charged|withdrawn|credited|received|sent|paid|transferred|refunded|deposited)\\b" +
            "|\\b(?:has|have)\\s+been\\s+(?:successfully\\s+)?(?:made|done|completed|executed|processed)\\b" +
            "|\\b(?:was|were|is)\\s+(?:successfully\\s+)?(?:made|done|completed|executed|processed)\\b" +
            "|\\b(?:executed|processed|completed)\\s+successfully\\b"
    )
    private val SUCCESS_REGEX = Regex("\\bsuccessful(?:ly)?\\b")

    /** An AutoPay being set up, changed or cancelled, or a failure: "successful(ly)" then says
     *  nothing about money moving ("AutoPay … set up successfully"). */
    private val NOT_A_PAYMENT_REGEX = Regex(
        "\\b(?:registered|registration|set\\s*up|created|activated|enabled|approved|modified|updated|revoked|" +
            "cancell?ed|paused|resumed|declined|rejected|failed|unsuccessful)\\b"
    )

    /**
     * True for an SMS about money that hasn't moved: it only announces a debit or credit, reads
     * like a reminder, or is an AutoPay / standing instruction / e-mandate message that doesn't
     * confirm a payment. One that also reports a completed transaction is kept, e.g. "Rs.500 spent
     * at Amazon… Reward points will be credited in 3 days" or "AutoPay … executed successfully".
     * The "autopay" inclusion keyword stays (some banks' AutoPay success SMS have no other
     * transaction word), but this check runs first, so it can't let a reminder in.
     */
    private fun isUnconfirmedMoneyNotice(lower: String): Boolean {
        val announced = ANNOUNCED_MONEY_REGEX.containsMatchIn(lower) || REMINDER_WORDING_REGEX.containsMatchIn(lower)
        if (!announced && !AUTOPAY_REGEX.containsMatchIn(lower)) return false
        // Looks for a completed transaction only in what's left once the announcements are
        // removed, so "will be deducted" or "ignore if paid" can't count as one.
        val rest = REMINDER_WORDING_REGEX.replace(ANNOUNCED_MONEY_REGEX.replace(lower, " "), " ")
        val completed = COMPLETED_MONEY_REGEX.containsMatchIn(rest) ||
            (SUCCESS_REGEX.containsMatchIn(rest) && !NOT_A_PAYMENT_REGEX.containsMatchIn(rest))
        return !completed
    }

    private fun isPromoOrReminderSms(lower: String): Boolean {
        val isPromo =
            lower.contains("is due") || lower.contains("payment due") ||  // "is due" covers "is due by"
            lower.contains("reminds you") || lower.contains("reminder:") || lower.contains("pay before") ||
            lower.contains("outstanding") || lower.contains("overdue") ||
            (lower.contains("will be debited") && !lower.contains("autopay") && !lower.contains("auto-pay")) ||
            lower.contains("scheduled transfer") || lower.contains("is scheduled") ||
            lower.contains("upcoming payment") || lower.contains("requires action") ||
            lower.contains("eligible for") || lower.contains("pre-approved") || lower.contains("apply now") ||
            lower.contains("win up to") || lower.contains("congratulations") || lower.contains("earn cashback") ||
            (lower.contains("flat") && lower.contains("off")) || lower.contains("exclusive discount")
        val isConfirmed =
            lower.contains("received towards") || lower.contains("payment of") ||
            lower.contains("received") || lower.contains("payment received")
        return isPromo && !isConfirmed
    }

    private fun hasTransactionKeywords(lower: String) =
        SmsFilterUtility.INCLUSION_KEYWORDS.any { lower.contains(it) }

    // ─── Extraction helpers ───────────────────────────────────────────────────────

    private fun extractAmount(lower: String): Double? {
        // Primary: currency prefix (Rs., INR, ₹, $, etc.)
        Pattern.compile(
            "(?:rs\\.?|inr|usd|eur|egp|sgd|₹|\\$|debited with|debited\\s+by|debited\\s+of|sent\\s+rs\\.?|paid\\s+rs\\.?|received\\s+rs\\.?)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
        ).matcher(lower).let { m ->
            if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        // Fallback: verb-adjacent amount ("debited 500", "paid 1,200.00")
        Pattern.compile(
            "(?:debited|spent|paid|received|charged|credited|sent|withdrawn|transfer|transferred|deducted)\\s+(?:of|by|with|to|for)?\\s*(?:rs\\.?\\s*)?([0-9,]+(?:\\.[0-9]{1,2})?)"
        ).matcher(lower).let { m ->
            if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        return null
    }

    // Returns the 3–4 digit account/card suffix, or null if not found. Of a longer masked number
    // ("A/c XXX2123837") it's the last 4 digits, as accounts are matched by those.
    // Note: bare "-" is intentionally excluded — it falsely matched date separators (e.g. "22-May-2026").
    private fun extractAccountRef(lower: String): String? {
        val m = Pattern.compile(
            "(?i)(?:a/c|\\bac\\b|acct|acc|account|card|ending in|ending with|ending at|ending|ended with|ended|vpa|xx|\\*+|no\\.?)\\s*(?:no\\.?\\s*)?([xX*]*\\d{3,4})\\b" +
                "|${SmsFilterUtility.LONG_MASKED_ACCOUNT}"
        ).matcher(lower)
        if (!m.find()) return null
        val digits = (m.group(1) ?: m.group(2) ?: "").replace("[^0-9]".toRegex(), "")
        return digits.takeLast(4).takeIf { it.length >= 3 }
    }

    // ─── Special wallet parsers ───────────────────────────────────────────────────

    // ─── Comprehensive Indian digital wallet parser ───────────────────────────────
    // Covers Paytm, PhonePe, MobiKwik, FreeCharge, JioMoney, Airtel Money,
    // Ola Money, CRED, LazyPay, Simpl, Slice, Fampay, Apay, NeuCoins, and others.
    // Each wallet is identified by sender-ID substring OR body keyword — a single unified
    // code path (parseIndianWallet, below) instead of a dedicated parse function per wallet.
    private data class WalletDef(
        val ref: String,          // accountRef stored in DB (e.g. "PAYTM_WALLET")
        val displayName: String,  // human-readable name used in title
        val senderSubstrings: List<String> = emptyList(),   // substrings matched against UPPER sender ID
        val bodyKeywords: List<String> = emptyList(),       // substrings matched against lower body
        // Some wallets report their amount as "<number> <unit>" instead of the standard
        // currency-prefixed "Rs./INR/₹ <number>" (e.g. NeuCoins: "50 neucoins"). Set to the
        // exact regex alternation for that unit (e.g. "neucoin|neu\\s*coins?") to use
        // suffix-style amount extraction instead of the default prefix style.
        val amountUnitPattern: String? = null,
        // Overrides the generic ExpenseCategory.INCOME_OTHERS default for this wallet's
        // credit transactions (e.g. NeuCoins uses COINS since they're literally a coin/points
        // currency, not general wallet cash).
        val incomeCategory: ExpenseCategory? = null
    )

    private val INDIA_WALLETS = listOf(
        WalletDef("PAYTM_WALLET", "Paytm",
            listOf("PYTMBN", "PAYTMB", "PAYTMW", "PAYTM", "PYTM"),
            listOf("paytm wallet", "paytm balance", "paytm postpaid", "paytm cashback",
                   "your paytm", "into paytm")),
        WalletDef("PHONEPE_WALLET", "PhonePe",
            listOf("PHNEPE", "PHONPE", "PTAXIS", "YPHPE", "YPHONE"),
            listOf("phonepe wallet", "phone pe wallet", "phonepe cashback", "via phonepe")),
        WalletDef("MOBIKWIK_WALLET", "MobiKwik",
            listOf("MOBIKW", "MBKWIK", "ZSTLSE"),
            listOf("mobikwik", "mbikwik", "zip coins", "zipcoins", "via zip")),
        WalletDef("FREECHARGE_WALLET", "FreeCharge",
            listOf("FRECHG", "FREECHG", "FRCHRG"),
            listOf("freecharge wallet", "freecharge balance", "freecharge cashback")),
        WalletDef("JIOMONEY_WALLET", "JioMoney",
            listOf("JIOMNY", "JIOPAY", "JIOPMT"),
            listOf("jio money", "jiomoney", "jio wallet", "jio payment")),
        WalletDef("AIRTEL_WALLET", "Airtel Money",
            listOf("AIRTLM", "AIRMON", "AIRPAY", "AIRTLB"),
            listOf("airtel money", "airtel payments bank wallet", "airtel wallet",
                   "airtel pay", "airtel upi")),
        WalletDef("OLAMONEY_WALLET", "Ola Money",
            listOf("OLAMNY", "OLAPY", "OLAMON"),
            listOf("ola money", "ola postpaid", "ola wallet")),
        WalletDef("CRED_WALLET", "CRED",
            listOf("CREDPY", "CREDLT"),
            listOf("cred pay", "cred coins", "cred cashback", "cred wallet",
                   "cred upi", "credited to cred")),
        WalletDef("LAZYPAY_WALLET", "LazyPay",
            listOf("LAZYPY", "LAZPAY", "LAZYBE"),
            listOf("lazypay", "lazy pay")),
        WalletDef("SIMPL_WALLET", "Simpl",
            listOf("SIMPLP", "SIMPAY"),
            listOf("simpl wallet", "simpl pay", "simpl bill", "using simpl")),
        WalletDef("SLICE_WALLET", "Slice",
            listOf("SLICEC", "SLCPAY"),
            listOf("slice card", "slice account", "slice cashback", "slice wallet")),
        WalletDef("FAMPAY_WALLET", "FamPay",
            listOf("FAMPAY", "FAMAPP"),
            listOf("fampay", "fam card")),
        WalletDef("JUPITER_WALLET", "Jupiter",
            listOf("JUPMNY", "JUPTER"),
            listOf("jupiter wallet", "jupiter account", "jupiter upi")),
        WalletDef("FI_WALLET", "Fi Money",
            listOf("FIBANK", "FIMNYS"),
            listOf("fi money", "fi account", "fi wallet")),
        WalletDef("NIYO_WALLET", "Niyo",
            listOf("NIYOPB", "NIYOGL"),
            listOf("niyo wallet", "niyo account")),
        WalletDef("BHARATPE_WALLET", "BharatPe",
            listOf("BHARPE", "BRTPE"),
            listOf("bharatpe wallet", "bharatpe cashback")),
        WalletDef("OXIGEN_WALLET", "Oxigen",
            listOf("OXIGEN"),
            listOf("oxigen wallet", "oxigen money")),
        WalletDef("ITZCASH_WALLET", "ItzCash",
            listOf("ITZCSH"),
            listOf("itzcash wallet", "itzcash")),
        WalletDef("VODAFONEMPESA_WALLET", "Vodafone M-Pesa",
            listOf("VODMPS", "VMPESA"),
            listOf("m-pesa wallet", "mpesa wallet", "vodafone m-pesa")),
        WalletDef("POCKETAPP_WALLET", "Pockets by ICICI",
            listOf("ICICIP", "PKTAPP"),
            listOf("icici pockets", "pockets wallet")),
        WalletDef("ZOMATO_WALLET", "Zomato Money",
            listOf("ZOMATO"),
            listOf("zomato money", "zomato wallet")),
        WalletDef("PLUXEE_WALLET", "Pluxee",
            listOf("PLUXEE"),
            listOf("pluxee card", "pluxee meal", "pluxee wallet"),
            // Pluxee Meal Wallet top-ups are an employer-provided meal benefit, not salary/
            // cashback/rewards-points — Grants is the closest existing fit.
            incomeCategory = ExpenseCategory.GRANTS),
        WalletDef("APAY_WALLET", "Apay Wallet",
            bodyKeywords = listOf("apay wallet", "apay balance", "using apay")),
        WalletDef("NEUCOINS_WALLET", "NeuCoins",
            bodyKeywords = listOf("neucoin", "neucard"),
            amountUnitPattern = "neucoin|neu\\s*coins?",
            incomeCategory = ExpenseCategory.COINS),
    )

    /**
     * Public lookup so ensureAccountExists() (FinanceViewModel + SmsReceiver, which both
     * create the actual Account row from a parsed [SmsParsingResult.accountRef]) can create
     * a proper WALLET-type account with the correct display name for ANY wallet ref this
     * parser produces — including a brand-new/unlisted wallet caught by the generic
     * [parseGenericWalletCredit] fallback (ref prefixed "GENERIC_WALLET:"), whose display
     * name was extracted directly from the SMS body rather than needing a curated entry.
     */
    fun walletDisplayNameForRef(ref: String): String? {
        if (ref.startsWith("GENERIC_WALLET:")) return ref.removePrefix("GENERIC_WALLET:")
        return INDIA_WALLETS.firstOrNull { it.ref == ref }?.displayName
    }

    /**
     * The biller in "your Airtel Payments Bank NETC FASTag bill payment of Rs.100 is successful". It's who was
     * paid, not what paid: here the FASTag's issuer, whose name would otherwise read as the Airtel Money wallet.
     */
    private val PAID_BILLER_REGEX = Regex("\\byour\\s+(?:(?!\\b(?:from|using|via|with|through|for|towards|to|wallet|balance)\\b).){2,60}?\\s+bill\\s+payment\\b")

    private fun parseIndianWallet(cleanBody: String, lower: String, upperSender: String, smsTimestamp: Long?): SmsParsingResult? {
        val withoutBiller = PAID_BILLER_REGEX.replace(lower, " ")
        val wallet = INDIA_WALLETS.firstOrNull { w ->
            w.senderSubstrings.any { upperSender.contains(it) } ||
            w.bodyKeywords.any { withoutBiller.contains(it) }
        } ?: return null

        // Extract amount — suffix-style unit (e.g. "50 neucoins") for wallets that declare
        // one, otherwise the standard currency-prefixed "Rs./INR/₹ <number>" style.
        val amount = if (wallet.amountUnitPattern != null) {
            Pattern.compile("([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:${wallet.amountUnitPattern})", Pattern.CASE_INSENSITIVE)
                .let { p -> val m = p.matcher(cleanBody); if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null }
        } else {
            Pattern.compile(
                "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
                Pattern.CASE_INSENSITIVE
            ).let { p ->
                val m = p.matcher(cleanBody)
                if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null
            } ?: Pattern.compile(
                "([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:rs|inr)",
                Pattern.CASE_INSENSITIVE
            ).let { p ->
                val m = p.matcher(cleanBody)
                if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null
            }
        } ?: return null
        if (amount <= 0.0) return null

        // Determine type
        val type = when {
            lower.contains("debited") || lower.contains("deducted") ||
            lower.contains("paid") || lower.contains("spent") ||
            lower.contains("charged") || lower.contains("withdrawn") ||
            lower.contains("used") -> "EXPENSE"
            lower.contains("credited") || lower.contains("added") ||
            lower.contains("received") || lower.contains("cashback") ||
            lower.contains("refund") || lower.contains("reward") ||
            lower.contains("earn") -> "INCOME"
            else -> "EXPENSE"
        }

        // Extract payee/merchant for expense; or source for income
        val title: String = run {
            // UPI VPA handle
            Pattern.compile("\\b([a-zA-Z0-9.\\-_]+@[a-zA-Z0-9]{2,})\\b").matcher(cleanBody).let { m ->
                if (m.find()) return@run m.group(1) ?: "${wallet.displayName} Transfer"
            }
            // "at <Merchant>" or "to <Merchant>"
            val vendorMatcher = Pattern.compile(
                "(?:at|to|paid to|for|merchant)\\s+([A-Za-z][A-Za-z0-9 .\\-&]{2,}?)(?:\\s+on\\b|\\s*\\.\\s|\\s+via\\b|\\s*,|$)",
                Pattern.CASE_INSENSITIVE
            ).matcher(cleanBody)
            if (vendorMatcher.find()) {
                val raw = (vendorMatcher.group(1) ?: "").trim()
                    .split("\\s+".toRegex()).take(4).joinToString(" ") {
                        it.replaceFirstChar { c -> c.titlecase() }
                    }
                if (raw.length > 2) return@run raw
            }
            // "from <Source>" for income
            if (type == "INCOME") {
                val fromMatcher = Pattern.compile(
                    "(?:from)\\s+([A-Za-z][A-Za-z0-9 .\\-&]{2,}?)(?:\\s+on\\b|\\s*\\.\\s|$)",
                    Pattern.CASE_INSENSITIVE
                ).matcher(cleanBody)
                if (fromMatcher.find()) {
                    val raw = (fromMatcher.group(1) ?: "").trim()
                    if (raw.length > 2) return@run raw.split("\\s+".toRegex()).take(4)
                        .joinToString(" ") { it.replaceFirstChar { c -> c.titlecase() } }
                }
                return@run when {
                    lower.contains("cashback") -> "${wallet.displayName} Cashback"
                    lower.contains("refund")   -> "${wallet.displayName} Refund"
                    lower.contains("reward")   -> "${wallet.displayName} Reward"
                    else                       -> "${wallet.displayName} Credit"
                }
            }
            "${wallet.displayName} Transfer"
        }

        val category = when {
            lower.contains("cashback") || lower.contains("reward") -> ExpenseCategory.CASHBACK
            lower.contains("refund")                               -> ExpenseCategory.REFUNDS
            type == "INCOME"                                       -> wallet.incomeCategory ?: ExpenseCategory.INCOME_OTHERS
            // Route wallet-sourced expenses through the same merchant-keyword inference used
            // for regular bank SMS (e.g. "at BIG BASKET" -> Groceries), instead of always
            // defaulting to Shopping regardless of the actual merchant.
            else                                                   -> inferCategory(type, title, lower, amount)
        }

        // Extract appended wallet balance so the same "Balance Sync" snapshot mechanism used
        // for regular bank transactions also applies to wallets — e.g. "Payment of Rs.7.85
        // from Zomato Money Balance is successful. Updated balance: Rs. 0.00." must update the
        // wallet's tracked balance to 0.00, not just record the Rs.7.85 payment on its own.
        val walletBalance = Pattern.compile(
            "(?:avl|avail\\.?|available|updated|current|remaining)?\\s*\\bbal(?:ance)?\\b\\s*(?:is)?\\s*:?\\s*(?:inr|rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        ).let { pat -> val m = pat.matcher(cleanBody); if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null }

        return SmsParsingResult(
            title = title,
            amount = amount,
            category = category,
            type = type,
            accountRef = wallet.ref,
            parsedTimestamp = extractTimestampFromSms(cleanBody, smsTimestamp),
            availableBalance = walletBalance
        )
    }

    /**
     * Last-resort fallback for wallet-style "top-up" SMS from merchants/wallets not in the
     * curated [INDIA_WALLETS] list above. A fixed, curated list gives precise, correctly-
     * cased brand names ("PhonePe", not "Phonepe") and avoids false positives — but it can
     * never cover every wallet in existence, and that gap is exactly what silently dropped
     * a real Zomato Money credit before "Zomato Money" was added above. This fills the gap
     * generically: it extracts the wallet's name directly from the SMS body instead of
     * requiring a hardcoded entry, so a brand-new/unlisted wallet still becomes a real,
     * correctly-named account rather than being dropped entirely.
     *
     * Deliberately narrow to avoid misfiring on unrelated text: only matches the common
     * "added to <Wallet Name>" template (used by Zomato Money, Swiggy Money, BookMyShow
     * Wallet, and many others), and requires the captured name to start with a capital
     * letter (i.e. look like an actual proper noun/brand), not just any lowercase phrase
     * that happens to follow "to". Word order varies between merchants — Zomato phrases it
     * "Rs.X added to Name" (amount first), Swiggy phrases it "Added Rs.X to Name" (verb
     * first, amount in between) — so the trigger only requires the bare word "added"
     * somewhere in the message, and the name is captured from the nearest "to <Name>"
     * regardless of where the amount sits relative to it.
     */
    private fun parseGenericWalletCredit(cleanBody: String, lower: String, smsTimestamp: Long?): SmsParsingResult? {
        if (!lower.contains("added")) return null
        val amount = Pattern.compile("(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE)
            .let { p -> val m = p.matcher(cleanBody); if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null }
            ?: return null
        if (amount <= 0.0) return null
        // Case-SENSITIVE on purpose — the capital-letter requirement is what keeps this from
        // matching generic lowercase phrasing that isn't actually naming a wallet/brand.
        // An optional lowercase "your"/"the" filler word is skipped (not captured) since some
        // wallets phrase it "added to your Ola Money account" rather than bare "to Ola Money".
        val nameMatcher = Pattern.compile("\\bto\\s+(?:your\\s+|the\\s+)?([A-Z][a-zA-Z]+(?:\\s+[A-Z][a-zA-Z]+){0,2})\\b").matcher(cleanBody)
        if (!nameMatcher.find()) return null
        val walletName = (nameMatcher.group(1) ?: "").trim()
        if (walletName.length < 3) return null
        return SmsParsingResult(
            title = "$walletName Credit",
            amount = amount,
            category = ExpenseCategory.INCOME_OTHERS,
            type = "INCOME",
            accountRef = "GENERIC_WALLET:$walletName",
            parsedTimestamp = extractTimestampFromSms(cleanBody, smsTimestamp)
        )
    }

    // EPFO: passbook balance is the running total, not the transaction amount.
    // We extract the contribution amount as PROVIDENT_FUND income instead.
    private fun parseEpfoContribution(cleanBody: String, lower: String, smsTimestamp: Long?): SmsParsingResult? {
        if (!lower.contains("passbook balance") || !lower.contains("contribution")) return null
        val contribution = Pattern.compile(
            "contribution\\s+of\\s+(?:rs\\.?\\s*|inr\\s*)([0-9,]+(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE
        ).let { p -> val m = p.matcher(cleanBody); if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0 else 0.0 }
        if (contribution <= 0.0) return null
        val passbookBal = Pattern.compile(
            "passbook\\s+balance\\s+(?:against\\s+[^\\s]+\\s+)?is\\s+(?:rs\\.?\\s*)([0-9,]+(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE
        ).let { p -> val m = p.matcher(cleanBody); if (m.find()) m.group(1)?.replace(",", "")?.toDoubleOrNull() else null }
        val epfoLast4 = Pattern.compile("[A-Z]+\\*+([0-9]{4})\\b")
            .let { p -> val m = p.matcher(cleanBody); if (m.find()) m.group(1) else null }
        return SmsParsingResult(
            title = "PF Contribution", amount = contribution,
            category = ExpenseCategory.PROVIDENT_FUND, type = "INCOME",
            accountRef = epfoLast4,
            parsedTimestamp = extractTimestampFromSms(cleanBody, smsTimestamp),
            availableBalance = passbookBal
        )
    }

    // ─── Payee / title extraction ─────────────────────────────────────────────────

    // Trailing fraud-warning/opt-out boilerplate ("Not you? SMS BLOCK to..., Dial 1930 for
    // Cyber Fraud - Indian Bank") that several banks append after the real transaction info —
    // without cutting it off first, the vendor-name fallback below can wander into it and
    // return "Cyber Fraud" or similar nonsense instead of the actual payee. Matched
    // structurally rather than via a fixed phrase list: either the near-universal "Not you?"
    // rhetorical opener, or a short "call/dial/sms/contact/report ... <number>" call-to-action
    // (block/helpline/short-code), which covers phrasing this list can't enumerate in advance.
    private val PAYEE_BOILERPLATE_CUTOFF_REGEX = Regex(
        "\\bnot\\s+you\\b\\s*\\??|\\b(?:sms|call|dial|contact|report)\\b[^.]{0,30}?\\d{3,}",
        RegexOption.IGNORE_CASE
    )

    private fun stripTrailingBoilerplate(text: String): String {
        val m = PAYEE_BOILERPLATE_CUTOFF_REGEX.find(text)
        return if (m != null) text.substring(0, m.range.first).trimEnd() else text
    }

    // Bank-transfer credits laid out as "NEFT Cr-<IFSC>-<sender>-<beneficiary>-<reference>", e.g.
    // HDFC's "for NEFT Cr-ABCD0123456-SALARYPAYMENTFORNOV2 Acme Corp (India)-RAVI K-ABCDH00012345678":
    // the sender field is the payee (the beneficiary is the account holder). The code before it is
    // usually an 11-character IFSC, but any short alphanumeric code is accepted.
    private val BANK_TRANSFER_CREDIT_REGEX = Regex("\\b(?:NEFT|IMPS|RTGS)\\s*Cr-[A-Z0-9]{4,15}-([^-]+)-", RegexOption.IGNORE_CASE)

    // A salary remark the sender put in front of its name, spaced or run together
    // ("SALARYPAYMENTFORNOV2", "SALARY FOR NOVEMBER 2026", "SAL NOV26").
    private val SALARY_REMARK_PREFIX_REGEX = Regex(
        "^SAL(?:ARY)?\\s*(?:PAYMENT|PAY|CREDIT|CR)?\\s*(?:FOR\\s*)?(?:THE\\s*MONTH\\s*(?:OF\\s*)?)?" +
            "(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC)[A-Z]*\\s*\\d{0,4}\\s+",
        RegexOption.IGNORE_CASE
    )

    /**
     * The sender's name from a "NEFT/IMPS/RTGS Cr-<IFSC>-<sender>-..." credit, without a leading
     * salary remark and title-cased ("Acme Corp (India)"), or null for other layouts.
     * The employer's name stays the same every month, so learned categories and Merchant → Category
     * rules keep matching (the salary itself is still picked up from the body by inferCategory).
     */
    private fun bankTransferCreditPayee(body: String): String? {
        val cleanBody = body.replace("\\s+".toRegex(), " ").trim()
        val sender = BANK_TRANSFER_CREDIT_REGEX.find(cleanBody)?.groupValues?.get(1)?.trim() ?: return null
        val name = SALARY_REMARK_PREFIX_REGEX.replace(sender, "").trim().ifEmpty { sender }
        if (name.length < 3) return null
        val titled = Regex("(^|[\\s(/&.])([a-z])").replace(name.lowercase()) { it.groupValues[1] + it.groupValues[2].uppercase() }
        return if (titled.length <= 45) titled else titled.take(45).substringBeforeLast(' ')
    }

    /** A labelled payee, as in SBI Card's e-mandate SMS: "Details: Merchant: ANTHROPICCLAUDESUB SiHub ID: …". */
    private val LABELLED_MERCHANT_REGEX = Regex(
        "\\bmerchant(?:\\s+name)?\\s*:\\s*([a-z0-9][^,;:]*?)\\s*" +
            "(?:[,;]|\\.(?:\\s|$)|\\b(?:si[\\s-]?hub|trxn|txn|transaction|ref|date|time|amount|description|card)\\b|$)",
        RegexOption.IGNORE_CASE
    )

    /** The name in YONO's "debited … for transfer to My HDF Ac x1234", as the user saved it there. */
    private val TRANSFER_TO_ACCOUNT_REGEX = Regex("\\bfor\\s+transfer\\s+to\\s+([a-z][a-z0-9 .&'-]*?)\\s+(?:a/c|ac|acct|account)\\b", RegexOption.IGNORE_CASE)

    private val CASH_POINT_REGEX = Regex("\\bat\\s+(.+?)\\s*(?:\\b(?:on|from|using|via|dt|dated|ref|txn|transaction|bal|balance|avl|avbl|available)\\b|[.,;]|$)", RegexOption.IGNORE_CASE)

    /** "ATM - SBI Electronic City", or just "ATM Withdrawal" when the SMS doesn't say where. */
    private fun cashWithdrawalTitle(cleanBody: String): String {
        val place = CASH_POINT_REGEX.find(cleanBody)?.groupValues?.get(1).orEmpty().split(' ')
            // Machine numbers such as "S1BW000123" say nothing.
            .filter { word -> word.isNotEmpty() && word.none { it.isDigit() } && !word.equals("atm", ignoreCase = true) }
            .joinToString(" ") { word -> if (isBankCode(word)) word.uppercase() else word.lowercase().replaceFirstChar { it.titlecase() } }
        return if (place.length in 3..39) "ATM - $place" else "ATM Withdrawal"
    }

    private fun extractPayeeTitle(cleanBodyRaw: String, lowerBodyRaw: String, rawBodyRaw: String, type: String, bankName: String): String {
        val cleanBody = stripTrailingBoilerplate(cleanBodyRaw)
        val lowerBody = cleanBody.lowercase()
        val rawBody = stripTrailingBoilerplate(rawBodyRaw)

        if (type == "EXPENSE" && isCashWithdrawal(cleanBody)) return cashWithdrawalTitle(cleanBody)
        if (type == "EXPENSE") TRANSFER_TO_ACCOUNT_REGEX.find(cleanBody)?.groupValues?.get(1)?.takeIf { it.length in 3..45 }?.let { return it }

        // Priority 1: UPI VPA handle (e.g. jeeva@okaxis) — 1-char handles allowed since some
        // banks truncate the domain in the SMS (e.g. "7010629253@p.")
        Pattern.compile("\\b([a-zA-Z0-9.\\-_]+@[a-zA-Z0-9]{1,})\\b").matcher(cleanBody).let { m ->
            if (m.find()) return m.group(1) ?: ""
        }

        // A "Merchant: X" label names the payee outright; the preposition search below would find
        // "to your SBI Credit Card" first.
        LABELLED_MERCHANT_REGEX.find(cleanBody)?.groupValues?.get(1)?.trim()?.takeIf { it.length in 3..45 }?.let { name ->
            return name.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }
        }

        // Priority 2: the sender of a "NEFT/IMPS/RTGS Cr-<IFSC>-<sender>-..." credit — the generic
        // extraction below would read "for NEFT Cr-..." and give up, leaving "<bank> Transfer".
        if (type == "INCOME") bankTransferCreditPayee(cleanBody)?.let { return it }

        // Scrub noise: card/account refs, verb+amount pairs, standalone amounts, date strings
        var payeeBody = lowerBody
        payeeBody = payeeBody.replace("(?:spent on|from)\\s+(?:your\\s+)?(?:[a-zA-Z0-9\\s]+)?(?:card|credit card|debit card|acc|account|a/c|bank|acct)\\s*(?:a/c|acc|card)?\\s*(?:ending with|ending in|ending at|ending|ended with|ended|at|with)?\\s*[xX*\\s-]*\\d{3,4}".toRegex(), "")
        payeeBody = payeeBody.replace("(?:a/c|\\bac\\b)\\.?\\s*(?:no\\.?)?\\s*[xX*\\s-]*\\d{3,14}\\s*(?:debited|spent|paid|received|charged|credited|sent|withdrawn|transfer|transferred|deducted|has been|is)?".toRegex(), "")
        payeeBody = payeeBody.replace("(?:debited|credited|spent|paid|received|sent|withdrawn)\\s+(?:by|for|of)?\\s*(?:rs\\.?\\s*)?\\d+(?:\\.\\d+)?".toRegex(), "")
        // The "by <amount>" left once "A/C x5300 debited" is scrubbed above (SBI's "debited by 110.0 … trf to
        // <payee>"): its "by" would otherwise be read as the payee's preposition, giving "Trf To <payee>".
        payeeBody = payeeBody.replace("\\bby\\s+(?:rs\\.?\\s*|inr\\s*)?\\d[\\d,]*(?:\\.\\d+)?".toRegex(), "")
        payeeBody = payeeBody.replace("(?:rs\\.?\\s*)?\\d+(?:\\.\\d+)?".toRegex(), "")
        payeeBody = payeeBody.replace("on\\s+date\\s+[a-zA-Z0-9/.-]+".toRegex(), "")
        payeeBody = payeeBody.replace("dated\\s+[a-zA-Z0-9/.-]+".toRegex(), "")

        // Extract vendor name via prepositions (most-specific to least-specific)
        var title = ""
        val vendorMatcher = Pattern.compile(
            "(?:transferred to|received from|spent on|paid to|transfer to|trf to|towards|merchant|info:|credited by|by|from|for|at|to)\\s+([a-zA-Z0-9\\s\\.\\-\\'&_]+)"
        ).matcher(payeeBody)
        if (vendorMatcher.find()) {
            val raw = vendorMatcher.group(1)?.trim() ?: ""
            // "rrn"/"utr" (reference number labels banks tack on right after the payee name,
            // e.g. "to P UMMAR SHAFFI.RRN 621702128345") must be treated as hard boundaries
            // too, otherwise the reference-number text bleeds into the payee title. "for" is
            // deliberately NOT a boundary here — it legitimately appears inside real business
            // names (e.g. "MS NEHA PG FOR LADIES"), and by this point card/amount/date noise
            // has already been scrubbed above, so a trailing "for <reason>" is uncommon enough
            // that keeping the fuller name is the safer default.
            val parts = raw.split("\\b(on|by|using|with|via|against|card|account|txn|ref|refno|ref\\.no|rrn|utr|dated|at|transfer|if|call|dial|contact|help|link|click|visit|balance|bal|limit|avl|upi)\\b".toRegex())
            title = parts.firstOrNull()?.trim() ?: ""
        }
        title = title.replace("\\d+".toRegex(), "").trimEnd('.', ',', ':', ';').trim()

        // Fallback: payment channel + mobile number (IMPS/NEFT/RTGS/UPI)
        if (title.isEmpty() || title.length <= 2 || title.lowercase() in listOf("merchant store", "bank transfer")) {
            val mobile = Pattern.compile("\\b(?:linked\\s+)?mobile\\s*([0-9xX*]{5,15})\\b", Pattern.CASE_INSENSITIVE)
                .let { p -> val m = p.matcher(rawBody); if (m.find()) "Mobile " + m.group(1) else "" }
            val mode = when {
                rawBody.lowercase().contains("imps") -> "IMPS"
                rawBody.lowercase().contains("neft") -> "NEFT"
                rawBody.lowercase().contains("rtgs") -> "RTGS"
                rawBody.lowercase().contains("upi")  -> "UPI"
                else -> ""
            }
            title = when {
                mode.isNotEmpty() && mobile.isNotEmpty() -> "$mode - $mobile"
                mode.isNotEmpty()                        -> "$mode Transfer"
                mobile.isNotEmpty()                      -> mobile
                else                                     -> ""
            }
        }

        if (title.isEmpty() || title.length > 45 || title.length <= 2) {
            return if (type == "EXPENSE") "Merchant Store" else "$bankName Transfer"
        }
        // Title-case plain names; keep mode strings (IMPS, UPI, etc.) and mobile numbers as-is
        if ("Mobile" !in title && "IMPS" !in title && "NEFT" !in title && "RTGS" !in title && "UPI" !in title) {
            title = title.split(" ").filter { it.isNotEmpty() }
                .joinToString(" ") { w -> w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } }
        }
        return title
    }

    // ─── Category inference ───────────────────────────────────────────────────────

    /** Fruit-shop chains (Pazhamudhir Cholai and its spellings in bank SMS). */
    private val FRUIT_SHOP_NAMES = listOf("palamuthir", "pazhamudhir", "pazhamudir", "pazhamuthir", "palamudhir", "palamudir")

    /** Ola as a word ("OLA CABS", "Olacabs"), not the letters inside a longer name such as "PALAMUTHIRCHOLAI". */
    private val OLA_WORD_REGEX = Regex("\\bola(?:cabs?)?\\b")

    /** The part of Bengaluru, in the names of the shops there. */
    private val ELECTRONIC_CITY_REGEX = Regex("\\belectronics?\\s*city\\b")

    private fun inferCategory(type: String, titleText: String, lowerBody: String, amount: Double): ExpenseCategory {
        val t = titleText.lowercase()
        if (type == "INCOME") return when {
            lowerBody.contains("refund") || t.contains("refund")     -> ExpenseCategory.REFUNDS
            t.contains("cashback") || lowerBody.contains("cashback") -> ExpenseCategory.CASHBACK
            lowerBody.contains("upi") || lowerBody.contains("vpa") || t.contains("upi") || t.contains("@") -> ExpenseCategory.UPI
            t.contains("pocket money") || t.contains("allowance")   -> ExpenseCategory.INCOME_OTHERS
            lowerBody.contains("salary") || t.contains("salary")    -> ExpenseCategory.SALARY
            t.contains("dividend") || lowerBody.contains("dividend") -> ExpenseCategory.DIVIDEND
            t.contains("interest") || lowerBody.contains("interest") -> ExpenseCategory.INTEREST
            t.contains("provident fund") || t.contains("epf") || lowerBody.contains("provident fund") -> ExpenseCategory.PROVIDENT_FUND
            t.contains("coin") || lowerBody.contains("coin")         -> ExpenseCategory.COINS
            t.contains("coupon") || lowerBody.contains("coupon")     -> ExpenseCategory.COUPONS
            t.contains("reward") || lowerBody.contains("reward")     -> ExpenseCategory.REWARDS
            t.contains("sale") || lowerBody.contains("sale")         -> ExpenseCategory.SALE
            t.contains("rental") || t.contains("rent received") || lowerBody.contains("house rent") -> ExpenseCategory.RENTAL
            t.contains("grant") || lowerBody.contains("grant")       -> ExpenseCategory.GRANTS
            t.contains("borrow") || lowerBody.contains("borrow")     -> ExpenseCategory.BORROWED_MONEY
            t.contains("reimburse") || lowerBody.contains("reimburse") -> ExpenseCategory.REIMBURSEMENT
            else                                                     -> ExpenseCategory.INCOME_OTHERS
        }
        return when {
            // Cash isn't spent on what its ATM is named after ("Electronic City").
            isCashWithdrawal(lowerBody) -> ExpenseCategory.OTHERS

            // Fruit-shop chains, checked first: "PALAMUTHIRCHOLAI" contains "ola" and used to be filed under Transport.
            FRUIT_SHOP_NAMES.any { t.contains(it) } -> ExpenseCategory.FRUITS

            t.contains("tea") || t.contains("stall") || t.contains("cafe") ||
                (amount == 10.0 || amount == 12.0 || amount == 15.0 || amount == 18.0
                || amount == 20.0) -> ExpenseCategory.SOFT_HOT_DRINKS

            t.contains("starbucks") || t.contains("mcdonald") || t.contains("swiggy") ||
                t.contains("zomato") || t.contains("food") || t.contains("restaurant") ||
                t.contains("eats") || t.contains("pizza") || t.contains("hotel") ||
                t.contains("domino") || t.contains("kfc") || t.contains("burger king") ||
                t.contains("subway") || t.contains("dunzo") ||
                lowerBody.contains("canteen") || lowerBody.contains("bakery") -> ExpenseCategory.FOOD

            t.contains("gas") || t.contains("petrol") || t.contains("fuel") || t.contains("agencies") || lowerBody.contains("bunk") -> ExpenseCategory.FUEL

            t.contains("loan") || t.contains("debt") || t.contains("emi") ||
                t.contains("credila") || lowerBody.contains("repayment") -> ExpenseCategory.DEBT

            t.contains("nike") || t.contains("adidas") || t.contains("shoes") ||
                t.contains("footwear") || t.contains("bata") -> ExpenseCategory.SHOES

            t.contains("clothes") || t.contains("fashion") || t.contains("clothing") ||
                t.contains("zara") || t.contains("readymade") || t.contains("apparel") ||
                t.contains("trends") || t.contains("zudio") || t.contains("levi's") ||
                t.contains("raymond") || t.contains("texttile") ||
                t.contains("myntra") || t.contains("ajio") || t.contains("westside") ||
                t.contains("pantaloons") || t.contains("lifestyle") || t.contains("shoppers stop") ||
                t.contains("max fashion") -> ExpenseCategory.CLOTHES

            t.contains("walmart") || t.contains("blinkit") || t.contains("zepto") ||
                t.contains("mart") || t.contains("dmart") || t.contains("bigbasket") || t.contains("big basket") ||
                t.contains("grocery") || t.contains("departmental") ||
                t.contains("reliance fresh") || t.contains("reliance smart") ||
                t.contains("big bazaar") || t.contains("spencer") || t.contains("star bazaar") ||
                t.contains("nature's basket") || t.contains("easyday") ||
                (t.contains("store") && !t.contains("playstore") && !t.contains("play store")) ||
                lowerBody.contains("supermarket") -> ExpenseCategory.GROCERIES

            t.contains("uber") || t.contains("lyft") || OLA_WORD_REGEX.containsMatchIn(t) ||
                t.contains("rapido") || t.contains("taxi") || t.contains("cab") ||
                t.contains("metro") || lowerBody.contains("transit") -> ExpenseCategory.TRANSPORT

            t.contains("parking") || t.contains("toll") || t.contains("fastag") -> ExpenseCategory.PARKING_TOLLS

            t.contains("amazon") || t.contains("flipkart") ||
                (t.contains("electro") && !ELECTRONIC_CITY_REGEX.containsMatchIn(t)) ||
                t.contains("techno") || t.contains("croma") ||
                t.contains("reliance digital") || t.contains("vijay sales") || t.contains("poorvika") || t.contains("asspl") -> ExpenseCategory.ELECTRONICS

            t.contains("electric") || t.contains("water") || t.contains("utility") ||
                t.contains("bill") || t.contains("recharge") || t.contains("netflix") ||
                t.contains("broadband") || t.contains("club") || t.contains("payments") ||
                t.contains("airtel") || t.contains("jio") || lowerBody.contains("insurance") ||
                lowerBody.contains("mobile bill") -> ExpenseCategory.BILLS

            t.contains("movie") || t.contains("cinema") || t.contains("steam") ||
                t.contains("spotify") || t.contains("pub") || t.contains("bar") ||
                t.contains("concert") || t.contains("game") ||
                t.contains("playstore") || t.contains("play store") || t.contains("theatre") ||
                t.contains("pvr") || t.contains("inox") || t.contains("cinepolis") ||
                t.contains("bookmyshow") -> ExpenseCategory.ENTERTAINMENT

            t.contains("shopping") || t.contains("mall") -> ExpenseCategory.SHOPPING

            t.contains("hospital") || t.contains("pharmacy") || t.contains("medical") ||
                t.contains("doctor") || t.contains("clinic") || lowerBody.contains("medicine") ||
                t.contains("apollo pharmacy") || t.contains("medplus") || t.contains("netmeds") ||
                t.contains("pharmeasy") || t.contains("1mg") -> ExpenseCategory.HEALTHCARE

            t.contains("school") || t.contains("college") || t.contains("tuition") ||
                t.contains("education") || t.contains("book") || t.contains("course") -> ExpenseCategory.EDUCATION

            t.contains("zerodha") || t.contains("groww") || t.contains("indmoney") || t.contains("invest") || t.contains("trading")-> ExpenseCategory.INVESTMENT

            t.contains("mutual fund") || t.contains("mutualfund") -> ExpenseCategory.MUTUAL_FUND

            t.contains("redbus") || t.contains("irctc") || t.contains("travel") -> ExpenseCategory.TRAVEL

            t.contains("protein") || t.contains("powder") || t.contains("supplement") ||
                t.contains("whey") || t.contains("nutrition") || t.contains("gym") ||
                t.contains("fitness") || t.contains("workout") || t.contains("decathlon") -> ExpenseCategory.GYM

            t.contains("nykaa") || t.contains("salon") || t.contains("saloon") || t.contains("parlour") || t.contains("spa") -> ExpenseCategory.BEAUTY

            t.contains("donation") || t.contains("donate") || t.contains("charity") || t.contains("ngo") -> ExpenseCategory.DONATION

            t.contains("fruit") || t.contains("market") || t.contains("banana") ||
                t.contains("vegetable") || t.contains("veggies") -> ExpenseCategory.FRUITS

            t.contains("bike") || t.contains("motorcycle") || t.contains("two wheeler") ||
                t.contains("garage") || t.contains("automobile") || t.contains("mechanic") ||
                t.contains("royal enfield") || t.contains("RE bike") ||
                t.contains("water wash") -> ExpenseCategory.BIKE

            t.contains("gift") || t.contains("gifting") || t.contains("friend") ||
                t.contains("shagun") || t.contains("giftcard") -> ExpenseCategory.GIFTING_FRIENDS

            else -> ExpenseCategory.OTHERS
        }
    }

    private fun extractTimestampFromSms(body: String, referenceTimestamp: Long? = null): Long? {
        val lower = body.lowercase()

        // Some SMS mention an unrelated future date alongside the real transaction — most
        // commonly wallet "balance expiry" T&C text ("This balance expires on 21 Aug 2026.")
        // that has nothing to do with when the credit actually happened. Skip any date match
        // whose nearby preceding context names it as an expiry/validity date rather than the
        // actual transaction date, so those messages fall through (return null) and the
        // caller uses the real SMS-received time instead.
        fun isExpiryContextDate(matchStart: Int): Boolean {
            val ctxStart = maxOf(0, matchStart - 30)
            val ctx = body.substring(ctxStart, matchStart).lowercase()
            return ctx.contains("expir") || ctx.contains("valid till") || ctx.contains("valid until") ||
                ctx.contains("valid upto") || ctx.contains("valid up to")
        }

        // Match formats DD-MM-YYYY, DD/MM/YYYY, DD-MM-YY, DD/MM/YY
        val datePattern = Pattern.compile("\\b(\\d{1,2})[-/](\\d{1,2})[-/](\\d{2,4})\\b")
        val matcher = datePattern.matcher(body)
        
        var day = -1
        var month = -1
        var year = -1
        
        var matchedNumericDate = false
        while (matcher.find()) {
            if (isExpiryContextDate(matcher.start())) continue
            day = matcher.group(1)?.toIntOrNull() ?: -1
            month = matcher.group(2)?.toIntOrNull() ?: -1
            val rawYear = matcher.group(3)?.toIntOrNull() ?: -1
            year = if (rawYear in 0..99) rawYear + 2000 else rawYear
            matchedNumericDate = true
            break
        }
        if (!matchedNumericDate) {
            // Match formats DD-MMM-YYYY or DD-MMM-YY e.g. 29-May-2026 or 15-May-26
            val textMonthPattern = Pattern.compile("\\b(\\d{1,2})[-/\\s]?(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[-/\\s]?(\\d{2,4})\\b", Pattern.CASE_INSENSITIVE)
            val textMatcher = textMonthPattern.matcher(body)
            while (textMatcher.find()) {
                if (isExpiryContextDate(textMatcher.start())) continue
                day = textMatcher.group(1)?.toIntOrNull() ?: -1
                val mStr = textMatcher.group(2)?.lowercase() ?: ""
                month = when (mStr) {
                    "jan" -> 1
                    "feb" -> 2
                    "mar" -> 3
                    "apr" -> 4
                    "may" -> 5
                    "jun" -> 6
                    "jul" -> 7
                    "aug" -> 8
                    "sep" -> 9
                    "oct" -> 10
                    "nov" -> 11
                    "dec" -> 12
                    else -> -1
                }
                val rawYear = textMatcher.group(3)?.toIntOrNull() ?: -1
                year = if (rawYear in 0..99) rawYear + 2000 else rawYear
                break
            }
        }
        
        if (day in 1..31 && month in 1..12 && year >= 2000) {
            val refCal = java.util.Calendar.getInstance()
            if (referenceTimestamp != null) {
                refCal.timeInMillis = referenceTimestamp
            }
            var hour = refCal.get(java.util.Calendar.HOUR_OF_DAY)
            var minute = refCal.get(java.util.Calendar.MINUTE)
            var second = refCal.get(java.util.Calendar.SECOND)
            
            // Match formats HH:MM:SS, HH:MM, HH.MM AM/PM — but a bare "H.MM" (period, no
            // seconds, no am/pm) is indistinguishable from a plain 2-decimal money amount
            // like "7.00", which was being misread as time 07:00 (amount and time share the
            // exact same shape). Colon-separated times are unambiguous (amounts never use
            // ":") so always allowed; period-separated times are only trusted when they carry
            // extra evidence they're really a clock time (a seconds group, or an am/pm
            // marker) — otherwise we fall through and keep the actual SMS-received time.
            val timePattern = Pattern.compile(
                "\\b(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*(am|pm)?\\b" +
                "|\\b(\\d{1,2})\\.(\\d{2})(?:\\.(\\d{2})|\\s*(am|pm))\\b",
                Pattern.CASE_INSENSITIVE
            )
            val timeMatcher = timePattern.matcher(body)
            if (timeMatcher.find()) {
                val colonMatched = timeMatcher.group(1) != null
                var h = (if (colonMatched) timeMatcher.group(1) else timeMatcher.group(5))?.toIntOrNull() ?: 12
                val m = (if (colonMatched) timeMatcher.group(2) else timeMatcher.group(6))?.toIntOrNull() ?: 0
                val s = (if (colonMatched) timeMatcher.group(3) else timeMatcher.group(7))?.toIntOrNull() ?: 0
                val ampm = (if (colonMatched) timeMatcher.group(4) else timeMatcher.group(8))?.lowercase()
                
                if (ampm != null) {
                    if (ampm == "pm" && h < 12) h += 12
                    if (ampm == "am" && h == 12) h = 0
                }
                if (h in 0..23 && m in 0..59 && s in 0..59) {
                    hour = h
                    minute = m
                    second = s
                }
            }
            
            try {
                val cal = java.util.Calendar.getInstance()
                cal.set(java.util.Calendar.YEAR, year)
                cal.set(java.util.Calendar.MONTH, month - 1)
                cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                cal.set(java.util.Calendar.MINUTE, minute)
                cal.set(java.util.Calendar.SECOND, second)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            } catch (e: Exception) {
                // fall through
            }
        }
        return null
    }

    fun getReferenceNumber(body: String?): String? {
        if (body == null) return null
        val patterns = listOf(
            "\\bupi\\s*ref(?:erence)?(?:\\s*no)?[:\\s-]+([a-z0-9]+)\\b",
            "\\bref(?:erence)?\\s*(?:no|num|number)?\\.?\\s*[:\\s-]+([a-z0-9]+)\\b",
            "\\bref\\.\\s*(?:no|num|number)\\.?\\s*[:\\s-]+([a-z0-9]+)\\b",   // "Trxn. Ref. No.: 123456789012"
            "\\btxn(?:\\s*id)?[:\\s-]+([a-z0-9]+)\\b",
            "\\btransaction\\s*id[:\\s-]+([a-z0-9]+)\\b",
            "\\bimps[:\\s-/]+([a-z0-9]+)\\b",
            "\\bref\\.([a-z0-9]+)\\b",
            // "UPI 1234567890" / "IMPS 1234567890" — payment-channel keyword directly followed by
            // a long numeric ref (≥8 digits) with no "Ref" keyword between them.
            "\\b(?:upi|imps|neft|rtgs)\\s+([0-9]{8,})\\b"
        )
        
        for (patStr in patterns) {
            val pattern = Pattern.compile(patStr, Pattern.CASE_INSENSITIVE)
            val matcher = pattern.matcher(body)
            while (matcher.find()) {
                // A real reference has digits; without that check "txn from ..." gave the reference "from",
                // and two different payments worded alike were taken for the same one.
                val ref = matcher.group(1)?.trim() ?: continue
                if (ref.length >= 3 && ref.any { it.isDigit() }) return ref
            }
        }
        return null
    }

    /**
     * Detects bank available balance / balance notification SMS messages.
     * Patterns:
     *   "Avail Bal in A/c xxx300: Rs.3393.08 CR -SBI"
     *   "Your Balance in account no. ending with 9553 is Rs. 0.12 -HDFC BANK"
     */
    private fun tryParseBalanceUpdate(cleanBody: String, lowerBody: String, senderId: String?, smsTimestamp: Long?): SmsParsingResult? {

        // ── Credit Card Summary SMS (checked FIRST, before generic isBalanceSms guard) ──────
        // Some CC Summary formats lack "ending with"/"a/c" so they fail the generic guard.
        // Always route them here when all three key phrases are present.
        // e.g. "HDFC BANK Credit Card Summary: Total Credit Limit: Rs. 2,00,000.
        //       Available Credit Limit: Rs. 1,50,000. Total Outstanding Balance: Rs. 50,000."
        val isCcSummaryBody = lowerBody.contains("credit card") && (
            lowerBody.contains("total outstanding balance") ||
            lowerBody.contains("outstanding balance") ||
            lowerBody.contains("outstanding bal")
        )
        if (isCcSummaryBody) {
            // Use [^0-9]* to skip any currency prefix (Rs., ₹, INR, invisible chars, etc.)
            val outstandingPat = Pattern.compile(
                "(?:total\\s+)?outstanding\\s+(?:balance|bal)[^0-9]*([0-9,]+(?:\\.[0-9]{1,2})?)",
                Pattern.CASE_INSENSITIVE
            )
            val outstandingMatcher = outstandingPat.matcher(cleanBody)
            val outstanding = if (outstandingMatcher.find())
                outstandingMatcher.group(1)?.replace(",", "")?.toDoubleOrNull() else null

            val availLimitPat = Pattern.compile(
                "available\\s+credit\\s+limit[^0-9]*([0-9,]+(?:\\.[0-9]{1,2})?)",
                Pattern.CASE_INSENSITIVE
            )
            val availLimitMatcher = availLimitPat.matcher(cleanBody)
            val availCreditLimit = if (availLimitMatcher.find())
                availLimitMatcher.group(1)?.replace(",", "")?.toDoubleOrNull() else null

            val totalLimitPat = Pattern.compile(
                "total\\s+credit\\s+limit[^0-9]*([0-9,]+(?:\\.[0-9]{1,2})?)",
                Pattern.CASE_INSENSITIVE
            )
            val totalLimitMatcher = totalLimitPat.matcher(cleanBody)
            val totalCreditLimit = if (totalLimitMatcher.find())
                totalLimitMatcher.group(1)?.replace(",", "")?.toDoubleOrNull() else null

            val refPat = Pattern.compile(
                "(?:ending\\s+with|ending\\s+in|ending)\\s*[*xX\\s]*([0-9]{3,4})",
                Pattern.CASE_INSENSITIVE
            )
            val refMatcher = refPat.matcher(cleanBody)
            val ccRef = if (refMatcher.find()) refMatcher.group(1) else null

            // Return CC Summary result whenever we can identify the account or limits.
            // If outstandingPat couldn't match directly, derive outstanding from the two limits
            // (Total Limit - Available Limit) which are more reliably parsed.
            val effectiveOutstanding = outstanding
                ?: if (totalCreditLimit != null && availCreditLimit != null)
                    totalCreditLimit - availCreditLimit
                   else null
            if (ccRef != null || totalCreditLimit != null) {
                return SmsParsingResult(
                    title = "CC Summary",
                    amount = effectiveOutstanding ?: 0.0,
                    category = ExpenseCategory.INCOME_OTHERS,
                    type = "INCOME",
                    accountRef = ccRef,
                    parsedTimestamp = extractTimestampFromSms(cleanBody, smsTimestamp),
                    isBalanceUpdate = true,
                    availableBalance = if (effectiveOutstanding != null) -effectiveOutstanding else null,
                    availableLimit = availCreditLimit,
                    totalCreditLimit = totalCreditLimit
                )
            }
        }

        // Generic balance SMS guard — applies only to non-CC-Summary paths below
        val isBalanceSms =
            lowerBody.contains("avail bal") ||
            lowerBody.contains("avail. bal") ||
            lowerBody.contains("available bal") ||
            lowerBody.contains("available balance") ||
            lowerBody.contains("your balance") ||
            (lowerBody.contains("balance") && (
                lowerBody.contains("a/c") || lowerBody.contains("account no") ||
                lowerBody.contains("account number") || lowerBody.contains("ending with")
            )) ||
            (lowerBody.contains(" bal ") && lowerBody.contains("a/c"))
        if (!isBalanceSms) return null

        // ── Transaction SMS with appended balance info — NOT a pure balance update ──────
        // Any debit/credit/transfer keyword means this is a real transaction;
        // the "Avl bal" is just post-transaction info appended by the bank.
        // Let the main parser handle it — it will extract both the transaction AND the balance.
        // "added" covers wallet top-up SMS (e.g. "Rs.7.14 added to Zomato Money... This
        // balance expires on...") which otherwise looked identical to a pure balance
        // snapshot (mentions "balance" + "ending with") and got silently misrouted here
        // instead of reaching the wallet parser as the real credit transaction it is.
        // "sent"/"paid"/"withdrawn"/"spent"/"deducted" cover UPI "Sent Rs.X ... to PAYEE.
        // Avl Bal Rs.Y" SMS, which were previously missing here and got wrongly swallowed
        // as a pure balance update instead of also creating the underlying EXPENSE.
        val hasTransactionAction = lowerBody.contains("deposited") ||
            lowerBody.contains("credited") ||
            lowerBody.contains("debited") ||
            lowerBody.contains("transferred") ||
            lowerBody.contains("added") ||
            lowerBody.contains("sent") ||
            lowerBody.contains("paid") ||
            lowerBody.contains("withdrawn") ||
            lowerBody.contains("spent") ||
            lowerBody.contains("deducted") ||
            lowerBody.contains("received")
        if (hasTransactionAction) return null

        val allPairs = mutableListOf<Pair<String, Double>>()

        // Multi-account format: "XXXXXX1234 INR 2204.092Cr, XXXXXXX5678 INR 100Cr"
        val multiAccPattern = Pattern.compile(
            "[xX*]{2,}(\\d{3,14})\\s+(?:inr|rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,3})?)",
            Pattern.CASE_INSENSITIVE
        )
        val multiMatcher = multiAccPattern.matcher(cleanBody)
        while (multiMatcher.find()) {
            val ref = multiMatcher.group(1)?.takeLast(4) ?: continue
            val bal = multiMatcher.group(2)?.replace(",", "")?.toDoubleOrNull() ?: continue
            allPairs.add(ref to bal)
        }

        // Standard single-account format: "a/c xxx300: Rs.3393.08" / "ending with 1234 is Rs. 0.12"
        if (allPairs.isEmpty()) {
            val amtPattern = Pattern.compile(
                "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,3})?)",
                Pattern.CASE_INSENSITIVE
            )
            val amtMatcher = amtPattern.matcher(cleanBody)
            var balance = if (amtMatcher.find()) amtMatcher.group(1)?.replace(",", "")?.toDoubleOrNull() else null
            // Fallback: amount without currency symbol, e.g. "is 10,000.12" or ": 10,000.12"
            // Only trigger when amount has Indian comma-format (e.g. 1,000 or 10,000.12) to avoid false matches on years/dates.
            if (balance == null) {
                val noCurrPat = Pattern.compile(
                    "(?:is|:)\\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\\.[0-9]{1,2})?)",
                    Pattern.CASE_INSENSITIVE
                )
                val noCurrMatcher = noCurrPat.matcher(cleanBody)
                if (noCurrMatcher.find()) balance = noCurrMatcher.group(1)?.replace(",", "")?.toDoubleOrNull()
            }
            if (balance == null) return null

            val refPattern = Pattern.compile(
                "(?:a/c|acc|account|ending\\s*with|no\\.?\\s*ending|ending)\\s*[xXx*\\s-]*([0-9]{3,4})\\b",
                Pattern.CASE_INSENSITIVE
            )
            val refMatcher = refPattern.matcher(cleanBody)
            val accountRef = if (refMatcher.find()) refMatcher.group(1)?.replace("[^0-9]".toRegex(), "") else extractAccountRef(lowerBody)
            if (accountRef == null) return null
            allPairs.add(accountRef to balance)
        }

        if (allPairs.isEmpty()) return null

        val (firstRef, firstBal) = allPairs.first()
        val parsedTime = extractTimestampFromSms(cleanBody, smsTimestamp)

        // "As of yesterday" / "as on yesterday" balance SMS:
        // The reported balance is the closing balance of the PREVIOUS day, not today.
        // Pin the timestamp to 23:59:59 of that date so the baseline sits at the
        // very end of yesterday — today's transactions are unaffected and account
        // correctly from this balance onward.
        val isYesterdayBalance = lowerBody.contains("as on yesterday") ||
            lowerBody.contains("as of yesterday") ||
            lowerBody.contains("yesterday")

        val effectiveTime: Long? = if (isYesterdayBalance) {
            val cal = java.util.Calendar.getInstance()
            when {
                parsedTime != null -> {
                    // extractTimestampFromSms already found yesterday's date in the body — just fix the time.
                    cal.timeInMillis = parsedTime
                }
                smsTimestamp != null -> {
                    // No date in body; roll back one day from the SMS receive time.
                    cal.timeInMillis = smsTimestamp
                    cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
                }
                else -> {
                    // Fallback: roll back one day from now.
                    cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
                }
            }
            cal.set(java.util.Calendar.HOUR_OF_DAY, 23)
            cal.set(java.util.Calendar.MINUTE, 59)
            cal.set(java.util.Calendar.SECOND, 59)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } else {
            parsedTime
        }

        return SmsParsingResult(
            title = "Balance Update",
            amount = firstBal,
            category = ExpenseCategory.INCOME_OTHERS,
            type = "INCOME",
            accountRef = firstRef,
            parsedTimestamp = effectiveTime,
            isBalanceUpdate = true,
            availableBalance = firstBal,
            allBalancePairs = allPairs
        )
    }
}
