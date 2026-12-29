package com.example.cryptotracker.data

import com.example.cryptotracker.data.remote.BinanceApi
import com.example.cryptotracker.data.remote.CoinGeckoApi
import com.example.cryptotracker.data.remote.dto.BinanceTickerDto
import com.example.cryptotracker.data.remote.dto.CoinDto
import com.example.cryptotracker.data.remote.dto.MarketChartDto
import com.example.cryptotracker.model.MarketDataSource
import com.example.cryptotracker.util.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * Проверяет поведение CoinRepository при лимитах CoinGecko (HTTP 429):
 * паузу, переключение на Binance, кеширование графиков и ошибку при недоступности обоих источников.
 */
class CoinRepositoryFallbackTest {

    private lateinit var coinGecko: FakeCoinGeckoApi
    private lateinit var binance: FakeBinanceApi
    private lateinit var store: FakeLocalDataSource
    private lateinit var repository: CoinRepository
    private var currentTime = 1_000_000_000L

    @Before
    fun setUp() {
        coinGecko = FakeCoinGeckoApi()
        binance = FakeBinanceApi()
        store = FakeLocalDataSource()
        currentTime = 1_000_000_000L
        repository = CoinRepository(coinGecko, binance, store, now = { currentTime })
    }

    @Test
    fun refreshMarkets_429_usesBinanceDuringCooldownThenReturnsToCoinGecko() = runTest {
        coinGecko.markets = { throw httpError(429, retryAfterSeconds = 90) }
        binance.tickersHandler = {
            listOf(
                ticker("BTCUSDT", "46500.0", "2.5", high = "49000.0", low = "44000.0", volume = "1500000000.0"),
                ticker("ETHUSDT", "1500.0", "-1.2", high = "1600.0", low = "1450.0", volume = "700000000.0"),
                // Нулевая цена (как у неактивной пары на Binance) — монета должна быть пропущена.
                ticker("SOLUSDT", "0.0", "0", high = "0", low = "0", volume = "0"),
            )
        }

        val first = repository.refreshMarkets().getOrThrow()
        assertEquals(MarketDataSource.BINANCE, repository.dataSource.value)
        assertEquals(listOf("bitcoin", "ethereum"), first.map { it.id })
        assertEquals("btc", first[0].symbol)
        assertEquals("Bitcoin", first[0].name)
        assertEquals(46_500.0, first[0].price!!, 0.0)
        assertEquals(2.5, first[0].change24hPercent!!, 0.0)
        assertEquals(1, first[0].marketCapRank)
        assertEquals(2, first[1].marketCapRank)
        assertEquals(1, coinGecko.marketsCalls)
        assertEquals(1, binance.tickersCalls)
        // В запросе к Binance не должно быть пробелов между символами (иначе HTTP 400).
        val symbolsParam = binance.lastSymbols!!
        assertFalse(symbolsParam.contains(" "))
        assertTrue(symbolsParam.startsWith("[\"BTCUSDT\",\"ETHUSDT\","))
        assertTrue(symbolsParam.contains("\"SOLUSDT\""))

        // Прошло 89 секунд из 90 — CoinGecko всё ещё на паузе, данные снова берём у Binance.
        currentTime += 89_000
        coinGecko.markets = {
            listOf(coinDto("bitcoin", "btc", "Bitcoin", 47_000.0, image = "https://img/btc.png", marketCap = 900e9, rank = 1))
        }
        val second = repository.refreshMarkets().getOrThrow()
        assertEquals(MarketDataSource.BINANCE, repository.dataSource.value)
        assertEquals(1, coinGecko.marketsCalls)
        assertEquals(2, binance.tickersCalls)
        assertEquals(46_500.0, second.first().price!!, 0.0)

        // Пауза закончилась — приложение снова пробует основной источник и возвращается к CoinGecko.
        currentTime += 2_000
        val third = repository.refreshMarkets().getOrThrow()
        assertEquals(MarketDataSource.COINGECKO, repository.dataSource.value)
        assertEquals(2, coinGecko.marketsCalls)
        assertEquals(2, binance.tickersCalls)
        assertEquals(47_000.0, third.single().price!!, 0.0)
    }

    @Test
    fun refreshMarkets_fallbackKeepsLogoAndMarketCapFromCoinGecko() = runTest {
        coinGecko.markets = {
            listOf(
                coinDto(
                    id = "bitcoin",
                    symbol = "btc",
                    name = "Bitcoin",
                    price = 40_000.0,
                    change = 1.0,
                    image = "https://img/btc.png",
                    marketCap = 800e9,
                    rank = 1,
                    high = 41_000.0,
                    low = 39_000.0,
                    volume = 10e9,
                    supply = 20e6,
                    ath = 126_000.0,
                ),
            )
        }
        val primary = repository.refreshMarkets().getOrThrow().single()
        assertEquals(MarketDataSource.COINGECKO, repository.dataSource.value)
        assertEquals("https://img/btc.png", primary.imageUrl)

        // CoinGecko начал отдавать 429; Binance отдаёт только цену и 24-часовые метрики.
        coinGecko.markets = { throw httpError(429, retryAfterSeconds = 120) }
        binance.tickersHandler = {
            listOf(ticker("BTCUSDT", "47000.0", "5.5", high = "48000.0", low = "45000.0", volume = "2000000000.0"))
        }

        val fallback = repository.refreshMarkets().getOrThrow().single()
        assertEquals(MarketDataSource.BINANCE, repository.dataSource.value)
        // Метаданные из последнего ответа CoinGecko сохранились:
        assertEquals("Bitcoin", fallback.name)
        assertEquals("https://img/btc.png", fallback.imageUrl)
        assertEquals(800e9, fallback.marketCap!!, 0.0)
        assertEquals(1, fallback.marketCapRank)
        assertEquals(20e6, fallback.circulatingSupply!!, 0.0)
        assertEquals(126_000.0, fallback.ath!!, 0.0)
        // А цены и 24-часовые метрики — свежие, от Binance:
        assertEquals(47_000.0, fallback.price!!, 0.0)
        assertEquals(5.5, fallback.change24hPercent!!, 0.0)
        assertEquals(48_000.0, fallback.high24h!!, 0.0)
        assertEquals(45_000.0, fallback.low24h!!, 0.0)
        assertEquals(2_000_000_000.0, fallback.volume24h!!, 0.0)
    }

    @Test
    fun refreshMarkets_bothSourcesFail_keepsLastGoodCoinsAndShowsCombinedError() = runTest {
        coinGecko.markets = { listOf(coinDto("bitcoin", "btc", "Bitcoin", 40_000.0)) }
        repository.refreshMarkets().getOrThrow()
        val lastGoodCoins = repository.coins.value

        coinGecko.markets = { throw httpError(429) } // без Retry-After — пауза 60 секунд по умолчанию
        binance.tickersHandler = { throw IOException("network down") }

        val result = repository.refreshMarkets()
        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()!!
        assertTrue(error is DataSourcesUnavailableException)
        val message = error.toUserMessage()
        assertTrue(message.contains("Превышен лимит запросов к CoinGecko"))
        assertTrue(message.contains("Резервный источник (Binance)"))
        assertTrue(message.contains("проблема с сетью"))
        // Последние успешные данные и источник не затёрты.
        assertSame(lastGoodCoins, repository.coins.value)
        assertEquals(MarketDataSource.COINGECKO, repository.dataSource.value)

        // Следующая попытка во время паузы не дёргает CoinGecko и сообщает, сколько ждать.
        val second = repository.refreshMarkets()
        assertTrue(second.isFailure)
        assertTrue(second.exceptionOrNull()!!.toUserMessage().contains("Повторите примерно через 60 с"))
        // 1 — первая успешная загрузка, 2 — попытка, получившая 429; во время паузы CoinGecko не вызывался.
        assertEquals(2, coinGecko.marketsCalls)
        assertEquals(2, binance.tickersCalls)
    }

    @Test
    fun fetchCoinsByIds_429_usesBinanceForMappedFavorites() = runTest {
        coinGecko.marketsByIds = { throw httpError(429) }
        binance.tickersHandler = {
            listOf(
                ticker("BTCUSDT", "46000.0", "2.0"),
                ticker("ETHUSDT", "1500.0", "-0.5"),
            )
        }

        // leo-token отсутствует в каталоге Binance — он просто пропускается.
        val coins = repository.fetchCoinsByIds(listOf("bitcoin", "leo-token", "ethereum"))

        assertEquals(listOf("bitcoin", "ethereum"), coins.map { it.id })
        assertEquals(46_000.0, coins[0].price!!, 0.0)
        assertEquals(1_500.0, coins[1].price!!, 0.0)
        assertEquals(1, coinGecko.marketsByIdsCalls)
        assertEquals(1, binance.tickersCalls)
        assertEquals("[\"BTCUSDT\",\"ETHUSDT\"]", binance.lastSymbols)
    }

    @Test
    fun getPriceChart_429_usesBinanceKlinesAndCachesResult() = runTest {
        coinGecko.chart = { throw httpError(429, retryAfterSeconds = 120) }
        binance.klinesHandler = { _, _, _ -> sampleKlines() }

        val first = repository.getPriceChart("bitcoin", 1).getOrThrow()
        assertEquals(3, first.size)
        assertEquals(listOf(45_047.52, 48_033.77, 46_549.98), first.map { it.price })
        assertEquals(1, coinGecko.chartCalls)
        assertEquals(1, binance.klinesCalls)
        assertEquals("BTCUSDT", binance.lastKlineSymbol)
        assertEquals("5m", binance.lastKlineInterval)
        assertEquals(288, binance.lastKlineLimit)

        // Повторный запрос того же графика обслуживается кешем — ни одного сетевого вызова.
        currentTime += 10_000
        val cached = repository.getPriceChart("bitcoin", 1).getOrThrow()
        assertEquals(first, cached)
        assertEquals(1, coinGecko.chartCalls)
        assertEquals(1, binance.klinesCalls)

        // Кеш устарел и пауза CoinGecko прошла — снова работаем через основной источник.
        currentTime += 125_000
        coinGecko.chart = {
            MarketChartDto(prices = listOf(listOf(1_000_000.0, 50_000.0), listOf(1_060_000.0, 51_000.0)))
        }
        val fromCoinGecko = repository.getPriceChart("bitcoin", 1).getOrThrow()
        assertEquals(listOf(50_000.0, 51_000.0), fromCoinGecko.map { it.price })
        assertEquals(2, coinGecko.chartCalls)
        assertEquals(1, binance.klinesCalls)
    }

    @Test
    fun refreshMarkets_binanceInvalidSymbol400_retriesWithFullTickerList() = runTest {
        coinGecko.markets = { throw httpError(429) }
        binance.tickersHandler = { throw httpError(400) }
        binance.allTickersHandler = {
            listOf(
                ticker("BTCUSDT", "46000.0", "2.0"),
                ticker("JUNKUSDT", "1.0", "0.0"),
            )
        }

        val coins = repository.refreshMarkets().getOrThrow()

        assertEquals(listOf("bitcoin"), coins.map { it.id })
        assertEquals(1, binance.tickersCalls)
        assertEquals(1, binance.allTickersCalls)
    }

    @Test
    fun toggleFavorite_removesCoinFromAlertSnapshotOnlyWhenUnfavorited() = runTest {
        store.favoriteIds.value = setOf("bitcoin")

        assertFalse(repository.toggleFavorite("bitcoin"))
        assertEquals(listOf("bitcoin"), store.removedSnapshotEntries)

        assertTrue(repository.toggleFavorite("bitcoin"))
        assertEquals(listOf("bitcoin"), store.removedSnapshotEntries)
    }

    // ---------------------------------------------------------------------------------------------

    private fun coinDto(
        id: String,
        symbol: String,
        name: String,
        price: Double,
        change: Double = 1.0,
        image: String? = null,
        marketCap: Double? = null,
        rank: Int = 1,
        high: Double? = null,
        low: Double? = null,
        volume: Double? = null,
        supply: Double? = null,
        ath: Double? = null,
    ) = CoinDto(
        id = id,
        symbol = symbol,
        name = name,
        image = image,
        currentPrice = price,
        marketCap = marketCap,
        marketCapRank = rank,
        totalVolume = volume,
        high24h = high,
        low24h = low,
        priceChangePercentage24h = change,
        circulatingSupply = supply,
        ath = ath,
    )

    private fun ticker(
        symbol: String,
        price: String,
        change: String,
        high: String? = null,
        low: String? = null,
        volume: String? = null,
    ) = BinanceTickerDto(
        symbol = symbol,
        lastPrice = price,
        priceChangePercent = change,
        highPrice = high,
        lowPrice = low,
        quoteVolume = volume,
    )

    private fun sampleKlines(): List<List<JsonElement>> = Json.decodeFromString(
        """
        [
          [1797811200000, "46442.96", "46472.66", "44468.00", "45047.52", "20757.33"],
          [1797897600000, "45047.52", "49588.00", "44640.09", "48033.77", "32812.00"],
          [1797984000000, "48033.77", "48146.68", "46259.01", "46549.98", "14172.50"]
        ]
        """.trimIndent(),
    )

    private fun httpError(code: Int, retryAfterSeconds: Long? = null): HttpException {
        val request = Request.Builder().url("https://api.coingecko.com/api/v3/coins/markets").build()
        val rawBuilder = okhttp3.Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Error")
        if (retryAfterSeconds != null) {
            rawBuilder.header("Retry-After", retryAfterSeconds.toString())
        }
        val response = Response.error<Any>(
            "{}".toResponseBody("application/json".toMediaType()),
            rawBuilder.build(),
        )
        return HttpException(response)
    }

    // ---------------------------------------------------------------------------------------------

    private class FakeCoinGeckoApi : CoinGeckoApi {
        var markets: suspend () -> List<CoinDto> = { emptyList() }
        var marketsByIds: suspend () -> List<CoinDto> = { emptyList() }
        var chart: suspend () -> MarketChartDto = { MarketChartDto() }
        var marketsCalls = 0
        var marketsByIdsCalls = 0
        var chartCalls = 0

        override suspend fun getMarkets(
            vsCurrency: String,
            order: String,
            perPage: Int,
            page: Int,
            sparkline: Boolean,
            priceChangePercentage: String,
        ): List<CoinDto> {
            marketsCalls++
            return markets()
        }

        override suspend fun getMarketsByIds(
            ids: String,
            vsCurrency: String,
            priceChangePercentage: String,
        ): List<CoinDto> {
            marketsByIdsCalls++
            return marketsByIds()
        }

        override suspend fun getMarketChart(id: String, vsCurrency: String, days: Int): MarketChartDto {
            chartCalls++
            return chart()
        }
    }

    private class FakeBinanceApi : BinanceApi {
        var tickersHandler: suspend (String) -> List<BinanceTickerDto> = { emptyList() }
        var allTickersHandler: suspend () -> List<BinanceTickerDto> = { emptyList() }
        var klinesHandler: suspend (String, String, Int) -> List<List<JsonElement>> = { _, _, _ -> emptyList() }
        var tickersCalls = 0
        var allTickersCalls = 0
        var klinesCalls = 0
        var lastSymbols: String? = null
        var lastKlineSymbol: String? = null
        var lastKlineInterval: String? = null
        var lastKlineLimit: Int? = null

        override suspend fun getTickers24h(symbols: String): List<BinanceTickerDto> {
            tickersCalls++
            lastSymbols = symbols
            return tickersHandler(symbols)
        }

        override suspend fun getAllTickers24h(): List<BinanceTickerDto> {
            allTickersCalls++
            return allTickersHandler()
        }

        override suspend fun getKlines(symbol: String, interval: String, limit: Int): List<List<JsonElement>> {
            klinesCalls++
            lastKlineSymbol = symbol
            lastKlineInterval = interval
            lastKlineLimit = limit
            return klinesHandler(symbol, interval, limit)
        }
    }

    private class FakeLocalDataSource : CoinLocalDataSource {
        override val favoriteIds = MutableStateFlow<Set<String>>(emptySet())
        override val refreshIntervalSeconds = MutableStateFlow(30)
        val removedSnapshotEntries = mutableListOf<String>()

        override suspend fun toggleFavorite(coinId: String): Boolean {
            val current = favoriteIds.value
            val nowFavorite = coinId !in current
            favoriteIds.value = if (nowFavorite) current + coinId else current - coinId
            return nowFavorite
        }

        override suspend fun removeAlertSnapshotEntry(coinId: String) {
            removedSnapshotEntries.add(coinId)
        }
    }
}
