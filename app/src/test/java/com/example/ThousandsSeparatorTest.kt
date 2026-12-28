package com.example

import com.example.ui.components.ThousandsSeparatorTransformation
import org.junit.Assert.assertEquals
import org.junit.Test

class ThousandsSeparatorTest {

    @Test
    fun formatsEmptyAndShortDigitsWithoutSeparator() {
        val empty = ThousandsSeparatorTransformation.formatWithMapping("")
        assertEquals("", empty.formatted)
        assertEquals(0, empty.originalToTransformed[0])
        assertEquals(0, empty.transformedToOriginal[0])

        val short = ThousandsSeparatorTransformation.formatWithMapping("500")
        assertEquals("500", short.formatted)
        assertEquals(3, short.originalToTransformed[3])
        assertEquals(3, short.transformedToOriginal[3])
    }

    @Test
    fun formatsThousandsAndMillionsWithExactCursorMapping() {
        val k = ThousandsSeparatorTransformation.formatWithMapping("25000")
        assertEquals("25.000", k.formatted)
        assertEquals(0, k.originalToTransformed[0])
        assertEquals(1, k.originalToTransformed[1])
        assertEquals(3, k.originalToTransformed[2])
        assertEquals(6, k.originalToTransformed[5])
        assertEquals(2, k.transformedToOriginal[2]) // cursor before '.'
        assertEquals(2, k.transformedToOriginal[3]) // cursor after '.'
        assertEquals(5, k.transformedToOriginal[6])

        val m = ThousandsSeparatorTransformation.formatWithMapping("1250000")
        assertEquals("1.250.000", m.formatted)
        assertEquals(9, m.originalToTransformed[7])
        assertEquals(7, m.transformedToOriginal[9])
    }
}
