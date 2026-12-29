package com.example.cryptotracker.data

import com.example.cryptotracker.data.remote.BinanceCatalog
import com.example.cryptotracker.data.remote.dto.BinanceTickerDto
import com.example.cryptotracker.data.remote.dto.parseBinanceKlines
import com.example.cryptotracker.data.remote.dto.toFallbackCoin
import com.example.cryptotracker.model.Coin
import com.example.cryptotracker.util.toUserMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Резервный источник Binance: каталог пар, маппинг тикеров, разбор свечей и тексты ошибок. */
class BinanceFallbackTest {

    private val market = BinanceCatalog.marketForCoin("bitcoin")!!

    @Test
    fun catalog_idsAndPairsAreUnique() {
        assertEquals(36, BinanceCatalog.markets.size)
        assertEquals(BinanceCatalog.markets.size, BinanceCatalog.markets.map { it.coinId }.toSet().size)
        assertEquals(BinanceCatalog.markets.size, BinanceCatalog.pairs.toSet().size)
        assertTrue(BinanceCatalog.pairs.all { it.endsWith("USDT") })
        assertEquals("BTCUSDT", BinanceCatalog.marketForCoin("bitcoin")?.pair)
        assertEquals("bitcoin", BinanceCatalog.marketForPair("BTCUSDT")?.coinId)
        assertNull(BinanceCatalog.marketForCoin("unknown-coin"))
    }

    @Test
    fun catalog_containsPopularCoins() {
        listOf("bitcoin", "ethereum", "solana", "dogecoin", "cardano", "ripple", "sui", "pepe").forEach { id ->
            assertNotNull("Нет пары Binance для $id", BinanceCatalog.marketForCoin(id))
        }
    }

    @Test
    fun klineParams_matchPeriods() {
        assertEquals(BinanceCatalog.KlineParams("5m", 288), BinanceCatalog.klineParams(1))
        assertEquals(BinanceCatalog.KlineParams("1h", 168), BinanceCatalog.klineParams(7))
        assertEquals(BinanceCatalog.KlineParams("4h", 180), BinanceCatalog.klineParams(30))
        assertEquals(BinanceCatalog.KlineParams("1d", 365), BinanceCatalog.klineParams(365))
        assertEquals(BinanceCatalog.KlineParams("1d", 2), BinanceCatalog.klineParams(0))
        assertEquals(BinanceCatalog.KlineParams("1d", 1000), BinanceCatalog.klineParams(5000))
    }

    @Test
    fun tickerWithoutMetadata_buildsCoinFromBinanceFields() {
        val coin = BinanceTickerDto(
            symbol = "BTCUSDT",
            lastPrice = "46526.51000000",
            priceChangePercent = "2.598",
            highPrice = "49588.00000000",
            lowPrice = "44952.53000000",
            quoteVolume = "1526283982.69339450",
        ).toFallbackCoin(market = market, metadata = null, fallbackRank = 1)!!

        assertEquals("bitcoin", coin.id)
        assertEquals("btc", coin.symbol)
        assertEquals("Bitcoin", coin.name)
        assertNull(coin.imageUrl)
        assertEquals(46_526.51, coin.price!!, 1e-9)
        assertEquals(2.598, coin.change24hPercent!!, 1e-9)
        assertEquals(49_588.0, coin.high24h!!, 0.0)
        assertEquals(44_952.53, coin.low24h!!, 0.0)
        assertEquals(1_526_283_982.6933945, coin.volume24h!!, 1e-6)
        assertEquals(1, coin.marketCapRank)
        assertNull(coin.marketCap)
        assertNull(coin.ath)
        assertNull(coin.circulatingSupply)
    }

    @Test
    fun tickerWithMetadata_keepsCoinGeckoMetadataAndTakesPriceFromBinance() {
        val metadata = Coin(
            id = "bitcoin",
            symbol = "btc",
            name = "Bitcoin (CoinGecko)",
            imageUrl = "https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png",
            price = 40_000.0, // старая цена — должна замениться ценой Binance
            change24hPercent = 1.0,
            marketCap = 950_754_478_840.0,
            marketCapRank = 1,
            volume24h = 1.0,
            high24h = 1.0,
            low24h = 1.0,
            circulatingSupply = 20_124_390.625,
            ath = 126_080.0,
        )

        val coin = BinanceTickerDto(
            symbol = "BTCUSDT",
            lastPrice = "47244.0",
            priceChangePercent = "3.72",
            highPrice = "49271.0",
            lowPrice = "44939.0",
            quoteVolume = "34187602236.0",
        ).toFallbackCoin(market = market, metadata = metadata, fallbackRank = 7)!!

        assertEquals("Bitcoin (CoinGecko)", coin.name)
        assertEquals("https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png", coin.imageUrl)
        assertEquals(47_244.0, coin.price!!, 0.0)
        assertEquals(3.72, coin.change24hPercent!!, 0.0)
        assertEquals(950_754_478_840.0, coin.marketCap!!, 0.0)
        assertEquals(1, coin.marketCapRank) // ранг из метаданных, а не fallbackRank
        assertEquals(20_124_390.625, coin.circulatingSupply!!, 0.0)
        assertEquals(126_080.0, coin.ath!!, 0.0)
        assertEquals(34_187_602_236.0, coin.volume24h!!, 0.0)
    }

    @Test
    fun tickerWithInvalidPrice_isSkipped() {
        listOf("", "abc", "0", "-5", "NaN").forEach { badPrice ->
            val ticker = BinanceTickerDto(symbol = "BTCUSDT", lastPrice = badPrice, priceChangePercent = "1.0")
            assertNull("Цена '$badPrice' должна быть отброшена", ticker.toFallbackCoin(market, null, 1))
        }
    }

    @Test
    fun parseKlines_extractsClosePricesAndSorts() {
        val raw = """
            [
              [1797811200000, "46442.96", "46472.66", "44468.00", "45047.52", "20757.33", 1797897599999, "939977161.23"],
              [1797984000000, "48033.77", "48146.68", "46259.01", "46549.98", "14172.50", 1798070399999, "668983334.10"],
              [1797897600000, "45047.52", "49588.00", "44640.09", "48033.77", "32812.00", 1797983999999, "1518643877.64"]
            ]
        """.trimIndent()
        val rows = Json.decodeFromString<List<List<JsonElement>>>(raw)

        val points = parseBinanceKlines(rows)

        assertEquals(3, points.size)
        assertEquals(listOf(1_797_811_200_000L, 1_797_897_600_000L, 1_797_984_000_000L), points.map { it.timestamp })
        assertEquals(listOf(45_047.52, 48_033.77, 46_549.98), points.map { it.price })
    }

    @Test
    fun parseKlines_skipsBrokenRows() {
        val raw = """
            [
              [1797811200000, "1", "1", "1", "not-a-number"],
              [1797897600000, "1", "1", "1"],
              [1797984000000, "48033.77", "48146.68", "46259.01", "46549.98"],
              [1798070400000, "1", "1", "1", "0"]
            ]
        """.trimIndent()
        val rows = Json.decodeFromString<List<List<JsonElement>>>(raw)

        val points = parseBinanceKlines(rows)

        assertEquals(1, points.size)
        assertEquals(1_797_984_000_000L, points.single().timestamp)
        assertEquals(46_549.98, points.single().price, 0.0)
        assertTrue(parseBinanceKlines(emptyList()).isEmpty())
    }

    @Test
    fun errorMessages_describeFallbackFailures() {
        val combined = DataSourcesUnavailableException(
            primaryMessage = "Превышен лимит запросов к CoinGecko. Подождите минуту или добавьте API-ключ.",
            fallbackMessage = "Проблема с сетью. Проверьте подключение и повторите попытку.",
        ).toUserMessage()
        assertEquals(
            "Превышен лимит запросов к CoinGecko. Подождите минуту или добавьте API-ключ. " +
                "Резервный источник (Binance): проблема с сетью. Проверьте подключение и повторите попытку.",
            combined,
        )

        val same = DataSourcesUnavailableException(
            primaryMessage = "Нет подключения к интернету.",
            fallbackMessage = "Нет подключения к интернету.",
        ).toUserMessage()
        assertEquals("Нет подключения к интернету.", same)

        val cooldown = RateLimitCooldownException(retryAfterSeconds = 45).toUserMessage()
        assertTrue(cooldown.contains("лимит запросов"))
        assertTrue(cooldown.contains("45 с"))
    }
}
