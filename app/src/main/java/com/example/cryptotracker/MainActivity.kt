package com.example.cryptotracker

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cryptotracker.ui.navigation.AppRoot
import com.example.cryptotracker.ui.theme.CryptoTrackerTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /**
     * id монеты из уведомления: при переходе по пушу открываем карточку этой монеты.
     * Живёт только в памяти Activity — после обработки сбрасывается в null.
     */
    private val pendingCoinId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Приложение всегда тёмное, поэтому иконки статус-бара и навигации — светлые.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (savedInstanceState == null) {
            pendingCoinId.value = intent?.getStringExtra(EXTRA_COIN_ID)
        }

        setContent {
            CryptoTrackerTheme {
                val openCoinId by pendingCoinId.collectAsStateWithLifecycle()
                AppRoot(
                    openCoinId = openCoinId,
                    onOpenCoinHandled = { pendingCoinId.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_COIN_ID)?.let { pendingCoinId.value = it }
    }

    companion object {
        const val EXTRA_COIN_ID = "extra_coin_id"
    }
}
