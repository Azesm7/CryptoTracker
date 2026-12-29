package com.example.cryptotracker.data.remote

/** Описание монеты, для которой на Binance есть торговая пара к USDT. */
data class BinanceMarket(
    /** id монеты в CoinGecko — чтобы избранное и карточки работали одинаково в обоих источниках. */
    val coinId: String,
    /** Базовый актив пары, например BTC для BTCUSDT. */
    val baseAsset: String,
    /** Название на случай, если данных CoinGecko ещё нет в кеше. */
    val name: String,
) {
    val pair: String get() = baseAsset + "USDT"
}

/**
 * Сопоставление популярных монет CoinGecko с парами Binance USDT.
 * Порядок списка примерно соответствует порядку по капитализации — он используется
 * как резервный ранг, пока нет метаданных CoinGecko.
 */
object BinanceCatalog {

    val markets: List<BinanceMarket> = listOf(
        BinanceMarket("bitcoin", "BTC", "Bitcoin"),
        BinanceMarket("ethereum", "ETH", "Ethereum"),
        BinanceMarket("usd-coin", "USDC", "USDC"),
        BinanceMarket("binancecoin", "BNB", "BNB"),
        BinanceMarket("ripple", "XRP", "XRP"),
        BinanceMarket("solana", "SOL", "Solana"),
        BinanceMarket("tron", "TRX", "TRON"),
        BinanceMarket("hyperliquid", "HYPE", "Hyperliquid"),
        BinanceMarket("zcash", "ZEC", "Zcash"),
        BinanceMarket("dogecoin", "DOGE", "Dogecoin"),
        BinanceMarket("usds", "USDS", "USDS"),
        BinanceMarket("monero", "XMR", "Monero"),
        BinanceMarket("chainlink", "LINK", "Chainlink"),
        BinanceMarket("ethena-usde", "USDE", "Ethena USDe"),
        BinanceMarket("cardano", "ADA", "Cardano"),
        BinanceMarket("dai", "DAI", "Dai"),
        BinanceMarket("stellar", "XLM", "Stellar"),
        BinanceMarket("bitcoin-cash", "BCH", "Bitcoin Cash"),
        BinanceMarket("litecoin", "LTC", "Litecoin"),
        BinanceMarket("ripple-usd", "RLUSD", "Ripple USD"),
        BinanceMarket("tether-gold", "XAUT", "Tether Gold"),
        BinanceMarket("near", "NEAR", "NEAR Protocol"),
        BinanceMarket("uniswap", "UNI", "Uniswap"),
        BinanceMarket("avalanche-2", "AVAX", "Avalanche"),
        BinanceMarket("sui", "SUI", "Sui"),
        BinanceMarket("the-open-network", "GRAM", "Gram"),
        BinanceMarket("usd1-wlfi", "USD1", "USD1"),
        BinanceMarket("hedera-hashgraph", "HBAR", "Hedera"),
        BinanceMarket("bittensor", "TAO", "Bittensor"),
        BinanceMarket("shiba-inu", "SHIB", "Shiba Inu"),
        BinanceMarket("united-stables", "U", "United Stables"),
        BinanceMarket("quant-network", "QNT", "Quant"),
        BinanceMarket("ethena", "ENA", "Ethena"),
        BinanceMarket("pepe", "PEPE", "Pepe"),
        BinanceMarket("pax-gold", "PAXG", "PAX Gold"),
        BinanceMarket("wrapped-bitcoin", "WBTC", "Wrapped Bitcoin"),
    )

    val pairs: List<String> = markets.map { it.pair }

    private val byCoinId: Map<String, BinanceMarket> = markets.associateBy { it.coinId }
    private val byPair: Map<String, BinanceMarket> = markets.associateBy { it.pair }

    fun marketForCoin(coinId: String): BinanceMarket? = byCoinId[coinId]

    fun marketForPair(pair: String): BinanceMarket? = byPair[pair]

    /** Параметры свечей Binance под период графика в днях. */
    fun klineParams(days: Int): KlineParams = when (days) {
        1 -> KlineParams(interval = "5m", limit = 288) // 288 * 5 мин = 24 часа
        7 -> KlineParams(interval = "1h", limit = 168) // 168 часов = 7 дней
        30 -> KlineParams(interval = "4h", limit = 180) // 180 * 4 ч = 30 дней
        else -> KlineParams(interval = "1d", limit = days.coerceIn(2, 1000))
    }

    data class KlineParams(val interval: String, val limit: Int)
}
