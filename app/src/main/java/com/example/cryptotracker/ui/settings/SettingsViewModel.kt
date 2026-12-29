package com.example.cryptotracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.cryptotracker.data.prefs.CryptoPreferences
import com.example.cryptotracker.data.work.PriceAlertWorker
import com.example.cryptotracker.di.AppGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** ViewModel экрана настроек: порог уведомлений, интервал обновления, разовая проверка. */
class SettingsViewModel(private val graph: AppGraph) : ViewModel() {

    val alertsEnabled: StateFlow<Boolean> = graph.preferences.alertsEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val thresholdPercent: StateFlow<Float> = graph.preferences.alertThresholdPercent
        .stateIn(viewModelScope, SharingStarted.Eagerly, CryptoPreferences.DEFAULT_ALERT_THRESHOLD)

    val refreshIntervalSeconds: StateFlow<Int> = graph.preferences.refreshIntervalSeconds
        .stateIn(viewModelScope, SharingStarted.Eagerly, CryptoPreferences.DEFAULT_REFRESH_INTERVAL)

    private val _checkState = MutableStateFlow<CheckState>(CheckState.Idle)
    val checkState: StateFlow<CheckState> = _checkState.asStateFlow()

    fun setAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.preferences.setAlertsEnabled(enabled)
            _checkState.value = CheckState.Idle
        }
    }

    fun setThresholdPercent(percent: Float) {
        viewModelScope.launch { graph.preferences.setAlertThresholdPercent(percent) }
    }

    fun setRefreshInterval(seconds: Int) {
        viewModelScope.launch { graph.preferences.setRefreshIntervalSeconds(seconds) }
    }

    /** Ставит разовую задачу WorkManager и ждёт её завершения, чтобы показать результат. */
    fun checkNow() {
        if (_checkState.value is CheckState.Running) return
        _checkState.value = CheckState.Running

        val workId = graph.scheduler.runCheckNow()
        viewModelScope.launch {
            val workManager = WorkManager.getInstance(graph.appContext)
            // Если сети нет, задача может долго ждать в очереди — не держим спиннер бесконечно.
            val info = withTimeoutOrNull(CHECK_TIMEOUT_MS) {
                workManager.getWorkInfoByIdFlow(workId)
                    .filterNotNull()
                    .first { it.state.isFinished }
            }

            _checkState.value = when {
                info == null -> CheckState.Error(
                    "Проверка ещё выполняется: возможно, пропало соединение. Когда задача завершится, результат придёт в уведомлении.",
                )
                info.state == WorkInfo.State.SUCCEEDED -> {
                    val error = info.outputData.getString(PriceAlertWorker.KEY_ERROR)
                    if (error != null) {
                        CheckState.Error(error)
                    } else {
                        CheckState.Done(
                            checked = info.outputData.getInt(PriceAlertWorker.KEY_CHECKED, 0),
                            signals = info.outputData.getInt(PriceAlertWorker.KEY_SIGNALS, 0),
                            notified = info.outputData.getInt(PriceAlertWorker.KEY_NOTIFIED, 0),
                        )
                    }
                }
                info.state == WorkInfo.State.FAILED -> CheckState.Error("Не удалось выполнить проверку. Попробуйте ещё раз.")
                else -> CheckState.Error("Проверка была отменена.")
            }
        }
    }

    companion object {
        private const val CHECK_TIMEOUT_MS = 25_000L
    }

    sealed interface CheckState {
        data object Idle : CheckState
        data object Running : CheckState
        data class Done(val checked: Int, val signals: Int, val notified: Int) : CheckState
        data class Error(val message: String) : CheckState
    }
}
