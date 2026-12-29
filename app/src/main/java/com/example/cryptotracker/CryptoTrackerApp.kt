package com.example.cryptotracker

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.example.cryptotracker.di.AppGraph
import com.example.cryptotracker.notifications.PriceNotifications

class CryptoTrackerApp : Application(), SingletonImageLoader.Factory {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)

        // Канал создаём заранее, чтобы уведомления не терялись.
        PriceNotifications.ensureChannel(this)

        // Периодическая проверка резких скачков цены (WorkManager, каждые 15 минут).
        // Если уведомления выключены в настройках, воркер завершится сразу без запроса в сеть.
        graph.scheduler.schedulePeriodicCheck()
    }

    /**
     * Явно подключаем сетевой загрузчик Coil (OkHttp), чтобы логотипы монет
     * грузились с CoinGecko независимо от ServiceLoader-авторегистрации.
     */
    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory())
            }
            .build()
}
