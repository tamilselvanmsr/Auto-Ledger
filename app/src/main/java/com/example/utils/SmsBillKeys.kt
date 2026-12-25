package com.example.utils

import android.content.Context
import com.example.data.RecurringTransaction

/**
 * Remembers which Upcoming item each bill or e-mandate SMS became. While that item exists, even edited,
 * its SMS adds nothing more. Once it's deleted, Scan Inbox may add it again, unless the user chose
 * "Don't add again".
 */
object SmsBillKeys {
    private const val PREFS = "finance_settings"
    private const val LINKS = "sms_bill_items" // "<item id>:<key>"
    private const val NEVER_AGAIN = "sms_bills_never_again"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun stored(context: Context, name: String): Set<String> = prefs(context).getStringSet(name, emptySet())?.toSet() ?: emptySet()

    fun billKey(lastFourOrTitle: String, dueDate: Long) = "$lastFourOrTitle|$dueDate"

    fun link(context: Context, key: String, itemId: Long) =
        prefs(context).edit().putStringSet(LINKS, stored(context, LINKS) + "$itemId:$key").apply()

    /** Whether the bill [key] is still in [items] or isn't wanted any more. */
    fun isTaken(context: Context, key: String, items: List<RecurringTransaction>): Boolean =
        key in stored(context, NEVER_AGAIN) || items.any { "${it.id}:$key" in stored(context, LINKS) }

    fun neverAgain(context: Context, key: String) =
        prefs(context).edit().putStringSet(NEVER_AGAIN, stored(context, NEVER_AGAIN) + key).apply()

    /** Keeps [item]'s SMS from adding it again after it's deleted. */
    fun neverAgain(context: Context, item: RecurringTransaction) {
        val linked = stored(context, LINKS).filter { it.startsWith("${item.id}:") }.map { it.substringAfter(':') }
        val own = listOfNotNull(BillMatcher.hubIdOf(item), billKey(BillMatcher.billedCardOf(item) ?: item.title, item.startDate))
        prefs(context).edit().putStringSet(NEVER_AGAIN, stored(context, NEVER_AGAIN) + linked + own).apply()
    }

    fun reset(context: Context) = prefs(context).edit().remove(LINKS).remove(NEVER_AGAIN).apply()
}
