package com.example.cryptotracker.model

/** Точка графика: момент времени (epoch millis) и цена в долларах. */
data class PricePoint(
    val timestamp: Long,
    val price: Double,
)
