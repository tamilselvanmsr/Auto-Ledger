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
import com.example.utils.SmsBillKeys
import com.example.utils.SmsParser
import com.example.utils.UpcomingReminders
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

    private val bescomBody = "Your BESCOM bill payment of Rs. 1515.00 is successful. Total amount paid: Rs. 1540.03 including convenience fee (if any). " +
        "Click on the link for more details"
    private val airtelBody = "Hi Customer, we have received a payment of Rs. 487.64 for your Airtel Black ID 10000000000000. " +
        "To download the payment receipt, click https://example.com"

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

    @Test fun `payment confirmations are read without the card's limit`() {
        val card = BillSmsParser.parseConfirmation(paymentBody, "VM-SBICRD-S")!!
        assertTrue(card.isCardPayment)
        assertEquals("SBI", card.bank)
        assertEquals(listOf(36597.0), card.amounts)
        assertNull(BillSmsParser.parseConfirmation(paymentBody.replace("have received", "have not received"), "VM-SBICRD-S"))
        val power = BillSmsParser.parseConfirmation(bescomBody, "JX-TATANU-S")!!
        assertFalse(power.isCardPayment)
        assertEquals(listOf(1515.0, 1540.03), power.amounts)
        assertNotNull(BillSmsParser.parseConfirmation(airtelBody, "AD-AIRBIL-S"))
    }

    // ── From the bill to "paid" ───────────────────────────────────────────────

    @Test fun `a card payment without a number settles its bill but is never a record`() = withDao { dao ->
        dao.addCard(limit = 400000.0, available = 300000.0)
        // Newest first, as an inbox scan reads them.
        BillAutomation.process(app, dao, listOf(paymentSms, billSms), since, now)
        assertTrue(dao.getAllTransactionsOnce().isEmpty())
        assertEquals(300000.0, dao.getAccountByName("SBI CC ·1234")!!.availableLimit, 0.001)
        assertTrue(SkippedSms.entries.value.isEmpty())
        assertNull("paid", UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
        assertNotNull(history().single().paidBy)

        // Scanning again changes nothing.
        val again = BillAutomation.process(app, dao, listOf(paymentSms, billSms), since, now)
        assertEquals(emptyList<Pair<String, String>>(), again.messages)
        assertEquals(1, dao.getAllRecurringTransactionsSync().size)
        assertEquals(1, history().size)
    }

    @Test fun `a card payment split over two accounts still settles the bill and leaves the bank debit alone`() = withDao { dao ->
        dao.addCard()
        val debit = TransactionEntry(
            title = "Cred Club", amount = 36591.0, category = "OTHERS", type = "EXPENSE", timestamp = time(2027, 1, 5, 10),
            smsBody = "A/c *2045 debited Rs.36591.00 to CRED club", note = "[Acc: Indian Bank ·2045]"
        )
        dao.insertTransaction(debit)
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        assertEquals(debit, dao.getAllTransactionsOnce().single().copy(id = 0))
        assertNull(UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
    }

    private suspend fun moveBack(dao: FinanceDao) {
        app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).edit().remove(UpcomingSchedule.HISTORY_PREF_KEY).commit()
        dao.updateRecurringTransaction(dao.getAllRecurringTransactionsSync().single().copy(lastExecutedDate = 0L))
    }

    @Test fun `an undone match is made again only by a manual scan`() = withDao { dao ->
        dao.addCard()
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        val entry = history().single()
        BillAutomation.undone(app, entry.title, entry.dueDate, entry.paidBy!!)
        moveBack(dao)
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        assertEquals(time(2027, 1, 7), UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now, manualScan = true)
        assertNull(UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
    }

    @Test fun `a match answered with Not this stays ruled out, even for a manual scan`() = withDao { dao ->
        dao.addCard()
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now)
        val entry = history().single()
        app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).edit()
            .putStringSet("not_this_bill_matches", setOf("${entry.title}|${entry.dueDate}|${entry.paidBy}")).commit()
        moveBack(dao)
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now, manualScan = true)
        assertEquals(time(2027, 1, 7), UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
    }

    @Test fun `added and marked rows are new until Upcoming is closed`() = withDao { dao ->
        dao.addCard()
        BillAutomation.process(app, dao, listOf(billSms), since, time(2026, 12, 21))
        val item = BillAutomation.itemRowKey(dao.getAllRecurringTransactionsSync().single().id)
        assertEquals(setOf(item), BillAutomation.newRows(app))
        BillAutomation.clearNewRows(app)
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now, manualScan = true)
        assertEquals(setOf(BillAutomation.doneRowKey(history().single().id)), BillAutomation.newRows(app))
        BillAutomation.clearNewRows(app)
        BillAutomation.process(app, dao, listOf(billSms, paymentSms), since, now, manualScan = true)
        assertTrue(BillAutomation.newRows(app).isEmpty())
    }

    @Test fun `an old Airtel Black payment of 100 less marks the bill added by hand`() = withDao { dao ->
        dao.insertRecurringTransaction(planned("Airtel Black", 587.64, time(2026, 12, 13), UpcomingSchedule.ONCE))
        val paid = IncomingSms(airtelBody, "AD-AIRBIL-S", time(2026, 12, 6, 9), parsed = false)
        BillAutomation.process(app, dao, listOf(paid), since, time(2026, 12, 26), manualScan = true)
        assertNull(UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
        val entry = history().single()
        assertEquals("what was really paid", 487.64, entry.amount, 0.001)
        assertEquals(587.64, entry.billedAmount!!, 0.001)
        assertEquals("Paid ₹487.64 for a bill of ₹587.64 (₹100.00 less)",
            UpcomingSchedule.amountDifferenceNote(entry.amount, entry.billedAmount!!, false, java.text.DecimalFormat("₹0.00")))
        assertNull(UpcomingSchedule.amountDifferenceNote(587.64, 587.64, false, java.text.DecimalFormat("₹0.00")))
    }

    @Test fun `a completed bill keeps its note`() = withDao { dao ->
        dao.insertRecurringTransaction(planned("Airtel Black", 487.64, time(2026, 12, 13)).copy(note = "Home connection"))
        val paid = IncomingSms(airtelBody, "AD-AIRBIL-S", time(2026, 12, 6, 9), parsed = false)
        val result = BillAutomation.process(app, dao, listOf(paid), since, time(2026, 12, 10))
        assertEquals("Home connection", history().single().note)
        assertEquals(2, result.messages.single().second.lines().size)
    }

    @Test fun `card bills are shown on opening from 7 days before, other bills only once overdue`() {
        val today = time(2026, 12, 20, 15)
        val overdue = planned("House Rent", 100.0, time(2026, 12, 19))
        val card = planned("HDFC card", 100.0, time(2026, 12, 27))
        val fromSms = planned("SBI bill", 100.0, time(2026, 12, 25)).copy(note = "From SMS, Card ending 1234")
        val later = planned("ICICI Credit Card", 100.0, time(2026, 12, 28))
        val others = listOf(planned("BESCOM bill", 100.0, time(2026, 12, 21)), planned("Gift card", 100.0, time(2026, 12, 21)), mandateItem())
        assertEquals(listOf(overdue, fromSms, card), UpcomingReminders.launchPrompt(others + later + card + fromSms + overdue, today))
    }

    @Test fun `an exact payment takes the bill before a nearly equal one`() = withDao { dao ->
        dao.insertRecurringTransaction(planned("Airtel Black", 587.64, time(2026, 12, 13), UpcomingSchedule.ONCE))
        val near = IncomingSms(airtelBody, "AD-AIRBIL-S", time(2026, 12, 6, 9), parsed = false)
        val exact = near.copy(body = airtelBody.replace("487.64", "587.64"), timestamp = time(2026, 12, 8, 9))
        BillAutomation.process(app, dao, listOf(near, exact), since, time(2026, 12, 10))
        assertEquals(587.64, history().single().amount, 0.001)
    }

    // ── Paid by UPI, without the biller's name ────────────────────────────────

    private val upiCardBody = "Txn Rs.412.35\nOn HDFC Bank Card 4321\nAt *ecom@axisb\nby UPI 100000000001\nOn 06-12\nNot You?\n" +
        "Call 18000000000/SMS BLOCK CC 4321 to 7000000000."

    private fun paid(title: String, amount: Double, at: Long, smsBody: String? = null) =
        TransactionEntry(title = title, amount = amount, category = "UPI", type = "EXPENSE", timestamp = at, smsBody = smsBody)

    private suspend fun FinanceDao.dueDates() = getAllRecurringTransactionsSync().associate { it.title to UpcomingSchedule.nextDue(it) }

    @Test fun `a UPI payment that names nobody settles the bill with exactly its amount`() = withDao { dao ->
        val at = time(2026, 12, 6, 18)
        val read = SmsParser.parseOffline(upiCardBody, "JD-HDFCBK-S", at)!!
        assertEquals("ecom@axisb", read.title)
        assertEquals("EXPENSE", read.type)
        dao.insertRecurringTransaction(planned("BSNL Postpaid bill", 412.35, time(2026, 12, 7), UpcomingSchedule.ONCE))
        dao.insertRecurringTransaction(planned("Club fee", 500.0, time(2026, 12, 7)))
        dao.insertTransaction(paid(read.title, read.amount, at, upiCardBody))
        dao.insertTransaction(paid("shop@okbank", 500.0, at))
        val result = BillAutomation.process(app, dao, emptyList(), since, time(2026, 12, 27), manualScan = true)
        assertEquals("only asked about the round amount", mapOf("BSNL Postpaid bill" to null, "Club fee" to time(2026, 12, 7)), dao.dueDates())
        assertEquals(at, history().single().doneAt)
        assertEquals("Marked as paid", result.messages.single().first)
    }

    @Test fun `a payment settles a bill by its amount only when nothing else speaks against it`() {
        val due = time(2026, 12, 7)
        fun answer(payee: String, amount: Double, at: Long = time(2026, 12, 6), item: RecurringTransaction = planned("BSNL Postpaid", amount, due)) =
            BillMatcher.paidByAmount(paid(payee, amount, at), item, item.startDate)
        assertEquals(BillMatcher.Answer.PAID, answer("ecom@axisb", 412.35))
        assertEquals(BillMatcher.Answer.PAID, answer("Google Pay", 412.35))
        assertEquals(BillMatcher.Answer.PAID, answer("BSNL", 412.35))
        assertEquals("another name", BillMatcher.Answer.ASK, answer("Swiggy", 412.35))
        assertEquals("a round amount", BillMatcher.Answer.ASK, answer("ecom@axisb", 412.0))
        assertEquals(BillMatcher.Answer.NO, answer("Swiggy", 412.0))
        assertEquals("last month's", BillMatcher.Answer.NO, answer("ecom@axisb", 412.35, time(2026, 11, 7)))
        assertEquals("too late", BillMatcher.Answer.NO, answer("ecom@axisb", 412.35, time(2026, 12, 18)))
        assertEquals("another amount", BillMatcher.Answer.NO, answer("ecom@axisb", 412.35, item = planned("BSNL Postpaid", 412.45, due)))
        assertEquals("has its own SMS", BillMatcher.Answer.NO, answer("ecom@axisb", 649.5, time(2027, 1, 9), mandateItem(649.5)))
    }

    @Test fun `two bills of the same amount are told apart by name or left alone`() {
        fun duesAfter(payee: String): Map<String, Long?> {
            app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).edit().clear().commit()
            var dues = emptyMap<String, Long?>()
            withDao { dao ->
                dao.insertRecurringTransaction(planned("BSNL Postpaid", 412.35, time(2026, 12, 7)))
                dao.insertRecurringTransaction(planned("Water bill", 412.35, time(2026, 12, 6)))
                dao.insertTransaction(paid(payee, 412.35, time(2026, 12, 5)))
                BillAutomation.process(app, dao, emptyList(), since, time(2026, 12, 8))
                dues = dao.dueDates()
            }
            return dues
        }
        assertEquals(mapOf("BSNL Postpaid" to time(2026, 12, 7), "Water bill" to time(2026, 12, 6)), duesAfter("ecom@axisb"))
        assertEquals(mapOf("BSNL Postpaid" to time(2027, 1, 7), "Water bill" to time(2026, 12, 6)), duesAfter("BSNL Postpaid GPay"))
    }

    @Test fun `a bill added by hand isn't added again from its SMS`() = withDao { dao ->
        fun sms(body: String, sender: String, at: Long) = IncomingSms(body, sender, at, parsed = false)
        val lastMonth = sms(
            "Your BSNL Postpaid bill payment of Rs. 412.35 is successful. Total amount paid: Rs. 420.1 including convenience fee (if any).",
            "JD-TATANU-S", time(2026, 11, 7, 9)
        )
        val ready = sms("Your BSNL Postpaid bill of Rs. 412.35 is ready. Pay by 07-Dec to avoid late charges: https://example.com", "JD-MYTNEU-S", time(2026, 12, 2, 9))
        val reminder = sms("Your BSNL Postpaid bill of Rs. 412.35 is due in 3 days. Pay now to avoid late charges: https://example.com", "JK-TNBPAY-S", time(2026, 12, 4, 9))
        assertEquals(time(2026, 12, 7), BillSmsParser.parseBill(reminder.body, reminder.sender, reminder.timestamp)!!.dueDate)
        assertNull(SmsParser.parseOffline(reminder.body, reminder.sender, reminder.timestamp))

        dao.insertRecurringTransaction(planned("BSNL Postpaid bill", 400.0, time(2026, 12, 7)))
        BillAutomation.process(app, dao, listOf(lastMonth, ready, reminder), time(2026, 11, 1), time(2026, 12, 4, 10))
        assertEquals("last month's payment isn't for this bill", mapOf("BSNL Postpaid bill" to time(2026, 12, 7)), dao.dueDates())
        assertEquals("the SMS knows the amount", 412.35, dao.getAllRecurringTransactionsSync().single().amount, 0.001)

        dao.insertTransaction(paid("ecom@axisb", 412.35, time(2026, 12, 6, 18)))
        repeat(2) { BillAutomation.process(app, dao, listOf(reminder), since, time(2026, 12, 6, 19)) }
        assertEquals("paid, and its reminder adds nothing", mapOf("BSNL Postpaid bill" to time(2027, 1, 7)), dao.dueDates())
    }

    private fun planned(title: String, amount: Double, due: Long, frequency: String = "MONTHLY") = RecurringTransaction(
        title = title, amount = amount, category = "BILLS", type = "EXPENSE", frequency = frequency, startDate = due,
        endDate = if (frequency == UpcomingSchedule.ONCE) due else Long.MAX_VALUE, autoLog = false
    )

    @Test fun `BESCOM and Airtel Black confirmations mark those bills paid`() = withDao { dao ->
        dao.insertRecurringTransaction(planned("BESCOM bill", 1515.0, time(2026, 12, 15)))
        dao.insertRecurringTransaction(planned("Airtel Black", 487.64, time(2026, 12, 12)))
        dao.insertRecurringTransaction(planned("Airtel Broadband", 1179.0, time(2026, 12, 12)))
        val sms = listOf(
            IncomingSms(bescomBody, "JX-TATANU-S", time(2026, 12, 10, 9), parsed = false),
            IncomingSms(airtelBody, "AD-AIRBIL-S", time(2026, 12, 6, 9), parsed = false)
        )
        repeat(2) { BillAutomation.process(app, dao, sms, since, time(2026, 12, 10, 10)) }
        val due = dao.getAllRecurringTransactionsSync().associate { it.title to UpcomingSchedule.nextDue(it) }
        assertEquals(time(2027, 1, 15), due["BESCOM bill"])
        assertEquals(time(2027, 1, 12), due["Airtel Black"])
        assertEquals(time(2026, 12, 12), due["Airtel Broadband"])
        assertTrue(dao.getAllTransactionsOnce().isEmpty())
        assertTrue("nothing to import without an account number", SkippedSms.entries.value.isEmpty())
    }

    @Test fun `a confirmation needs the name and the amount, or it asks`() {
        val at = time(2026, 12, 10)
        val payment = BillSmsParser.parseConfirmation(bescomBody, "JX-TATANU-S")!!
        fun answer(title: String, amount: Double, due: Long = time(2026, 12, 15)) = BillMatcher.confirms(payment, at, planned(title, amount, due), due)
        assertEquals(BillMatcher.Answer.PAID, answer("Bescom", 1515.0))
        assertEquals(BillMatcher.Answer.PAID, answer("Bescom", 1540.03))
        assertEquals(BillMatcher.Answer.NEAR, answer("Bescom", 1400.0))
        assertEquals(BillMatcher.Answer.ASK, answer("Bescom", 1000.0))
        assertEquals(BillMatcher.Answer.ASK, answer("Bescom Electricity", 1515.0))
        assertEquals(BillMatcher.Answer.NO, answer("House Rent", 1515.0))
        assertEquals(BillMatcher.Answer.NO, answer("Bescom", 1515.0, time(2027, 1, 15)))
    }

    @Test fun `a deleted SMS bill comes back with a scan unless it isn't wanted`() = withDao { dao ->
        val before = time(2026, 12, 21)
        BillAutomation.process(app, dao, listOf(billSms), since, before)
        val first = dao.getAllRecurringTransactionsSync().single()
        dao.updateRecurringTransaction(first.copy(title = "My card", note = null, startDate = time(2027, 1, 20)))
        BillAutomation.process(app, dao, listOf(billSms), since, before)
        assertEquals("an edited bill isn't doubled", 1, dao.getAllRecurringTransactionsSync().size)

        dao.deleteRecurringTransactionById(first.id)
        BillAutomation.process(app, dao, listOf(billSms), since, before)
        val second = dao.getAllRecurringTransactionsSync().single()

        SmsBillKeys.neverAgain(app, second)
        dao.deleteRecurringTransactionById(second.id)
        BillAutomation.process(app, dao, listOf(billSms), since, before)
        assertTrue(dao.getAllRecurringTransactionsSync().isEmpty())
    }

    @Test fun `a part payment doesn't mark the bill paid`() = withDao { dao ->
        dao.addCard()
        val part = paymentSms.copy(body = paymentBody.replace("36,597.00", "5,000.00"))
        BillAutomation.process(app, dao, listOf(billSms, part), since, now)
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

    @Test fun `Airtel Black and ACT Fibernet bills are added, and their payments settle them`() = withDao { dao ->
        val airtelBill = IncomingSms(
            "Airtel Black Bill: Your bill for 10000000000000 dated 03-Dec-2026 is ready.\nBill Amount: Rs. 587.64 (incl. tax) | Due By: 13-Dec-2026\n" +
                "If you pay after the due date: Rs. 687.64 (incl. late payment charges).\nBill Breakdown:\nCharges for this month: Rs. 587.64(incl. tax)\n" +
                "Plan Rental: Rs. 498.00\nTax: Rs. 89.64\n" +
                "View your bill & get up to 25% cashback on Airtel Black payments with Airtel Axis Bank Credit Card. Visit https://example.com",
            "AD-AIRBIL-S", time(2026, 12, 3, 9), parsed = false
        )
        val actBill = IncomingSms(
            "Your ACT Fibernet bill of Rs. 914.50 is ready. Pay by 15-Dec to avoid late charges: https://example.com - Tata Neu",
            "JX-TATANU-S", time(2026, 12, 5, 9), parsed = false
        )
        val bills = listOf(airtelBill, actBill)
        bills.forEach { assertNull(SmsParser.parseOffline(it.body, it.sender, it.timestamp)) }
        BillAutomation.process(app, dao, bills, since, time(2026, 12, 5, 10))
        fun summary(items: List<RecurringTransaction>) = items.map { Triple(it.title, it.amount, UpcomingSchedule.nextDue(it)) }.toSet()
        assertEquals(
            setOf(Triple("Airtel Black", 587.64, time(2026, 12, 13)), Triple("ACT Fibernet", 914.5, time(2026, 12, 15))),
            summary(dao.getAllRecurringTransactionsSync())
        )
        val actPaid = IncomingSms(
            "Your ACT Fibernet bill payment of Rs. 914.50 is successful. Total amount paid: Rs. 929.6 including convenience fee (if any). " +
                "Click on the link for more details: https://example.com - Tata Neu",
            "JX-TATANU-S", time(2026, 12, 8, 9), parsed = false
        )
        // Airtel's payment is for a little less than its bill, which still counts as paid.
        val airtelPaid = IncomingSms(airtelBody, "AD-AIRBIL-S", time(2026, 12, 6, 9), parsed = false)
        BillAutomation.process(app, dao, bills + actPaid + airtelPaid, since, time(2026, 12, 8, 10))
        assertEquals(
            setOf(Triple("Airtel Black", 587.64, null), Triple("ACT Fibernet", 914.5, null)),
            summary(dao.getAllRecurringTransactionsSync())
        )
        assertTrue(dao.getAllTransactionsOnce().isEmpty())
    }

    @Test fun `a due date without a year is the nearest one`() {
        val body = "Your ACT Fibernet bill of Rs. 914.50 is ready. Pay by 5-Jan to avoid late charges."
        assertEquals(time(2027, 1, 5), BillSmsParser.parseBill(body, "JX-TATANU-S", time(2026, 12, 26))!!.dueDate)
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

    /** The record SmsParser makes from a card payment SMS that names the card. */
    private val cardPaymentRecord = TransactionEntry(
        title = "Credit Card Payment", amount = 36597.0, category = "INCOME_OTHERS", type = "INCOME", timestamp = time(2027, 1, 5, 11),
        smsBody = "Payment of Rs.36,597.00 received towards your SBI Credit Card ending 1234", note = "[Acc: SBI CC ·1234]"
    )

    @Test fun `a card payment and its bank debit become one transfer`() = withDao { dao ->
        dao.addCard()
        dao.insertAccount(Account(name = "Indian Bank ·2045", balance = 0.0, type = "BANK", lastFour = "2045"))
        dao.insertTransaction(
            TransactionEntry(
                title = "Cred Club", amount = 36597.0, category = "OTHERS", type = "EXPENSE", timestamp = time(2027, 1, 4, 20),
                smsBody = "A/c *2045 debited Rs.36597.00 to CRED club", note = "[Acc: Indian Bank ·2045]"
            )
        )
        dao.insertTransaction(cardPaymentRecord)
        BillAutomation.process(app, dao, listOf(billSms), since, now)
        val transfer = dao.getAllTransactionsOnce().single()
        assertEquals("TRANSFER", transfer.type)
        assertEquals("Indian Bank ·2045", transfer.getAccountName())
        assertTrue(transfer.note!!.contains("[To: SBI CC ·1234]"))
        assertNull("still settles the bill", UpcomingSchedule.nextDue(dao.getAllRecurringTransactionsSync().single()))
        // A rescan recognises the card's SMS although its own record is gone.
        assertTrue(isDuplicateImportedTransaction(transfer, "card SMS", "Credit Card Payment", 36597.0, "INCOME", paymentSms.timestamp, null, "SBI CC ·1234"))
        BillAutomation.process(app, dao, listOf(billSms), since, now)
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
        dao.insertTransaction(cardPaymentRecord)
        BillAutomation.process(app, dao, listOf(billSms), since, now)
        assertEquals(setOf("EXPENSE", "INCOME"), dao.getAllTransactionsOnce().map { it.type }.toSet())
    }

    // ── Transfers between own accounts ────────────────────────────────────────

    @Test fun `a transfer to one's own account and its credit become one transfer`() = withDao { dao ->
        listOf("SBI Bank ·4321" to "4321", "HDFC Bank ·8765" to "8765").forEach { (name, digits) ->
            dao.insertAccount(Account(name = name, balance = 0.0, type = "BANK", lastFour = digits))
        }
        fun record(title: String, type: String, body: String, account: String, at: Long) = TransactionEntry(
            title = title, amount = 1700.0, category = "OTHERS", type = type, timestamp = at, smsBody = body, note = "[Acc: $account]"
        )
        val at = time(2027, 1, 4, 10)
        val debitBody = "Your Ac x4321 debited Rs.1,700.00 for transfer to My HDF Ac x8765 dt 04.01.27 Ref 600000000001."
        val creditBody = "Rs.1700.00 credited to HDFC Bank A/c XX8765 on 04-01-27 (IMPS 600000000009)"
        dao.insertTransaction(record("My HDF", "EXPENSE", debitBody, "SBI Bank ·4321", at))
        dao.insertTransaction(record("Imps Transfer", "INCOME", creditBody, "HDFC Bank ·8765", at + 60_000))
        val result = BillAutomation.process(app, dao, emptyList(), since, now)
        val transfer = dao.getAllTransactionsOnce().single()
        assertEquals("TRANSFER", transfer.type)
        assertEquals("SBI Bank ·4321", transfer.getAccountName())
        assertTrue(transfer.note!!.contains("[To: HDFC Bank ·8765]"))
        assertEquals("Transfer merged", result.messages.single().first)
        // A rescan brings neither half back.
        listOf(Triple(debitBody, "EXPENSE", "SBI Bank ·4321"), Triple(creditBody, "INCOME", "HDFC Bank ·8765")).forEach { (body, type, account) ->
            assertTrue(type, isDuplicateImportedTransaction(transfer, body, "Any", 1700.0, type, at + 60_000, SmsParser.getReferenceNumber(body), account))
        }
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
