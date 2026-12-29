package com.example.cryptotracker.util

import com.example.cryptotracker.data.DataSourcesUnavailableException
import com.example.cryptotracker.data.RateLimitCooldownException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Превращает исключения сети/API в понятные пользователю сообщения. */
fun Throwable.toUserMessage(): String = when (this) {
    is RateLimitCooldownException ->
        "Превышен лимит запросов к CoinGecko. Повторите примерно через $retryAfterSeconds с."

    is DataSourcesUnavailableException ->
        if (primaryMessage == fallbackMessage) {
            primaryMessage
        } else {
            "$primaryMessage Резервный источник (Binance): ${fallbackMessage.replaceFirstChar { it.lowercase() }}"
        }

    is UnknownHostException -> "Нет подключения к интернету. Проверьте сеть и попробуйте снова."
    is SocketTimeoutException -> "CoinGecko не отвечает. Попробуйте ещё раз чуть позже."
    is HttpException -> when (val code = code()) {
        429 -> "Превышен лимит запросов к CoinGecko. Подождите минуту или добавьте API-ключ."
        in 500..599 -> "Сервер CoinGecko временно недоступен (код $code)."
        else -> "CoinGecko вернул ошибку (код $code)."
    }
    is IOException -> "Проблема с сетью. Проверьте подключение и повторите попытку."
    else -> message?.takeIf { it.isNotBlank() } ?: "Неизвестная ошибка"
}
