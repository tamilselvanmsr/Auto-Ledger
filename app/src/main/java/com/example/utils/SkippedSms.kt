package com.example.utils

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** An SMS that looks like a payment but wasn't imported, with the [reason]. */
data class SkippedSmsEntry(val sender: String, val body: String, val timestamp: Long, val reason: String) {
    val key: String get() = "$sender|${body.hashCode()}"
}

/**
 * The latest payment-like SMS the import left out, for the user to check. Kept in its own preferences
 * file, which is excluded from Android's cloud backup, so these messages stay on the phone.
 */
object SkippedSms {
    private const val PREFS = "skipped_sms"
    private const val ITEMS = "items"
    private const val DISMISSED = "dismissed"
    private const val LIMIT = 100
    private const val UNKNOWN_BANK = "Bank not recognised"

    private val AMOUNT_REGEX = Regex("(?:\\brs\\.?|\\binr\\b|₹)\\s*[0-9]", RegexOption.IGNORE_CASE)
    private val MONEY_MOVED_REGEX = Regex("\\b(?:debited|credited|deducted|spent|charged|withdrawn|received|paid|refunded)\\b", RegexOption.IGNORE_CASE)

    private val _entries = MutableStateFlow<List<SkippedSmsEntry>>(emptyList())
    val entries: StateFlow<List<SkippedSmsEntry>> = _entries.asStateFlow()

    /** Why [body] was left out, or null when it isn't worth showing (no amount, an OTP, a reminder…). */
    fun reasonFor(body: String, sender: String): String? {
        val header = sender.trim().uppercase()
        if (!header.endsWith("-S") && !header.endsWith("-T")) return null
        if (!AMOUNT_REGEX.containsMatchIn(body) || !MONEY_MOVED_REGEX.containsMatchIn(body) || SmsParser.isNeverATransaction(body)) return null
        // Without an account number it's never a record (a biller's confirmation, for example), so there's nothing to import.
        if (!SmsParser.hasAccountReference(body)) return null
        SmsFilterUtility.exclusionWordIn(body)?.let { return "Contains \"$it\"" }
        return when {
            inferSmsBankCode(sender, body) == "Bank" -> UNKNOWN_BANK
            else -> "Reads like an offer or a reminder"
        }
    }

    @Synchronized
    fun load(context: Context) {
        _entries.value = read(context)
    }

    @Synchronized
    fun add(context: Context, skipped: List<SkippedSmsEntry>) {
        if (skipped.isEmpty()) return
        val dismissed = prefs(context).getStringSet(DISMISSED, emptySet()) ?: emptySet()
        val merged = (skipped.filter { it.key !in dismissed } + read(context)).distinctBy { it.key }.sortedByDescending { it.timestamp }.take(LIMIT)
        write(context, merged)
    }

    /** The listed SMS from banks that are recognised by now: they'd be imported if they arrived today. */
    @Synchronized
    fun readableNow(context: Context): List<SkippedSmsEntry> =
        read(context).filter { it.reason == UNKNOWN_BANK && SmsParser.parseOffline(it.body, it.sender, it.timestamp) != null }

    /** Takes [entry] off the list for good, whether it was imported or ignored. */
    @Synchronized
    fun dismiss(context: Context, entry: SkippedSmsEntry) {
        val dismissed = prefs(context).getStringSet(DISMISSED, emptySet()) ?: emptySet()
        prefs(context).edit().putStringSet(DISMISSED, dismissed + entry.key).apply()
        write(context, read(context).filter { it.key != entry.key })
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun read(context: Context): List<SkippedSmsEntry> = try {
        val stored = JSONArray(prefs(context).getString(ITEMS, "[]") ?: "[]")
        (0 until stored.length()).map { i ->
            val o = stored.getJSONObject(i)
            SkippedSmsEntry(o.getString("sender"), o.getString("body"), o.getLong("timestamp"), o.getString("reason"))
        }.filter { SmsParser.hasAccountReference(it.body) } // v2.57 also listed SMS without an account number
    } catch (e: Exception) {
        Log.w("SkippedSms", "Couldn't read the skipped SMS list: ${e.message}")
        emptyList()
    }

    private fun write(context: Context, list: List<SkippedSmsEntry>) {
        val json = JSONArray()
        list.forEach { e ->
            json.put(JSONObject().apply {
                put("sender", e.sender); put("body", e.body); put("timestamp", e.timestamp); put("reason", e.reason)
            })
        }
        prefs(context).edit().putString(ITEMS, json.toString()).apply()
        _entries.value = list
    }
}
