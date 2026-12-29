package com.example.cryptotracker.util

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceFormatterTest {

    @Test
    fun formatUsd_regularPrice_hasTwoDecimalsAndGrouping() {
        assertEquals("$47,244.00", PriceFormatter.formatUsd(47_244.0))
        assertEquals("$1,519.43", PriceFormatter.formatUsd(1_519.43))
    }

    @Test
    fun formatUsd_smallPrice_getsMoreDecimals() {
        assertEquals("$1.23", PriceFormatter.formatUsd(1.2345))
        assertEquals("$0.5678", PriceFormatter.formatUsd(0.5678))
        assertEquals("$0.0123", PriceFormatter.formatUsd(0.01234))
        assertEquals("$0.00001234", PriceFormatter.formatUsd(0.00001234))
        assertEquals("$0.0000123", PriceFormatter.formatUsd(0.0000123))
    }

    @Test
    fun formatUsd_invalidValues_showDashOrZero() {
        assertEquals("—", PriceFormatter.formatUsd(null))
        assertEquals("—", PriceFormatter.formatUsd(Double.NaN))
        assertEquals("—", PriceFormatter.formatUsd(Double.POSITIVE_INFINITY))
        assertEquals("$0.00", PriceFormatter.formatUsd(0.0))
    }

    @Test
    fun formatSignedPercent_addsSignAndNormalizesTinyValues() {
        assertEquals("+3.72%", PriceFormatter.formatSignedPercent(3.72041))
        assertEquals("-2.10%", PriceFormatter.formatSignedPercent(-2.1))
        assertEquals("+0.00%", PriceFormatter.formatSignedPercent(0.0))
        assertEquals("+0.00%", PriceFormatter.formatSignedPercent(-0.001))
        assertEquals("—", PriceFormatter.formatSignedPercent(null))
    }

    @Test
    fun formatAbsPercent_dropsSign() {
        assertEquals("3.72%", PriceFormatter.formatAbsPercent(-3.72041))
        assertEquals("0.50%", PriceFormatter.formatAbsPercent(0.5))
        assertEquals("—", PriceFormatter.formatAbsPercent(null))
    }

    @Test
    fun formatCompactUsd_usesSuffixes() {
        assertEquals("$1.71T", PriceFormatter.formatCompactUsd(1_710_000_000_000.0))
        assertEquals("$950.75B", PriceFormatter.formatCompactUsd(950_754_478_840.0))
        assertEquals("$34.19B", PriceFormatter.formatCompactUsd(34_187_602_236.0))
        assertEquals("$12.30M", PriceFormatter.formatCompactUsd(12_300_000.0))
        assertEquals("$5.50K", PriceFormatter.formatCompactUsd(5_500.0))
        assertEquals("$12.50", PriceFormatter.formatCompactUsd(12.5))
        assertEquals("—", PriceFormatter.formatCompactUsd(null))
    }

    @Test
    fun formatCompactAmount_usesSuffixesWithoutCurrency() {
        assertEquals("19.98M", PriceFormatter.formatCompactAmount(19_980_000.0))
        assertEquals("19.98B", PriceFormatter.formatCompactAmount(19_980_000_000.0))
        assertEquals("1.23K", PriceFormatter.formatCompactAmount(1_234.5))
        assertEquals("950", PriceFormatter.formatCompactAmount(950.0))
    }

    @Test
    fun formatAxisUsd_isCompact() {
        assertEquals("$47.2K", PriceFormatter.formatAxisUsd(47_244.0))
        assertEquals("$100K", PriceFormatter.formatAxisUsd(100_000.0))
        assertEquals("$1.2B", PriceFormatter.formatAxisUsd(1_230_000_000.0))
        assertEquals("$1.23", PriceFormatter.formatAxisUsd(1.234))
        assertEquals("$0.012", PriceFormatter.formatAxisUsd(0.0123))
        assertEquals("$0.000012", PriceFormatter.formatAxisUsd(0.00001234))
        assertEquals("$0", PriceFormatter.formatAxisUsd(0.0))
    }
}
