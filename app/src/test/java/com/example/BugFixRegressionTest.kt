package com.example

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.Account
import com.example.data.BudgetEntry
import com.example.data.FinanceDatabase
import com.example.data.FinanceRepository
import com.example.data.TransactionEntry
import com.example.utils.SmsFilterUtility
import com.example.utils.SmsParser
import com.example.utils.accountFromBackupJson
import com.example.utils.accountToBackupJson
import com.example.utils.ccSnapshotTags
import com.example.utils.isAppBackupFile
import com.example.utils.isCsvBackup
import com.example.utils.matchesSmsBlocklist
import com.example.utils.parseCcSnapshotTags
import com.example.viewmodel.FinanceViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Backup and restore safety, SMS blocking, SMS filtering and balance fixes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BugFixRegressionTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun withDatabase(block: suspend (FinanceDatabase) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(app, FinanceDatabase::class.java).allowMainThreadQueries().build()
        try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }

    private fun tx(title: String, amount: Double, account: String, type: String = "EXPENSE", at: Long = 1_000L) =
        TransactionEntry(title = title, amount = amount, category = "FOOD", type = type, timestamp = at, note = "[Acc: $account]")

    // ── Backup files ──────────────────────────────────────────────────────────

    @Test fun `only the app's own backups are pruned`() {
        listOf("backup_20261225_093000.json", "auto_backup_20261225_000000.json", "backup_20261225_093000 (1).json")
            .forEach { assertTrue(it, isAppBackupFile(it)) }
        listOf("package.json", "statement.csv", "exported_backup_2026.csv", "backup_notes.json", "my_backup_20261225_093000.json", null)
            .forEach { assertFalse("$it", isAppBackupFile(it)) }
    }

    @Test fun `a CSV that isn't an AutoLedger backup is recognised`() {
        assertTrue(isCsvBackup("## ACCOUNTS\nName,Type,LastFour,CreditLimit,Balance".lineSequence()))
        assertFalse(isCsvBackup("Date,Description,Amount\n2026-12-01,Shop,100".lineSequence()))
        assertFalse(isCsvBackup("".lineSequence()))
    }

    @Test fun `an account keeps its icon and credit limit view through a backup`() {
        val account = Account(
            name = "HDFC CC", balance = 5.0, type = "CREDIT_CARD", lastFour = "1234", creditLimit = 100.0,
            availableLimit = 40.0, showCreditLimitBalance = true, iconName = "card", sharedLimitGroupId = "g1"
        )
        val restored = accountFromBackupJson(accountToBackupJson(account))
        assertEquals(account, restored.copy(id = account.id))
    }

    // ── Clean restore ─────────────────────────────────────────────────────────

    @Test fun `a clean restore replaces the current data`() = withDatabase { db ->
        val dao = db.financeDao()
        dao.insertAccount(Account(name = "Old", balance = 0.0, type = "BANK"))
        dao.insertTransaction(tx("Old", 10.0, "Old"))
        dao.insertRestoreBatch(
            listOf(Account(name = "New", balance = 0.0, type = "BANK")), listOf(tx("New", 20.0, "New")),
            emptyList(), emptyList(), replaceExisting = true
        )
        assertEquals(listOf("New"), dao.getAllAccountsOnce().map { it.name })
        assertEquals(listOf("New"), dao.getAllTransactionsOnce().map { it.title })
    }

    @Test fun `a clean restore that fails leaves the current data alone`() = withDatabase { db ->
        val dao = db.financeDao()
        dao.insertAccount(Account(name = "Old", balance = 0.0, type = "BANK"))
        dao.insertTransaction(tx("Old", 10.0, "Old"))
        // SQLite stores NaN as NULL, which the NOT NULL amountLimit column refuses.
        val broken = listOf(BudgetEntry(category = "FOOD", amountLimit = Double.NaN, monthYear = "2026-12"))
        val result = runCatching { dao.insertRestoreBatch(emptyList(), emptyList(), broken, emptyList(), replaceExisting = true) }
        assertTrue("the broken backup is refused", result.isFailure)
        assertEquals(listOf("Old"), dao.getAllAccountsOnce().map { it.name })
        assertEquals(listOf("Old"), dao.getAllTransactionsOnce().map { it.title })
    }

    // ── Accounts ──────────────────────────────────────────────────────────────

    @Test fun `deleting an account with an underscore in its name keeps other accounts' records`() = withDatabase { db ->
        val dao = db.financeDao()
        val account = Account(name = "HDFC_1", balance = 0.0, type = "BANK")
        dao.insertAccount(account)
        dao.insertTransactions(listOf(tx("Mine", 10.0, "HDFC_1"), tx("Other", 20.0, "HDFC 1")))
        FinanceRepository(dao).deleteAccount(account.id)
        assertEquals(listOf("Other"), dao.getAllTransactionsOnce().map { it.title })
    }

    @Test fun `every SMS of a blocked account is skipped, not only the first`() = runBlocking {
        val account = Account(name = "HDFC Bank ·9553", balance = 0.0, type = "BANK", lastFour = "9553")
        FinanceDatabase.getDatabase(app).financeDao().insertAccount(account)
        val viewModel = FinanceViewModel(app)
        val body = "Sent Rs.40.00 From HDFC Bank A/C *9553 to MALLI on 20/04/26."
        assertEquals(account.name, viewModel.ensureAccountExists("9553", "HD-HDFC-T", body))
        viewModel.setAccountSmsTrackingBlocked(account, true)
        repeat(3) { assertNull(viewModel.ensureAccountExists("9553", "HD-HDFC-T", body)) }
    }

    @Test fun `SMS blocklist patterns match by start, end or anywhere`() {
        assertTrue(matchesSmsBlocklist("HDFC Bank ·9553", setOf("hdfc*")))
        assertTrue(matchesSmsBlocklist("HDFC Bank ·9553", setOf("*9553")))
        assertTrue(matchesSmsBlocklist("VM-HDFCBK-S", setOf("*hdfc*")))
        assertTrue(matchesSmsBlocklist("VM-HDFCBK-S", setOf("hdfc")))
        assertFalse(matchesSmsBlocklist("SBI Bank ·5300", setOf("hdfc*", "*9553")))
        assertFalse(matchesSmsBlocklist("SBI Bank ·5300", emptySet()))
    }

    @Test fun `with accounts consolidated a transfer already in the destination's snapshot isn't added again`() {
        val accounts = listOf(
            Account(name = "SBI Bank", balance = 0.0, type = "BANK"),
            Account(name = "Cash", balance = 0.0, type = "CASH")
        )
        val transactions = listOf(
            TransactionEntry(title = "T", amount = 100.0, category = "TRANSFER", type = "TRANSFER", timestamp = 1_000L, note = "[Acc: Cash][To: SBI Bank]"),
            TransactionEntry(title = "Balance Sync", amount = 500.0, category = "", type = "BALANCE_UPDATE", timestamp = 2_000L, note = "[Acc: SBI Bank]")
        )
        val balances = computeWalletBalances(transactions, accounts, consolidate = true)
        assertEquals(500.0, balances["Bank Account"]!!, 0.001)
        assertEquals(-100.0, balances["Cash Wallet"]!!, 0.001)
    }

    @Test fun `credit limits over 1 crore or overdrawn are read back from a snapshot`() {
        assertEquals(12_000_000.0 to -2_500.0, parseCcSnapshotTags("[Acc: X]" + ccSnapshotTags(12_000_000.0, -2_500.0)))
        assertEquals(200_000.0 to 150_000.0, parseCcSnapshotTags("[Acc: X]" + ccSnapshotTags(200_000.0, 150_000.0)))
    }

    // ── SMS parsing ───────────────────────────────────────────────────────────

    @Test fun `words that only contain an excluded keyword don't drop a payment`() {
        listOf(
            "Rs.1200.00 debited from A/c XX5300 towards LIC premium on 19-06-26.",
            "Rs.499.00 debited from A/c XX5300 on 19-06-26. Download the app for details."
        ).forEach { assertTrue(it, SmsFilterUtility.isValidTransactionSms(it)) }
        listOf(
            "EMI of Rs.5000 debited from A/c XX5300.",
            "Bill overdue. Rs.500 to be paid from A/c XX5300.",
            "Rs.50,000 preapproved, credited to A/c XX5300 today.",
            "Your loans of Rs.50,000 can be credited to A/c XX5300."
        ).forEach { assertFalse(it, SmsFilterUtility.isValidTransactionSms(it)) }
    }

    @Test fun `a plain word after txn is not a reference number`() {
        assertNull(SmsParser.getReferenceNumber("Rs.20 debited via UPI txn from A/c XX5300 to TEA SHOP"))
        assertEquals("254123452345", SmsParser.getReferenceNumber("UPI txn from A/c XX5300. Ref no 254123452345"))
        assertEquals("AXIS12345", SmsParser.getReferenceNumber("txn of Rs.20 done, txn id AXIS12345"))
    }
}
