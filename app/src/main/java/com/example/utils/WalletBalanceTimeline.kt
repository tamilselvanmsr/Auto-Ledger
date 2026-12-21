package com.example.utils

import com.example.data.Account
import com.example.data.TransactionEntry
import java.util.Calendar

internal data class WalletMonthBalance(
    val opening: Double,
    val closing: Double
)

internal data class WalletBalanceTimeline(
    val monthlyBalances: Map<String, Map<String, WalletMonthBalance>>,
    val endingBalances: Map<String, Double>
)

internal fun computeWalletBalanceTimeline(
    accounts: List<Account>,
    transactions: List<TransactionEntry>,
    monthKeys: List<String>
): WalletBalanceTimeline {
    val orderedTransactions = transactions.sortedWith(
        compareBy<TransactionEntry>({ it.timestamp }, { if (it.type == "BALANCE_UPDATE") 1 else 0 })
    )
    val running = accounts.associateTo(mutableMapOf()) { it.name to it.balance }
    if (accounts.isEmpty()) {
        running["Cash Wallet"] = 0.0
        running["Bank Account"] = 0.0
        running["Credit Card"] = 0.0
        running["Digital Wallet"] = 0.0
    }

    fun apply(tx: TransactionEntry) {
        val accountName = tx.getAccountName()
        when (tx.type) {
            "BALANCE_UPDATE" -> running[accountName] = tx.amount
            "DUPLICATE" -> Unit
            "TRANSFER" -> {
                val destination = tx.note
                    ?.substringAfter("[To: ", "")
                    ?.substringBefore("]")
                    ?.takeIf { it.isNotEmpty() }
                if (destination != null) {
                    running[accountName] = (running[accountName] ?: 0.0) - tx.amount
                    running[destination] = (running[destination] ?: 0.0) + tx.amount
                }
            }
            else -> {
                val delta = if (tx.type == "INCOME") tx.amount else -tx.amount
                running[accountName] = (running[accountName] ?: 0.0) + delta
            }
        }
    }

    val monthlyBalances = mutableMapOf<String, Map<String, WalletMonthBalance>>()
    var transactionIndex = 0
    for (monthKey in monthKeys.sorted()) {
        val (year, month) = monthKey.split("-").map { it.toInt() }
        val calendar = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1, 0, 0, 0)
        }
        val monthStart = calendar.timeInMillis
        calendar.add(Calendar.MONTH, 1)
        calendar.add(Calendar.MILLISECOND, -1)
        val monthEnd = calendar.timeInMillis

        while (transactionIndex < orderedTransactions.size &&
            orderedTransactions[transactionIndex].timestamp < monthStart
        ) {
            apply(orderedTransactions[transactionIndex++])
        }
        val opening = running.toMap()
        while (transactionIndex < orderedTransactions.size &&
            orderedTransactions[transactionIndex].timestamp <= monthEnd
        ) {
            apply(orderedTransactions[transactionIndex++])
        }
        monthlyBalances[monthKey] = (opening.keys + running.keys).associateWith { accountName ->
            WalletMonthBalance(opening[accountName] ?: 0.0, running[accountName] ?: 0.0)
        }
    }
    while (transactionIndex < orderedTransactions.size) {
        apply(orderedTransactions[transactionIndex++])
    }
    return WalletBalanceTimeline(monthlyBalances, running.toMap())
}
