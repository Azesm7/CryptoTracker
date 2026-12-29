package com.example.cryptotracker.data.remote.dto

import com.example.cryptotracker.data.remote.BinanceMarket
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.model.PricePoint
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.util.Locale

/** Ответ Binance `/api/v3/ticker/24hr` (числа приходят строками). */
@Serializable
data class BinanceTickerDto(
    val symbol: String = "",
    val lastPrice: String = "",
    val priceChangePercent: String = "",
    val highPrice: String? = null,
    val lowPrice: String? = null,
    val quoteVolume: String? = null,
)

/**
 * Превращает тикер Binance в доменную модель.
 * Цена, изменение, максимум/минимум и объём берутся из Binance,
 * а логотип, капитализация, предложение и ATH — из последнего ответа CoinGecko ([metadata]),
 * если он уже был. Без метаданных эти поля остаются пустыми (в UI — «—»).
 */
fun BinanceTickerDto.toFallbackCoin(
    market: BinanceMarket,
    metadata: Coin?,
    fallbackRank: Int,
): Coin? {
    val price = lastPrice.toDoubleOrNull() ?: return null
    if (!price.isFinite() || price <= 0.0) return null

    return Coin(
        id = market.coinId,
        symbol = market.baseAsset.lowercase(Locale.US),
        name = metadata?.name?.takeIf { it.isNotBlank() } ?: market.name,
        imageUrl = metadata?.imageUrl,
        price = price,
        change24hPercent = priceChangePercent.toDoubleOrNull()?.takeIf { it.isFinite() },
        marketCap = metadata?.marketCap,
        marketCapRank = metadata?.marketCapRank ?: fallbackRank,
        volume24h = quoteVolume?.toDoubleOrNull()?.takeIf { it.isFinite() },
        high24h = highPrice?.toDoubleOrNull()?.takeIf { it.isFinite() },
        low24h = lowPrice?.toDoubleOrNull()?.takeIf { it.isFinite() },
        circulatingSupply = metadata?.circulatingSupply,
        ath = metadata?.ath,
    )
}

/**
 * Разбор свечей Binance в точки графика.
 * Формат строки: [openTime, open, high, low, close, volume, ...] — берём время открытия и цену закрытия.
 */
fun parseBinanceKlines(rows: List<List<JsonElement>>): List<PricePoint> =
    rows.mapNotNull { row ->
        val openTime = row.getOrNull(0)
            ?.let { element -> runCatching { element.jsonPrimitive.long }.getOrNull() }
            ?: return@mapNotNull null
        val close = row.getOrNull(4)
            ?.let { element -> runCatching { element.jsonPrimitive.double }.getOrNull() }
            ?: return@mapNotNull null
        if (close.isFinite() && close > 0.0) {
            PricePoint(timestamp = openTime, price = close)
        } else {
            null
        }
    }.sortedBy { it.timestamp }
