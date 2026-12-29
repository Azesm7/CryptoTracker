package com.example.cryptotracker.data.remote.dto

import com.example.cryptotracker.model.Coin

fun CoinDto.toCoin(): Coin = Coin(
    id = id,
    symbol = symbol,
    name = name.ifBlank { symbol.uppercase() },
    imageUrl = image?.takeIf { it.isNotBlank() },
    price = currentPrice,
    change24hPercent = priceChangePercentage24h,
    marketCap = marketCap,
    marketCapRank = marketCapRank,
    volume24h = totalVolume,
    high24h = high24h,
    low24h = low24h,
    circulatingSupply = circulatingSupply,
    ath = ath,
)
