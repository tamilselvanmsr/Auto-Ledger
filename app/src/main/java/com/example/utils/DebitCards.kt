package com.example.utils

import android.content.Context
import com.example.data.Account
import com.example.data.FinanceDao

/** Debit cards are accounts of their own, but the money on them is their bank account's. */
object DebitCards {
    private val BANK_ACCOUNT_TYPES = setOf("BANK", "SAVINGS")

    /**
     * Up to v2.62 HDFC's debit card SMS, which only say "HDFC Bank Card", made a credit card account.
     * Turns those into debit cards, along with their records, and returns their old and new names. Only accounts
     * that still have the name the import gave them and no credit limit, with an SMS that gives a debit card away.
     */
    suspend fun correctMistyped(context: Context, dao: FinanceDao): List<Pair<String, String>> {
        val accounts = dao.getAllAccountsOnce()
        val suspects = accounts.filter {
            it.type == "CREDIT_CARD" && it.creditLimit <= 0.0 && it.sharedLimitGroupId == null && !it.lastFour.isNullOrBlank() && it.name.endsWith(" CC ·${it.lastFour}")
        }
        if (suspects.isEmpty()) return emptyList()
        val records = dao.getAllTransactionsOnce().filter { !it.smsBody.isNullOrBlank() }.groupBy { it.getAccountName() }
        return suspects.mapNotNull { card ->
            val own = records[card.name].orEmpty()
            val isDebitCard = own.any { inferSmsCardKind(it.smsBody.orEmpty(), it.smsSender) == SmsCardKind.DEBIT } && own.none { namesCreditCard(it.smsBody.orEmpty()) }
            if (!isDebitCard) return@mapNotNull null
            val newName = "${card.name.removeSuffix(" CC ·${card.lastFour}")} Card ·${card.lastFour}".takeIf { name -> accounts.none { it.name.equals(name, ignoreCase = true) } } ?: card.name
            dao.renameAccount(card.copy(name = newName, type = "DEBIT_CARD"), oldName = card.name)
            val prefs = context.getSharedPreferences("finance_settings", Context.MODE_PRIVATE)
            if (prefs.getString("last_used_account", null) == card.name) prefs.edit().putString("last_used_account", newName).apply()
            card.name to newName
        }
    }

    /**
     * Whether the balance that a payment SMS from [sender] also reports is kept for [account]. A credit card's isn't
     * a balance, and a debit card's belongs to its bank account: next to that one, the same money would count twice.
     */
    suspend fun keepsBalance(dao: FinanceDao, account: Account, sender: String): Boolean = when (account.type) {
        "CREDIT_CARD" -> false
        "DEBIT_CARD" -> {
            val bank = inferSmsBankCode(sender, "")
            dao.getLatestBalanceAnchorAmount(account.name) != null || bank == "Bank" ||
                dao.getAllAccountsOnce().none { it.type in BANK_ACCOUNT_TYPES && smsBankMatchesAccount(bank, it.name) }
        }
        else -> true
    }
}
