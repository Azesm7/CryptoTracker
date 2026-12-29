package com.example.cryptotracker.ui.market

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cryptotracker.data.CoinRepository
import com.example.cryptotracker.data.prefs.CryptoPreferences
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.model.MarketDataSource
import com.example.cryptotracker.util.toUserMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/**
 * ViewModel рынка: список монет, избранное, ручное и автоматическое обновление по таймеру.
 * Живёт на уровне Activity, поэтому «Рынок», «Избранное» и карточка монеты видят одни и те же данные.
 */
class MarketViewModel(private val repository: CoinRepository) : ViewModel() {

    val coins: StateFlow<List<Coin>> = repository.coins

    /** Текущий источник данных: CoinGecko или резервный Binance. */
    val dataSource: StateFlow<MarketDataSource?> = repository.dataSource

    val favoriteIds: StateFlow<Set<String>> = repository.favoriteIds
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val refreshIntervalSeconds: StateFlow<Int> = repository.refreshIntervalSeconds
        .stateIn(viewModelScope, SharingStarted.Eagerly, CryptoPreferences.DEFAULT_REFRESH_INTERVAL)

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _lastUpdatedAt = MutableStateFlow<Long?>(null)
    val lastUpdatedAt: StateFlow<Long?> = _lastUpdatedAt.asStateFlow()

    private val refreshMutex = Mutex()
    private var autoRefreshJob: Job? = null

    init {
        // Первая загрузка сразу при создании ViewModel.
        viewModelScope.launch { refreshInternal() }
    }

    /** Ручное обновление: кнопка в шапке, pull-to-refresh, «Повторить» после ошибки. */
    fun refresh() {
        viewModelScope.launch { refreshInternal() }
    }

    /**
     * Автообновление по таймеру, пока экран на переднем плане.
     * Интервал читается из настроек на каждой итерации, поэтому смена настройки
     * применяется без перезапуска приложения.
     */
    fun startAutoRefresh() {
        if (autoRefreshJob?.isActive == true) return
        autoRefreshJob = viewModelScope.launch {
            val last = _lastUpdatedAt.value
            val isStale = last == null || System.currentTimeMillis() - last >= STALE_AFTER_MS
            if (coins.value.isEmpty() || isStale) refreshInternal()

            while (isActive) {
                val interval = refreshIntervalSeconds.value
                    .coerceAtLeast(CryptoPreferences.MIN_REFRESH_INTERVAL)
                delay(interval * 1000L)
                refreshInternal()
            }
        }
    }

    /** Вызывается, когда приложение уходит в фон — таймер останавливается. */
    fun stopAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
    }

    fun toggleFavorite(coinId: String) {
        viewModelScope.launch { repository.toggleFavorite(coinId) }
    }

    private suspend fun refreshInternal() {
        // Защита от параллельных запросов: ручной таймер и автообновление не дублируют друг друга.
        if (!refreshMutex.tryLock()) return
        try {
            if (coins.value.isEmpty()) _isLoading.value = true
            _isRefreshing.value = true
            repository.refreshMarkets()
                .onSuccess {
                    _lastUpdatedAt.value = System.currentTimeMillis()
                    _errorMessage.value = null
                }
                .onFailure { error ->
                    // Старые данные не затираем: экран покажет их вместе с баннером ошибки.
                    _errorMessage.value = error.toUserMessage()
                }
        } finally {
            _isLoading.value = false
            _isRefreshing.value = false
            refreshMutex.unlock()
        }
    }

    companion object {
        /** При возврате в приложение данные старше 10 секунд обновляются сразу. */
        private const val STALE_AFTER_MS = 10_000L
    }
}
