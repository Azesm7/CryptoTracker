package com.example.cryptotracker.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cryptotracker.BuildConfig
import com.example.cryptotracker.data.prefs.CryptoPreferences
import com.example.cryptotracker.notifications.PriceNotifications
import com.example.cryptotracker.ui.components.HintRow
import com.example.cryptotracker.ui.components.PeriodChip
import com.example.cryptotracker.ui.components.ResultBanner
import com.example.cryptotracker.ui.components.ScreenHeader
import com.example.cryptotracker.ui.settings.SettingsViewModel.CheckState
import com.example.cryptotracker.ui.theme.AccentGold
import com.example.cryptotracker.ui.theme.AppOutline
import com.example.cryptotracker.ui.theme.AppOutlineVariant
import com.example.cryptotracker.ui.theme.AppSurface
import com.example.cryptotracker.ui.theme.AppSurfaceElevated
import com.example.cryptotracker.ui.theme.OnAccentGold
import com.example.cryptotracker.ui.theme.PriceDown
import com.example.cryptotracker.ui.theme.TextPrimary
import com.example.cryptotracker.ui.theme.TextSecondary
import kotlin.math.abs

/**
 * Настройки:
 *  - уведомления о сильных изменениях цены (порог, разрешение, «Проверить сейчас»);
 *  - интервал автообновления котировок;
 *  - информация о приложении.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    favoriteCount: Int,
    onOpenMarket: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val alertsEnabled by viewModel.alertsEnabled.collectAsStateWithLifecycle()
    val threshold by viewModel.thresholdPercent.collectAsStateWithLifecycle()
    val interval by viewModel.refreshIntervalSeconds.collectAsStateWithLifecycle()
    val checkState by viewModel.checkState.collectAsStateWithLifecycle()

    // Разрешение могло измениться в системных настройках — перепроверяем при возврате в приложение.
    var notificationsAllowed by remember { mutableStateOf(PriceNotifications.canPost(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = PriceNotifications.canPost(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = PriceNotifications.canPost(context)
        if (granted || notificationsAllowed) {
            viewModel.setAlertsEnabled(true)
        }
    }

    val onAlertsToggle: (Boolean) -> Unit = { checked ->
        if (!checked) {
            viewModel.setAlertsEnabled(false)
        } else {
            val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED

            if (needsRuntimePermission) {
                // Включим уведомления только после того, как пользователь выдаст разрешение.
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                notificationsAllowed = PriceNotifications.canPost(context)
                viewModel.setAlertsEnabled(true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(
            title = "Настройки",
            subtitle = "Уведомления и автообновление котировок",
        )

        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard(title = "Уведомления о скачках цены", icon = Icons.Rounded.NotificationsActive) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Оповещать о резких изменениях",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Фоновая проверка избранных монет каждые 15 минут через WorkManager",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = alertsEnabled,
                        onCheckedChange = onAlertsToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnAccentGold,
                            checkedTrackColor = AccentGold,
                            checkedBorderColor = AccentGold,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = AppSurfaceElevated,
                            uncheckedBorderColor = AppOutline,
                        ),
                    )
                }

                if (alertsEnabled) {
                    HorizontalDivider(color = AppOutlineVariant)

                    Column {
                        Text(
                            text = "Порог изменения цены",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CryptoPreferences.THRESHOLD_OPTIONS.forEach { option ->
                                PeriodChip(
                                    label = "${option.toInt()}%",
                                    selected = abs(threshold - option) < 0.01f,
                                    onClick = { viewModel.setThresholdPercent(option) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = AppOutlineVariant)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Проверить сейчас",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Разовая задача WorkManager без ожидания 15 минут",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        val isRunning = checkState is CheckState.Running
                        Button(
                            onClick = viewModel::checkNow,
                            enabled = !isRunning && favoriteCount > 0,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentGold,
                                contentColor = OnAccentGold,
                                disabledContainerColor = AppSurfaceElevated,
                                disabledContentColor = TextSecondary,
                            ),
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = AccentGold,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = if (isRunning) "Проверяем…" else "Проверить",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (favoriteCount == 0) {
                        HintRow(
                            text = "В избранном пока нет монет. Уведомления работают только по избранным монетам — добавьте хотя бы одну.",
                            actionLabel = "К рынку",
                            onAction = onOpenMarket,
                        )
                    }

                    CheckResult(state = checkState)

                    if (!notificationsAllowed) {
                        NotificationsDisabledWarning(
                            onOpenSettings = { openNotificationSettings(context) },
                        )
                    }
                } else {
                    HintRow(
                        text = "Включите опцию и разрешите уведомления, чтобы получать сигналы о скачках цены сильнее выбранного порога.",
                    )
                }
            }

            SettingsCard(title = "Автообновление котировок", icon = Icons.Rounded.Sync) {
                Text(
                    text = "Пока приложение открыто, цены обновляются по таймеру. Выберите интервал:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CryptoPreferences.REFRESH_INTERVAL_OPTIONS.forEach { seconds ->
                        PeriodChip(
                            label = "$seconds с",
                            selected = interval == seconds,
                            onClick = { viewModel.setRefreshInterval(seconds) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                HintRow(
                    text = "Бесплатный CoinGecko ограничивает частоту запросов. При ошибке 429 увеличьте интервал или добавьте API-ключ (см. README).",
                    icon = Icons.Rounded.Info,
                )
            }

            SettingsCard(title = "О приложении", icon = Icons.Rounded.Info) {
                InfoRow("Источник данных", "CoinGecko API v3")
                HorizontalDivider(color = AppOutlineVariant)
                InfoRow("Резервный источник", "Binance API (при лимите CoinGecko)")
                HorizontalDivider(color = AppOutlineVariant)
                InfoRow("Валюта", "Доллар США (USD)")
                HorizontalDivider(color = AppOutlineVariant)
                InfoRow("Обновление в фоне", "WorkManager, каждые 15 минут")
                HorizontalDivider(color = AppOutlineVariant)
                InfoRow("Версия", BuildConfig.VERSION_NAME)
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = AppSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(AccentGold.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            content()
        }
    }
}

@Composable
private fun CheckResult(state: CheckState) {
    when (state) {
        CheckState.Idle, CheckState.Running -> Unit
        is CheckState.Done -> {
            val message: String
            val positive: Boolean
            when {
                state.checked == 0 -> {
                    message = "Нет избранных монет для проверки."
                    positive = false
                }
                state.signals == 0 -> {
                    message = "Проверено монет: ${state.checked}. Резких изменений не обнаружено."
                    positive = true
                }
                state.notified > 0 -> {
                    message = "Проверено монет: ${state.checked}. Отправлено уведомлений: ${state.notified}."
                    positive = true
                }
                else -> {
                    message = "Обнаружено резких изменений: ${state.signals}, но уведомления запрещены в настройках Android."
                    positive = false
                }
            }
            ResultBanner(message = message, positive = positive)
        }
        is CheckState.Error -> ResultBanner(message = state.message, positive = false)
    }
}

@Composable
private fun NotificationsDisabledWarning(onOpenSettings: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = AccentGold.copy(alpha = 0.12f),
        contentColor = TextPrimary,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsOff,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Уведомления запрещены в системе",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Разрешите их в настройках Android, иначе сигналы не будут показаны.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            TextButton(onClick = onOpenSettings) {
                Text("Открыть", color = AccentGold, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
        )
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(fallback) }
    }
}
