package com.example.cryptotracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.ui.theme.AccentGold
import com.example.cryptotracker.ui.theme.AppSurfaceElevated
import com.example.cryptotracker.ui.theme.CryptoTrackerTheme
import com.example.cryptotracker.ui.theme.PriceDown
import com.example.cryptotracker.ui.theme.PriceUp
import com.example.cryptotracker.ui.theme.TextPrimary
import com.example.cryptotracker.ui.theme.TextSecondary
import com.example.cryptotracker.util.PriceFormatter
import java.util.Locale
import kotlin.math.abs

/** Круглый логотип монеты (Coil). Пока картинка грузится или недоступна — буква-заглушка. */
@Composable
fun CoinLogo(
    url: String?,
    symbol: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var loaded by remember(url) { mutableStateOf(false) }
    val request = remember(url) {
        url?.takeIf { it.isNotBlank() }?.let { imageUrl ->
            ImageRequest.Builder(context)
                .data(imageUrl)
                .crossfade(true)
                .build()
        }
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(AppSurfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        if (request == null || !loaded) {
            Text(
                text = symbol.take(1).uppercase(Locale.US).ifBlank { "?" },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = AccentGold,
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                onError = { loaded = false },
                modifier = Modifier.matchParentSize().padding(3.dp),
            )
        }
    }
}

/** Цветной бейдж изменения цены: ▲ 3.72% (зелёный) или ▼ 1.05% (красный). */
@Composable
fun ChangeBadge(
    changePercent: Double?,
    modifier: Modifier = Modifier,
    showArrow: Boolean = true,
) {
    val isValid = changePercent != null && changePercent.isFinite()
    val positive = (changePercent ?: 0.0) >= 0.0
    val color = when {
        !isValid -> TextSecondary
        positive -> PriceUp
        else -> PriceDown
    }
    val background = when {
        !isValid -> AppSurfaceElevated
        positive -> PriceUp.copy(alpha = 0.14f)
        else -> PriceDown.copy(alpha = 0.14f)
    }
    val text = if (changePercent == null || !changePercent.isFinite()) {
        "—"
    } else {
        val arrow = when {
            !showArrow -> ""
            positive -> "▲ "
            else -> "▼ "
        }
        arrow + PriceFormatter.formatAbsPercent(changePercent)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = background,
        contentColor = color,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

/** Строка списка монет: ранг, логотип, название, цена, изменение за 24ч, звёздочка. */
@Composable
fun CoinRow(
    coin: Coin,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = coin.marketCapRank?.toString() ?: "–",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            modifier = Modifier.width(22.dp),
        )
        CoinLogo(
            url = coin.imageUrl,
            symbol = coin.symbol,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = coin.name,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = coin.symbol.uppercase(Locale.US),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = PriceFormatter.formatUsd(coin.price),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            ChangeBadge(changePercent = coin.change24hPercent)
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (isFavorite) "Убрать из избранного" else "Добавить в избранное",
                tint = if (isFavorite) AccentGold else TextSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0F1C, widthDp = 380)
@Composable
private fun CoinRowPreview() {
    CryptoTrackerTheme {
        Column {
            CoinRow(
                coin = Coin(
                    id = "bitcoin",
                    symbol = "btc",
                    name = "Bitcoin",
                    imageUrl = null,
                    price = 47244.0,
                    change24hPercent = 3.72041,
                    marketCap = 950_754_478_840.0,
                    marketCapRank = 1,
                    volume24h = 34_187_602_236.0,
                    high24h = 49271.0,
                    low24h = 44939.0,
                    circulatingSupply = 19_980_000.0,
                    ath = 126080.0,
                ),
                isFavorite = true,
                onClick = {},
                onToggleFavorite = {},
            )
            CoinRow(
                coin = Coin(
                    id = "ethereum",
                    symbol = "eth",
                    name = "Ethereum",
                    imageUrl = null,
                    price = 1519.43,
                    change24hPercent = -1.254,
                    marketCap = 185_871_269_272.0,
                    marketCapRank = 2,
                    volume24h = 11_971_766_511.0,
                    high24h = 1579.35,
                    low24h = 1457.05,
                    circulatingSupply = 122_329_229.0,
                    ath = 4946.05,
                ),
                isFavorite = false,
                onClick = {},
                onToggleFavorite = {},
            )
        }
    }
}
