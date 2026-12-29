package com.example.cryptotracker.model

/**
 * Монета в том виде, в котором её показывают экраны приложения.
 */
data class Coin(
    val id: String,
    val symbol: String,
    val name: String,
    val imageUrl: String?,
    val price: Double?,
    val change24hPercent: Double?,
    val marketCap: Double?,
    val marketCapRank: Int?,
    val volume24h: Double?,
    val high24h: Double?,
    val low24h: Double?,
    val circulatingSupply: Double?,
    val ath: Double?,
)
