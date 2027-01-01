package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Made-up messages. Replace with redacted real ones.
class SmsParserTest {
    @Test fun mpesaReceived() = assertEquals(
        ParsedCredit(JOB1, 12500.0),
        SmsParser.parse("MPESA", "ABC123 Confirmed.You have received Ksh12,500.00 from JOHN DOE. New M-PESA balance is Ksh13,000.00")
    )

    @Test fun equityCreditMentioningMpesaIsJob2() = assertEquals(
        ParsedCredit(JOB2, 8000.0),
        SmsParser.parse("EquityBank", "KES 8,000.00 has been credited to your account from M-PESA.")
    )

    @Test fun unknownSenderIgnored() =
        assertNull(SmsParser.parse("+254700000000", "You have received Ksh50,000.00 M-PESA"))

    @Test fun mpesaPaymentIgnored() =
        assertNull(SmsParser.parse("MPESA", "ABC123 Confirmed. Ksh500.00 sent to JANE DOE."))

    @Test fun equityDebitIgnored() =
        assertNull(SmsParser.parse("EquityBank", "KES 900 debited. Recipient has received the funds."))
}
