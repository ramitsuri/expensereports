package com.ramitsuri.expensereports.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import com.ramitsuri.expensereports.ui.main.MainScreen
import com.ramitsuri.expensereports.ui.main.MainTab
import com.ramitsuri.expensereports.ui.settings.SettingsScreen
import com.ramitsuri.expensereports.ui.settings.SettingsViewModel
import com.ramitsuri.expensereports.ui.theme.AppTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun NavGraph(
    modifier: Modifier = Modifier,
    windowSize: WindowSizeClass,
    navController: NavHostController = rememberNavController(),
    dynamicDarkColorScheme: ColorScheme? = null,
    dynamicLightColorScheme: ColorScheme? = null,
) {
    AppTheme(
        dynamicDarkColorScheme = dynamicDarkColorScheme,
        dynamicLightColorScheme = dynamicLightColorScheme,
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            modifier =
                modifier
                    .fillMaxSize(),
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Destination.Home,
                modifier =
                    Modifier.padding(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
            ) {
                composable<Destination.Home>(
                    deepLinks =
                        listOf(
                            navDeepLink<Destination.Home>(basePath = Destination.Home.deepLinkUri),
                        ),
                ) {
                    MainScreen(
                        windowSize = windowSize,
                        initialTab = MainTab.OVERVIEW,
                        onSettingsClick = { navController.navigate(Destination.Settings) },
                    )
                }

                composable<Destination.Settings> {
                    val viewModel = koinViewModel<SettingsViewModel>()
                    val viewState by viewModel.viewState.collectAsStateWithLifecycle()
                    SettingsScreen(
                        viewState = viewState,
                        onBack = { navController.navigateUp() },
                        onUrlSet = viewModel::setBaseUrl,
                    )
                }

                composable<Destination.Report>(
                    deepLinks =
                        listOf(
                            navDeepLink<Destination.Report>(basePath = Destination.Report.deepLinkUri),
                        ),
                ) {
                    MainScreen(
                        windowSize = windowSize,
                        initialTab = MainTab.REPORTS,
                        onSettingsClick = { navController.navigate(Destination.Settings) },
                    )
                }

                composable<Destination.Transactions>(
                    deepLinks =
                        listOf(
                            navDeepLink<Destination.Transactions>(basePath = Destination.Transactions.deepLinkUri),
                        ),
                ) {
                    MainScreen(
                        windowSize = windowSize,
                        initialTab = MainTab.REGISTER,
                        initialShowSearch = true,
                        onSettingsClick = { navController.navigate(Destination.Settings) },
                    )
                }
            }
        }
    }
}
