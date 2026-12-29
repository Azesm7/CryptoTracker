package com.example.cryptotracker.data.alert

/**
 * Чистая логика обнаружения резких скачков цены.
 * Используется и в WorkManager-задаче, и в юнит-тестах.
 */
object AlertEvaluator {

    data class Signal(
        val coinId: String,
        val previousPrice: Double,
        val currentPrice: Double,
        val changePercent: Double,
    )

    /**
     * Сравнивает текущие цены с прошлым снимком и возвращает сигналы,
     * у которых изменение по модулю не меньше [thresholdPercent].
     * Монеты без прошлого снимка игнорируются — для них просто запомнится новая цена.
     */
    fun evaluate(
        previous: Map<String, Double>,
        current: Map<String, Double>,
        thresholdPercent: Double,
    ): List<Signal> {
        if (!thresholdPercent.isFinite() || thresholdPercent <= 0.0) return emptyList()

        return current.mapNotNull { (coinId, currentPrice) ->
            val previousPrice = previous[coinId] ?: return@mapNotNull null
            if (!previousPrice.isFinite() || !currentPrice.isFinite() || previousPrice <= 0.0) {
                return@mapNotNull null
            }
            val changePercent = (currentPrice - previousPrice) / previousPrice * 100.0
            val isStrongMove = kotlin.math.abs(changePercent) + EPSILON >= thresholdPercent
            if (isStrongMove) {
                Signal(
                    coinId = coinId,
                    previousPrice = previousPrice,
                    currentPrice = currentPrice,
                    changePercent = changePercent,
                )
            } else {
                null
            }
        }.sortedByDescending { kotlin.math.abs(it.changePercent) }
    }

    /** Небольшой допуск, чтобы ровно пороговое изменение не терялось из-за floating point. */
    private const val EPSILON = 1e-9
}
