package com.example.cryptotracker.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Ответ CoinGecko `/api/v3/coins/{id}/market_chart`.
 * Каждая точка prices — пара [timestampMillis, price].
 */
@Serializable
data class MarketChartDto(
    val prices: List<List<Double>> = emptyList(),
)
