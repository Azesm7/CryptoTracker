package com.example.cryptotracker.util

import java.util.Locale
import kotlin.math.abs

/**
 * Единое форматирование цен и процентов (USD, en-US разделители).
 * Чистые функции без зависимостей от Android — покрыты юнит-тестами.
 */
object PriceFormatter {

    /** Полная цена: $47,244.00, $1.2345, $0.00001234. Для null/NaN — «—». */
    fun formatUsd(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val absValue = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absValue >= 1.0 -> sign + "$" + String.format(Locale.US, "%,.2f", absValue)
            absValue >= 0.01 -> sign + "$" + String.format(Locale.US, "%.4f", absValue)
            absValue > 0.0 -> {
                val trimmed = trimZeros(String.format(Locale.US, "%.8f", absValue))
                if (trimmed == "0" || trimmed.isEmpty()) "$0.00" else sign + "$" + trimmed
            }
            else -> "$0.00"
        }
    }

    /** Знаковый процент для итогов: +3.72%, -1.05%. */
    fun formatSignedPercent(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val normalized = if (abs(value) < 0.005) 0.0 else value
        return String.format(Locale.US, "%+.2f%%", normalized)
    }

    /** Процент по модулю без знака: 3.72%. */
    fun formatAbsPercent(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        return String.format(Locale.US, "%.2f%%", abs(value))
    }

    /** Короткая запись больших сумм: $1.71T, $34.19B, $950.75B, $12.30M. */
    fun formatCompactUsd(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val absValue = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absValue >= 1_000_000_000_000.0 -> sign + "$" + String.format(Locale.US, "%.2fT", absValue / 1_000_000_000_000.0)
            absValue >= 1_000_000_000.0 -> sign + "$" + String.format(Locale.US, "%.2fB", absValue / 1_000_000_000.0)
            absValue >= 1_000_000.0 -> sign + "$" + String.format(Locale.US, "%.2fM", absValue / 1_000_000.0)
            absValue >= 1_000.0 -> sign + "$" + String.format(Locale.US, "%.2fK", absValue / 1_000.0)
            else -> formatUsd(value)
        }
    }

    /** Количество монет в обращении: 19.98M, 123.45B, 950. */
    fun formatCompactAmount(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val absValue = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absValue >= 1_000_000_000_000.0 -> sign + String.format(Locale.US, "%.2fT", absValue / 1_000_000_000_000.0)
            absValue >= 1_000_000_000.0 -> sign + String.format(Locale.US, "%.2fB", absValue / 1_000_000_000.0)
            absValue >= 1_000_000.0 -> sign + String.format(Locale.US, "%.2fM", absValue / 1_000_000.0)
            absValue >= 1_000.0 -> sign + String.format(Locale.US, "%.2fK", absValue / 1_000.0)
            else -> sign + String.format(Locale.US, "%,.0f", absValue)
        }
    }

    /** Подпись оси Y графика: $47.2K, $1.23B, $1.23, $0.012, $0.000012. */
    fun formatAxisUsd(value: Double): String {
        if (!value.isFinite()) return ""
        val absValue = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absValue >= 1_000_000_000.0 -> sign + "$" + compactNumber(absValue / 1_000_000_000.0) + "B"
            absValue >= 1_000_000.0 -> sign + "$" + compactNumber(absValue / 1_000_000.0) + "M"
            absValue >= 1_000.0 -> sign + "$" + compactNumber(absValue / 1_000.0) + "K"
            absValue >= 1.0 -> sign + "$" + String.format(Locale.US, "%.2f", absValue)
            absValue >= 0.01 -> sign + "$" + String.format(Locale.US, "%.3f", absValue)
            absValue > 0.0 -> {
                val trimmed = trimZeros(String.format(Locale.US, "%.6f", absValue))
                if (trimmed == "0" || trimmed.isEmpty()) "$0" else sign + "$" + trimmed
            }
            else -> "$0"
        }
    }

    private fun compactNumber(value: Double): String =
        if (value >= 100.0) {
            String.format(Locale.US, "%.0f", value)
        } else {
            trimZeros(String.format(Locale.US, "%.1f", value))
        }

    private fun trimZeros(text: String): String =
        if (!text.contains('.')) text else text.trimEnd('0').trimEnd('.')
}
