package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    // Transactions
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntry>)

    /** [insertTransaction] that returns the new row id (used to remember the sample records). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionReturningId(transaction: TransactionEntry): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntry)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Int)

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM transactions WHERE timestamp BETWEEN :startTime AND :endTime")
    suspend fun deleteTransactionsInRange(startTime: Long, endTime: Long)

    @Query("DELETE FROM transactions WHERE category = :category AND timestamp BETWEEN :startTime AND :endTime")
    suspend fun deleteTransactionsByCategoryInRange(category: String, startTime: Long, endTime: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE smsBody = :smsBody")
    suspend fun countTransactionsWithSmsBody(smsBody: String): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE amount = :amount AND type = :type AND ABS(timestamp - :timestamp) < 300000")
    suspend fun countPotentialDuplicates(amount: Double, type: String, timestamp: Long): Int

    @Query("SELECT * FROM transactions WHERE amount = :amount AND type = :type AND ABS(timestamp - :timestamp) < 300000")
    suspend fun getPotentialDuplicates(amount: Double, type: String, timestamp: Long): List<TransactionEntry>

    @Query("SELECT * FROM transactions WHERE smsBody = :smsBody")
    suspend fun getTransactionsWithSmsBody(smsBody: String): List<TransactionEntry>

    @Query("SELECT * FROM transactions WHERE amount = :amount AND type = :type AND timestamp BETWEEN :startTime AND :endTime")
    suspend fun getTransactionsForAmountAndType(
        amount: Double,
        type: String,
        startTime: Long,
        endTime: Long
    ): List<TransactionEntry>

    @Query(
        "SELECT * FROM transactions WHERE timestamp < :beforeTimestamp AND " +
            "(instr(note, '[Acc: ' || :accountName || ']') > 0 OR instr(note, '[To: ' || :accountName || ']') > 0)"
    )
    suspend fun getTransactionsForAccountBefore(
        accountName: String,
        beforeTimestamp: Long
    ): List<TransactionEntry>

    @Query(
        "SELECT * FROM transactions WHERE timestamp > :afterTimestamp AND " +
            "(instr(note, '[Acc: ' || :accountName || ']') > 0 OR instr(note, '[To: ' || :accountName || ']') > 0)"
    )
    suspend fun getTransactionsForAccountAfter(
        accountName: String,
        afterTimestamp: Long
    ): List<TransactionEntry>

    @Query("SELECT COUNT(*) FROM transactions WHERE type = 'BALANCE_UPDATE' AND title = 'Balance Sync' AND note LIKE '%[Acc: ' || :accountName || ']%' AND ABS(timestamp - :timestamp) < 1000")
    suspend fun countExactBalanceUpdates(accountName: String, timestamp: Long): Int

    @Query("SELECT * FROM transactions WHERE type = 'BALANCE_UPDATE' AND title = 'Balance Sync' AND note LIKE '%[Acc: ' || :accountName || ']%' AND ABS(timestamp - :timestamp) < 1000 LIMIT 1")
    suspend fun getExactBalanceUpdate(accountName: String, timestamp: Long): TransactionEntry?

    // Runs the "does a Balance Sync already exist near this timestamp?" check and the
    // insert/replace inside one Room transaction, so two concurrent SMS-import paths (e.g.
    // the live SmsReceiver and a background/manual Scan Inbox) processing the same message
    // at the same time can no longer both pass the check and each insert their own duplicate
    // snapshot — the second caller now always sees the first caller's already-committed row.
    // Returns true if a new row was actually inserted (fresh or replacing a stale value),
    // false if an identical snapshot already existed and nothing changed.
    @Transaction
    suspend fun upsertBalanceSync(accountName: String, timestamp: Long, transaction: TransactionEntry): Boolean {
        val existing = getExactBalanceUpdate(accountName, timestamp)
        if (existing != null) {
            if (kotlin.math.abs(existing.amount - transaction.amount) < 0.01) return false
            deleteTransactionById(existing.id)
        }
        insertTransaction(transaction)
        return true
    }

    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :startTime AND :endTime")
    suspend fun getTransactionsBetween(startTime: Long, endTime: Long): List<TransactionEntry>

    /** Stores [transfer] over the debit it was made from, and drops the other half of the pair, in one go. */
    @Transaction
    suspend fun replaceWithTransfer(transfer: TransactionEntry, otherId: Int) {
        updateTransaction(transfer)
        deleteTransactionById(otherId)
    }

    @Query("SELECT COUNT(*) FROM transactions WHERE note LIKE '%[Acc: ' || :accountName || ']%'")
    suspend fun countTransactionsForAccount(accountName: String): Int
    // Budgets
    @Query("SELECT * FROM budgets WHERE monthYear = :monthYear")
    fun getBudgetsForMonth(monthYear: String): Flow<List<BudgetEntry>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgetsOnce(): List<BudgetEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgets(budgets: List<BudgetEntry>)

    /** [insertBudget] that returns the new row id (used to remember the sample budgets). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgetReturningId(budget: BudgetEntry): Long

    @Query("UPDATE transactions SET category = :newCategory WHERE TRIM(LOWER(title)) = TRIM(LOWER(:title)) AND id != :excludeId")
    suspend fun recategorizeByTitle(title: String, newCategory: String, excludeId: Int)

    @Query("SELECT category FROM transactions WHERE TRIM(LOWER(title)) = TRIM(LOWER(:title)) ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLearnedCategoryForTitle(title: String): String?

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudgetById(id: Int)

    @Query("DELETE FROM budgets")
    suspend fun clearAllBudgets()

    // Custom Categories
    @Query("SELECT * FROM custom_categories ORDER BY name ASC")
    fun getAllCustomCategories(): Flow<List<CustomCategory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomCategory(category: CustomCategory)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomCategories(categories: List<CustomCategory>)

    // COLLATE NOCASE prevents duplicate rows when the same category name is looked up
    // with different capitalisation (e.g. "GROCERIES" vs "Groceries").
    @Query("SELECT * FROM custom_categories WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getCustomCategoryByName(name: String): CustomCategory?

    @Query("UPDATE transactions SET category = :newCategory WHERE category = :oldCategory")
    suspend fun updateTransactionCategory(oldCategory: String, newCategory: String)

    @Query("UPDATE budgets SET category = :newCategory WHERE category = :oldCategory")
    suspend fun updateBudgetCategory(oldCategory: String, newCategory: String)

    @Query("UPDATE recurring_transactions SET category = :newCategory WHERE category = :oldCategory")
    suspend fun updateRecurringCategory(oldCategory: String, newCategory: String)

    @Query("DELETE FROM custom_categories WHERE id = :id")
    suspend fun deleteCustomCategoryById(id: Int)

    @Query("DELETE FROM custom_categories")
    suspend fun clearAllCustomCategories()

    // Recurring Transactions
    @Query("SELECT * FROM recurring_transactions")
    fun getAllRecurringTransactions(): Flow<List<RecurringTransaction>>

    @Query("SELECT * FROM recurring_transactions")
    suspend fun getAllRecurringTransactionsSync(): List<RecurringTransaction>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringTransaction(recurring: RecurringTransaction)

    /** [insertRecurringTransaction] that returns the new row id (used to remember the sample Upcoming items). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringTransactionReturningId(recurring: RecurringTransaction): Long

    @Update
    suspend fun updateRecurringTransaction(recurring: RecurringTransaction)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteRecurringTransactionById(id: Int)

    @Query("DELETE FROM recurring_transactions")
    suspend fun clearAllRecurringTransactions()

    // Accounts
    @Query("SELECT * FROM accounts ORDER BY name ASC")
    fun getAllAccounts(): Flow<List<Account>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: Account)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<Account>)

    /** Inserts a parsed backup. With [replaceExisting] the current data is wiped first, in the same
     *  transaction, so a restore that fails leaves everything as it was. */
    @Transaction
    suspend fun insertRestoreBatch(
        accounts: List<Account>,
        transactions: List<TransactionEntry>,
        budgets: List<BudgetEntry>,
        customCategories: List<CustomCategory>,
        replaceExisting: Boolean
    ) {
        if (replaceExisting) {
            clearAllTransactions()
            clearAllBudgets()
            clearAllAccounts()
            clearAllCustomCategories()
            clearAllRecurringTransactions()
        }
        if (accounts.isNotEmpty()) insertAccounts(accounts)
        if (transactions.isNotEmpty()) insertTransactions(transactions)
        if (budgets.isNotEmpty()) insertBudgets(budgets)
        if (customCategories.isNotEmpty()) insertCustomCategories(customCategories)
    }

    @Update
    suspend fun updateAccount(account: Account)

    /** Saves [account], which was called [oldName], and has its records and transfers follow the new name. */
    @Transaction
    suspend fun renameAccount(account: Account, oldName: String) {
        updateAccount(account)
        if (account.name != oldName) renameAccountInNotes(oldName, account.name)
    }

    @Query(
        "UPDATE transactions SET note = REPLACE(REPLACE(note, '[Acc: ' || :oldName || ']', '[Acc: ' || :newName || ']'), " +
            "'[To: ' || :oldName || ']', '[To: ' || :newName || ']') WHERE instr(note, ': ' || :oldName || ']') > 0"
    )
    suspend fun renameAccountInNotes(oldName: String, newName: String)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccountById(id: String)

    // instr, not LIKE: "_" or "%" in an account name is a LIKE wildcard and would match other accounts too.
    @Query("DELETE FROM transactions WHERE instr(note, '[Acc: ' || :accountName || ']') > 0")
    suspend fun deleteTransactionsForAccount(accountName: String)

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): Account?

    @Query("SELECT * FROM accounts WHERE lastFour = :lastFour LIMIT 1")
    suspend fun getAccountByLastFour(lastFour: String): Account?

    @Query("SELECT * FROM accounts WHERE lastFour LIKE '%' || :suffix LIMIT 1")
    suspend fun getAccountByLastFourSuffix(suffix: String): Account?

    @Query("SELECT * FROM accounts WHERE name = :name LIMIT 1")
    suspend fun getAccountByName(name: String): Account?

    @Query("DELETE FROM accounts")
    suspend fun clearAllAccounts()

    @Query("UPDATE accounts SET availableLimit = :availableLimit WHERE id = :accountId")
    suspend fun updateAccountAvailableLimit(accountId: String, availableLimit: Double)

    @Query("UPDATE accounts SET creditLimit = :creditLimit WHERE id = :accountId")
    suspend fun updateAccountCreditLimit(accountId: String, creditLimit: Double)

    /** Removes ALL 'Balance Sync' BALANCE_UPDATE snapshots for one account.
     *  Used for CC Summary: each new statement supersedes all previous snapshots. */
    @Query("DELETE FROM transactions WHERE type = 'BALANCE_UPDATE' AND title = 'Balance Sync' AND note LIKE '%[Acc: ' || :accountName || ']%'")
    suspend fun deleteAllBalanceSyncForAccount(accountName: String)

    /** Returns the most-recent Balance Sync amount for an account (used to skip re-import when unchanged). */
    @Query("SELECT amount FROM transactions WHERE type = 'BALANCE_UPDATE' AND title = 'Balance Sync' AND note LIKE '%[Acc: ' || :accountName || ']%' ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestBalanceSyncAmount(accountName: String): Double?

    /** Returns the most-recent BALANCE_UPDATE amount for an account, from EITHER a bank
     *  Balance Sync OR a manual Balance Adjustment — whichever happened most recently. Used
     *  to compute the Balance Sync notification's delta against the account's true last-known
     *  balance (so a manual correction right before a new sync isn't ignored). */
    @Query("SELECT amount FROM transactions WHERE type = 'BALANCE_UPDATE' AND note LIKE '%[Acc: ' || :accountName || ']%' ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestBalanceAnchorAmount(accountName: String): Double?

    /** Returns the timestamp of the most-recent Balance Sync for an account.
     *  Used by adjustCcAvailableLimit to skip pre-CC-Summary transactions. */
    @Query("SELECT timestamp FROM transactions WHERE type = 'BALANCE_UPDATE' AND title = 'Balance Sync' AND note LIKE '%[Acc: ' || :accountName || ']%' ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestBalanceSyncTimestamp(accountName: String): Long?

    /** One-shot snapshot of ALL transactions — used for merge-restore deduplication. */
    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsOnce(): List<TransactionEntry>

    /** One-shot snapshot of ALL accounts — used for merge-restore deduplication. */
    @Query("SELECT * FROM accounts")
    suspend fun getAllAccountsOnce(): List<Account>

    /** One-shot snapshot of ALL custom categories — used for merge-restore deduplication. */
    @Query("SELECT * FROM custom_categories")
    suspend fun getAllCustomCategoriesOnce(): List<CustomCategory>
}

