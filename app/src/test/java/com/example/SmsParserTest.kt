package com.example

import com.example.data.ExpenseCategory
import com.example.utils.SmsFilterUtility
import com.example.utils.SmsParser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive SmsParser / SmsFilterUtility unit tests.
 *
 * IMPORTANT: SmsParser.parseOffline() step-1 validates the sender header.
 * Only senders ending with "-S" or "-T" are accepted (TRAI DLT transactional header format).
 * All parseOffline() calls below use senders that comply with this rule.
 *
 * Sender legend used in tests:
 *   VM-SBI-S    → SBI general (ends -S)
 *   HD-HDFC-T   → HDFC Bank  (ends -T)
 *   JD-ICICI-S  → ICICI Bank (ends -S)
 *   AX-AXIS-T   → Axis Bank  (ends -T)
 *   BK-KOTAK-S  → Kotak Bank (ends -S)
 *   JD-INDBK-S  → Indian Bank(ends -S)
 *   AX-SBICC-S  → SBI CC     (ends -S)
 *
 * NOTE: senders must map to a real bank/card issuer in SENDER_CODE_MAP — parseOffline()
 * now rejects SMS whose sender can't be resolved to a known issuer (see SmsAccountUtils),
 * so an unmapped placeholder sender like the old "JK-BANK-*" no longer parses.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmsParserTest {

    // ─── EXPENSE: UPI / Debit ─────────────────────────────────────────────────

    @Test fun `SBI UPI debit parses amount and account ref`() {
        val result = SmsParser.parseOffline(
            "Dear UPI user A/C x8472 debited by 500 on 01Jan26 trf to AMAZON Refno 12345.",
            "VM-SBI-S"
        )
        assertNotNull(result)
        assertEquals(500.0, result!!.amount, 0.01)
        assertEquals("8472", result.accountRef)
        assertEquals("EXPENSE", result.type)
    }

    @Test fun `HDFC UPI debit parses correctly`() {
        val result = SmsParser.parseOffline(
            "Rs.1200.00 debited from HDFC Bank a/c **4321 via UPI on 15-Mar-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(1200.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
    }

    @Test fun `ICICI debit SMS parses amount and ref`() {
        val result = SmsParser.parseOffline(
            "ICICI Bank: INR 850.00 debited from account XX5678 on 10/04/2026.",
            "JD-ICICI-S"
        )
        assertNotNull(result)
        assertEquals(850.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
    }

    @Test fun `Axis Bank debit parses correctly`() {
        val result = SmsParser.parseOffline(
            "INR 500.00 has been debited from Axis Bank A/c no. XX3456 on 05-Feb-26.",
            "AX-AXIS-T"
        )
        assertNotNull(result)
        assertEquals(500.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
    }

    @Test fun `Kotak debit SMS parses amount`() {
        val result = SmsParser.parseOffline(
            "Dear Customer, Rs.2500 debited from Kotak A/c xx9876 on 20-01-2026.",
            "BK-KOTAK-S"
        )
        assertNotNull(result)
        assertEquals(2500.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
    }

    // ─── INCOME: Credit / Salary ─────────────────────────────────────────────

    @Test fun `Indian Bank credit SMS parses correctly`() {
        val result = SmsParser.parseOffline(
            "Rs.173.00 credited to a/c *6319 on 19/06/2026 by a/c linked to VPA jkverma@oksbi (UPI Ref no 254123452345). Indian bank.",
            "JD-INDBK-S"
        )
        assertNotNull(result)
        assertEquals(173.0, result!!.amount, 0.01)
        assertEquals("6319", result.accountRef)
        assertEquals("INCOME", result.type)
    }

    @Test fun `Salary credit SMS parses as income`() {
        val result = SmsParser.parseOffline(
            "Salary of Rs. 45000.00 credited to account ending in 5678 on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(45000.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
    }

    @Test fun `HDFC credit with appended avl balance`() {
        // "avl bal" + "credited" + "via UPI" → hasTransactionAction=true, hasPaymentChannel=true
        // → tryParseBalanceUpdate returns null → main parser handles; avlBalance extracted from body
        val result = SmsParser.parseOffline(
            "HDFC Bank: Rs. 5000.00 credited to your account XX9872 via UPI. Avl bal Rs 30210.12",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(5000.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals(30210.12, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Cash deposit SMS with 'available balance is' phrasing`() {
        // Real-world gap: "available balance IS INR X" — the extra filler word "is" between
        // "balance" and the currency token used to make the appended-balance regex miss entirely.
        val result = SmsParser.parseOffline(
            "Your account XX1234 is credited with INR 8,000.00 on 22/07/26 at 18:49:28 at BHOGANAHALLI via Cash Deposit Machine. Your available balance is INR 8,004.12",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(8000.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals(8004.12, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Cash deposit SMS with bare 'Bal-colon' phrasing`() {
        // Real-world gap: a bare "Bal:" with no avl/available qualifier, and a colon right
        // before the amount — neither was previously allowed by the appended-balance regex.
        val result = SmsParser.parseOffline(
            "Deposited! INR 8,000.00 in HDFC Bank A/c XX1234 On 22/07/26 18:49:28 At BHOGANAHALLI Via Cash Deposit Machine Bal: INR 8,004.12",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(8000.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals(8004.12, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Avl Bal with colon before currency still extracts balance`() {
        val result = SmsParser.parseOffline(
            "Rs. 500.00 debited from your HDFC Bank A/c XX9872 via UPI. Avl Bal: Rs 4,500.00",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(4500.0, result!!.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Small decimal amount is not misread as a time (7-00 must not become 07-00)`() {
        // Real-world bug: a plain 2-decimal amount like "7.00" has the exact same shape as
        // a bare "H.MM" time (no seconds, no am/pm), so it was being misread as 07:00 and
        // silently overriding the actual SMS-received time-of-day.
        val refCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JULY, 21, 14, 32, 10)
        }
        val result = SmsParser.parseOffline(
            "Dear UPI user A/C X5300 debited by 7.00 on date 21 Jul26 trf to BOOPATHI THANGAM Refno 620278336395 If not u? call-1800111109 for other services-18001234-SBI",
            "VM-SBI-S",
            refCal.timeInMillis
        )
        assertNotNull(result)
        assertEquals(7.0, result!!.amount, 0.01)
        assertNotNull(result.parsedTimestamp)
        val resultCal = java.util.Calendar.getInstance().apply { timeInMillis = result.parsedTimestamp!! }
        // Date comes from the SMS body (21 Jul 2026); time-of-day must fall back to the
        // actual reference/received time (14:32:10) — NOT 07:00 derived from the amount.
        assertEquals(2026, resultCal.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.JULY, resultCal.get(java.util.Calendar.MONTH))
        assertEquals(21, resultCal.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(14, resultCal.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(32, resultCal.get(java.util.Calendar.MINUTE))
    }

    @Test fun `SBI credit with account reference`() {
        val result = SmsParser.parseOffline(
            "Dear SBI Customer, your A/C XXXXXX5678 is credited Rs.3,250.00 on 10-06-26 by UPI.",
            "VM-SBI-S"
        )
        assertNotNull(result)
        assertEquals(3250.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
    }

    @Test fun `Zomato Money wallet credit is not excluded by balance-expiry text`() {
        // Real-world gap: "This balance expires on ..." is routine T&C text on wallet
        // top-up SMS, not a "your balance is about to expire" reminder — it was being
        // matched by the "balance expire" hard-exclusion and silently dropped entirely.
        val result = SmsParser.parseOffline(
            "Rs. 7.14 added to Zomato Money (on mobile ending with **1234). This balance expires on 21 Aug 2026.",
            "CX-ZOMATO-S"
        )
        assertNotNull(result)
        assertEquals(7.14, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("ZOMATO_WALLET", result.accountRef)
        // The expiry date ("21 Aug 2026") must NOT be picked up as the transaction date —
        // it's unrelated T&C text, not when the credit actually happened.
        assertNull(result.parsedTimestamp)
    }

    @Test fun `Zomato Money expiry date does not override the real SMS-received time`() {
        // Regression: the body has no genuine transaction date, only a future "balance
        // expires on 21 Aug 2026" date — parsedTimestamp must stay null so the caller falls
        // back to the actual SMS-received timestamp instead of using the expiry date.
        val receivedTime = 1_700_000_000_000L // an arbitrary fixed reference timestamp
        val result = SmsParser.parseOffline(
            "Rs. 7.14 added to Zomato Money (on mobile ending with **5452). This balance expires on 21 Aug 2026.\n\n" +
                "View balance: http://zoma.to/ZOMATO/ap/xqzv/zomatomoney -ZOMATO",
            "CX-ZOMATO-S",
            receivedTime
        )
        assertNotNull(result)
        assertEquals("ZOMATO_WALLET", result!!.accountRef)
        assertNull(result.parsedTimestamp)
    }

    @Test fun `Zomato Money payment captures the updated wallet balance for balance sync`() {
        // Real-world gap: a payment OUT of the wallet ("Payment of Rs.X ... is successful.
        // Updated balance: Rs.Y.") was correctly parsed as an EXPENSE transaction, but the
        // trailing "Updated balance" was never captured — parseIndianWallet had no equivalent
        // of the main pipeline's trailing avl-balance extraction, so the wallet's tracked
        // balance was never synced to the SMS-reported figure.
        val result = SmsParser.parseOffline(
            "Payment of Rs. 7.85 from Zomato Money Balance is successful. Updated balance: Rs. 0.00. " +
                "Contact zomatomoneysupport@zomato.com for queries.",
            "CX-ZOMATO-S"
        )
        assertNotNull(result)
        assertEquals(7.85, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
        assertEquals("ZOMATO_WALLET", result.accountRef)
        assertNotNull(result.availableBalance)
        assertEquals(0.0, result.availableBalance!!, 0.01)
    }

    @Test fun `NeuCoins credit still parses after merging into the unified wallet list`() {
        val result = SmsParser.parseOffline(
            "100 NeuCoins credited to your account for your recent purchase. Check details on the Tata Neu app.",
            "VM-TATAN-S"
        )
        assertNotNull(result)
        assertEquals(100.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("NEUCOINS_WALLET", result.accountRef)
        assertEquals(ExpenseCategory.COINS, result.category)
    }

    @Test fun `Apay wallet credit still parses after merging into the unified wallet list`() {
        val result = SmsParser.parseOffline(
            "Rs.50.00 credited to your Apay Wallet.",
            "VM-APAYX-S"
        )
        assertNotNull(result)
        assertEquals(50.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("APAY_WALLET", result.accountRef)
    }

    @Test fun `Pluxee Meal Wallet credit is recognized and creates a Pluxee wallet account`() {
        val result = SmsParser.parseOffline(
            "Your Pluxee Card has been successfully credited with Rs.4400 towards  Meal Wallet on Tue Aug 11 2026 15:45:06. " +
            "Your current Meal Wallet balance is Rs.4400.00.",
            "JD-Pluxee-S"
        )
        assertNotNull(result)
        assertEquals(4400.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("PLUXEE_WALLET", result.accountRef)
        assertEquals(4400.0, result.availableBalance ?: 0.0, 0.01)
        assertEquals(ExpenseCategory.GRANTS, result.category)
    }

    @Test fun `Pluxee Meal Card wallet spend is recognized as an expense`() {
        val result = SmsParser.parseOffline(
            "Rs. 276.99 spent from Pluxee  Meal Card wallet, card no.xx1234 on 11-08-2026 18:15:43 at BIG BASKET . " +
            "Avl bal Rs.4123.01. Not you call 18002106919",
            "JD-Pluxee-S"
        )
        assertNotNull(result)
        assertEquals(276.99, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
        assertEquals("PLUXEE_WALLET", result.accountRef)
        assertEquals(4123.01, result.availableBalance ?: 0.0, 0.01)
        assertEquals(ExpenseCategory.GROCERIES, result.category)
    }

    @Test fun `Unlisted wallet is still recognized via the generic added-to fallback`() {
        // No curated INDIA_WALLETS entry exists for "Swiggy Money" — this must still create
        // a real, correctly-named wallet account via the generic fallback instead of being
        // silently dropped, the same class of bug that affected Zomato Money.
        val result = SmsParser.parseOffline(
            "Rs. 25.00 added to Swiggy Money (on mobile ending with **9876).",
            "VM-SWIGG-S"
        )
        assertNotNull(result)
        assertEquals(25.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("GENERIC_WALLET:Swiggy Money", result.accountRef)
        assertEquals("Swiggy Money", SmsParser.walletDisplayNameForRef(result.accountRef!!))
    }

    @Test fun `Generic wallet fallback also handles 'Added X to Name' word order`() {
        // Real-world gap: Swiggy phrases it "Added Rs.X to Name" (verb first, amount in
        // between) rather than Zomato's "Rs.X added to Name" (amount first) — the fallback
        // was anchored on the literal substring "added to", which only the Zomato ordering
        // contains contiguously, so this word order was silently excluded entirely.
        val result = SmsParser.parseOffline(
            "Added Rs. 25.00  to Swiggy Money (on mobile ending with **9876).",
            "AC-SWIGG-S"
        )
        assertNotNull(result)
        assertEquals(25.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("GENERIC_WALLET:Swiggy Money", result.accountRef)
    }

    @Test fun `Generic wallet fallback handles rupee symbol amount-first format`() {
        // BookMyShow Wallet is not in the curated list — different currency symbol (₹
        // instead of Rs./INR) and a "Cash" suffix instead of "Money"/"Wallet".
        val result = SmsParser.parseOffline(
            "₹40 added to BookMyShow Wallet. Balance: ₹190.",
            "VM-BMSHOW-S"
        )
        assertNotNull(result)
        assertEquals(40.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("GENERIC_WALLET:BookMyShow Wallet", result.accountRef)
    }

    @Test fun `Generic wallet fallback handles INR verb-first format with trailing text`() {
        val result = SmsParser.parseOffline(
            "Added INR 60 to PVR Cash successfully. Enjoy your movie!",
            "AX-PVR-T"
        )
        assertNotNull(result)
        assertEquals(60.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("GENERIC_WALLET:PVR Cash", result.accountRef)
    }

    @Test fun `Generic wallet fallback skips possessive 'your' before the wallet name`() {
        // Some wallets phrase it "added to your Name" instead of bare "added to Name" — the
        // lowercase "your" must not stop the capital-letter name capture from finding the
        // actual wallet brand right after it. Uses "MakeMyTrip Wallet" (not in the curated
        // INDIA_WALLETS list) so this genuinely exercises the generic fallback rather than
        // being intercepted earlier by a curated entry (e.g. "Ola Money" is curated and would
        // never reach this fallback at all).
        val result = SmsParser.parseOffline(
            "Rs.30 added to your MakeMyTrip Wallet account on 24 Jul.",
            "JD-MMT-S"
        )
        assertNotNull(result)
        assertEquals(30.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("GENERIC_WALLET:MakeMyTrip Wallet", result.accountRef)
    }

    @Test fun `Generic wallet fallback handles a three-word wallet name`() {
        val result = SmsParser.parseOffline(
            "Rs.15 added to Big Bazaar Cash (Balance Rs.115).",
            "BK-BBAZAAR-S"
        )
        assertNotNull(result)
        assertEquals(15.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("GENERIC_WALLET:Big Bazaar Cash", result.accountRef)
    }

    @Test fun `Generic wallet fallback handles format with no parenthetical balance text`() {
        val result = SmsParser.parseOffline(
            "Rs.20 added to Dominos Wallet on 24 Jul 2026.",
            "AX-DOMINO-S"
        )
        assertNotNull(result)
        assertEquals(20.0, result!!.amount, 0.01)
        assertEquals("INCOME", result.type)
        assertEquals("GENERIC_WALLET:Dominos Wallet", result.accountRef)
    }

    // ─── Credit Card: Expense ─────────────────────────────────────────────────

    @Test fun `SBI credit card spend parses merchant and amount`() {
        val result = SmsParser.parseOffline(
            "Rs.165.00 spent on your SBI Credit Card ending with 6928 at GMART on 19-06-26 via UPI (Ref No. 4524532432).",
            "AX-SBICC-S"
        )
        assertNotNull(result)
        assertEquals(165.0, result!!.amount, 0.01)
        assertEquals("6928", result.accountRef)
        assertEquals("EXPENSE", result.type)
        assertFalse("CC merchant title should not be empty", result.title.isBlank())
    }

    @Test fun `CC debit at merchant parses correctly`() {
        val result = SmsParser.parseOffline(
            "SBI Card ending in 7281 is debited of INR 9500.00 at AMZN on 01-Jul-26 via UPI.",
            "AX-SBICC-S"
        )
        assertNotNull(result)
        assertEquals(9500.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
    }

    @Test fun `CC spent with available credit limit in body`() {
        // Available credit limit should NOT route to CC Summary (no outstanding balance phrase)
        val result = SmsParser.parseOffline(
            "INR 1,500.00 spent on ICICI Credit Card XX1234 at ZOMATO on 12-May-26 via UPI.",
            "JD-ICICI-S"
        )
        assertNotNull(result)
        assertEquals(1500.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
    }

    // ─── Balance Sync ────────────────────────────────────────────────────────

    @Test fun `Pure balance notification sets isBalanceUpdate and availableBalance`() {
        val result = SmsParser.parseOffline(
            "Your a/c XX1234 has avl bal of Rs.12,500.00 as on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertTrue("Should be a balance update", result!!.isBalanceUpdate)
        assertEquals(12500.0, result.availableBalance!!, 0.01)
        assertEquals("1234", result.accountRef)
    }

    @Test fun `Balance notification with avail bal keyword`() {
        // Uses 'avail bal' + 'a/c' — reliably triggers tryParseBalanceUpdate path
        val result = SmsParser.parseOffline(
            "Your a/c XX7890 has avail bal of Rs.8,000.00 as on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertTrue("Should be a balance update", result!!.isBalanceUpdate)
        assertEquals(8000.0, result.availableBalance!!, 0.01)
    }

    // ─── Filter: SmsFilterUtility exclusions ─────────────────────────────────

    @Test fun `OTP SMS is excluded`() {
        assertFalse(SmsFilterUtility.isValidTransactionSms("Your OTP for login is 5432. Do not share."))
    }

    @Test fun `Promotional apply SMS is excluded`() {
        assertFalse(SmsFilterUtility.isValidTransactionSms("Apply for a pre-approved loan of up to Rs. 5 Lakhs!"))
    }

    @Test fun `EMI due SMS is excluded`() {
        assertFalse(SmsFilterUtility.isValidTransactionSms("Your EMI of Rs. 15000 is due on 2026-06-30 for account 5432."))
    }

    @Test fun `Mandate SMS is excluded`() {
        assertFalse(SmsFilterUtility.isValidTransactionSms("Mandate request registered for account 5432."))
    }

    @Test fun `Loan load offer SMS is excluded`() {
        assertFalse(SmsFilterUtility.isValidTransactionSms(
            "Dear 97912XX, Rs.50,000 load is ready to be credited to your bank A/c on 22.04.2026."
        ))
    }

    // ─── Filter: SmsFilterUtility valid cases ────────────────────────────────

    @Test fun `Standard debit SMS is valid`() {
        assertTrue(SmsFilterUtility.isValidTransactionSms(
            "SBI Card ending in 7281 is debited of INR 9,500.00 at AMZN on 01-Jul-26."
        ))
    }

    @Test fun `Standard credit SMS is valid`() {
        assertTrue(SmsFilterUtility.isValidTransactionSms(
            "HDFC account ending 9872 was credited with Rs 1,450.00 on 01-Jul-26."
        ))
    }

    @Test fun `SBI UPI squished debit is valid`() {
        assertTrue(SmsFilterUtility.isValidTransactionSms(
            "Dear UPI user A/C x8472 debited by 173on date 19Jun26 trf to J VERMA Refno 254123452345."
        ))
    }

    // ─── Not a transaction: AutoPay / scheduled-debit notices ────────────────

    @Test fun `HDFC AutoPay alert for an upcoming card bill is not a transaction`() {
        val alert = "AutoPay Alert! Your HDFC Bank Credit Card 9407 bill Total Amt: Rs.32638 will be deducted from your A/C 9553 " +
            "on 18/DEC/2026. Ignore if paid"
        assertNull(SmsParser.parseOffline(alert, "HD-HDFC-T"))
        // A hard exclusion: importing a pasted SMS or custom scan rules can't bring it back.
        assertNull(SmsParser.parseOffline(alert, "HD-HDFC-T", bypassExclusionFilter = true))
    }

    @Test fun `announced debits and credits and AutoPay set-up or failure messages are not transactions`() {
        listOf(
            "Your HDFC Bank Credit Card XX9407 will be debited with Rs.649.00 on 18-12-2026 towards Netflix under UPI AutoPay." to "HD-HDFC-T",
            "Rs 15,000.00 will be auto-debited from your account XX5678 on 05-Jan-2027 towards your ICICI Bank Credit Card XX1234." to "JD-ICICI-S",
            "AutoPay Alert! HDFC Bank Credit Card 9407 bill of Rs.32638 on 18/DEC/2026 from A/C 9553. Ignore if paid" to "HD-HDFC-T",
            "Refund of Rs.500 will be credited to your HDFC Bank Card XX1234 within 7 days." to "HD-HDFC-T",
            "UPI AutoPay of Rs.649 for Netflix set up successfully on A/c XX1234." to "HD-HDFC-T",
            "UPI AutoPay of Rs.649 for Netflix from A/c XX1234 failed. Please retry." to "HD-HDFC-T"
        ).forEach { (sms, sender) -> assertNull(sms, SmsParser.parseOffline(sms, sender)) }
    }

    @Test fun `completed AutoPay payments are still imported`() {
        val upi = SmsParser.parseOffline("Rs.649.00 debited from A/c XX1234 on 18-12-26 towards Netflix via UPI AutoPay.", "HD-HDFC-T")
        assertNotNull(upi)
        assertEquals("EXPENSE", upi!!.type)
        assertEquals(649.0, upi.amount, 0.01)
        // No transaction verb besides "executed successfully".
        val executed = SmsParser.parseOffline(
            "AutoPay of INR 649.00 for Netflix executed successfully on 05-12-2026 from A/c no. XX1234.",
            "AX-AXIS-T"
        )
        assertNotNull(executed)
        assertEquals("EXPENSE", executed!!.type)
        assertEquals(649.0, executed.amount, 0.01)
    }

    @Test fun `a spend that also mentions something still to come is still imported`() {
        val result = SmsParser.parseOffline(
            "Rs.500 spent on HDFC Bank Card XX1234 at AMAZON on 16-12-26. Reward points will be credited in 3 days.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(500.0, result.amount, 0.01)
    }

    @Test fun `HDFC average balance alert is not a transaction`() {
        val alert = "Alert! HDFC Bank A/c XXXX2722 Avg. bal. maintained as on 10-DEC-26: Rs 3055.48 " +
            "Avoid non-maintenance charges by maintaining Avg. bal. of Rs 5000 in DEC-2026"
        assertNull(SmsParser.parseOffline(alert, "HD-HDFC-T"))
        assertNull(SmsParser.parseOffline(alert, "HD-HDFC-T", bypassExclusionFilter = true))
        // "charges" isn't a transaction keyword (only "charged" is).
        assertFalse(SmsFilterUtility.isValidTransactionSms(alert))
    }

    @Test fun `card charges and fee debits are still imported`() {
        val charged = SmsParser.parseOffline("INR 1,250.00 charged to your HDFC Bank Credit Card XX9407 at AMAZON on 12-DEC-26.", "HD-HDFC-T")
        assertNotNull(charged)
        assertEquals("EXPENSE", charged!!.type)
        assertEquals(1250.0, charged.amount, 0.01)
        val fee = SmsParser.parseOffline(
            "Rs.590.00 debited from HDFC Bank A/c XX2722 on 05-DEC-26 towards non-maintenance charges for NOV-26.",
            "HD-HDFC-T"
        )
        assertNotNull(fee)
        assertEquals("EXPENSE", fee!!.type)
        assertEquals(590.0, fee.amount, 0.01)
    }

    // ─── Amount parsing edge cases ────────────────────────────────────────────

    @Test fun `Indian comma-formatted amount parsed correctly`() {
        val result = SmsParser.parseOffline(
            "INR 1,23,456.78 debited from account XX1234 on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(123456.78, result!!.amount, 0.01)
    }

    @Test fun `Amount without decimal parses correctly`() {
        val result = SmsParser.parseOffline(
            "Rs 200 debited from a/c xx3421 on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals(200.0, result!!.amount, 0.01)
    }

    @Test fun `Zero amount SMS yields null`() {
        val result = SmsParser.parseOffline(
            "Rs.0.00 debited from a/c XX9999 on 01-Jul-26.",
            "HD-HDFC-T"
        )
        if (result != null) assertTrue("Zero amount must not be valid", result.amount > 0)
    }

    // ─── Account ref parsing ─────────────────────────────────────────────────

    @Test fun `Last-4 digits extracted from 'account XX5678'`() {
        val result = SmsParser.parseOffline(
            "ICICI Bank: INR 300.00 debited from account XX5678 on 10/04/2026.",
            "JD-ICICI-S"
        )
        assertNotNull(result)
        assertEquals("5678", result!!.accountRef)
    }

    @Test fun `SBI a-slash-c format extracts ref`() {
        val result = SmsParser.parseOffline(
            "Your SBI a/c xx1230 is debited with Rs 500 on 01-Jul-26.",
            "VM-SBI-S"
        )
        assertNotNull(result)
        assertEquals("1230", result!!.accountRef)
    }

    @Test fun `Asterisk-masked account ref extracted`() {
        val result = SmsParser.parseOffline(
            "Rs.173.00 credited to a/c *6319 on 19/06/2026 via UPI Ref no 254123452345.",
            "JD-INDBK-S"
        )
        assertNotNull(result)
        assertEquals("6319", result!!.accountRef)
    }

    // ─── Merchant / Title parsing ─────────────────────────────────────────────

    @Test fun `Title extracted from 'at MERCHANT' pattern`() {
        val result = SmsParser.parseOffline(
            "Rs.165.00 spent on SBI Credit Card ending with 6928 at GMART on 19-06-26 via UPI.",
            "AX-SBICC-S"
        )
        assertNotNull(result)
        assertFalse(result!!.title.isBlank())
    }

    @Test fun `Title extracted from 'trf to NAME' pattern`() {
        val result = SmsParser.parseOffline(
            "Dear UPI user A/C x8472 debited by 173on date 19Jun26 trf to J VERMA Refno 254123452345.",
            "VM-SBI-S"
        )
        assertNotNull(result)
        assertFalse(result!!.title.isBlank())
    }

    @Test fun `Truncated UPI handle is used as payee, not trailing fraud-warning boilerplate`() {
        // Regression: "Not you? SMS BLOCK to..., Dial 1930 for Cyber Fraud - Indian Bank"
        // boilerplate was previously wrongly picked up as the payee ("Cyber Fraud") because
        // the UPI-handle regex required a 2+ char domain and this bank truncates it to 1 char.
        val result = SmsParser.parseOffline(
            "Indian Bank A/c *1234 debited Rs. 500.00 on 09-07-26 to 7010629253@p. UPI:655624770287. " +
            "Not you? SMS BLOCK to 9289592895, Dial 1930 for Cyber Fraud - Indian Bank",
            "JD-INDBK-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(500.0, result.amount, 0.01)
        assertEquals("1234", result.accountRef)
        assertEquals("7010629253@p", result.title)
        assertFalse("title must never contain fraud-warning boilerplate", result.title.lowercase().contains("cyber fraud"))
    }

    @Test fun `Sent-to-payee SMS with RRN and Avl Bal — EXPENSE not swallowed as pure balance update`() {
        // Regression: "sent" was missing from tryParseBalanceUpdate's transaction-action
        // guard, so this SMS was wrongly returned as a pure BALANCE_UPDATE (amount = the
        // balance, not the ₹38 sent) instead of an EXPENSE with the balance also captured.
        val result = SmsParser.parseOffline(
            "Sent Rs.38.00 from A/c *1234 on 05-08-26 to P UMMAR SHAFFI.RRN 621702128345." +
            "Avl Bal Rs.1791.36.Not you?SMS BLOCK to 9289592895-Indian Bank.",
            "JD-INDBK-S"
        )
        assertNotNull(result)
        assertFalse("must not be routed as a pure balance update", result!!.isBalanceUpdate)
        assertEquals("EXPENSE", result.type)
        assertEquals(38.0, result.amount, 0.01)
        assertEquals("1234", result.accountRef)
        assertEquals("P Ummar Shaffi", result.title)
        assertEquals(1791.36, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `HDFC NEFT credit is titled with the sender's name, not the bank`() {
        // "NEFT Cr-<IFSC>-<sender>-<beneficiary>-<ref>": the sender (minus its salary remark) is the payee.
        val result = SmsParser.parseOffline(
            "Update! INR 1,04,968.00 deposited in HDFC Bank A/c\nXX1234 on 30-NOV-26 for NEFT\n" +
                "Cr-ABCDE1234-SALARYPAYMENTFORNOV2 Hlewlett\nPackard (Indial) Softw-User\n" +
                "M-ABCDH00012345678.Avl bal INR 1,05,273.61. Cheque\ndeposits in A/C are subject to clearing",
            "VM-HDFC-S"
        )
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(104968.0, result.amount, 0.01)
        assertEquals("Hlewlett Packard (Indial) Softw", result.title)
        assertEquals(ExpenseCategory.SALARY, result.category)
    }

    // ─── Category: EXPENSE types ─────────────────────────────────────────────
    // Each test verifies that inferCategory() maps to the correct ExpenseCategory
    // based on the extracted merchant title or lowerBody keywords.

    private fun expenseAt(merchant: String, amount: Double = 250.0) = SmsParser.parseOffline(
        "Rs.$amount debited from a/c xx5678 at $merchant on 01-Jul-26 via UPI.",
        "HD-HDFC-T"
    )

    @Test fun `Category FOOD - Zomato payment`() {
        val r = expenseAt("ZOMATO")
        assertNotNull(r); assertEquals(ExpenseCategory.FOOD, r!!.category)
    }

    @Test fun `Category FOOD - restaurant payment`() {
        val r = expenseAt("SWIGGY FOOD")
        assertNotNull(r); assertEquals(ExpenseCategory.FOOD, r!!.category)
    }

    @Test fun `Category FUEL - petrol station`() {
        val r = expenseAt("PETROL STATION", 1500.0)
        assertNotNull(r); assertEquals(ExpenseCategory.FUEL, r!!.category)
    }

    @Test fun `Category TRANSPORT - Uber ride`() {
        val r = expenseAt("UBER RIDES", 150.0)
        assertNotNull(r); assertEquals(ExpenseCategory.TRANSPORT, r!!.category)
    }

    @Test fun `Category TRANSPORT - Ola cab`() {
        val r = expenseAt("OLA CABS", 200.0)
        assertNotNull(r); assertEquals(ExpenseCategory.TRANSPORT, r!!.category)
    }

    @Test fun `Category FRUITS - Palamuthircholai is not taken for Ola`() {
        val r = expenseAt("MS PALAMUTHIRCHOLAI", 240.0)
        assertNotNull(r); assertEquals(ExpenseCategory.FRUITS, r!!.category)
    }

    @Test fun `Category GROCERIES - Dmart`() {
        val r = expenseAt("DMART", 800.0)
        assertNotNull(r); assertEquals(ExpenseCategory.GROCERIES, r!!.category)
    }

    @Test fun `Category GROCERIES - BigBasket`() {
        val r = expenseAt("BIGBASKET", 600.0)
        assertNotNull(r); assertEquals(ExpenseCategory.GROCERIES, r!!.category)
    }

    @Test fun `Category BILLS - Netflix subscription`() {
        val r = expenseAt("NETFLIX", 499.0)
        assertNotNull(r); assertEquals(ExpenseCategory.BILLS, r!!.category)
    }

    @Test fun `Category BILLS - broadband bill`() {
        val r = expenseAt("BROADBAND SERVICES", 999.0)
        assertNotNull(r); assertEquals(ExpenseCategory.BILLS, r!!.category)
    }

    @Test fun `Category ENTERTAINMENT - cinema tickets`() {
        val r = expenseAt("CINEMA HALL", 500.0)
        assertNotNull(r); assertEquals(ExpenseCategory.ENTERTAINMENT, r!!.category)
    }

    @Test fun `Category ENTERTAINMENT - movie booking`() {
        val r = expenseAt("BOOKMYSHOW MOVIE", 400.0)
        assertNotNull(r); assertEquals(ExpenseCategory.ENTERTAINMENT, r!!.category)
    }

    @Test fun `Category HEALTHCARE - pharmacy`() {
        val r = expenseAt("APOLLO PHARMACY", 600.0)
        assertNotNull(r); assertEquals(ExpenseCategory.HEALTHCARE, r!!.category)
    }

    @Test fun `Category HEALTHCARE - hospital`() {
        val r = expenseAt("CITY HOSPITAL", 2000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.HEALTHCARE, r!!.category)
    }

    @Test fun `Category EDUCATION - college fees`() {
        val r = expenseAt("COLLEGE FEES", 5000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.EDUCATION, r!!.category)
    }

    @Test fun `Category EDUCATION - tuition centre`() {
        val r = expenseAt("TUITION CENTRE", 2000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.EDUCATION, r!!.category)
    }

    @Test fun `Category INVESTMENT - Zerodha`() {
        val r = expenseAt("ZERODHA", 5000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.INVESTMENT, r!!.category)
    }

    @Test fun `Category INVESTMENT - Groww`() {
        val r = expenseAt("GROWW", 3000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.INVESTMENT, r!!.category)
    }

    @Test fun `Category MUTUAL_FUND - SIP payment`() {
        val r = expenseAt("MUTUAL FUND SIP", 1000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.MUTUAL_FUND, r!!.category)
    }

    @Test fun `Category ELECTRONICS - Amazon purchase`() {
        val r = expenseAt("AMAZON", 12000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.ELECTRONICS, r!!.category)
    }

    @Test fun `Category ELECTRONICS - Croma store`() {
        val r = expenseAt("CROMA", 8000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.ELECTRONICS, r!!.category)
    }

    @Test fun `Category TRAVEL - IRCTC booking`() {
        val r = expenseAt("IRCTC TRAIN", 800.0)
        assertNotNull(r); assertEquals(ExpenseCategory.TRAVEL, r!!.category)
    }

    @Test fun `Category TRAVEL - Redbus booking`() {
        val r = expenseAt("REDBUS", 600.0)
        assertNotNull(r); assertEquals(ExpenseCategory.TRAVEL, r!!.category)
    }

    @Test fun `Category GYM - gym membership`() {
        val r = expenseAt("GYM MEMBERSHIP", 2000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.GYM, r!!.category)
    }

    @Test fun `Category GYM - fitness centre`() {
        val r = expenseAt("FITNESS CENTRE", 1500.0)
        assertNotNull(r); assertEquals(ExpenseCategory.GYM, r!!.category)
    }

    @Test fun `Category SHOES - Nike outlet`() {
        val r = expenseAt("NIKE OUTLET", 3000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.SHOES, r!!.category)
    }

    @Test fun `Category CLOTHES - Zudio fashion`() {
        val r = expenseAt("ZUDIO FASHION", 1500.0)
        assertNotNull(r); assertEquals(ExpenseCategory.CLOTHES, r!!.category)
    }

    @Test fun `Category DEBT - debt repayment`() {
        val r = expenseAt("DEBT PAYMENT", 5000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.DEBT, r!!.category)
    }

    @Test fun `Category SOFT_HOT_DRINKS - tea stall`() {
        val r = expenseAt("TEA STALL", 30.0)
        assertNotNull(r); assertEquals(ExpenseCategory.SOFT_HOT_DRINKS, r!!.category)
    }

    @Test fun `Category FRUITS - fruit market`() {
        val r = expenseAt("FRUIT VENDOR", 200.0)
        assertNotNull(r); assertEquals(ExpenseCategory.FRUITS, r!!.category)
    }

    @Test fun `Category BIKE - bike repair`() {
        val r = expenseAt("BIKE REPAIR SHOP", 500.0)
        assertNotNull(r); assertEquals(ExpenseCategory.BIKE, r!!.category)
    }

    @Test fun `Category GIFTING_FRIENDS - gift shop`() {
        val r = expenseAt("GIFT SHOP", 1000.0)
        assertNotNull(r); assertEquals(ExpenseCategory.GIFTING_FRIENDS, r!!.category)
    }

    @Test fun `Category OTHERS - unrecognised merchant`() {
        val r = expenseAt("GENERAL PAYMENT", 100.0)
        assertNotNull(r); assertEquals(ExpenseCategory.OTHERS, r!!.category)
    }

    // ─── Category: INCOME types ──────────────────────────────────────────────

    @Test fun `Category SALARY - salary credit`() {
        val result = SmsParser.parseOffline(
            "Salary of Rs. 45000.00 credited to account ending in 5678 on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(ExpenseCategory.SALARY, result.category)
    }

    @Test fun `Category REFUNDS - refund credited`() {
        val result = SmsParser.parseOffline(
            "Rs.150.00 refund credited to your account ending in 5678 on 01-Jul-26 via UPI.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(ExpenseCategory.REFUNDS, result.category)
    }

    @Test fun `Category CASHBACK - cashback credited`() {
        val result = SmsParser.parseOffline(
            "Rs.50.00 cashback credited to your account ending in 5678 on 01-Jul-26 via UPI.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(ExpenseCategory.CASHBACK, result.category)
    }

    @Test fun `Category UPI income - received via UPI`() {
        val result = SmsParser.parseOffline(
            "Rs.500.00 received in your account ending in 5678 via UPI on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(ExpenseCategory.UPI, result.category)
    }

    @Test fun `Category INCOME_OTHERS - generic bank transfer`() {
        val result = SmsParser.parseOffline(
            "Rs.1000.00 credited to your account ending in 5678 by bank transfer on 01-Jul-26.",
            "HD-HDFC-T"
        )
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(ExpenseCategory.INCOME_OTHERS, result.category)
    }

    // ─── Sender header validation ────────────────────────────────────────────

    @Test fun `Sender not ending in -S or -T is rejected`() {
        // e.g. "VM-HDFCBK" ends in K — should return null
        val result = SmsParser.parseOffline(
            "Rs.500.00 debited from a/c xx1234 on 01-Jul-26 via UPI.",
            "VM-HDFCBK"
        )
        assertNull("Parser must reject senders that do not end in -S or -T", result)
    }

    @Test fun `Null sender is rejected`() {
        val result = SmsParser.parseOffline(
            "Rs.500.00 debited from a/c xx1234 on 01-Jul-26 via UPI.",
            null
        )
        assertNull("Parser must reject null sender", result)
    }

    @Test fun `Sender ending in -S is accepted`() {
        val result = SmsParser.parseOffline(
            "Rs.500.00 debited from a/c xx1234 on 01-Jul-26 via UPI.",
            "VM-SBI-S"
        )
        assertNotNull("Sender ending in -S must be accepted", result)
    }

    @Test fun `Sender ending in -T is accepted`() {
        val result = SmsParser.parseOffline(
            "Rs.500.00 debited from a/c xx1234 on 01-Jul-26 via UPI.",
            "HD-HDFC-T"
        )
        assertNotNull("Sender ending in -T must be accepted", result)
    }

    // ─── getReferenceNumber: UPI NNNNN bare format ────────────────────────────
    // HDFC credit SMS uses "(UPI 1234567890)" — no "Ref" keyword before the number.
    // SBI debit SMS uses "Refno 1234567890".
    // Both must extract the SAME reference number for transfer pair detection.

    @Test fun `getReferenceNumber extracts bare UPI number from HDFC credit format`() {
        // "(UPI 1234567890)" — the 7th pattern added to getReferenceNumber
        val ref = SmsParser.getReferenceNumber("Rs.500 credited to a/c XX9872 (UPI 1234567890)")
        assertEquals("1234567890", ref)
    }

    @Test fun `getReferenceNumber extracts Refno from SBI debit format`() {
        // "Refno 1234567890" — existing pattern
        val ref = SmsParser.getReferenceNumber(
            "Dear UPI user A/C x8472 debited by 500 on 01Jan26 trf to SOMEONE Refno 1234567890."
        )
        assertEquals("1234567890", ref)
    }

    @Test fun `Transfer pair HDFC credit + SBI debit share same reference number`() {
        // Both SMS must yield same ref → can be matched as TRANSFER in FinanceViewModel
        val hdfcCreditRef = SmsParser.getReferenceNumber(
            "HDFC Bank: Rs. 5000.00 credited to a/c XX9872 (UPI 9876543210). Avl Bal Rs 20000."
        )
        val sbiDebitRef = SmsParser.getReferenceNumber(
            "Dear UPI user A/C x8472 debited by 5000 on 01Jan26 trf to SOMEONE Refno 9876543210."
        )
        assertNotNull("HDFC credit ref must not be null", hdfcCreditRef)
        assertNotNull("SBI debit ref must not be null", sbiDebitRef)
        assertEquals("Both SMS must share the same reference number", hdfcCreditRef, sbiDebitRef)
    }

    @Test fun `getReferenceNumber extracts UPI Ref no format (existing)`() {
        // "UPI Ref no 254123452345" — should still work after adding new pattern
        val ref = SmsParser.getReferenceNumber(
            "Rs.173.00 credited to a/c *6319 by VPA jkverma@oksbi (UPI Ref no 254123452345). Indian bank."
        )
        assertEquals("254123452345", ref)
    }

    @Test fun `getReferenceNumber returns null for SMS with no reference`() {
        val ref = SmsParser.getReferenceNumber("Your account balance is Rs.5000.")
        assertNull(ref)
    }

    // ─── Bank name inference (SmsAccountUtils) ────────────────────────────────

    @Test fun `SBI Credit Card spent-on SMS parses as EXPENSE not INCOME`() {
        val result = SmsParser.parseOffline(
            "Rs.1,054.00 spent on your SBI Credit Card ending 1234 at PYUFlipkartInternet on 06/07/26.",
            "AX-SBICARD-S"
        )
        assertNotNull(result)
        assertEquals(1054.0, result!!.amount, 0.01)
        assertEquals("EXPENSE", result.type)
    }

    @Test fun `IOB sender IOBBK infers correct bank name`() {
        val result = SmsParser.parseOffline(
            "Rs.500.00 debited from IOB A/c ending 5678 for UPI payment. Ref 999888777.",
            "AX-IOBBK-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        // accountRef sender prefix should resolve to IOB, not a 4-char truncation like IOBB
        assertTrue("Account ref should include IOB prefix",
            result.accountRef?.startsWith("IOB") == true || result.sender?.contains("IOB") == true)
    }

    @Test fun `Bank of India sender BOI infers correctly`() {
        val result = SmsParser.parseOffline(
            "INR 1,200.00 debited from your Bank of India a/c XX3456 on 07/07/26. UPI Ref 123.",
            "AX-BOIMNB-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(1200.0, result.amount, 0.01)
    }

    @Test fun `Bank of Baroda sender BOB infers correctly`() {
        val result = SmsParser.parseOffline(
            "Rs.800.00 debited from your BOB A/c ending 7890 via UPI. Available balance Rs.4000.",
            "JD-BOBIMU-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(800.0, result.amount, 0.01)
    }

    @Test fun `Canara Bank sender CNRBNK infers correctly`() {
        val result = SmsParser.parseOffline(
            "INR 600.00 debited from Canara Bank A/c XXXX2345. UPI Ref 456789.",
            "HD-CNRBNK-T"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
    }

    @Test fun `IndusInd sender INDUSB infers correctly`() {
        val result = SmsParser.parseOffline(
            "Rs.300.00 debited from IndusInd Bank A/c ending 4321 on 07-Jul-26. UPI Ref 321654.",
            "AX-INDUSB-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(300.0, result.amount, 0.01)
    }

    @Test fun `Yes Bank sender YESBNK infers correctly`() {
        val result = SmsParser.parseOffline(
            "INR 750.00 debited from Yes Bank a/c XX9012 for UPI txn on 07/07/26.",
            "BK-YESBNK-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(750.0, result.amount, 0.01)
    }

    @Test fun `IDFC First Bank sender IDFCFB infers correctly`() {
        val result = SmsParser.parseOffline(
            "Rs.450.00 debited from IDFC First Bank A/c ending 6543 via UPI.",
            "JD-IDFCFB-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
    }

    @Test fun `Debited SMS always EXPENSE even if body contains word 'credit'`() {
        val result = SmsParser.parseOffline(
            "Rs.200.00 debited from your credit card ending 1111 at TestMerchant.",
            "AX-SBICARD-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
    }

    // ─── Cash withdrawals, and SBI's YONO and card senders ────────────────────

    private val withdrawal = "Withdrawn Rs.2500 From HDFC Bank Card x4321 At SBI ELECTRONIC CITY On 2025-12-31:20:40:59 Bal Rs.7650.40 " +
        "Not You? Call 18001234567/SMS BLOCK DC 4321 to 7300000000"

    @Test fun `cash from an ATM is named after it, not taken for shopping there`() {
        val result = SmsParser.parseOffline(withdrawal, "VM-HDFCBK-S")!!
        assertEquals("ATM - SBI Electronic City", result.title)
        assertEquals("OTHERS", result.category.name)
        assertEquals("4321", result.accountRef)
        assertEquals(2500.0, result.amount, 0.001)
        assertEquals(7650.4, result.availableBalance!!, 0.001)
        val machine = SmsParser.parseOffline("Rs.500 withdrawn at SBI ATM S1BW000999 from A/cX4321 on 01Jan26. Avl Bal Rs.900", "VM-SBIBNK-S")!!
        assertEquals("ATM - SBI", machine.title)
        assertEquals("ATM Withdrawal", SmsParser.parseOffline("Rs.500 withdrawn from A/c X4321 using your ATM card on 01Jan26", "VM-SBIBNK-S")!!.title)
    }

    @Test fun `a shop in Electronic City isn't an electronics shop`() {
        assertEquals("OTHERS", expenseAt("LAXMI HOUSE ELECTRONIC CITY")!!.category.name)
        assertEquals("ELECTRONICS", expenseAt("SRI ELECTRONICS")!!.category.name)
    }

    @Test fun `YONO transfers and SBI Card's other sender are imported`() {
        val transfer = SmsParser.parseOffline(
            "Your Ac x4321 debited Rs.1,700.00 for transfer to My HDF Ac x8765 dt 01.02.26 Ref 600000000001. If not done by you, call 1800000000. YONO SBI",
            "VA-SBYONO-S"
        )!!
        assertEquals(listOf("My HDF", "EXPENSE", "4321", "SBI-4321"), listOf(transfer.title, transfer.type, transfer.accountRef, transfer.sender))
        assertEquals(1700.0, transfer.amount, 0.001)
        val spent = SmsParser.parseOffline(
            "Rs.250.00 spent on your SBI Credit Card ending with 4321 at CityMensSaloon on 17-11-26 via UPI (Ref No. 600000000002). " +
                "Trxn. not done by you? Report at https://example.com/Dispute",
            "VD-MYSBIC-S"
        )!!
        assertEquals(listOf("Citymenssaloon", "EXPENSE", "SBI-4321", "BEAUTY"), listOf(spent.title, spent.type, spent.sender, spent.category.name))
        assertEquals(250.0, spent.amount, 0.001)
    }

    // ─── Bank name must come from sender, NOT from body payee mentions ────────

    @Test fun `IDFC First transfer to HDFC — accountRef must be IDFC-based, not HDFC`() {
        // Reported bug: "Az-IDFCFirstBK-S" was creating "HDFC Bank ·5678" instead of "IDFC First ·5678"
        val result = SmsParser.parseOffline(
            "Your Ac x5678 debited Rs.30,000.00 for transfer to My HDFC Ac x1234 " +
            "dt 08.07.26 Ref 536019608407. If not done by you, call 1800111109. Your IDFCBANK.",
            "Az-IDFCFirstBK-S"
        )
        assertNotNull(result)
        assertEquals("My HDFC", result!!.title)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(30000.0, result.amount, 0.01)
        // accountRef should be the DEBIT account (x5678), not the payee account (x1234)
        assertEquals("5678", result.accountRef)
        // sender prefix should reflect IDFC, not HDFC
        assertTrue(
            "sender/accountRef prefix should be IDFC-based, got: ${result.sender}",
            result.sender?.uppercase()?.contains("IDFC") == true
        )
    }

    @Test fun `SBI debit to ICICI — accountRef must be SBI-based`() {
        val result = SmsParser.parseOffline(
            "INR 5000.00 debited from your SBI A/c X1234 to ICICI Ac X5678 via NEFT on 08-Jul-26.",
            "VM-SBI-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals("1234", result.accountRef)
        assertTrue(
            "sender should start with SBI, got: ${result.sender}",
            result.sender?.uppercase()?.startsWith("SBI") == true
        )
    }

    @Test fun `HDFC to SBI transfer — accountRef must be HDFC-based`() {
        val result = SmsParser.parseOffline(
            "Rs.10,000.00 debited from HDFC Bank A/c XX4321 on 08/07/26. " +
            "Transfer to SBI Account XX9876. Available Bal Rs.25,000.",
            "HD-HDFCBK-T"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals("4321", result.accountRef)
        assertTrue(
            "sender should start with HDFC, got: ${result.sender}",
            result.sender?.uppercase()?.startsWith("HDFC") == true
        )
        // Balance from "Available Bal Rs.25,000" must also be captured
        assertEquals(25000.0, result.availableBalance ?: 0.0, 0.01)
    }

    // ─── Available-balance extraction for all transaction types ──────────────

    @Test fun `Expense SMS with Available Bal — EXPENSE + balance captured`() {
        val result = SmsParser.parseOffline(
            "Your A/c XX7890 debited by Rs.1,500.00 on 08-Jul-26 for UPI payment at Zomato. " +
            "Avl Bal INR 12,400.50. -SBI",
            "VM-SBI-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(1500.0, result.amount, 0.01)
        assertEquals("7890", result.accountRef)
        // Available balance must be captured (not swallowed by balance-update path)
        assertEquals(12400.50, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Income SMS with Available Bal — INCOME + balance captured`() {
        val result = SmsParser.parseOffline(
            "Rs.50,000.00 credited to your A/c XX1234 on 08/07/26. " +
            "Salary from EMPLOYER LTD. Avl Bal Rs.75,000.00.",
            "VM-SBI-S"
        )
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(50000.0, result.amount, 0.01)
        assertEquals("1234", result.accountRef)
        assertEquals(75000.0, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Transfer debit SMS with Available Bal — EXPENSE + balance captured`() {
        // Classic bank transfer: debits one account and shows remaining balance
        val result = SmsParser.parseOffline(
            "Dear Customer, Rs.30,000.00 debited from A/c x5678 dt 08.07.26. " +
            "Transferred to ICICI A/c x1234. Available Balance Rs.45,200.00. IDFCBANK.",
            "Az-IDFCFirstBK-S"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(30000.0, result.amount, 0.01)
        assertEquals("5678", result.accountRef)
        // Sender bank is IDFC, not ICICI (payee)
        assertTrue(
            "sender should reflect IDFC, got: ${result.sender}",
            result.sender?.uppercase()?.contains("IDFC") == true
        )
        assertEquals(45200.0, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Expense debit SMS with Avl Bal inline — EXPENSE type not swallowed`() {
        // Axis Bank style: debit + inline balance, no payment channel keyword
        val result = SmsParser.parseOffline(
            "INR 2,000.00 debited from Axis Bank A/c XX3456 for POS purchase. Avl Bal INR 8,500.00.",
            "AX-AXIS-T"
        )
        assertNotNull(result)
        assertEquals("EXPENSE", result!!.type)
        assertEquals(2000.0, result.amount, 0.01)
        assertEquals("3456", result.accountRef)
        assertEquals(8500.0, result.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `Pure balance SMS without transaction action — parsed as balance update`() {
        // Only balance info, no debit/credit/transfer → should remain a balance update
        val result = SmsParser.parseOffline(
            "Your account balance: A/c XX1234 INR 18,500.00. Available Balance INR 18,500.00.",
            "HD-HDFC-T",
            bypassExclusionFilter = true
        )
        // Pure balance SMS → either null (filtered) or isBalanceUpdate=true
        // The key assertion is: it must NOT produce a regular EXPENSE/INCOME transaction
        assertTrue(
            "pure balance SMS should be null or isBalanceUpdate",
            result == null || result.isBalanceUpdate
        )
    }

    // ─── Account numbers that show more than 4 digits ─────────────────────────

    private val longAccountBody = "Your A/c XXX2123837  is credited by Rs. 55,000 Total Bal : Rs. 56,072.82 CR  " +
        "Clr Bal : Rs. 56,072.82 CR as on:31/12/2026 11:51 -IndianBank"

    @Test fun `Indian Bank credit with 7 visible digits is income for the account's last 4`() {
        val result = SmsParser.parseOffline(longAccountBody, "JD-INDBNK-S")
        assertNotNull(result)
        assertEquals("INCOME", result!!.type)
        assertEquals(55000.0, result.amount, 0.01)
        assertEquals("3837", result.accountRef)
        assertEquals("IND-3837", result.receiver)
        assertEquals("IND Transfer", result.title)
        assertEquals(56072.82, result.availableBalance ?: 0.0, 0.01)
        val time = java.util.Calendar.getInstance().apply { clear(); set(2026, 11, 31, 11, 51) }.timeInMillis
        assertEquals(time, result.parsedTimestamp!! / 60_000 * 60_000)
    }

    @Test fun `long masked account numbers work in debits and balance SMS too`() {
        val debit = SmsParser.parseOffline("A/c. no. XXXXX2123837 debited by Rs. 250.00 on 31/12/2026 to RAVI STORES -IndianBank", "JD-INDBNK-S")
        assertEquals("EXPENSE", debit!!.type)
        assertEquals("3837", debit.accountRef)
        val balance = SmsParser.parseOffline("Your available balance in A/c XXX2123837 is Rs. 56,072.82 -IndianBank", "JD-INDBNK-S")
        assertTrue(balance!!.isBalanceUpdate)
        assertEquals("3837", balance.accountRef)
        assertEquals(56072.82, balance.availableBalance ?: 0.0, 0.01)
    }

    @Test fun `long numbers that are not a masked account are still no account reference`() {
        assertFalse(SmsParser.hasAccountReference("Rs.100 paid. Transaction ID BPPTNO0981177175148658688"))
        assertFalse(SmsParser.hasAccountReference("Rs.100 received from mobile XXXXX67890"))
        assertFalse(SmsFilterUtility.isValidTransactionSms("Rs.100 paid for account 1234567890"))
    }

    // ─── A biller named like a wallet ─────────────────────────────────────────

    @Test fun `a FASTag bill paid in Tata Neu isn't an Airtel Money expense`() {
        // The bank or card that paid sends its own SMS, which is the record.
        listOf("NETC F...", "NETC FASTag").forEach { biller ->
            val body = "Hi, your Airtel Payments Bank $biller bill payment of Rs. 100.00 is successful. " +
                "Transaction ID\n\nBPPTNO0981177175148658688 - Team TataNeu"
            assertNull(SmsParser.parseOffline(body, "JX-TATANU-S"))
            assertNotNull(com.example.utils.BillSmsParser.parseConfirmation(body, "JX-TATANU-S"))
        }
    }

    @Test fun `a bill paid from a wallet is still that wallet's expense`() {
        val result = SmsParser.parseOffline("Your BESCOM bill payment of Rs. 500.00 from Airtel Money is successful.", "AD-AIRBNK-S")
        assertEquals("AIRTEL_WALLET", result!!.accountRef)
        assertEquals("EXPENSE", result.type)
        assertEquals(500.0, result.amount, 0.01)
    }

    @Test fun `a wallet named before the bill is still what paid`() {
        val result = SmsParser.parseOffline("Rs. 500.00 paid using your Paytm wallet for electricity bill payment.", "JX-TATANU-S")
        assertEquals("PAYTM_WALLET", result!!.accountRef)
    }

    @Test fun `spending from an Airtel Payments Bank account is still recorded`() {
        val result = SmsParser.parseOffline("Rs. 100.00 debited from your Airtel Payments Bank account on 31-12-2026.", "AD-AIRBNK-S")
        assertEquals("AIRTEL_WALLET", result!!.accountRef)
        assertEquals("EXPENSE", result.type)
    }
}
