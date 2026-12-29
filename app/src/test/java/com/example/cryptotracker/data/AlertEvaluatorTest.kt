package com.example.cryptotracker.data

import com.example.cryptotracker.data.alert.AlertEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEvaluatorTest {

    @Test
    fun evaluate_detectsRiseAboveThreshold() {
        val signals = AlertEvaluator.evaluate(
            previous = mapOf("bitcoin" to 100.0),
            current = mapOf("bitcoin" to 106.0),
            thresholdPercent = 5.0,
        )
        assertEquals(1, signals.size)
        val signal = signals.single()
        assertEquals("bitcoin", signal.coinId)
        assertEquals(100.0, signal.previousPrice, 0.0)
        assertEquals(106.0, signal.currentPrice, 0.0)
        assertEquals(6.0, signal.changePercent, 1e-9)
    }

    @Test
    fun evaluate_detectsFallByAbsoluteChange() {
        val signals = AlertEvaluator.evaluate(
            previous = mapOf("ethereum" to 2000.0),
            current = mapOf("ethereum" to 1800.0),
            thresholdPercent = 5.0,
        )
        assertEquals(1, signals.size)
        assertEquals(-10.0, signals.single().changePercent, 1e-9)
    }

    @Test
    fun evaluate_ignoresSmallChanges() {
        val signals = AlertEvaluator.evaluate(
            previous = mapOf("bitcoin" to 100.0, "ethereum" to 2000.0),
            current = mapOf("bitcoin" to 104.9, "ethereum" to 1930.0), // +4.9% и -3.5%
            thresholdPercent = 5.0,
        )
        assertTrue(signals.isEmpty())
    }

    @Test
    fun evaluate_includesMoveExactlyAtThreshold() {
        val signals = AlertEvaluator.evaluate(
            previous = mapOf("bitcoin" to 100.0),
            current = mapOf("bitcoin" to 105.0),
            thresholdPercent = 5.0,
        )
        assertEquals(1, signals.size)
        assertEquals(5.0, signals.single().changePercent, 1e-9)
    }

    @Test
    fun evaluate_ignoresCoinsWithoutPreviousPrice() {
        val signals = AlertEvaluator.evaluate(
            previous = mapOf("bitcoin" to 100.0),
            current = mapOf("bitcoin" to 102.0, "new-coin" to 50.0),
            thresholdPercent = 5.0,
        )
        assertTrue(signals.isEmpty())
    }

    @Test
    fun evaluate_sortsByAbsoluteChangeDescending() {
        val signals = AlertEvaluator.evaluate(
            previous = mapOf("bitcoin" to 100.0, "ethereum" to 100.0, "solana" to 100.0),
            current = mapOf("bitcoin" to 106.0, "ethereum" to 88.0, "solana" to 109.0),
            thresholdPercent = 5.0,
        )
        assertEquals(listOf("ethereum", "solana", "bitcoin"), signals.map { it.coinId })
        assertEquals(listOf(-12.0, 9.0, 6.0), signals.map { it.changePercent })
        assertFalse(signals.any { it.changePercent > 0 && it.coinId == "ethereum" })
    }

    @Test
    fun evaluate_respectsCustomThreshold() {
        val previous = mapOf("cardano" to 1.0)
        val current = mapOf("cardano" to 1.03) // +3%
        assertTrue(AlertEvaluator.evaluate(previous, current, thresholdPercent = 5.0).isEmpty())
        assertEquals(1, AlertEvaluator.evaluate(previous, current, thresholdPercent = 2.0).size)
    }

    @Test
    fun evaluate_ignoresInvalidInput() {
        val previous = mapOf(
            "zero" to 0.0,
            "nan" to Double.NaN,
            "ok" to 100.0,
        )
        val current = mapOf(
            "zero" to 50.0,
            "nan" to 50.0,
            "ok" to 110.0,
            "bad-current" to Double.NaN,
        )
        val signals = AlertEvaluator.evaluate(previous, current, thresholdPercent = 1.0)
        // zero и nan отбрасываются как previous, bad-current — как current; остаётся только ok.
        assertEquals(listOf("ok"), signals.map { it.coinId })
        assertTrue(AlertEvaluator.evaluate(previous, current, thresholdPercent = 0.0).isEmpty())
        assertTrue(AlertEvaluator.evaluate(previous, current, thresholdPercent = -5.0).isEmpty())
        assertTrue(AlertEvaluator.evaluate(previous, current, thresholdPercent = Double.NaN).isEmpty())
    }
}
