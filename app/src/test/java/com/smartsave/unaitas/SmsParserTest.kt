package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

// Made-up messages. Replace with redacted real ones.
class SmsParserTest {
    @Test fun ordinaryMpesaCreditIsNotGreenSpoon() = assertNull(
        SmsParser.parse("MPESA", "ABC123 Confirmed.You have received Ksh12,500.00 from JOHN DOE.")
    )

    @Test fun greenSpoonOpenfloatIsJob1() = assertEquals(
        ParsedCredit(JOB1, 9650.0, "GREEN-SPOON-ULS1F84F1F"),
        SmsParser.parse("OPENFLOAT", "Green Spoon Ltd has transferred KES 9,650.00 to 254768608605 via Openfloat. Mpesa Ref: ULS1F84F1F")
    )


    @Test fun greenSpoonOpenfloatAirtimeBillIsNonCashBenefit() = assertEquals(
        ParsedCredit(JOB1_BENEFIT, 2100.0, "OPENFLOAT-BILL-R261229.1152.22002d"),
        SmsParser.parse("OPENFLOAT", "Green Spoon Ltd has made a bill payment of KES 2,100.00 for Safaricom Prepaid 254768608605 via Openfloat. Ref: R261229.1152.22002d. For any queries, call us on+254709219000.")
    )

    @Test fun pesapalReceiptWaitsForGreenSpoonOpenfloatMatch() = assertEquals(
        ParsedCredit(JOB1_PENDING, 9650.0, "GREEN-SPOON-ULS1F84F1F"),
        SmsParser.parse("MPESA", "ULS1F84F1F Confirmed.You have received Ksh9,650.00 from PesaPal Ltd 220112 on 28/12/26.")
    )

    @Test fun openfloatAndMpesaShareTheSameReferenceKey() {
        val openfloat = SmsParser.parse("OPENFLOAT", "Green Spoon Ltd has transferred KES 9,650.00 to 254768608605 via Openfloat. Mpesa Ref: ULS1F84F1F")
        val mpesa = SmsParser.parse("MPESA", "ULS1F84F1F Confirmed.You have received Ksh9,650.00 from PesaPal Ltd 220112.")
        assertEquals(openfloat?.key, mpesa?.key)
    }

    @Test fun equityCreditMentioningMpesaIsJob2() = assertEquals(
        JOB2 to 8000.0,
        pair("EquityBank", "KES 8,000.00 has been credited to your account from M-PESA.")
    )

    @Test fun unknownSenderIgnored() =
        assertNull(SmsParser.parse("+254700000000", "You have received Ksh50,000.00 M-PESA"))

    @Test fun mpesaPaymentIgnored() =
        assertNull(SmsParser.parse("MPESA", "ABC123 Confirmed. Ksh500.00 sent to JANE DOE."))

    @Test fun equityDebitIgnored() =
        assertNull(SmsParser.parse("EquityBank", "KES 900 debited. Recipient has received the funds."))

    @Test fun mpesaToUnaitasIsSaving() = assertEquals(
        SAVING to 1000.0,
        pair("MPESA", "QWE1234567 Confirmed. Ksh1,000.00 sent to UNAITAS SACCO for account 123 on 1/1/27.")
    )

    @Test fun equityToUnaitasIsSaving() = assertEquals(
        SAVING to 2000.0, pair("EquityBank", "KES 2,000.00 sent to UNAITAS SACCO. Ref 99.")
    )

    @Test fun paymentFollowedByUnaitasAdvertIsNotSaving() =
        assertNull(SmsParser.parse("MPESA", "QWE1234567 Confirmed. Ksh50.00 sent to JANE DOE. Try UNAITAS today"))

    @Test fun moneyFromUnaitasIsNotSaving() = assertEquals(
        JOB2 to 9000.0, pair("EquityBank", "KES 9,000.00 credited to your account from UNAITAS SACCO")
    )

    @Test fun failedTransactionIgnored() =
        assertNull(SmsParser.parse("MPESA", "Failed. Ksh500.00 sent to UNAITAS SACCO"))

    @Test fun ordinaryMpesaSenderCreditIsExcludedButEquityFingerprintIsStable() {
        val body = "QWE1234567 Confirmed.You have received Ksh10.00 from X"
        assertNull(SmsParser.parse("MPESA", body))
        val equity = "KES 5 credited to your account"
        assertEquals(SmsParser.parse("EquityBank", equity)!!.key, SmsParser.parse("Equity Bank", equity)!!.key)
    }

    @Test fun employerFilter() {
        assertTrue(Filters().accepts(JOB1, "Green Spoon Ltd has transferred KES 100 via Openfloat"))
        assertFalse(Filters().accepts(JOB1, "You have received KES 100 from JOHN"))
        assertTrue(Filters().accepts(JOB1_PENDING, "You have received KES 100 from PesaPal Ltd"))
        assertTrue(Filters(equity = "acme").accepts(JOB2, "credited from ACME LTD"))
        assertFalse(Filters(equity = "acme").accepts(JOB2, "credited from JOHN"))
        assertTrue(Filters(equity = "acme").accepts(SAVING, "sent to UNAITAS"))
    }

    private fun pair(sender: String, body: String) = SmsParser.parse(sender, body)?.let { it.source to it.amount }

    @Test fun equityPaymentToSomeoneIsNotIncome() {
        assertEquals(null, SmsParser.parse("EquityBank", "KES 500.00 to JANE DOE was successful. She received it."))
        assertEquals(JOB2, SmsParser.parse("EquityBank", "KES 500.00 has been credited to your account.")?.source)
    }

    @Test fun equityToMyOwnNumberIsNotIncome() {
        val filters = Filters(myNumber = "0700000000")
        assertEquals(false, filters.accepts(JOB2, "KES 500 received by 254700000000"))
        assertEquals(true, filters.accepts(JOB2, "KES 500 credited to your account"))
    }
}
