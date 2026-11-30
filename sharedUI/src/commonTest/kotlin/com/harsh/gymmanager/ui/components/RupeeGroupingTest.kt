package com.harsh.gymmanager.ui.components

import androidx.compose.ui.text.AnnotatedString
import kotlin.test.Test
import kotlin.test.assertEquals

class RupeeGroupingTest {
    private fun shown(typed: String) = RupeeGrouping.filter(AnnotatedString(typed)).text.text

    @Test
    fun groupsTheIndianWay() {
        assertEquals("500", shown("500"))
        assertEquals("1,500", shown("1500"))
        assertEquals("15,000", shown("15000"))
        assertEquals("1,50,000", shown("150000"))
        assertEquals("10,00,000", shown("1000000"))
        assertEquals("1,23,45,678", shown("12345678"))
    }

    @Test
    fun leavesAnythingButDigitsAlone() {
        assertEquals("12a45", shown("12a45"))
    }

    @Test
    fun keepsTheCursorOnTheSameDigit() {
        val mapping = RupeeGrouping.filter(AnnotatedString("1000000")).offsetMapping
        // After all seven digits, past both commas; and back again.
        assertEquals(9, mapping.originalToTransformed(7))
        assertEquals(7, mapping.transformedToOriginal(9))
        // Shown as 10,00,000: after "10" the cursor sits past the comma; after "1", before it.
        assertEquals(1, mapping.originalToTransformed(1))
        assertEquals(3, mapping.originalToTransformed(2))
        assertEquals(2, mapping.transformedToOriginal(3))
    }
}
