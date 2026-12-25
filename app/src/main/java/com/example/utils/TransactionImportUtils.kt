package com.example.utils

import com.example.data.TransactionEntry
import kotlin.math.abs

private const val DUPLICATE_MATCH_WINDOW_MS = 60_000L
// Cross-bank transfers (NEFT/RTGS) can settle minutes to hours apart; use a wide window
// only when checking whether an INCOME is the receiver leg of an existing TRANSFER.
private const val CROSS_BANK_TRANSFER_WINDOW_MS = 4 * 60 * 60 * 1000L  // 4 hours

// Wider window for matching manual entries (no smsBody) against newly-parseable SMS patterns.
// A manual entry for April 18 and an SMS with timestamp extracted as "18/04/26 00:00" may
// be several hours apart — 24 h is the safe outer bound.
private const val MANUAL_ENTRY_DUPLICATE_WINDOW_MS = 24 * 60 * 60 * 1000L  // 24 hours

/**
 * Normalises a transaction title before comparison: strips trailing UPI reference noise
 * (e.g. "Cred Club. Upi: ." → "Cred Club") introduced by older parser versions.
 */
private fun normalizeTitle(t: String): String =
    t.split(Regex("\\bupi\\b", RegexOption.IGNORE_CASE))[0]
        .trimEnd('.', ',', ':', ';', ' ')
        .trim()

/** Extracts the 3-4 digit account/card suffix embedded in a [To: ...] or [Acc: ...] note tag. */
private fun lastFourFromNoteTag(note: String?, tag: String): String? {
    val regex = "\\[$tag: [^\\]]*(\\d{3,4})\\]".toRegex()
    return regex.find(note ?: "")?.groupValues?.getOrNull(1)
}

/**
 * Builds the "[CCLimit: X][CCAvail: Y]" tag suffix embedded in a Credit Card Summary's
 * "Balance Sync" snapshot note. A credit card account's [creditLimit]/[availableLimit]
 * fields live directly on the Account row (they are NOT derived from transaction history),
 * so if this snapshot transaction is later deleted, those fields can't be reconstructed
 * from the remaining ledger alone — embedding both values here lets the app restore them
 * from whatever the previous remaining CC Summary snapshot says.
 */
fun ccSnapshotTags(creditLimit: Double, availableLimit: Double): String =
    "[CCLimit: $creditLimit][CCAvail: $availableLimit]"

/** Extracts (creditLimit, availableLimit) from a CC Summary Balance Sync's note tags, or
 * null if this snapshot doesn't carry them (e.g. a regular bank balance sync). */
fun parseCcSnapshotTags(note: String?): Pair<Double, Double>? {
    val n = note ?: return null
    // Available can be negative (over the limit), and a Double of 1 crore or more prints as "1.0E7".
    val limit = "\\[CCLimit: (-?[0-9.]+(?:E[0-9]+)?)]".toRegex().find(n)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val avail = "\\[CCAvail: (-?[0-9.]+(?:E[0-9]+)?)]".toRegex().find(n)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    return if (limit != null && avail != null) limit to avail else null
}

/** Returns the value stored inside [IncRef: XXX] in a TRANSFER note, or null. */
private fun incRefFromNote(note: String?): String? {
    return "\\[IncRef: ([^\\]]+)\\]".toRegex().find(note ?: "")?.groupValues?.getOrNull(1)
}

/** Wildcard matching: `zerodha*` = startsWith, `*paytm*` = contains, `*nova` = endsWith, else = contains. */
fun matchesMerchantPattern(title: String, pattern: String): Boolean {
    val lower = title.lowercase().trim()
    val p = pattern.lowercase().trim()
    return when {
        p.startsWith("*") && p.endsWith("*") && p.length > 2 -> lower.contains(p.substring(1, p.length - 1))
        p.startsWith("*") -> lower.endsWith(p.substring(1))
        p.endsWith("*") -> lower.startsWith(p.dropLast(1))
        else -> lower.contains(p)
    }
}

/**
 * A Merchant -> Category rule. [type] is the target category's type ("EXPENSE" or "INCOME");
 * rules saved before income categories were selectable have no stored type and are expense rules.
 */
data class MerchantCategoryRule(val pattern: String, val category: String, val type: String = "EXPENSE")

/** Parses the `merchant_category_rules` JSON (also embedded in backups); malformed entries are skipped. */
fun parseMerchantCategoryRules(json: String?): List<MerchantCategoryRule> = try {
    val arr = org.json.JSONArray(json ?: "[]")
    (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val pattern = obj.optString("pattern", "")
        val category = obj.optString("category", "")
        if (pattern.isBlank() || category.isBlank()) return@mapNotNull null
        val type = obj.optString("type", "").uppercase()
        MerchantCategoryRule(pattern, category, if (type == "INCOME") "INCOME" else "EXPENSE")
    }
} catch (e: Exception) {
    emptyList()
}

fun merchantCategoryRulesToJson(rules: List<MerchantCategoryRule>): String {
    val arr = org.json.JSONArray()
    rules.forEach { r -> arr.put(org.json.JSONObject().put("pattern", r.pattern).put("category", r.category).put("type", r.type)) }
    return arr.toString()
}

/**
 * Loads the user's saved Merchant -> Category rules directly from SharedPreferences.
 * Used by the live [com.example.receiver.SmsReceiver] (a BroadcastReceiver with no ViewModel
 * access) so background-received SMS get the same category overrides that FinanceViewModel's
 * Scan Inbox / Scan Wallets buttons already apply — previously only those in-app scans
 * consulted the rules, so live SMS silently ignored active Merchant -> Category rules.
 */
fun loadMerchantCategoryRules(context: android.content.Context): List<MerchantCategoryRule> {
    val prefs = context.getSharedPreferences("finance_settings", android.content.Context.MODE_PRIVATE)
    return parseMerchantCategoryRules(prefs.getString("merchant_category_rules", "[]"))
}

/**
 * Returns the overriding category name for a transaction titled [title] of type [txType], or null.
 * Incoming money (INCOME) tries income rules first, then falls back to expense rules — exactly how
 * every rule behaved before income rules existed — while all other types only use expense rules,
 * so an income rule (e.g. "acme" -> Salary) never re-categorizes a payment to the same merchant.
 */
fun applyMerchantRulesToCategory(title: String, txType: String, rules: List<MerchantCategoryRule>): String? {
    fun firstMatch(ruleType: String) = rules.firstOrNull { it.type == ruleType && matchesMerchantPattern(title, it.pattern) }?.category
    return if (txType == "INCOME") firstMatch("INCOME") ?: firstMatch("EXPENSE") else firstMatch("EXPENSE")
}

fun isDuplicateImportedTransaction(
    existing: TransactionEntry,
    incomingSmsBody: String,
    incomingTitle: String,
    incomingAmount: Double,
    incomingType: String,
    incomingTimestamp: Long,
    incomingReference: String?,
    incomingAccountName: String
): Boolean {
    // 1. Exact SMS body match — same physical SMS re-scanned.
    //    A BALANCE_UPDATE entry stored from the same SMS (e.g. "Balance Sync" created from an
    //    HDFC "Received!" notification that also carries "Avl bal") must NOT block the same SMS
    //    from being later imported as a real INCOME/EXPENSE transaction.
    if (existing.smsBody == incomingSmsBody && existing.type != "BALANCE_UPDATE") return true

    // 2. Reference-number match.
    val existingReference = SmsParser.getReferenceNumber(existing.smsBody)
    if (incomingReference != null && existingReference != null && incomingReference == existingReference) {
        // Same ref no and same type → direct duplicate.
        // Same ref no and existing is TRANSFER → both legs were already consumed; this
        // incoming SMS is the receiver/sender leg that was merged into the TRANSFER.
        return existing.type == incomingType || existing.type == "TRANSFER"
    }

    // 3. Cross-bank NEFT/RTGS: the INCOME leg (bank deposit) arrives minutes or hours after
    //    the EXPENSE leg (bank debit). They carry different reference numbers, so check 2
    //    can't catch them.
    //    Matching strategy (most to least robust):
    //      a) [IncRef: XXX] in note  — income SMS ref stored at transfer creation (survives all restores)
    //      b) last-4 digits in [To: ]  — immune to account rename after restore
    //      c) exact account name string  — legacy fallback
    //    Guard: only apply for SMS-auto-detected transfers ([T:A] in note or live smsBody).
    if (incomingType == "INCOME" && existing.type == "TRANSFER") {
        // A card payment merged with its bank debit, which may be days apart: the card SMS's own time is in the tag.
        val cardPaymentTime = incRefFromNote(existing.note)?.takeIf { it.startsWith(BillMatcher.CARD_PAYMENT_REF) }
            ?.removePrefix(BillMatcher.CARD_PAYMENT_REF)?.toLongOrNull()
        if (cardPaymentTime != null && existing.amount == incomingAmount && existing.note?.contains("[To: $incomingAccountName]") == true &&
            abs(cardPaymentTime - incomingTimestamp) < CROSS_BANK_TRANSFER_WINDOW_MS) return true

        val isAutoTransfer = existing.smsBody != null ||
            existing.note?.contains("[T:A]") == true
        if (isAutoTransfer && existing.amount == incomingAmount &&
            abs(existing.timestamp - incomingTimestamp) < CROSS_BANK_TRANSFER_WINDOW_MS) {

            val storedIncRef  = incRefFromNote(existing.note)
            val toLast4       = lastFourFromNoteTag(existing.note, "To")
            val incomingLast4 = "\\d{3,4}$".toRegex().find(incomingAccountName.trim())?.value

            val accountMatches =
                existing.note?.contains("[To: $incomingAccountName]") == true ||       // exact
                (toLast4 != null && toLast4 == incomingLast4) ||                        // last-4 digits
                (storedIncRef != null && storedIncRef == incomingReference)             // IncRef tag

            if (accountMatches) return true
        }
    }

    // 3b. EXPENSE re-scan when a TRANSFER already covers the source account.
    //     When backup is restored the TRANSFER entry has smsBody=null (not in CSV), so checks
    //     1 and 2 cannot fire. The [Acc: ...] tag in the note IS preserved, so we use it.
    if (incomingType == "EXPENSE" && existing.type == "TRANSFER") {
        if (existing.amount == incomingAmount &&
            existing.note?.contains("[Acc: $incomingAccountName]") == true &&
            abs(existing.timestamp - incomingTimestamp) < DUPLICATE_MATCH_WINDOW_MS) {
            return true
        }
    }

    // 4. Core-fields match within 60-second window (same amount + type + title + account).
    //    Title is normalised to strip legacy UPI-reference noise before comparing.
    val sameCoreFields = existing.amount == incomingAmount &&
        existing.type == incomingType &&
        normalizeTitle(existing.title).equals(normalizeTitle(incomingTitle), ignoreCase = true) &&
        existing.getAccountName().equals(incomingAccountName, ignoreCase = true)

    if (sameCoreFields && abs(existing.timestamp - incomingTimestamp) < DUPLICATE_MATCH_WINDOW_MS) return true

    // 4b. Wider 24-hour window for records with no stored SMS body (manually entered or old
    //     backup format). A newly-parseable SMS pattern (e.g. "ending at N") may produce a
    //     transaction matching a manual entry that was backed up — their timestamps differ by
    //     hours (user entry time vs SMS date), so the 60-second window above misses them.
    if (sameCoreFields && existing.smsBody == null &&
        abs(existing.timestamp - incomingTimestamp) < MANUAL_ENTRY_DUPLICATE_WINDOW_MS) return true

    return false
}