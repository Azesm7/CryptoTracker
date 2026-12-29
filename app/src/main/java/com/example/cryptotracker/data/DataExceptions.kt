package com.example.cryptotracker.data

/**
 * CoinGecko вернул 429 и сейчас находится на «паузе»: запросы к нему временно не отправляются,
 * пока идёт [retryAfterSeconds] секунд (это время приложение работает через резервный Binance).
 */
class RateLimitCooldownException(val retryAfterSeconds: Int) :
    Exception("CoinGecko rate limit cooldown: ${retryAfterSeconds}s")

/** Не ответил ни основной источник (CoinGecko), ни резервный (Binance). */
class DataSourcesUnavailableException(
    val primaryMessage: String,
    val fallbackMessage: String,
) : Exception("$primaryMessage / $fallbackMessage")
