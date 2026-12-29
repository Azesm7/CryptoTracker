package com.example.cryptotracker.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.cryptotracker.data.CoinLocalDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.cryptoDataStore: DataStore<Preferences> by preferencesDataStore(name = "crypto_tracker")

/**
 * Локальное хранилище (DataStore Preferences):
 * избранные монеты, настройки уведомлений и снимок цен для сравнения.
 */
class CryptoPreferences(
    context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : CoinLocalDataSource {
    private val dataStore = context.applicationContext.cryptoDataStore

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorite_ids")
        val ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        val ALERT_THRESHOLD = floatPreferencesKey("alert_threshold_percent")
        val REFRESH_INTERVAL = intPreferencesKey("refresh_interval_seconds")
        val ALERT_SNAPSHOT = stringPreferencesKey("alert_snapshot_json")
    }

    override val favoriteIds: Flow<Set<String>> =
        dataStore.data.map { preferences -> preferences[Keys.FAVORITES] ?: emptySet() }

    val alertsEnabled: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[Keys.ALERTS_ENABLED] ?: false }

    val alertThresholdPercent: Flow<Float> =
        dataStore.data.map { preferences -> preferences[Keys.ALERT_THRESHOLD] ?: DEFAULT_ALERT_THRESHOLD }

    override val refreshIntervalSeconds: Flow<Int> =
        dataStore.data.map { preferences -> preferences[Keys.REFRESH_INTERVAL] ?: DEFAULT_REFRESH_INTERVAL }

    /** Переключает монету в избранном и возвращает новое состояние (true — теперь в избранном). */
    override suspend fun toggleFavorite(coinId: String): Boolean {
        var isFavorite = false
        dataStore.edit { preferences ->
            val current = preferences[Keys.FAVORITES] ?: emptySet()
            isFavorite = coinId !in current
            preferences[Keys.FAVORITES] = if (isFavorite) current + coinId else current - coinId
        }
        return isFavorite
    }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.ALERTS_ENABLED] = enabled }
        // При выключении забываем снимок цен, чтобы после долгой паузы не приходили
        // уведомления о «скачке» относительно устаревших данных.
        if (!enabled) clearAlertSnapshot()
    }

    suspend fun setAlertThresholdPercent(percent: Float) {
        dataStore.edit { preferences -> preferences[Keys.ALERT_THRESHOLD] = percent }
    }

    suspend fun setRefreshIntervalSeconds(seconds: Int) {
        dataStore.edit { preferences -> preferences[Keys.REFRESH_INTERVAL] = seconds }
    }

    /** Снимок цен на момент прошлой проверки: coinId -> цена. */
    suspend fun getAlertSnapshot(): Map<String, Double> {
        val raw = dataStore.data.first()[Keys.ALERT_SNAPSHOT] ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Double>>(raw) }.getOrDefault(emptyMap())
    }

    suspend fun saveAlertSnapshot(prices: Map<String, Double>) {
        dataStore.edit { preferences ->
            preferences[Keys.ALERT_SNAPSHOT] = json.encodeToString(prices)
        }
    }

    override suspend fun removeAlertSnapshotEntry(coinId: String) {
        dataStore.edit { preferences ->
            val raw = preferences[Keys.ALERT_SNAPSHOT] ?: return@edit
            val current = runCatching { json.decodeFromString<Map<String, Double>>(raw) }.getOrNull() ?: return@edit
            if (coinId in current) {
                preferences[Keys.ALERT_SNAPSHOT] = json.encodeToString(current - coinId)
            }
        }
    }

    suspend fun clearAlertSnapshot() {
        dataStore.edit { preferences -> preferences.remove(Keys.ALERT_SNAPSHOT) }
    }

    companion object {
        const val DEFAULT_ALERT_THRESHOLD = 5f
        const val DEFAULT_REFRESH_INTERVAL = 30

        val THRESHOLD_OPTIONS = listOf(1f, 2f, 3f, 5f, 10f)
        val REFRESH_INTERVAL_OPTIONS = listOf(15, 30, 60)
        const val MIN_REFRESH_INTERVAL = 10
    }
}
