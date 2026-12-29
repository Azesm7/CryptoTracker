package com.example.cryptotracker.data

import com.example.cryptotracker.data.remote.dto.CoinDto
import com.example.cryptotracker.data.remote.dto.MarketChartDto
import com.example.cryptotracker.data.remote.dto.toCoin
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Проверяет, что реальный формат ответов CoinGecko корректно разбирается
 * kotlinx.serialization и маппится в доменную модель.
 */
class CoinGeckoParsingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun marketsResponse_parsesAndMapsToCoin() {
        val raw = """
            [
              {
                "id": "bitcoin",
                "symbol": "btc",
                "name": "Bitcoin",
                "image": "https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png",
                "current_price": 47244,
                "market_cap": 950754478840,
                "market_cap_rank": 1,
                "fully_diluted_valuation": 950754478840,
                "total_volume": 34187602236,
                "high_24h": 49271,
                "low_24h": 44939,
                "price_change_24h": 1732.85,
                "price_change_percentage_24h": 3.72041,
                "circulating_supply": 20124390.625,
                "ath": 126080,
                "roi": null,
                "last_updated": "2026-12-23T08:54:56.000Z",
                "price_change_percentage_24h_in_currency": 3.72041
              },
              {
                "id": "ethereum",
                "symbol": "eth",
                "name": "Ethereum",
                "image": null,
                "current_price": 1519.43,
                "market_cap_rank": 2,
                "price_change_percentage_24h": -1.5
              }
            ]
        """.trimIndent()

        val dtos = json.decodeFromString<List<CoinDto>>(raw)
        assertEquals(2, dtos.size)

        val btc = dtos[0].toCoin()
        assertEquals("bitcoin", btc.id)
        assertEquals("btc", btc.symbol)
        assertEquals("Bitcoin", btc.name)
        assertEquals("https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png", btc.imageUrl)
        assertEquals(47_244.0, btc.price!!, 0.0)
        assertEquals(3.72041, btc.change24hPercent!!, 1e-9)
        assertEquals(950_754_478_840.0, btc.marketCap!!, 0.0)
        assertEquals(1, btc.marketCapRank)
        assertEquals(34_187_602_236.0, btc.volume24h!!, 0.0)
        assertEquals(49_271.0, btc.high24h!!, 0.0)
        assertEquals(44_939.0, btc.low24h!!, 0.0)
        assertEquals(20_124_390.625, btc.circulatingSupply!!, 0.0)
        assertEquals(126_080.0, btc.ath!!, 0.0)

        val eth = dtos[1].toCoin()
        assertEquals("ethereum", eth.id)
        assertNull(eth.imageUrl)
        assertNull(eth.marketCap)
        assertNull(eth.volume24h)
        assertEquals(-1.5, eth.change24hPercent!!, 1e-9)
    }

    @Test
    fun marketsResponse_toleratesNullsAndBlankNames() {
        val raw = """
            [
              {"id": "weird", "symbol": null, "name": "", "current_price": null, "market_cap_rank": null},
              {"id": "unknown-fields", "symbol": "unk", "name": "Unknown", "current_price": 1.5, "brand_new_field": [1, 2, 3]}
            ]
        """.trimIndent()

        val dtos = json.decodeFromString<List<CoinDto>>(raw)
        val weird = dtos[0].toCoin()
        assertEquals("", weird.symbol)
        assertEquals("", weird.name) // symbol тоже пустой — остаётся пустая строка
        assertNull(weird.price)

        val unknown = dtos[1].toCoin()
        assertEquals("Unknown", unknown.name)
        assertEquals(1.5, unknown.price!!, 0.0)
    }

    @Test
    fun marketsResponse_nameFallsBackToSymbolWhenBlank() {
        val raw = """[{"id": "x", "symbol": "xyz", "name": "  ", "current_price": 10}]"""
        val coin = json.decodeFromString<List<CoinDto>>(raw).single().toCoin()
        assertEquals("XYZ", coin.name)
    }

    @Test
    fun marketChartResponse_parsesPricePairsAndIgnoresOtherSeries() {
        val raw = """
            {
              "prices": [[1797929700000, 45511.04024390351], [1797930000000, 45491.28342633096], [1797930300000, 45531.99765983689]],
              "market_caps": [[1797929700000, 910000000000.0]],
              "total_volumes": [[1797929700000, 30000000000.0]]
            }
        """.trimIndent()

        val dto = json.decodeFromString<MarketChartDto>(raw)
        assertEquals(3, dto.prices.size)
        assertEquals(1_797_929_700_000L, dto.prices[0][0].toLong())
        assertEquals(45_511.04024390351, dto.prices[0][1], 0.0)
        assertEquals(45_491.28342633096, dto.prices[1][1], 0.0)
    }

    @Test
    fun marketChartResponse_missingPricesGivesEmptyList() {
        val dto = json.decodeFromString<MarketChartDto>("{}")
        assertTrue(dto.prices.isEmpty())
    }
}
