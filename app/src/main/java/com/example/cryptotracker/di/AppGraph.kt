package com.example.cryptotracker.di

import android.content.Context
import com.example.cryptotracker.BuildConfig
import com.example.cryptotracker.data.CoinRepository
import com.example.cryptotracker.data.prefs.CryptoPreferences
import com.example.cryptotracker.data.remote.BinanceApi
import com.example.cryptotracker.data.remote.CoinGeckoApi
import com.example.cryptotracker.data.work.PriceAlertScheduler
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Ручная DI (service locator): один граф на приложение.
 * Хранит Json, OkHttp, Retrofit-сервис, репозиторий, DataStore-обёртку и планировщик.
 */
class AppGraph(val appContext: Context) {

    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                // Необязательный демо-ключ CoinGecko (см. README).
                val apiKey = BuildConfig.COINGECKO_API_KEY
                val request = if (apiKey.isNotBlank()) {
                    chain.request().newBuilder()
                        .header("x-cg-demo-api-key", apiKey)
                        .build()
                } else {
                    chain.request()
                }
                chain.proceed(request)
            }
            .addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = if (BuildConfig.DEBUG) {
                        HttpLoggingInterceptor.Level.BASIC
                    } else {
                        HttpLoggingInterceptor.Level.NONE
                    }
                },
            )
            .build()
    }

    private val api: CoinGeckoApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.COINGECKO_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CoinGeckoApi::class.java)
    }

    private val binanceApi: BinanceApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BINANCE_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BinanceApi::class.java)
    }

    val preferences: CryptoPreferences by lazy { CryptoPreferences(appContext, json) }

    val repository: CoinRepository by lazy { CoinRepository(api, binanceApi, preferences) }

    val scheduler: PriceAlertScheduler by lazy { PriceAlertScheduler(appContext) }
}
