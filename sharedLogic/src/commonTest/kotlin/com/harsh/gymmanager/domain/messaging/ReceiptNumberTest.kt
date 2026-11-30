package com.harsh.gymmanager.domain.messaging

import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiptNumberTest {
    @Test
    fun uuidIsCutToItsFirstEightHexDigits() {
        assertEquals("5B279E90", receiptNumber("5b279e90-e878-4c1a-9f3e-2a7d1c0b9e44"))
    }

    @Test
    fun numericIdStaysAsItIs() {
        assertEquals("12", receiptNumber("12"))
    }
}
