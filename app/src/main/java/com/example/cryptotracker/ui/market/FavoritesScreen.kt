package com.example.cryptotracker.ui.market

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.cryptotracker.ui.theme.OnAccentGold
import com.example.cryptotracker.ui.theme.TextPrimary
import com.example.cryptotracker.ui.theme.TextSecondary
import com.example.cryptotracker.util.TimeFormatter

/** Вкладка «Избранное»: только отмеченные звёздочкой монеты. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    viewModel: MarketViewModel,
    onCoinClick: (Coin) -> Unit,
    onExploreMarket: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coins by viewModel.coins.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val lastUpdatedAt by viewModel.lastUpdatedAt.collectAsStateWithLifecycle()
    val dataSource by viewModel.dataSource.collectAsStateWithLifecycle()
    val isFallbackSource = dataSource == MarketDataSource.BINANCE

    val favoriteCoins = remember(coins, favoriteIds) { coins.filter { it.id in favoriteIds } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            title = "Избранное",
            subtitle = if (favoriteIds.isEmpty()) {
                "Монеты, за которыми вы следите"
            } else {
                "Монет: ${favoriteIds.size} · обновлено в ${TimeFormatter.formatTime(lastUpdatedAt)}"
            },
        ) {
            RefreshIconButton(isRefreshing = isRefreshing, onRefresh = viewModel::refresh)
        }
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
                favoriteIds.isEmpty() -> EmptyFavorites(
                    onExploreMarket = onExploreMarket,
                    modifier = Modifier.fillMaxSize(),
                )
                isLoading && coins.isEmpty() -> LoadingState(modifier = Modifier.fillMaxSize())
                coins.isEmpty() && errorMessage != null -> ErrorState(
                    message = errorMessage.orEmpty(),
                    onRetry = viewModel::refresh,
                    modifier = Modifier.fillMaxSize(),
                )
                favoriteCoins.isEmpty() -> ErrorState(
                    message = "Этих монет сейчас нет в списке топ-${CoinRepository.TOP_COINS_LIMIT}. Обновите данные или выберите другие монеты.",
                    onRetry = viewModel::refresh,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(items = favoriteCoins, key = { it.id }) { coin ->
                        CoinRow(
                            coin = coin,
                            isFavorite = true,
                            onClick = { onCoinClick(coin) },
                            onToggleFavorite = { viewModel.toggleFavorite(coin.id) },
                        )
                        HorizontalDivider(
                            color = AppOutlineVariant,
                            modifier = Modifier.padding(start = 88.dp, end = 16.dp),
                        )
                    }
                    item(key = "notifications_hint") {
                        HintRow(
                            text = "Уведомления о резких скачках приходят по этим монетам, если они включены в настройках.",
                            icon = Icons.Rounded.NotificationsActive,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFavorites(
    onExploreMarket: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(AppSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier.size(42.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "В избранном пока пусто",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Отмечайте монеты звёздочкой на вкладке «Рынок». Они появятся здесь, а приложение сможет следить за резкими изменениями их цены и присылать уведомления.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onExploreMarket,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold),
        ) {
            Text("Перейти к рынку", fontWeight = FontWeight.SemiBold)
        }
    }
}
