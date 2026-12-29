package com.example.cryptotracker.model

/** Источник, из которого получены текущие котировки. */
enum class MarketDataSource {
    /** Основной источник — CoinGecko API. */
    COINGECKO,

    /** Резервный источник — Binance API (используется, когда CoinGecko ограничил запросы или недоступен). */
    BINANCE,
}
