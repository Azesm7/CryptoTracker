package com.example.cryptotracker.model

/** Периоды, за которые можно посмотреть график цены. */
enum class ChartPeriod(val days: Int, val label: String) {
    DAY(1, "1Д"),
    WEEK(7, "7Д"),
    MONTH(30, "30Д"),
    YEAR(365, "1Г"),
}
