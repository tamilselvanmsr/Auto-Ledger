package com.example.utils

import android.util.Log
import java.util.regex.Pattern

object SmsFilterUtility {
    private const val TAG = "SmsFilterUtility"

    // 1. Mandatory transaction inclusion keywords — single source of truth, also used by
    // SmsParser.hasTransactionKeywords() and the Auto-Scan Hub's reference card so all three
    // can never drift out of sync with each other again. "charged" (a card charge), not "charge":
    // "charge" also matched fee warnings ("Avoid non-maintenance charges by maintaining…"), which
    // then came in as an expense of whatever amount the alert mentioned.
    val INCLUSION_KEYWORDS = listOf(
        "debited", "credited", "spent", "received", "deducted", "sent", "paid",
        "withdrawn", "withdrew", "transfer", "payment", "charged", "txn", "refund", "deposited",
        "salary", "autopay", "auto-pay", "added"
    )

    // 2. Strict exclusion keywords (including loan offers, credit line/load spam, and pre-approved/eligibility promos)
    // Matched as words, not as letters inside a longer one: "emi" is also in "premium", "load" in
    // "download" and "due" in "residue", which dropped real payments mentioning those.
    private val EXCLUSION_REGEX = Regex(
        "\\b(?:(?:over)?dues?|emis?|\\w*loans?|otps?|\\w*mandates?|(?:pre|re|up)?load(?:s|ed|ing)?|eligibility|apply|\\w*approved)(?![a-z])"
    )

    // A completed charge under an e-mandate: "Rs.2,399.00 has been debited to your SBI Credit Card XX1234
    // against recurring e-mandate registered by you… Manage E-mandate at… TnC apply". For these only, "mandate"
    // and the "TnC apply" footer don't count as exclusion words; every other exclusion word still does.
    private val COMPLETED_MANDATE_CHARGE_REGEX = Regex(
        "(?<!\\bbe )(?<!\\bnot )\\b(?:debited|charged|deducted|paid|spent)\\b.{0,120}?" +
            "\\b(?:against|towards|for|via|through|under|per)\\b.{0,40}?mandate"
    )
    private val FAILED_CHARGE_REGEX = Regex(
        "\\b(?:declined|failed|unsuccessful|rejected|insufficient)\\b|\\bnot\\s+(?:be(?:en)?\\s+)?(?:debited|charged|deducted|paid)\\b"
    )
    private val MANDATE_WORDING_REGEX = Regex(
        "\\w*mandates?\\b|\\b(?:t\\s?(?:&|n|and)\\s?cs?|terms(?:\\s+(?:&|and)\\s+conditions)?)\\s+apply\\b"
    )

    private fun isCompletedMandateCharge(lowerBody: String): Boolean =
        COMPLETED_MANDATE_CHARGE_REGEX.containsMatchIn(lowerBody) && !FAILED_CHARGE_REGEX.containsMatchIn(lowerBody)

    /**
     * An account or card number that shows more than its last 4 digits after the mask: "A/c XXX2123837".
     * Only after an account word and with a mask, so that phone and reference numbers don't count.
     */
    internal const val LONG_MASKED_ACCOUNT = "(?:a/c|\\bac\\b|acct|acc|account|card)\\.?\\s*(?:no\\.?\\s*)?[xX*]{2,}(\\d{5,14})\\b"

    // 3. Accounts or card numbers typically show last 3 or 4 digits.
    // This matches:
    // - explicit patterns like a/c, acct, ending in, card, ending, xx, etc. followed by 3-4 digits (with optional stars/x)
    // We STRICTLY do not match standalone 3 or 4 digit numbers to avoid misclassifying years (like 2026) or dates.
    // A masked number may also show more digits, as in Indian Bank's "A/c XXX2123837" (LONG_MASKED_ACCOUNT).
    private val ACC_CARD_PATTERN = Pattern.compile(
        "(?i)(?:a/c|\\bac\\b|acct|acc|account|card|ending in|ending with|ending at|ending|ended with|ended|vpa|xx|\\*+|-|no\\.?)\\s*(?:no\\.?\\s*)?([xX*]*\\d{3,4})\\b" +
            "|$LONG_MASKED_ACCOUNT"
    )

    /** The word that makes the filter reject [body], or null when there's none. */
    fun exclusionWordIn(body: String): String? {
        val lowerBody = body.replace("\\s+".toRegex(), " ").trim().lowercase()
        // "mandate" and the "TnC apply" footer don't count in the SMS of a completed e-mandate charge.
        val exclusionText = if (isCompletedMandateCharge(lowerBody)) MANDATE_WORDING_REGEX.replace(lowerBody, " ") else lowerBody
        return EXCLUSION_REGEX.find(exclusionText)?.value
    }

    /**
     * Strictly validates whether an SMS body represents a valid transaction message.
     */
    fun isValidTransactionSms(body: String): Boolean {
        val cleanBody = body.replace("\\s+".toRegex(), " ").trim()
        val lowerBody = cleanBody.lowercase()

        // A. Explicit ignore/exclusion check
        exclusionWordIn(body)?.let { excluded ->
            Log.d(TAG, "Filtering: SMS rejected. Found ignored/excluded pattern: '$excluded'")
            return false
        }

        // B. Presence check of mandatory past-tense transactional keywords
        var hasInclusion = false
        for (inc in INCLUSION_KEYWORDS) {
            if (lowerBody.contains(inc)) {
                hasInclusion = true
                break
            }
        }
        if (!hasInclusion) {
            Log.d(TAG, "Filtering: SMS rejected. Missing required inclusion keywords like debited/credited/spent/received/deducted.")
            return false
        }

        // C. Verify presence of last 3 or 4 digit a/c number or card number
        val matcher = ACC_CARD_PATTERN.matcher(cleanBody)
        if (!matcher.find()) {
            Log.d(TAG, "Filtering: SMS rejected. No 3 or 4 digit account/card number pattern detected.")
            return false
        }

        Log.d(TAG, "Filtering: SMS successfully validated as transaction.")
        return true
    }
}
