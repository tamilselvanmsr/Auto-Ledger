package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.Account
import com.example.data.FinanceDao
import com.example.data.FinanceDatabase
import com.example.data.RecurringTransaction
import com.example.data.TransactionEntry
import com.example.utils.BillAutomation
import com.example.utils.BillMatcher
import com.example.utils.BillSmsParser
import com.example.utils.IncomingSms
import com.example.utils.SkippedSms
import com.example.utils.SmsParser
import com.example.utils.UpcomingSchedule
import com.example.utils.isDuplicateImportedTransaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/** Bills from SMS, card payments without a card number, automatic "paid" marks and the skipped SMS list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BillAutomationTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    private val billBody = "Your credit card bill for SBI XXXX-1234 has been generated.\nTotal amount: INR 36,597.00\nDue date: January 07, 2027\n" +
        "Tap on the link to pay: https://example.com/pay and avoid late payment fees. - CRED"
    private val paymentBody = "We have received payment of Rs.36,597.00 via BBPS & the same has been credited to your SBI Credit Card. " +
        "Your available limit is Rs.364,521.99."

    private fun time(y: Int, m: Int, d: Int, h: Int = 0): Long = Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, 0, 0) }.timeInMillis

    private val billSms = IncomingSms(billBody, "VM-CREDIN-S", time(2026, 12, 19, 10), parsed = false)
    private val paymentSms = IncomingSms(paymentBody, "VM-SBICRD-S", time(2027, 1, 5, 11), parsed = false)
    private val now = time(2027, 1, 5, 12)
    private val since = time(2026, 12, 1)

    @Before fun clearSettings() {
        listOf("finance_settings", "skipped_sms").forEach { app.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        SkippedSms.load(app)
    }

    private fun withDao(block: suspend (FinanceDao) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(app, FinanceDatabase::class.java).allowMainThreadQueries().build()
        try {
            runBlocking { block(db.financeDao()) }
        } finally {
            db.close()
        }
    }

    private suspend fun FinanceDao.addCard(name: String = "SBI CC ·1234", lastFour: String = "1234", limit: Double = 0.0, available: Double = 0.0) =
        insertAccount(Account(name = name, balance = 0.0, type = "CREDIT_CARD", lastFour = lastFour, creditLimit = limit, availableLimit = available))

    private fun history() = UpcomingSchedule.parseHistory(
        app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]")
    )

    // ── Reading the SMS ───────────────────────────────────────────────────────

    @Test fun `a card bill from CRED is read, whichever of its senders is used`() {
        for (sender in listOf("VM-CREDIN-S", "VM-CREDLT-S")) {
            val bill = BillSmsParser.parseBill(billBody, sender)
            assertNotNull(sender, bill)
            assertEquals("SBI Credit Card ·1234", bill!!.title)
            assertEquals(36597.0, bill.amount, 0.001)
            assertEquals(time(2027, 1, 7), bill.dueDate)
            assertNull("a bill isn't an expense", SmsParser.parseOffline(billBody, sender))
        }
    }

    @Test fun `the total due is used, not the minimum due`() {
        val bill = BillSmsParser.parseBill(
            "HDFC Bank Credit Card ending 4321 statement is ready. Min Amt Due: Rs.1,830.00 Total Amt Due: Rs.18,300.50 Due date: 07-Jan-27.", "VM-HDFCBK-S"
        )!!
        assertEquals(18300.50, bill.amount, 0.001)
        assertEquals("HDFC Credit Card ·4321", bill.title)
        assertEquals(time(2027, 1, 7), bill.dueDate)
    }

    @Test fun `other bills are named after the biller and payments aren't bills`() {
        val bill = BillSmsParser.parseBill("Your Airtel Broadband bill of Rs.1,179 is due on 05/01/2027. Pay now.", "VM-AIRTEL-S")!!
        assertEquals("Airtel Broadband", bill.title)
        assertNull(bill.lastFour)
        assertNull(BillSmsParser.parseBill("Payment of Rs.1,179 received for your Airtel bill due on 05/01/2027.", "VM-AIRTEL-S"))
        assertNull(BillSmsParser.parseBill("Your Airtel bill of Rs.1,179 is due on 05/01/2027.", "+919876543210"))
    }

    @Test fun `a card payment that names no card is recognised`() {
        val payment = BillSmsParser.parseCardPaymentWithoutNumber(paymentBody, "VM-SBICRD-S")
        assertEquals(36597.0, payment!!.amount, 0.001)
        assertEquals("SBI", payment.bank)
        assertNull(BillSmsParser.parseCardPaymentWithoutNumber(paymentBody.replace("have received", "have not received"), "VM-SBICRD-S"))
    }

    // ── From the bill to "paid" ───────────────────────────────────────────────

    @Test fun `the bill gives the card, and its payment marks it paid`() = withDao { dao ->
        dao.addCard(limit = 400000.0, available = 300000.0)
        dao.addCard("SBI CC ·9999", "9999")
        // Newest first, as an inbox scan reads them.
        val result = BillAutomation.process(app, dao, listOf(paymentSms, billSms), since, now)

        val tx = dao.getAllTransactionsOnce().single()
        assertEquals("INCOME", tx.type)
        assertEquals("SBI CC ·1234", tx.getAccountName())
        assertEquals(1, result.imported.size)
        // The payment's own amount is freed up. The limit quoted in the SMS isn't used.
        assertEquals(336597.0, dao.getAccountByName("SBI CC ·1234")!!.availableLimit, 0.001)

        val item = dao.getAllRecurringTransactionsSync().single()
        assertEquals(36597.0, item.amount, 0.001)
        assertNull("paid", UpcomingSchedule.nextDue(item))
        assertEquals(BillMatcher.txKey(tx), history().single().paidBy)

        // Scanning again changes nothing.
        val again = BillAutomation.process(app, dao, listOf(paymentSms, billSms), since, now)
        assertEquals(emptyList<Pair<String, String>>(), again.messages)
        assertEquals(1, dao.getAllTransactionsOnce().size)
        assertEquals(1, dao.getAllRecurringTransactionsSync().size)
        assertEquals(1, history().size)
    }

    @Test fun `an undone match isn't made again`() = withDao { dao ->
        dao.addCard()
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        val entry = history().single()
        BillAutomation.reject(app, entry.title, entry.dueDate, entry.paidBy!!)
        app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).edit().remove(UpcomingSchedule.HISTORY_PREF_KEY).commit()
        dao.updateRecurringTransaction(dao.getAllRecurringTransactionsSync().single().copy(lastExecutedDate = 0L))
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        assertEquals(time(2027, 1, 7), UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
    }

    @Test fun `without a bill, a payment is never guessed between two cards`() = withDao { dao ->
        dao.addCard()
        dao.addCard("SBI CC ·9999", "9999")
        BillAutomation.process(app, dao, listOf(paymentSms), since, now)
        assertTrue(dao.getAllTransactionsOnce().isEmpty())
        assertEquals("Couldn't tell which card was paid", SkippedSms.entries.value.single().reason)
    }

    @Test fun `without a bill, the bank's only card is used`() = withDao { dao ->
        dao.addCard()
        dao.addCard("HDFC CC ·4321", "4321")
        BillAutomation.process(app, dao, listOf(paymentSms), since, now)
        assertEquals("SBI CC ·1234", dao.getAllTransactionsOnce().single().getAccountName())
    }

    @Test fun `a part payment doesn't mark the bill paid`() = withDao { dao ->
        dao.addCard()
        val part = paymentSms.copy(body = paymentBody.replace("36,597.00", "5,000.00"))
        BillAutomation.process(app, dao, listOf(billSms, part), since, now)
        assertEquals(1, dao.getAllTransactionsOnce().size)
        assertEquals(time(2027, 1, 7), UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
    }

    @Test fun `the same bill from the bank and from CRED is kept once, and old bills are left out`() = withDao { dao ->
        val fromBank = IncomingSms(
            "SBI Credit Card ending 1234: Total Amt Due Rs.36,597.00, Min Amt Due Rs.1,830.00. Due date 07/01/2027.", "VM-SBICRD-S",
            time(2026, 12, 20), parsed = false
        )
        BillAutomation.process(app, dao, listOf(billSms, fromBank), since, time(2026, 12, 21))
        assertEquals(1, dao.getAllRecurringTransactionsSync().size)
        dao.clearAllRecurringTransactions()
        BillAutomation.reset(app)
        BillAutomation.process(app, dao, listOf(billSms), since, time(2027, 2, 1))
        assertTrue(dao.getAllRecurringTransactionsSync().isEmpty())
    }

    // ── Repeating items and mandates ──────────────────────────────────────────

    private fun mandateItem(amount: Double = 649.0) = RecurringTransaction(
        title = "Netflix", amount = amount, category = "BILLS", type = "EXPENSE", frequency = "MONTHLY", startDate = time(2027, 1, 10),
        endDate = Long.MAX_VALUE, autoLog = false, note = "Card ending 1234, SI Hub ID AbCd12EfGh"
    )

    @Test fun `a mandate's charge moves it to the next month, even at a new price`() = withDao { dao ->
        dao.insertRecurringTransaction(mandateItem())
        dao.insertTransaction(
            TransactionEntry(
                title = "Netflix", amount = 699.0, category = "BILLS", type = "EXPENSE", timestamp = time(2027, 1, 10, 9),
                smsBody = "Rs.699 debited, SiHub ID: AbCd12EfGh", note = "[Acc: SBI CC ·1234]"
            )
        )
        BillAutomation.process(app, dao, emptyList(), since, time(2027, 1, 10, 10))
        assertEquals(time(2027, 2, 10), UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
    }

    @Test fun `an announced debit updates the bill and a cancellation removes it`() = withDao { dao ->
        dao.insertRecurringTransaction(mandateItem())
        val notice = IncomingSms(
            "Rs.699.00 will be debited on 12-01-2027 from your card for e-mandate. Merchant: Netflix, SiHub ID: AbCd12EfGh", "VM-SBICRD-S",
            time(2027, 1, 8), parsed = false
        )
        BillAutomation.process(app, dao, listOf(notice), since, time(2027, 1, 8))
        val item = dao.getAllRecurringTransactionsSync().single()
        assertEquals(699.0, item.amount, 0.001)
        assertEquals(time(2027, 1, 12), UpcomingSchedule.nextDue(item))

        val cancelled = notice.copy(body = "Your e-Mandate with SiHub ID: AbCd12EfGh has been cancelled successfully.")
        BillAutomation.process(app, dao, listOf(cancelled), since, time(2027, 1, 8))
        assertTrue(dao.getAllRecurringTransactionsSync().isEmpty())
    }

    @Test fun `a payment to someone else never settles a bill`() {
        val item = mandateItem().copy(note = null)
        fun paid(title: String, day: Int) = TransactionEntry(title = title, amount = 649.0, category = "X", type = "EXPENSE", timestamp = time(2027, 1, day))
        assertTrue(BillMatcher.settles(paid("Netflix India", 9), item, item.startDate, null))
        assertFalse(BillMatcher.settles(paid("Swiggy", 9), item, item.startDate, null))
        assertFalse(BillMatcher.settles(paid("Netflix India", 20), item, item.startDate, null))
    }

    // ── Card payment and bank debit ───────────────────────────────────────────

    @Test fun `a card payment and its bank debit become one transfer`() = withDao { dao ->
        dao.addCard()
        dao.insertAccount(Account(name = "Indian Bank ·2045", balance = 0.0, type = "BANK", lastFour = "2045"))
        dao.insertTransaction(
            TransactionEntry(
                title = "Cred Club", amount = 36597.0, category = "OTHERS", type = "EXPENSE", timestamp = time(2027, 1, 4, 20),
                smsBody = "A/c *2045 debited Rs.36597.00 to CRED club", note = "[Acc: Indian Bank ·2045]"
            )
        )
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        val transfer = dao.getAllTransactionsOnce().single()
        assertEquals("TRANSFER", transfer.type)
        assertEquals("Indian Bank ·2045", transfer.getAccountName())
        assertTrue(transfer.note!!.contains("[To: SBI CC ·1234]"))
        assertNull("still settles the bill", UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
        // A rescan recognises the card's SMS although its own record is gone.
        assertTrue(isDuplicateImportedTransaction(transfer, "card SMS", "Credit Card Payment", 36597.0, "INCOME", paymentSms.timestamp, null, "SBI CC ·1234"))
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        assertEquals(1, dao.getAllTransactionsOnce().size)
    }

    @Test fun `an unrelated debit of the same amount stays an expense`() = withDao { dao ->
        dao.addCard()
        dao.insertTransaction(
            TransactionEntry(
                title = "Jeweller", amount = 36597.0, category = "SHOPPING", type = "EXPENSE", timestamp = time(2027, 1, 4),
                smsBody = "A/c *2045 debited Rs.36597.00 to Jeweller", note = "[Acc: Indian Bank ·2045]"
            )
        )
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        assertEquals(setOf("EXPENSE", "INCOME"), dao.getAllTransactionsOnce().map { it.type }.toSet())
    }

    // ── Skipped SMS ───────────────────────────────────────────────────────────

    @Test fun `skipped SMS give a reason, leave out OTPs and stay dismissed`() = withDao { dao ->
        val body = "Rs.499 paid to Bookshop from a/c XX2045. Offers apply."
        val sms = IncomingSms(body, "VM-INDBNK-S", now, parsed = false)
        val otp = IncomingSms("OTP 123456 for Rs.499 to be charged on card XX1234. Never share your OTP.", "VM-SBICRD-S", now, parsed = false)
        BillAutomation.process(app, dao, listOf(sms, otp), since, now)
        val entry = SkippedSms.entries.value.single()
        assertEquals("Contains \"apply\"", entry.reason)
        val parsed = SmsParser.parseSkipped(entry.body, entry.sender, entry.timestamp)!!
        assertEquals(499.0, parsed.amount, 0.001)
        assertEquals("EXPENSE", parsed.type)
        SkippedSms.dismiss(app, entry)
        BillAutomation.process(app, dao, listOf(sms), since, now)
        assertTrue(SkippedSms.entries.value.isEmpty())
    }
}
