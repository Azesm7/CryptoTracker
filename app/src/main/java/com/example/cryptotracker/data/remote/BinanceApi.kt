package com.example.cryptotracker.data.remote

import com.example.cryptotracker.data.remote.dto.BinanceTickerDto
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Публичное рыночное API Binance (резервный источник, ключ не нужен).
 * Документация: https://developers.binance.com/docs/binance-spot-api-docs/rest-api/market-data-endpoints
 *
 * Используется, когда CoinGecko вернул 429 (лимит запросов) или временно недоступен.
 */
interface BinanceApi {

    /** Котировки только нужных пар: symbols = ["BTCUSDT","ETHUSDT",...]. */
    @GET("api/v3/ticker/24hr")
    suspend fun getTickers24h(@Query("symbols") symbols: String): List<BinanceTickerDto>

    /** Все пары (тяжёлый запрос). Нужен только если какую-то пару из списка убрали с Binance. */
    @GET("api/v3/ticker/24hr")
    suspend fun getAllTickers24h(): List<BinanceTickerDto>

    /**
     * Свечи: массив [openTime, open, high, low, close, volume, closeTime, ...].
     * Тип элементов разный (числа и строки), поэтому разбираем через JsonElement.
     */
    @GET("api/v3/klines")
    suspend fun getKlines(
        @Query("symbol") symbol: String,
        @Query("interval") interval: String,
        @Query("limit") limit: Int,
    ): List<List<JsonElement>>
}
