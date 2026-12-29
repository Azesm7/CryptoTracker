package com.example.cryptotracker.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.cryptotracker.CryptoTrackerApp
import com.example.cryptotracker.ui.detail.CoinDetailScreen
import com.example.cryptotracker.ui.market.FavoritesScreen
import com.example.cryptotracker.ui.market.MarketScreen
import com.example.cryptotracker.ui.market.MarketViewModel
import com.example.cryptotracker.ui.settings.SettingsScreen
import com.example.cryptotracker.ui.settings.SettingsViewModel
import com.example.cryptotracker.ui.theme.AccentGold
import com.example.cryptotracker.ui.theme.AppSurface
import com.example.cryptotracker.ui.theme.TextPrimary
import com.example.cryptotracker.ui.theme.TextSecondary

/** Маршруты навигации. */
object Routes {
    const val MARKET = "market"
    const val FAVORITES = "favorites"
    const val SETTINGS = "settings"
    const val ARG_COIN_ID = "coinId"
    const val COIN_DETAIL = "coin/{$ARG_COIN_ID}"

    fun coinDetail(coinId: String): String = "coin/$coinId"
}

private enum class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    Market(Routes.MARKET, "Рынок", Icons.AutoMirrored.Rounded.ShowChart),
    Favorites(Routes.FAVORITES, "Избранное", Icons.Rounded.Star),
    Settings(Routes.SETTINGS, "Настройки", Icons.Rounded.Settings),
}

/**
 * Корень приложения: Scaffold с нижней навигацией для трёх вкладок и NavHost.
 * Автообновление котировок запускается, только пока приложение на переднем плане.
 */
@Composable
fun AppRoot(
    openCoinId: String?,
    onOpenCoinHandled: () -> Unit,
) {
    val context = LocalContext.current
    val graph = remember(context) { (context.applicationContext as CryptoTrackerApp).graph }
    // Activity-scoped ViewModel: общий для «Рынка», «Избранного» и карточки монеты.
    val marketViewModel: MarketViewModel = viewModel { MarketViewModel(graph.repository) }
    val favoriteIds by marketViewModel.favoriteIds.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LifecycleStartEffect(marketViewModel) {
        marketViewModel.startAutoRefresh()
        onStopOrDispose { marketViewModel.stopAutoRefresh() }
    }

    // Переход к монете по тапу на уведомление.
    LaunchedEffect(openCoinId) {
        if (openCoinId != null) {
            navController.navigate(Routes.coinDetail(openCoinId)) { launchSingleTop = true }
            onOpenCoinHandled()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (BottomTab.entries.any { it.route == currentRoute }) {
                AppBottomBar(
                    currentRoute = currentRoute,
                    onSelect = { tab -> navController.navigateToTab(tab.route) },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.MARKET,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable(Routes.MARKET) {
                MarketScreen(
                    viewModel = marketViewModel,
                    onCoinClick = { coin -> navController.navigate(Routes.coinDetail(coin.id)) },
                )
            }
            composable(Routes.FAVORITES) {
                FavoritesScreen(
                    viewModel = marketViewModel,
                    onCoinClick = { coin -> navController.navigate(Routes.coinDetail(coin.id)) },
                    onExploreMarket = { navController.navigateToTab(Routes.MARKET) },
                )
            }
            composable(Routes.SETTINGS) {
                val settingsViewModel: SettingsViewModel = viewModel { SettingsViewModel(graph) }
                SettingsScreen(
                    viewModel = settingsViewModel,
                    favoriteCount = favoriteIds.size,
                    onOpenMarket = { navController.navigateToTab(Routes.MARKET) },
                )
            }
            composable(
                route = Routes.COIN_DETAIL,
                arguments = listOf(navArgument(Routes.ARG_COIN_ID) { type = NavType.StringType }),
            ) { entry ->
                val coinId = entry.arguments?.getString(Routes.ARG_COIN_ID) ?: return@composable
                CoinDetailScreen(
                    coinId = coinId,
                    marketViewModel = marketViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}

@Composable
private fun AppBottomBar(
    currentRoute: String?,
    onSelect: (BottomTab) -> Unit,
) {
    NavigationBar(
        containerColor = AppSurface,
        contentColor = TextPrimary,
        tonalElevation = 0.dp,
    ) {
        BottomTab.entries.forEach { tab ->
            val selected = currentRoute == tab.route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AccentGold,
                    selectedTextColor = AccentGold,
                    indicatorColor = AccentGold.copy(alpha = 0.16f),
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
            )
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
