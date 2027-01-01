package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Synthetic examples only; validate against redacted real alerts before relying on them.
class SmsParserTest {
    @Test fun mpesaReceived() = assertEquals(
        ParsedCredit(JOB1, 12500.0),
        SmsParser.parse("MPESA", "ABC123 Confirmed.You have received Ksh12,500.00 from JOHN DOE. New M-PESA balance is Ksh13,000.00")
    )

    @Test fun pesapalSenderMappedToJob1() = assertEquals(
        ParsedCredit(JOB1, 12500.0),
        SmsParser.parse("PESAPAL", "Payment received. KES 12,500.00 credited to your account.")
    )

    @Test fun pesapalLtdSenderMappedToJob1() = assertEquals(
        ParsedCredit(JOB1, 7500.0),
        SmsParser.parse("PESAPAL LTD", "You have received Ksh 7,500.00.")
    )

    @Test fun pesapalDebitIgnored() =
        assertNull(SmsParser.parse("PESAPAL LTD", "KES 500.00 debited from your account."))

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
