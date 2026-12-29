package com.example.cryptotracker.util

import com.example.cryptotracker.model.ChartPeriod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Форматирование времени для шапки экрана и подписей оси X графика. */
object TimeFormatter {

    /** Время последнего обновления: 12:34:56. */
    fun formatTime(timestampMillis: Long?): String {
        if (timestampMillis == null) return "—"
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMillis))
    }

    /**
     * Подпись оси X: для суток — часы и минуты, для недели/месяца — день и месяц,
     * для года — месяц.
     */
    fun formatAxisTime(timestampMillis: Long, period: ChartPeriod): String {
        val pattern = when (period) {
            ChartPeriod.DAY -> "HH:mm"
            ChartPeriod.WEEK, ChartPeriod.MONTH -> "dd.MM"
            ChartPeriod.YEAR -> "MMM"
        }
        return SimpleDateFormat(pattern, Locale.forLanguageTag("ru")).format(Date(timestampMillis))
    }
}
