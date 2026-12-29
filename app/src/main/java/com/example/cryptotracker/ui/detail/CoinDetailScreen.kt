package com.example.cryptotracker.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cryptotracker.CryptoTrackerApp
import com.example.cryptotracker.data.CoinRepository
import com.example.cryptotracker.model.ChartPeriod
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.ui.components.ChangeBadge
import com.example.cryptotracker.ui.components.CoinLogo
import com.example.cryptotracker.ui.components.ErrorState
import com.example.cryptotracker.ui.components.LoadingState
import com.example.cryptotracker.ui.components.PeriodChip
import com.example.cryptotracker.ui.components.PriceChart
import com.example.cryptotracker.ui.market.MarketViewModel
import com.example.cryptotracker.ui.theme.AccentGold
import com.example.cryptotracker.ui.theme.AppOutlineVariant
import com.example.cryptotracker.ui.theme.AppSurface
import com.example.cryptotracker.ui.theme.AppSurfaceElevated
import com.example.cryptotracker.ui.theme.OnAccentGold
import com.example.cryptotracker.ui.theme.PriceDown
import com.example.cryptotracker.ui.theme.PriceUp
import com.example.cryptotracker.ui.theme.TextPrimary
import com.example.cryptotracker.ui.theme.TextSecondary
import com.example.cryptotracker.util.PriceFormatter
import java.util.Locale

/**
 * Карточка монеты: цена, изменение за 24 часа, график за 1Д/7Д/30Д/1Г и статистика.
 */
@Composable
fun CoinDetailScreen(
    coinId: String,
    marketViewModel: MarketViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as CryptoTrackerApp
    val detailViewModel: CoinDetailViewModel = viewModel(key = "detail-$coinId") {
        CoinDetailViewModel(app.graph.repository, coinId)
    }

    val coins by marketViewModel.coins.collectAsStateWithLifecycle()
    val favoriteIds by marketViewModel.favoriteIds.collectAsStateWithLifecycle()
    val isLoading by marketViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by marketViewModel.errorMessage.collectAsStateWithLifecycle()

    val coin = remember(coins, coinId) { coins.firstOrNull { it.id == coinId } }
    val isFavorite = coinId in favoriteIds

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        DetailTopBar(
            title = coin?.name ?: "Монета",
            isFavorite = isFavorite,
            onBack = onBack,
            onToggleFavorite = { marketViewModel.toggleFavorite(coinId) },
        )

        when {
            coin != null -> DetailContent(coin = coin, detailViewModel = detailViewModel)
            isLoading || (coins.isEmpty() && errorMessage == null) -> LoadingState(text = "Загружаем монету…")
            coins.isEmpty() && errorMessage != null -> ErrorState(
                message = errorMessage.orEmpty(),
                onRetry = marketViewModel::refresh,
            )
            else -> CoinNotFound(onBack = onBack)
        }
    }
}

@Composable
private fun DetailTopBar(
    title: String,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Назад",
                tint = TextPrimary,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        )
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (isFavorite) "Убрать из избранного" else "Добавить в избранное",
                tint = if (isFavorite) AccentGold else TextSecondary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun DetailContent(
    coin: Coin,
    detailViewModel: CoinDetailViewModel,
) {
    val chartState by detailViewModel.chartState.collectAsStateWithLifecycle()
    val period by detailViewModel.period.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoinLogo(
                url = coin.imageUrl,
                symbol = coin.symbol,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = coin.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = coin.symbol.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    val rank = coin.marketCapRank
                    if (rank != null) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AppSurfaceElevated,
                            contentColor = TextSecondary,
                        ) {
                            Text(
                                text = "#$rank",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "Текущая цена",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = PriceFormatter.formatUsd(coin.price),
            style = MaterialTheme.typography.displaySmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChangeBadge(changePercent = coin.change24hPercent)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "за 24 часа",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }

        Spacer(Modifier.height(20.dp))
        ChartCard(
            detailViewModel = detailViewModel,
            period = period,
            chartState = chartState,
        )

        Spacer(Modifier.height(16.dp))
        StatsCard(coin = coin)

        Spacer(Modifier.height(14.dp))
        Text(
            text = "Источник данных: CoinGecko API · цены в USD",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ChartCard(
    detailViewModel: CoinDetailViewModel,
    period: ChartPeriod,
    chartState: ChartUiState,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = AppSurface,
        contentColor = TextPrimary,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "График цены",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                val periodChange = (chartState as? ChartUiState.Success)?.let { state ->
                    val first = state.points.first().price
                    val last = state.points.last().price
                    if (first > 0.0) (last - first) / first * 100.0 else null
                }
                if (periodChange != null) {
                    Text(
                        text = PriceFormatter.formatSignedPercent(periodChange),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (periodChange >= 0.0) PriceUp else PriceDown,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChartPeriod.entries.forEach { option ->
                    PeriodChip(
                        label = option.label,
                        selected = option == period,
                        onClick = { detailViewModel.selectPeriod(option) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            ) {
                when (chartState) {
                    ChartUiState.Loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = AccentGold,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    is ChartUiState.Error -> Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = chartState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = detailViewModel::retry) {
                            Text("Повторить", color = AccentGold, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    is ChartUiState.Success -> PriceChart(
                        points = chartState.points,
                        period = chartState.period,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsCard(coin: Coin) {
    val symbol = coin.symbol.uppercase(Locale.US)
    val stats: List<Pair<String, String?>> = listOf(
        "Максимум за 24ч" to coin.high24h?.let { PriceFormatter.formatUsd(it) },
        "Минимум за 24ч" to coin.low24h?.let { PriceFormatter.formatUsd(it) },
        "Капитализация" to coin.marketCap?.let { PriceFormatter.formatCompactUsd(it) },
        "Объём за 24ч" to coin.volume24h?.let { PriceFormatter.formatCompactUsd(it) },
        "В обращении" to coin.circulatingSupply?.let { "${PriceFormatter.formatCompactAmount(it)} $symbol" },
        "Исторический максимум" to coin.ath?.let { PriceFormatter.formatUsd(it) },
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = AppSurface,
        contentColor = TextPrimary,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Статистика",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(14.dp))
            stats.chunked(2).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) {
                    HorizontalDivider(
                        color = AppOutlineVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEachIndexed { cellIndex, (label, value) ->
                        if (cellIndex > 0) Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = value ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (row.size == 1) {
                        Spacer(Modifier.width(12.dp))
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CoinNotFound(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Монета не найдена",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Возможно, она больше не входит в топ-${CoinRepository.TOP_COINS_LIMIT} по капитализации.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onBack,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold),
        ) {
            Text("Назад", fontWeight = FontWeight.SemiBold)
        }
    }
}
