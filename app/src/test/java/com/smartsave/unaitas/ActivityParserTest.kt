package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivityParserTest {
    @Test fun personToPersonMpesaTransferKeepsRecipientAndTimestamp() {
        val parsed = ActivityParser.parse(
            "MPESA",
            "QWE1234567 Confirmed. Ksh1,250.00 sent to JANE DOE 0712345678 on 1/1/27 at 10:20 AM. New M-PESA balance is Ksh3,000.00.",
            1767262800000L
        )
        assertEquals(1250.0, parsed?.amount)
        assertEquals(FlowKind.TRANSFER, parsed?.kind)
        assertEquals("JANE DOE 0712345678", parsed?.recipient)
        assertEquals(1767262800000L, parsed?.date)
    }

    @Test fun merchantPaymentIsPurchase() {
        val parsed = ActivityParser.parse("MPESA", "QWE1234567 Confirmed. Ksh450.00 paid to QUICKMART on 1/1/27.")
        assertEquals(FlowKind.PURCHASE, parsed?.kind)
        assertEquals(450.0, parsed?.amount)
    }

    @Test fun withdrawalIsNotPurchase() {
        val parsed = ActivityParser.parse("MPESA", "QWE1234567 Confirmed. Ksh2,000.00 withdrawn from 123456 - Agent 123.")
        assertEquals(FlowKind.WITHDRAWAL, parsed?.kind)
    }

    @Test fun failedAndUnknownSenderMessagesAreIgnored() {
        assertNull(ActivityParser.parse("MPESA", "Failed. Ksh500.00 sent to JANE DOE"))
        assertNull(ActivityParser.parse("+254700000000", "Ksh500.00 sent to JANE DOE"))
    }

    @Test fun paybillIsABillWithoutNumbers() {
        val made = MoneyActivity("x", 85.0, 0L, FlowKind.TRANSFER, "SAMPLE  MOBILE LTD for account 000111")
        assertEquals("SAMPLE MOBILE LTD", tidy(made).recipient)
        assertEquals(FlowKind.BILL, tidy(made).kind)
        assertEquals("JANE DOE", tidy(made.copy(recipient = "JANE  DOE 0700000000")).recipient)
    }

    @Test fun ziidiWorksBothWays() {
        assertEquals(FlowKind.ZIIDI_DEPOSIT, ActivityParser.parse("MPESA", "ABCDE12345 Confirmed. Ksh500.00 sent to ZIIDI on 1/1/27.")?.kind)
        assertEquals(FlowKind.ZIIDI_WITHDRAWAL, ActivityParser.parse("MPESA", "ABCDE12346 Confirmed. You have received Ksh200.00 from ZIIDI.")?.kind)
        assertEquals(null, ActivityParser.parse("MPESA", "Invest in Ziidi from Ksh100 today"))
    }
}
