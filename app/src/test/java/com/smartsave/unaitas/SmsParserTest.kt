package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Synthetic examples only; validate against redacted real alerts before relying on them.
class SmsParserTest {
    @Test fun ordinaryMpesaDepositIsNotGreenSpoon() = assertNull(
        SmsParser.parse("MPESA", "ABC123 Confirmed.You have received Ksh12,500.00 from JOHN DOE.")
    )

    @Test fun greenSpoonOpenfloatNoticeIsJob1() = assertEquals(
        ParsedCredit(JOB1, 9650.0, "ULS1F84F1F", false),
        SmsParser.parse("OPENFLOAT", "Green Spoon Ltd has transferred KES 9,650.00 to 254700000000 via Openfloat. Mpesa Ref: ULS1F84F1F.")
    )

    @Test fun matchingPesapalMpesaReceiptIsHeldForOpenfloatMatch() = assertEquals(
        ParsedCredit(JOB1_UNMATCHED_PESAPAL, 9650.0, "ULS1F84F1F", true),
        SmsParser.parse("MPESA", "ULS1F84F1F Confirmed.You have received Ksh9,650.00 from PesaPal Ltd 220112 on 28/12/26.")
    )

    @Test fun genericPesapalNoticeIsNotJob1() = assertNull(
        SmsParser.parse("PESAPAL", "Payment received. KES 12,500.00 credited to your account.")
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
