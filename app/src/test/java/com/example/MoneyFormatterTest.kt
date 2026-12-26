package com.example

import com.example.domain.model.CurrencyCode
import com.example.domain.util.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyFormatterTest {

    @Test
    fun `parseToCents avoids floating point drift`() {
        assertEquals(1999L, MoneyFormatter.parseToCents("19.99"))
        assertEquals(125050L, MoneyFormatter.parseToCents("1,250.5"))
        assertEquals(-25075L, MoneyFormatter.parseToCents("-250.75", allowNegative = true))
        assertNull(MoneyFormatter.parseToCents("-10", allowNegative = false))
        assertNull(MoneyFormatter.parseToCents("abc"))
    }

    @Test
    fun `convert between USD and LKR using scaled integer rate`() {
        val rateScaled = 2_985_000L // 298.5000 LKR per USD
        assertEquals(298_500L, MoneyFormatter.convert(1_000L, CurrencyCode.USD, CurrencyCode.LKR, rateScaled))
        assertEquals(1_000L, MoneyFormatter.convert(298_500L, CurrencyCode.LKR, CurrencyCode.USD, rateScaled))
    }

    @Test
    fun `format masks balances when hidden`() {
        assertEquals("Rs. ••••••", MoneyFormatter.format(123_456L, CurrencyCode.LKR, hidden = true))
        assertEquals("-Rs. 1,234.56", MoneyFormatter.format(-123_456L, CurrencyCode.LKR))
        assertEquals("+$ 50.00", MoneyFormatter.format(5_000L, CurrencyCode.USD, showSign = true))
    }
}
