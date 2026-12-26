package com.example

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.Account
import com.example.data.BudgetEntry
import com.example.data.FinanceDatabase
import com.example.data.FinanceRepository
import com.example.data.TransactionEntry
import com.example.utils.DebitCards
import com.example.utils.SkippedSms
import com.example.utils.SkippedSmsEntry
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

    @Test fun `a debit card once taken for a credit card is corrected, with its records`() = withDatabase { db ->
        val dao = db.financeDao()
        val debitSms = "Withdrawn Rs.2500 From HDFC Bank Card x4321 At A PLACE On 2025-12-31:20:40:59 Bal Rs.7650.40 Not You? SMS BLOCK DC 4321 to 7300000000"
        val creditSms = "Rs.99 spent on HDFC Bank Card x1111 at SHOP on 2025-12-31. Not You? SMS BLOCK CC 1111 to 7300000000"
        fun card(name: String, digits: String, limit: Double = 0.0) = Account(name = name, balance = 0.0, type = "CREDIT_CARD", lastFour = digits, creditLimit = limit)
        dao.insertAccounts(listOf(card("HDFC CC ·4321", "4321"), card("HDFC CC ·1111", "1111"), card("HDFC CC ·2222", "2222", limit = 5000.0), card("My card", "3333")))
        dao.insertTransactions(
            listOf("HDFC CC ·4321" to debitSms, "HDFC CC ·1111" to creditSms, "HDFC CC ·2222" to debitSms, "My card" to debitSms).map { (account, body) ->
                tx("Cash", 2500.0, account).copy(smsBody = body, smsSender = "VM-HDFCBK-S")
            }
        )
        dao.insertTransaction(tx("Moved", 10.0, "Cash").copy(type = "TRANSFER", note = "[Acc: Cash][To: HDFC CC ·4321][T:A]"))
        assertEquals(listOf("HDFC CC ·4321" to "HDFC Card ·4321"), DebitCards.correctMistyped(app, dao))
        assertEquals(
            mapOf("HDFC Card ·4321" to "DEBIT_CARD", "HDFC CC ·1111" to "CREDIT_CARD", "HDFC CC ·2222" to "CREDIT_CARD", "My card" to "CREDIT_CARD"),
            dao.getAllAccountsOnce().associate { it.name to it.type }
        )
        val records = dao.getAllTransactionsOnce()
        assertEquals(setOf("HDFC Card ·4321", "HDFC CC ·1111", "HDFC CC ·2222", "My card", "Cash"), records.map { it.getAccountName() }.toSet())
        assertEquals("[Acc: Cash][To: HDFC Card ·4321][T:A]", records.single { it.type == "TRANSFER" }.note)
        assertEquals("once is enough", emptyList<Pair<String, String>>(), DebitCards.correctMistyped(app, dao))
    }

    @Test fun `a debit card doesn't repeat its bank account's balance`() = withDatabase { db ->
        val dao = db.financeDao()
        val card = Account(name = "HDFC Card ·4321", balance = 0.0, type = "DEBIT_CARD", lastFour = "4321")
        dao.insertAccount(card)
        assertTrue("the only account of its bank", DebitCards.keepsBalance(dao, card, "VM-HDFCBK-S"))
        dao.insertAccount(Account(name = "HDFC Bank ·8765", balance = 0.0, type = "BANK", lastFour = "8765"))
        assertFalse(DebitCards.keepsBalance(dao, card, "VM-HDFCBK-S"))
        assertTrue("another bank's", DebitCards.keepsBalance(dao, card, "VM-SBIBNK-S"))
    }

    @Test fun `SMS skipped before their bank was known are imported once`() = runBlocking {
        val dao = FinanceDatabase.getDatabase(app).financeDao()
        val now = System.currentTimeMillis()
        val known = SkippedSmsEntry("AX-SBYONO-S", "Your Ac x4321 debited Rs.1,700.00 for transfer to My HDF Ac x8765 dt 01.02.26 Ref 600000000001.", now, "Bank not recognised")
        val unknown = SkippedSmsEntry("AX-NOBANK-S", "Your Ac x4321 debited Rs.55.00 for transfer to a friend Ref 600000000003.", now, "Bank not recognised")
        SkippedSms.add(app, listOf(known, unknown))
        val viewModel = FinanceViewModel(app)
        repeat(2) { viewModel.importRecognisedSms() }
        val record = dao.getAllTransactionsOnce().single { it.smsSender == known.sender }
        assertEquals(listOf("My HDF", "EXPENSE", "SBI Bank ·4321"), listOf(record.title, record.type, record.getAccountName()))
        assertEquals(listOf(unknown), SkippedSms.entries.value)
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
