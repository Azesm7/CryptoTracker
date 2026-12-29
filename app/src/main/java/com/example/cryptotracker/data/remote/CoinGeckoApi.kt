package com.example.cryptotracker.data.remote

import com.example.cryptotracker.data.remote.dto.CoinDto
import com.example.cryptotracker.data.remote.dto.MarketChartDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Публичное API CoinGecko v3.
 * Документация: https://docs.coingecko.com/reference/introduction
 */
interface CoinGeckoApi {

    /** Топ монет по капитализации с ценой и изменением за 24 часа. */
    @GET("api/v3/coins/markets")
    suspend fun getMarkets(
        @Query("vs_currency") vsCurrency: String,
        @Query("order") order: String,
        @Query("per_page") perPage: Int,
        @Query("page") page: Int,
        @Query("sparkline") sparkline: Boolean,
        @Query("price_change_percentage") priceChangePercentage: String,
    ): List<CoinDto>

    /** Конкретные монеты по списку id (используется фоновой проверкой избранного). */
    @GET("api/v3/coins/markets")
    suspend fun getMarketsByIds(
        @Query("ids") ids: String,
        @Query("vs_currency") vsCurrency: String,
        @Query("price_change_percentage") priceChangePercentage: String,
    ): List<CoinDto>

    /** История цены для графика. days: 1, 7, 30, 365. */
    @GET("api/v3/coins/{id}/market_chart")
    suspend fun getMarketChart(
        @Path("id") id: String,
        @Query("vs_currency") vsCurrency: String,
        @Query("days") days: Int,
    ): MarketChartDto
}
