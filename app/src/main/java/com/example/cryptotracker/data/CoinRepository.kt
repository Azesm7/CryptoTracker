package com.example.cryptotracker.data

import com.example.cryptotracker.data.remote.BinanceApi
import com.example.cryptotracker.data.remote.BinanceCatalog
import com.example.cryptotracker.data.remote.BinanceMarket
import com.example.cryptotracker.data.remote.CoinGeckoApi
import com.example.cryptotracker.data.remote.dto.BinanceTickerDto
import com.example.cryptotracker.data.remote.dto.parseBinanceKlines
import com.example.cryptotracker.data.remote.dto.toCoin
import com.example.cryptotracker.data.remote.dto.toFallbackCoin
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.model.MarketDataSource
import com.example.cryptotracker.model.PricePoint
import com.example.cryptotracker.util.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.HttpException
import java.util.concurrent.ConcurrentHashMap

/**
 * Единый источник данных о монетах.
 *
 * Основной источник — CoinGecko. Если он вернул 429 (лимит запросов), 5xx или не ответил,
 * репозиторий автоматически переключается на резервный Binance API:
 *  - после 429 CoinGecko «остывает» (Retry-After или 60 секунд), и запросы к нему не отправляются;
 *  - Binance отдаёт цены, изменение за 24ч, максимум/минимум, объём и свечи для графика;
 *  - логотипы, капитализация и прочие метаданные берутся из последнего успешного ответа CoinGecko.
 * Последний успешный список хранится в [coins], а [dataSource] показывает, чьи данные на экране.
 */
class CoinRepository(
    private val coinGeckoApi: CoinGeckoApi,
    private val binanceApi: BinanceApi,
    private val preferences: CoinLocalDataSource,
    /** Источник времени (вынесен параметром, чтобы тесты могли управлять паузой после 429). */
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _coins = MutableStateFlow<List<Coin>>(emptyList())
    val coins: StateFlow<List<Coin>> = _coins.asStateFlow()

    private val _dataSource = MutableStateFlow<MarketDataSource?>(null)
    val dataSource: StateFlow<MarketDataSource?> = _dataSource.asStateFlow()

    val favoriteIds: Flow<Set<String>> = preferences.favoriteIds
    val refreshIntervalSeconds: Flow<Int> = preferences.refreshIntervalSeconds

    /** Метаданные из последнего успешного ответа CoinGecko: coinId -> монета. */
    private val coinGeckoMetadata = ConcurrentHashMap<String, Coin>()

    /** До какого времени (epoch ms) CoinGecko не опрашивается после 429. */
    @Volatile
    private var coinGeckoCooldownUntil = 0L

    private data class CachedChart(val points: List<PricePoint>, val loadedAt: Long)
    private val chartCache = ConcurrentHashMap<Pair<String, Int>, CachedChart>()

    /**
     * Загружает топ монет по капитализации: сначала CoinGecko, при неудаче — Binance.
     * При ошибке обоих источников прежние данные остаются в [coins].
     */
    suspend fun refreshMarkets(): Result<List<Coin>> {
        val primary = tryCoinGecko {
            val remote = coinGeckoApi.getMarkets(
                vsCurrency = "usd",
                order = "market_cap_desc",
                perPage = TOP_COINS_LIMIT,
                page = 1,
                sparkline = false,
                priceChangePercentage = "24h",
            )
            val mapped = remote.map { it.toCoin() }.filter { it.id.isNotBlank() && it.price != null }
            if (mapped.isEmpty()) error("CoinGecko вернул пустой список монет")
            rememberMetadata(mapped)
            mapped
        }

        primary.getOrNull()?.let { coins ->
            _coins.value = coins
            _dataSource.value = MarketDataSource.COINGECKO
            return Result.success(coins)
        }

        val primaryError = primary.exceptionOrNull() ?: IllegalStateException("Неизвестная ошибка CoinGecko")
        return try {
            val fallback = fetchMarketsFromBinance()
            _coins.value = fallback
            _dataSource.value = MarketDataSource.BINANCE
            Result.success(fallback)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(DataSourcesUnavailableException(primaryError.toUserMessage(), e.toUserMessage()))
        }
    }

    /**
     * Котировки избранных монет для фоновой проверки уведомлений.
     * Тоже умеет переключаться на Binance, чтобы алерты продолжали работать при лимите CoinGecko.
     */
    suspend fun fetchCoinsByIds(ids: Collection<String>): List<Coin> {
        if (ids.isEmpty()) return emptyList()

        val primary = tryCoinGecko {
            val remote = coinGeckoApi.getMarketsByIds(
                ids = ids.joinToString(","),
                vsCurrency = "usd",
                priceChangePercentage = "24h",
            )
            val mapped = remote.map { it.toCoin() }.filter { it.id.isNotBlank() && it.price != null }
            rememberMetadata(mapped)
            mapped
        }
        primary.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }

        val mappedFavorites = ids.mapNotNull { BinanceCatalog.marketForCoin(it) }
        if (mappedFavorites.isEmpty()) {
            primary.exceptionOrNull()?.let { throw it }
            return emptyList()
        }

        return try {
            val tickers = fetchBinanceTickers(mappedFavorites.map { it.pair }).associateBy { it.symbol }
            mappedFavorites.mapIndexedNotNull { index, market ->
                tickers[market.pair]?.toFallbackCoin(
                    market = market,
                    metadata = coinGeckoMetadata[market.coinId],
                    fallbackRank = index + 1,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val primaryError = primary.exceptionOrNull()
            if (primaryError != null) {
                throw DataSourcesUnavailableException(primaryError.toUserMessage(), e.toUserMessage())
            }
            throw e
        }
    }

    /**
     * История цены для графика за [days] дней: CoinGecko, при неудаче — свечи Binance.
     * Успешные ответы недолго кешируются в памяти, чтобы переключение периодов
     * и повторное открытие монеты не расходовали лимит запросов впустую.
     */
    suspend fun getPriceChart(coinId: String, days: Int): Result<List<PricePoint>> {
        val cacheKey = coinId to days
        val cacheTtlMs = if (days <= 1) DAY_CHART_TTL_MS else LONG_CHART_TTL_MS
        chartCache[cacheKey]
            ?.takeIf { now() - it.loadedAt < cacheTtlMs }
            ?.let { return Result.success(it.points) }

        val primary = tryCoinGecko {
            val remote = coinGeckoApi.getMarketChart(id = coinId, vsCurrency = "usd", days = days)
            val points = remote.prices.mapNotNull { pair ->
                val timestamp = pair.getOrNull(0)?.toLong()
                val price = pair.getOrNull(1)
                if (timestamp != null && price != null && price.isFinite() && price > 0.0) {
                    PricePoint(timestamp = timestamp, price = price)
                } else {
                    null
                }
            }.sortedBy { it.timestamp }
            if (points.size < 2) error("Недостаточно данных для построения графика")
            points
        }

        primary.getOrNull()?.let { points ->
            cacheChart(cacheKey, points)
            return Result.success(points)
        }

        val primaryError = primary.exceptionOrNull() ?: IllegalStateException("Неизвестная ошибка CoinGecko")
        val market = BinanceCatalog.marketForCoin(coinId) ?: return Result.failure(primaryError)

        return try {
            val points = fetchBinanceChart(market, days)
            cacheChart(cacheKey, points)
            Result.success(points)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(DataSourcesUnavailableException(primaryError.toUserMessage(), e.toUserMessage()))
        }
    }

    /** Добавляет/убирает монету из избранного; при удалении чистит её снимок цены. */
    suspend fun toggleFavorite(coinId: String): Boolean {
        val isFavorite = preferences.toggleFavorite(coinId)
        if (!isFavorite) preferences.removeAlertSnapshotEntry(coinId)
        return isFavorite
    }

    // ---------------------------------------------------------------------------------------------
    // CoinGecko
    // ---------------------------------------------------------------------------------------------

    /**
     * Выполняет запрос к CoinGecko с учётом паузы после 429.
     * При 429 запоминает Retry-After (или 60 секунд по умолчанию) и возвращает failure —
     * вызывающий код сразу уходит в резервный Binance.
     */
    private suspend fun <T> tryCoinGecko(block: suspend () -> T): Result<T> {
        val remainingMs = coinGeckoCooldownUntil - now()
        if (remainingMs > 0) {
            return Result.failure(RateLimitCooldownException(((remainingMs + 999) / 1000).toInt()))
        }
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is HttpException && e.code() == HTTP_TOO_MANY_REQUESTS) {
                startCooldown(e)
            }
            Result.failure(e)
        }
    }

    private fun startCooldown(error: HttpException) {
        val retryAfterSeconds = error.response()?.headers()?.get("Retry-After")?.toLongOrNull()
            ?.coerceIn(MIN_COOLDOWN_SECONDS, MAX_COOLDOWN_SECONDS)
            ?: DEFAULT_COOLDOWN_SECONDS
        coinGeckoCooldownUntil = now() + retryAfterSeconds * 1000L
    }

    private fun rememberMetadata(coins: List<Coin>) {
        coins.forEach { coin -> coinGeckoMetadata[coin.id] = coin }
    }

    // ---------------------------------------------------------------------------------------------
    // Binance (резервный источник)
    // ---------------------------------------------------------------------------------------------

    private suspend fun fetchMarketsFromBinance(): List<Coin> {
        val tickersBySymbol = fetchBinanceTickers(BinanceCatalog.pairs).associateBy { it.symbol }
        val result = ArrayList<Coin>(BinanceCatalog.markets.size)
        for (market in BinanceCatalog.markets) {
            val ticker = tickersBySymbol[market.pair] ?: continue
            val coin = ticker.toFallbackCoin(
                market = market,
                metadata = coinGeckoMetadata[market.coinId],
                fallbackRank = result.size + 1,
            ) ?: continue
            result.add(coin)
        }
        if (result.isEmpty()) error("Binance не вернул котировки")
        return result
    }

    /**
     * Запрос котировок по списку пар. Если Binance отвечает 400 (какую-то пару делистили),
     * берём полный список тикеров и фильтруем сами — резервный источник не должен падать из-за одной пары.
     */
    private suspend fun fetchBinanceTickers(symbols: List<String>): List<BinanceTickerDto> {
        if (symbols.isEmpty()) return emptyList()
        val symbolsParam = symbols.joinToString(separator = ",", prefix = "[", postfix = "]") { "\"$it\"" }
        return try {
            binanceApi.getTickers24h(symbolsParam)
        } catch (e: HttpException) {
            if (e.code() == HTTP_BAD_REQUEST) {
                val wanted = symbols.toSet()
                binanceApi.getAllTickers24h().filter { it.symbol in wanted }
            } else {
                throw e
            }
        }
    }

    private suspend fun fetchBinanceChart(market: BinanceMarket, days: Int): List<PricePoint> {
        val params = BinanceCatalog.klineParams(days)
        val rows = binanceApi.getKlines(
            symbol = market.pair,
            interval = params.interval,
            limit = params.limit,
        )
        val points = parseBinanceKlines(rows)
        if (points.size < 2) error("Binance вернул недостаточно данных для графика")
        return points
    }

    private fun cacheChart(key: Pair<String, Int>, points: List<PricePoint>) {
        chartCache[key] = CachedChart(points, now())
        // Держим кеш маленьким: максимум несколько последних графиков.
        if (chartCache.size > MAX_CACHED_CHARTS) {
            chartCache.keys
                .minByOrNull { cacheKey -> chartCache[cacheKey]?.loadedAt ?: 0L }
                ?.let(chartCache::remove)
        }
    }

    companion object {
        const val TOP_COINS_LIMIT = 50

        private const val DAY_CHART_TTL_MS = 60_000L
        private const val LONG_CHART_TTL_MS = 5 * 60_000L
        private const val MAX_CACHED_CHARTS = 12

        private const val HTTP_BAD_REQUEST = 400
        private const val HTTP_TOO_MANY_REQUESTS = 429

        private const val DEFAULT_COOLDOWN_SECONDS = 60L
        private const val MIN_COOLDOWN_SECONDS = 30L
        private const val MAX_COOLDOWN_SECONDS = 300L
    }
}
