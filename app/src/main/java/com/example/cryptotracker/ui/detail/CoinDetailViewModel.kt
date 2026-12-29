package com.example.cryptotracker.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cryptotracker.data.CoinRepository
import com.example.cryptotracker.model.ChartPeriod
import com.example.cryptotracker.model.PricePoint
import com.example.cryptotracker.util.toUserMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Состояние загрузки графика на карточке монеты. */
sealed interface ChartUiState {
    data object Loading : ChartUiState
    data class Success(val period: ChartPeriod, val points: List<PricePoint>) : ChartUiState
    data class Error(val message: String) : ChartUiState
}

/**
 * ViewModel карточки монеты. Сама монета (цена, изменение за 24ч) берётся из общего
 * MarketViewModel, а здесь живёт только график: выбранный период и загрузка истории цены.
 */
class CoinDetailViewModel(
    private val repository: CoinRepository,
    private val coinId: String,
) : ViewModel() {

    private val _period = MutableStateFlow(ChartPeriod.DAY)
    val period: StateFlow<ChartPeriod> = _period.asStateFlow()

    private val _chartState = MutableStateFlow<ChartUiState>(ChartUiState.Loading)
    val chartState: StateFlow<ChartUiState> = _chartState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadChart(ChartPeriod.DAY)
    }

    fun selectPeriod(newPeriod: ChartPeriod) {
        if (_period.value == newPeriod) return
        _period.value = newPeriod
        loadChart(newPeriod)
    }

    fun retry() {
        loadChart(_period.value)
    }

    private fun loadChart(period: ChartPeriod) {
        // Быстрое переключение периодов отменяет предыдущий запрос.
        loadJob?.cancel()
        _chartState.value = ChartUiState.Loading
        loadJob = viewModelScope.launch {
            repository.getPriceChart(coinId, period.days)
                .onSuccess { points ->
                    _chartState.value = ChartUiState.Success(period = period, points = points)
                }
                .onFailure { error ->
                    _chartState.value = ChartUiState.Error(error.toUserMessage())
                }
        }
    }
}
