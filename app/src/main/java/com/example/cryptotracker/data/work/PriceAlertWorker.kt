package com.example.cryptotracker.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.cryptotracker.CryptoTrackerApp
import com.example.cryptotracker.data.alert.AlertEvaluator
import com.example.cryptotracker.notifications.PriceNotifications
import com.example.cryptotracker.util.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Фоновая задача WorkManager:
 *  1) берёт избранные монеты и порог из DataStore;
 *  2) запрашивает их текущие цены у CoinGecko;
 *  3) сравнивает со снимком прошлой проверки (AlertEvaluator);
 *  4) отправляет уведомления о сильных скачках и сохраняет новый снимок.
 *
 * Возвращает результат в outputData: сколько монет проверено, сколько скачков найдено
 * и сколько уведомлений отправлено — это использует экран настроек.
 */
class PriceAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CryptoTrackerApp ?: return Result.failure()
        val preferences = app.graph.preferences

        // Уведомления выключены — не тратим трафик и батарею.
        if (!preferences.alertsEnabled.first()) {
            return Result.success(emptyResult())
        }

        val favorites = preferences.favoriteIds.first()
        if (favorites.isEmpty()) {
            return Result.success(emptyResult())
        }

        val thresholdPercent = preferences.alertThresholdPercent.first().toDouble()
        val coins = try {
            app.graph.repository.fetchCoinsByIds(favorites)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return if (runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                Result.success(emptyResult(error = e.toUserMessage()))
            }
        }

        val previousPrices = preferences.getAlertSnapshot()
        val currentPrices = coins.mapNotNull { coin -> coin.price?.let { coin.id to it } }.toMap()
        val signals = AlertEvaluator.evaluate(
            previous = previousPrices,
            current = currentPrices,
            thresholdPercent = thresholdPercent,
        )

        val coinById = coins.associateBy { it.id }
        var notified = 0
        if (signals.isNotEmpty() && PriceNotifications.canPost(applicationContext)) {
            signals.forEach { signal ->
                val coin = coinById[signal.coinId] ?: return@forEach
                if (PriceNotifications.postAlert(applicationContext, coin, signal)) {
                    notified++
                }
            }
        }

        // Новый снимок — база для следующего сравнения.
        preferences.saveAlertSnapshot(currentPrices)

        return Result.success(
            workDataOf(
                KEY_CHECKED to coins.size,
                KEY_SIGNALS to signals.size,
                KEY_NOTIFIED to notified,
            ),
        )
    }

    private fun emptyResult(error: String? = null) = workDataOf(
        KEY_CHECKED to 0,
        KEY_SIGNALS to 0,
        KEY_NOTIFIED to 0,
        KEY_ERROR to error,
    )

    companion object {
        const val KEY_CHECKED = "checked"
        const val KEY_SIGNALS = "signals"
        const val KEY_NOTIFIED = "notified"
        const val KEY_ERROR = "error"

        private const val MAX_RETRIES = 2
    }
}
