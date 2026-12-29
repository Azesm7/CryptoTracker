package com.example.cryptotracker.ui.market

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cryptotracker.data.CoinRepository
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.model.MarketDataSource
import com.example.cryptotracker.ui.components.CoinRow
import com.example.cryptotracker.ui.components.ErrorBanner
import com.example.cryptotracker.ui.components.ErrorState
import com.example.cryptotracker.ui.components.HintRow
import com.example.cryptotracker.ui.components.LoadingState
import com.example.cryptotracker.ui.components.RefreshIconButton
import com.example.cryptotracker.ui.components.ScreenHeader
import com.example.cryptotracker.ui.theme.AccentGold
import com.example.cryptotracker.ui.theme.AppOutlineVariant
import com.example.cryptotracker.ui.theme.AppSurface
import com.example.cryptotracker.ui.theme.PriceUp
import com.example.cryptotracker.ui.theme.TextPrimary
import com.example.cryptotracker.ui.theme.TextSecondary
import com.example.cryptotracker.util.TimeFormatter
import java.util.Locale

/** Главный экран: топ монет по капитализации, поиск, избранное и автообновление. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(
    viewModel: MarketViewModel,
    onCoinClick: (Coin) -> Unit,
    modifier: Modifier = Modifier,
) {
    val coins by viewModel.coins.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val lastUpdatedAt by viewModel.lastUpdatedAt.collectAsStateWithLifecycle()
    val refreshIntervalSeconds by viewModel.refreshIntervalSeconds.collectAsStateWithLifecycle()
    val dataSource by viewModel.dataSource.collectAsStateWithLifecycle()
    val isFallbackSource = dataSource == MarketDataSource.BINANCE

    var query by rememberSaveable { mutableStateOf("") }
    val filteredCoins = remember(coins, query) {
        val normalized = query.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) {
            coins
        } else {
            coins.filter { coin ->
                coin.name.lowercase(Locale.ROOT).contains(normalized) ||
                    coin.symbol.lowercase(Locale.ROOT).contains(normalized) ||
                    coin.id.contains(normalized)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(title = "CryptoTracker", subtitle = "Курсы криптовалют онлайн") {
            RefreshIconButton(isRefreshing = isRefreshing, onRefresh = viewModel::refresh)
        }
        SearchField(
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        MarketStatusLine(
            lastUpdatedAt = lastUpdatedAt,
            refreshIntervalSeconds = refreshIntervalSeconds,
            hasError = errorMessage != null,
            isFallback = isFallbackSource,
            isLoading = isLoading && coins.isEmpty(),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
        if (errorMessage != null && coins.isNotEmpty()) {
            ErrorBanner(
                message = errorMessage.orEmpty(),
                onRetry = viewModel::refresh,
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp),
            )
        }
        if (isFallbackSource && errorMessage == null) {
            HintRow(
                text = "CoinGecko временно ограничил частоту запросов — показаны данные резервного источника Binance.",
                icon = Icons.Rounded.Info,
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp),
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing && coins.isNotEmpty(),
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                isLoading && coins.isEmpty() -> LoadingState(modifier = Modifier.fillMaxSize())
                coins.isEmpty() && errorMessage != null -> ErrorState(
                    message = errorMessage.orEmpty(),
                    onRetry = viewModel::refresh,
                    modifier = Modifier.fillMaxSize(),
                )
                filteredCoins.isEmpty() && query.isNotBlank() -> EmptySearchState(
                    query = query,
                    onReset = { query = "" },
                    modifier = Modifier.fillMaxSize(),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    item(key = "section_title") {
                        Text(
                            text = if (query.isBlank()) {
                                "Топ-${CoinRepository.TOP_COINS_LIMIT} по капитализации"
                            } else {
                                "Найдено монет: ${filteredCoins.size}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
                        )
                    }
                    items(items = filteredCoins, key = { it.id }) { coin ->
                        CoinRow(
                            coin = coin,
                            isFavorite = coin.id in favoriteIds,
                            onClick = { onCoinClick(coin) },
                            onToggleFavorite = { viewModel.toggleFavorite(coin.id) },
                        )
                        HorizontalDivider(
                            color = AppOutlineVariant,
                            modifier = Modifier.padding(start = 88.dp, end = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Строка состояния: онлайн/офлайн, время последнего обновления и интервал таймера. */
@Composable
fun MarketStatusLine(
    lastUpdatedAt: Long?,
    refreshIntervalSeconds: Int,
    hasError: Boolean,
    isFallback: Boolean,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val (label, dotColor) = when {
        isLoading -> "Загрузка данных…" to TextSecondary
        hasError && lastUpdatedAt == null -> "Нет соединения" to AccentGold
        hasError -> "Устаревшие данные · ${TimeFormatter.formatTime(lastUpdatedAt)}" to AccentGold
        isFallback -> "Binance (резерв) · ${TimeFormatter.formatTime(lastUpdatedAt)}" to AccentGold
        lastUpdatedAt != null -> "Онлайн · обновлено в ${TimeFormatter.formatTime(lastUpdatedAt)}" to PriceUp
        else -> "Подключение к CoinGecko…" to TextSecondary
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Авто: $refreshIntervalSeconds с",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = AppSurface,
        contentColor = TextPrimary,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "Поиск: Bitcoin, ETH, solana…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                    cursorBrush = SolidColor(AccentGold),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Очистить поиск",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySearchState(
    query: String,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(AppSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Ничего не найдено",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "По запросу «$query» монет нет. Попробуйте название или тикер, например BTC.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onReset) {
            Text("Сбросить поиск", color = AccentGold, fontWeight = FontWeight.SemiBold)
        }
    }
}
