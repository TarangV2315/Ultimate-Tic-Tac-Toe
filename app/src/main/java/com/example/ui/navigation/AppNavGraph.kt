package com.example.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.GameUiAction
import com.example.ui.UltimateTttUiState
import com.example.ui.screens.GameBoardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data object GameRoute

@Serializable data object SettingsRoute

@Composable
fun AppNavGraph(
  uiState: UltimateTttUiState,
  onAction: (GameUiAction) -> Unit,
  navController: NavHostController = rememberNavController(),
) {
  NavHost(
    navController = navController,
    startDestination = HomeRoute,
    enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
    exitTransition = { fadeOut() },
    popEnterTransition = { fadeIn() },
    popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } },
  ) {
    composable<HomeRoute> {
      HomeScreen(
        uiState = uiState,
        onAction = onAction,
        onNavigateToGame = {
          navController.navigate(GameRoute) { launchSingleTop = true }
        },
        onNavigateToSettings = {
          navController.navigate(SettingsRoute) { launchSingleTop = true }
        },
      )
    }

    composable<GameRoute> {
      GameBoardScreen(
        uiState = uiState,
        onAction = onAction,
        onNavigateBack = { navController.popBackStack() },
      )
    }

    composable<SettingsRoute> {
      SettingsScreen(
        uiState = uiState,
        onAction = onAction,
        onNavigateBack = { navController.popBackStack() },
      )
    }
  }
}
