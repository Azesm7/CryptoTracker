package com.example.cryptotracker.data

import kotlinx.coroutines.flow.Flow

/**
 * Локальные данные, которые нужны [CoinRepository]: избранное, интервал обновления
 * и удаление монеты из снимка цен для алертов.
 * В приложении реализуется через DataStore ([com.example.cryptotracker.data.prefs.CryptoPreferences]),
 * в юнит-тестах — простой фейк в памяти.
 */
interface CoinLocalDataSource {
    val favoriteIds: Flow<Set<String>>
    val refreshIntervalSeconds: Flow<Int>

    /** Переключает монету в избранном и возвращает новое состояние (true — теперь в избранном). */
    suspend fun toggleFavorite(coinId: String): Boolean

    suspend fun removeAlertSnapshotEntry(coinId: String)
}
