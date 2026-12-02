package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.SoundEffectPlayer
import com.example.domain.model.Player
import com.example.ui.GameFeedbackEvent
import com.example.ui.GameViewModel
import com.example.ui.navigation.AppNavGraph
import com.example.ui.theme.UltimateTttTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: GameViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val soundPlayer = remember { SoundEffectPlayer() }
      val haptic = LocalHapticFeedback.current

      LaunchedEffect(viewModel) {
        viewModel.feedbackEvents.collect { event ->
          val prefs = uiState.preferences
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
          }
        }
      }

      UltimateTttTheme(
        themePreference = uiState.preferences.themePreference,
        dynamicColor = uiState.preferences.useDynamicColor,
      ) {
        AppNavGraph(
          uiState = uiState,
          onAction = viewModel::onAction,
        )
      }
    }
  }
}
