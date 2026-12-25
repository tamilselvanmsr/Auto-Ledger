package com.example

import com.example.utils.MandateImport
import com.example.utils.SmsFilterUtility
import com.example.utils.SmsParser
import com.example.utils.UpcomingSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/** Card e-mandates: a completed charge is a transaction, a registration is an Upcoming bill. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MandateSmsTest {

    private val sender = "VM-SBICRD-S"

    private val charge = "Transaction Successful! Rs.2,399.00 has been debited to your SBI Credit Card XX1234 against recurring e-mandate " +
        "registered by you at merchant site. Details: Merchant: ANTHROPICCLAUDESUB SiHub ID: AbCd12EfGh Trxn. Ref. No.: 123456789012 " +
        "Date: 26-Dec-2026. Time: 15:43:27 Manage E-mandate at www.sbicard.com/emandates or call us at 18605001290, 18601801290 " +
        "for any grievances. TnC apply"

    private val registration = "Dear Cardholder, your payment e-Mandate set at merchant platform with your credit card ending 1234 has been " +
        "registered with the following details.\nMerchant: Anthropic, Description: ClaudePro, e-Mandate Limit Amount (INR): 2399.00, " +
        "Frequency: monthly, Start date: 26/12/2026, End date:26/12/2046, Si-Hub ID: AbCd12EfGh. Please note that you have authorised " +
        "debit of 2399.00 from your account towards the first Trxn. against this payment e-Mandate. To manage e-Mandate(s), click: " +
        "https://www.sbicard.com/emandates - SBI Card"

    private fun time(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0, s: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, min, s) }.timeInMillis

    @Test fun `completed e-mandate charge is imported`() {
        val result = SmsParser.parseOffline(charge, sender, time(2026, 12, 26, 15, 44))
        assertNotNull(result)
        assertEquals(2399.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
        assertEquals("1234", result.accountRef)
        assertEquals("Anthropicclaudesub", result.title)
        assertEquals(time(2026, 12, 26, 15, 43, 27), result.parsedTimestamp)
        assertEquals("123456789012", SmsParser.getReferenceNumber(charge))
    }

    @Test fun `failed and future e-mandate charges stay excluded`() {
        assertFalse(SmsFilterUtility.isValidTransactionSms("Rs.500 could not be debited to your card XX1234 against e-mandate."))
        assertFalse(SmsFilterUtility.isValidTransactionSms("Rs.500 has not been debited to your card XX1234 against e-mandate."))
        assertNull(SmsParser.parseOffline("Rs.500 will be debited to your SBI Credit Card XX1234 against e-mandate on 26-Jan-2027.", sender))
    }

    @Test fun `e-mandate registration is not a transaction`() {
        assertNull(SmsParser.parseOffline(registration, sender, time(2026, 12, 26, 15, 40)))
    }

    @Test fun `e-mandate registration becomes a monthly bill due next month`() {
        val smsTime = time(2026, 12, 26, 15, 40)
        val mandate = MandateImport.parse(registration, sender, smsTime)
        assertNotNull(mandate)
        assertEquals("AbCd12EfGh", mandate!!.hubId)
        assertTrue(mandate.firstPaymentTaken)
        val item = MandateImport.toUpcomingItem(mandate, "BILLS", smsTime)!!
        assertEquals("Anthropic", item.title)
        assertEquals(2399.0, item.amount, 0.01)
        assertEquals("MONTHLY", item.frequency)
        assertEquals(time(2046, 12, 26), item.endDate)
        assertFalse(item.autoLog)
        assertEquals("ClaudePro, Card ending 1234, SI Hub ID AbCd12EfGh", item.note)
        assertEquals(time(2027, 1, 26), UpcomingSchedule.nextDue(item))
        // The same SMS found by a scan months later: earlier payments aren't shown as overdue.
        val later = MandateImport.toUpcomingItem(mandate, "BILLS", time(2027, 3, 10))!!
        assertEquals(time(2027, 3, 26), UpcomingSchedule.nextDue(later))
    }

    @Test fun `other mandate SMS add nothing to Upcoming`() {
        val now = time(2026, 12, 26)
        assertNull(MandateImport.parse(charge, sender, now))
        assertNull(MandateImport.parse(registration, "+919876543210", now))
        assertNull(MandateImport.parse(registration.replace("has been registered", "has been cancelled"), sender, now))
        assertNull(MandateImport.parse(registration.replace("monthly", "as presented"), sender, now))
    }
}
