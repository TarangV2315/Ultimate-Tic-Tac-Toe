package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.BackgroundMusicPlayer
import com.example.audio.SoundEffectPlayer
import com.example.domain.model.Player
import com.example.ui.GameFeedbackEvent
import com.example.ui.GameViewModel
import com.example.ui.navigation.AppNavGraph
import com.example.ui.theme.UltimateTttTheme
import com.example.update.AppUpdateCoordinator
import com.example.update.AppUpdateUiStatus
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      val viewModel: GameViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val soundPlayer = remember { SoundEffectPlayer() }
      val musicPlayer = remember { BackgroundMusicPlayer() }
      val updateCoordinator = remember { AppUpdateCoordinator(context) }
      val updateStatus by updateCoordinator.status.collectAsStateWithLifecycle()
      val updateSnackbarHost = remember { SnackbarHostState() }
      val haptic = LocalHapticFeedback.current
      val lifecycleOwner = LocalLifecycleOwner.current

      var isGameScreenActive by remember { mutableStateOf(false) }
      var isAppResumed by remember { mutableStateOf(true) }
      val currentPreferences by rememberUpdatedState(uiState.preferences)

      val updateResultLauncher =
        rememberLauncherForActivityResult(
          contract = ActivityResultContracts.StartIntentSenderForResult()
        ) { _ ->
          updateCoordinator.clearTransientStatus()
        }

      DisposableEffect(updateCoordinator, updateResultLauncher) {
        updateCoordinator.attach(updateResultLauncher)
        updateCoordinator.checkForUpdates(userInitiated = false)
        onDispose { updateCoordinator.detach() }
      }

      DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> {
              isAppResumed = true
              updateCoordinator.resumeStalledUpdateIfNeeded()
            }
            Lifecycle.Event.ON_PAUSE -> isAppResumed = false
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          musicPlayer.release()
        }
      }

      val updateReadyMsg = stringResource(R.string.app_updates_ready)
      val updateRestartLabel = stringResource(R.string.app_updates_restart)
      LaunchedEffect(updateStatus) {
        if (updateStatus == AppUpdateUiStatus.DownloadedReadyToInstall) {
          val result =
            updateSnackbarHost.showSnackbar(
              message = updateReadyMsg,
              actionLabel = updateRestartLabel,
              duration = SnackbarDuration.Indefinite,
            )
          if (result == SnackbarResult.ActionPerformed) {
            updateCoordinator.completeFlexibleUpdate()
          }
        }
      }

      LaunchedEffect(
        isGameScreenActive,
        isAppResumed,
        uiState.preferences.musicEnabled,
        uiState.preferences.musicStyle,
      ) {
        if (isGameScreenActive && isAppResumed && uiState.preferences.musicEnabled) {
          musicPlayer.startOrUpdate(uiState.preferences.musicStyle)
        } else {
          musicPlayer.stop()
        }
      }

      LaunchedEffect(viewModel) {
        viewModel.feedbackEvents.collect { event ->
          val prefs = currentPreferences
          when (event) {
            is GameFeedbackEvent.MovePlaced -> {
              if (prefs.hapticsEnabled) {
                haptic.performHapticFeedback(
                  if (event.subBoardCaptured) HapticFeedbackType.LongPress
                  else HapticFeedbackType.TextHandleMove
                )
              }
              if (prefs.soundEnabled) {
                if (event.subBoardCaptured) {
                  soundPlayer.playSubBoardCaptured()
                } else {
                  soundPlayer.playMoveTap(isX = event.player == Player.X)
                }
              }
            }
            GameFeedbackEvent.MatchWonByHumanOrLocal -> {
              if (prefs.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              }
              if (prefs.soundEnabled) {
                soundPlayer.playVictory()
              }
            }
            GameFeedbackEvent.MatchLostToCpu,
            GameFeedbackEvent.MatchDraw -> {
              if (prefs.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              }
              if (prefs.soundEnabled) {
                soundPlayer.playDraw()
              }
            }
            GameFeedbackEvent.DataDeleted -> Unit
            is GameFeedbackEvent.GameSavedLocally -> {
              if (prefs.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              launch {
                updateSnackbarHost.showSnackbar(
                  message = context.getString(R.string.game_saved_snackbar, event.title),
                  duration = SnackbarDuration.Short,
                )
              }
            }
          }
        }
      }

      UltimateTttTheme(
        themePreference = uiState.preferences.themePreference,
        dynamicColor = uiState.preferences.useDynamicColor,
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          AppNavGraph(
            uiState = uiState,
            onAction = viewModel::onAction,
            appUpdateStatus = updateStatus,
            onCheckForUpdates = { updateCoordinator.checkForUpdates(userInitiated = true) },
            onCompleteUpdate = { updateCoordinator.completeFlexibleUpdate() },
            onGameScreenActiveChanged = { active -> isGameScreenActive = active },
          )

          SnackbarHost(
            hostState = updateSnackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
          )
        }
      }
    }
  }
}
