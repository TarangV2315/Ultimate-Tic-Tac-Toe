package com.example.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.GameUiAction
import com.example.ui.UltimateTttUiState
import com.example.ui.screens.GameBoardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SettingsScreen
import com.example.update.AppUpdateUiStatus
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data object GameRoute

@Serializable data object SettingsRoute

@Serializable data object PrivacyPolicyRoute

@Composable
fun AppNavGraph(
  uiState: UltimateTttUiState,
  onAction: (GameUiAction) -> Unit,
  appUpdateStatus: AppUpdateUiStatus = AppUpdateUiStatus.Idle,
  onCheckForUpdates: () -> Unit = {},
  onCompleteUpdate: () -> Unit = {},
  onGameScreenActiveChanged: (Boolean) -> Unit = {},
  navController: NavHostController = rememberNavController(),
) {
  val backStackEntry by navController.currentBackStackEntryAsState()
  val isOnGameRoute = backStackEntry?.destination?.hasRoute<GameRoute>() == true

  LaunchedEffect(isOnGameRoute) {
    onGameScreenActiveChanged(isOnGameRoute)
  }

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
        appUpdateStatus = appUpdateStatus,
        onCheckForUpdates = onCheckForUpdates,
        onCompleteUpdate = onCompleteUpdate,
        onOpenPrivacyPolicy = {
          navController.navigate(PrivacyPolicyRoute) { launchSingleTop = true }
        },
        onNavigateBack = { navController.popBackStack() },
      )
    }

    composable<PrivacyPolicyRoute> {
      PrivacyPolicyScreen(
        onNavigateBack = { navController.popBackStack() },
      )
    }
  }
}
