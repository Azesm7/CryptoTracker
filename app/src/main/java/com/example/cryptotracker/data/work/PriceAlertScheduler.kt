package com.example.cryptotracker.data.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Планирование фоновых проверок цен через WorkManager. */
class PriceAlertScheduler(private val context: Context) {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    /**
     * Периодическая проверка каждые 15 минут (минимальный интервал WorkManager).
     * UPDATE обновляет параметры уже поставленной задачи, не сбрасывая расписание.
     */
    fun schedulePeriodicCheck() {
        val request = PeriodicWorkRequestBuilder<PriceAlertWorker>(
            PERIODIC_INTERVAL_MINUTES,
            TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(WORK_TAG)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    /** Немедленная разовая проверка (кнопка «Проверить сейчас» в настройках). Возвращает id задачи. */
    fun runCheckNow(): UUID {
        val request: OneTimeWorkRequest = OneTimeWorkRequestBuilder<PriceAlertWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(WORK_TAG)
            .build()

        workManager.enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
        return request.id
    }

    companion object {
        const val PERIODIC_INTERVAL_MINUTES = 15L
        const val PERIODIC_WORK_NAME = "price_alert_periodic"
        const val IMMEDIATE_WORK_NAME = "price_alert_immediate"
        const val WORK_TAG = "price_alerts"
    }
}
