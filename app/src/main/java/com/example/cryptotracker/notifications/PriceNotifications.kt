package com.example.cryptotracker.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.cryptotracker.MainActivity
import com.example.cryptotracker.R
import com.example.cryptotracker.data.alert.AlertEvaluator
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.util.PriceFormatter
import java.util.Locale
import kotlin.math.abs

/** Канал уведомлений и отправка алертов о резких изменениях цены. */
object PriceNotifications {

    const val CHANNEL_ID = "price_alerts"
    const val CHANNEL_NAME = "Резкие изменения цен"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Уведомления о сильных изменениях цены избранных монет"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Можно ли сейчас показать уведомление: выдано ли разрешение POST_NOTIFICATIONS (Android 13+)
     * и не отключены ли уведомления приложения в системных настройках.
     */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Показывает уведомление о скачке. Возвращает true, если оно реально отправлено. */
    @SuppressLint("MissingPermission")
    fun postAlert(context: Context, coin: Coin, signal: AlertEvaluator.Signal): Boolean {
        if (!canPost(context)) return false
        ensureChannel(context)

        val isUp = signal.changePercent >= 0.0
        val percentText = String.format(Locale.US, "%.2f%%", abs(signal.changePercent))
        val title = if (isUp) {
            "${coin.name} (${coin.symbol.uppercase(Locale.US)}) ▲ +$percentText"
        } else {
            "${coin.name} (${coin.symbol.uppercase(Locale.US)}) ▼ -$percentText"
        }
        val direction = if (isUp) "выросла" else "упала"
        val text = "Цена $direction с ${PriceFormatter.formatUsd(signal.previousPrice)} " +
            "до ${PriceFormatter.formatUsd(signal.currentPrice)}"

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_COIN_ID, coin.id)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            coin.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setColor(if (isUp) COLOR_POSITIVE else COLOR_NEGATIVE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(coin.id.hashCode(), notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    private const val COLOR_POSITIVE = 0xFF16C784.toInt()
    private const val COLOR_NEGATIVE = 0xFFEA3943.toInt()
}
