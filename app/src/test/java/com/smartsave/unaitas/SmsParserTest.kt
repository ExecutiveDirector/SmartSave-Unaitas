package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

// Made-up messages. Replace with redacted real ones.
class SmsParserTest {
    @Test fun mpesaReceived() = assertEquals(
        JOB1 to 12500.0,
        pair("MPESA", "ABC123 Confirmed.You have received Ksh12,500.00 from JOHN DOE. New M-PESA balance is Ksh13,000.00")
    )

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

    @Test fun sameMessageSameKey() {
        val body = "QWE1234567 Confirmed.You have received Ksh10.00 from X"
        assertEquals("JOB1_MPESA-QWE1234567", SmsParser.parse("MPESA", body)!!.key)
        val equity = "KES 5 credited to your account"
        assertEquals(SmsParser.parse("EquityBank", equity)!!.key, SmsParser.parse("Equity Bank", equity)!!.key)
    }

    @Test fun employerFilter() {
        assertTrue(Filters(mpesa = "acme, beta").accepts(JOB1, "received from ACME LTD"))
        assertFalse(Filters(mpesa = "acme").accepts(JOB1, "received from JOHN"))
        assertTrue(Filters(mpesa = "acme").accepts(SAVING, "sent to UNAITAS"))
    }

    private fun pair(sender: String, body: String) = SmsParser.parse(sender, body)?.let { it.source to it.amount }
}
