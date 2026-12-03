package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameDataRepository
import com.example.data.MatchStats
import com.example.data.MusicStyle
import com.example.data.SavedGameSlot
import com.example.data.ThemePreference
import com.example.data.UserPreferences
import com.example.domain.engine.AiEngine
import com.example.domain.engine.GameEngine
import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.UltimateBoardState
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GameFeedbackEvent {
  data class MovePlaced(val player: Player, val subBoardCaptured: Boolean) : GameFeedbackEvent
  data object MatchWonByHumanOrLocal : GameFeedbackEvent
  data object MatchLostToCpu : GameFeedbackEvent
  data object MatchDraw : GameFeedbackEvent
  data class GameSavedLocally(val title: String) : GameFeedbackEvent
  data object DataDeleted : GameFeedbackEvent
}

data class UltimateTttUiState(
  val activeGame: UltimateBoardState = GameEngine.newGame(GameMode.VS_CPU),
  val savedGame: UltimateBoardState? = null,
  val savedGameSlots: List<SavedGameSlot> = emptyList(),
  val stats: MatchStats = MatchStats(),
  val preferences: UserPreferences = UserPreferences(),
  val isCpuThinking: Boolean = false,
)

sealed interface GameUiAction {
  data class SelectGameMode(val mode: GameMode) : GameUiAction
  data class SelectSymbol(val symbol: Player) : GameUiAction
  data class SelectDifficulty(val difficulty: Difficulty) : GameUiAction
  data object StartNewMatch : GameUiAction
  data object ResumeSavedMatch : GameUiAction
  data object DiscardSavedMatch : GameUiAction
  data class SaveCurrentGameLocally(val customTitle: String = "") : GameUiAction
  data class LoadSavedGameSlot(val slot: SavedGameSlot) : GameUiAction
  data class DeleteSavedGameSlot(val slotId: String) : GameUiAction
  data object DeleteAllSavedGames : GameUiAction
  data class PlaceMark(val subBoardIndex: Int, val cellIndex: Int) : GameUiAction
  data object RestartCurrentMatch : GameUiAction
  data object ToggleSoundEnabled : GameUiAction
  data class SetSoundEnabled(val enabled: Boolean) : GameUiAction
  data object ToggleMusicEnabled : GameUiAction
  data class SetMusicEnabled(val enabled: Boolean) : GameUiAction
  data class SetMusicStyle(val style: MusicStyle) : GameUiAction
  data class SetHapticsEnabled(val enabled: Boolean) : GameUiAction
  data class SetThemePreference(val theme: ThemePreference) : GameUiAction
  data class SetDynamicColor(val enabled: Boolean) : GameUiAction
  data object DeleteAllLocalData : GameUiAction
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = GameDataRepository(application)
  private val aiEngine = AiEngine()

  private val _activeGame = MutableStateFlow(GameEngine.newGame(GameMode.VS_CPU))
  private val _isCpuThinking = MutableStateFlow(false)

  private val _feedbackEvents = MutableSharedFlow<GameFeedbackEvent>(extraBufferCapacity = 8)
  val feedbackEvents: SharedFlow<GameFeedbackEvent> = _feedbackEvents.asSharedFlow()

  private var cpuJob: Job? = null

  private val persistenceCombine =
    combine(
      repository.savedGameFlow,
      repository.savedGameSlotsFlow,
      repository.matchStatsFlow,
      repository.userPreferencesFlow,
    ) { savedGame, savedSlots, stats, prefs ->
      PersistenceSnapshot(
        savedGame = savedGame,
        savedGameSlots = savedSlots,
        stats = stats,
        preferences = prefs,
      )
    }

  val uiState: StateFlow<UltimateTttUiState> =
    combine(
      _activeGame,
      persistenceCombine,
      _isCpuThinking,
    ) { activeGame, persisted, cpuThinking ->
      UltimateTttUiState(
        activeGame = activeGame,
        savedGame = persisted.savedGame,
        savedGameSlots = persisted.savedGameSlots,
        stats = persisted.stats,
        preferences = persisted.preferences,
        isCpuThinking = cpuThinking,
      )
    }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UltimateTttUiState(),
      )

  fun onAction(action: GameUiAction) {
    when (action) {
      is GameUiAction.SelectGameMode -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(preferredGameMode = action.mode) }
        }
      }
      is GameUiAction.SelectSymbol -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(preferredSymbol = action.symbol) }
        }
      }
      is GameUiAction.SelectDifficulty -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(preferredDifficulty = action.difficulty) }
        }
      }
      GameUiAction.StartNewMatch -> startNewMatch()
      GameUiAction.ResumeSavedMatch -> resumeSavedMatch()
      GameUiAction.DiscardSavedMatch -> {
        viewModelScope.launch { repository.clearInProgressGame() }
      }
      is GameUiAction.SaveCurrentGameLocally -> saveCurrentGameLocally(action.customTitle)
      is GameUiAction.LoadSavedGameSlot -> loadSavedGameSlot(action.slot)
      is GameUiAction.DeleteSavedGameSlot -> {
        viewModelScope.launch { repository.deleteSavedGameSlot(action.slotId) }
      }
      GameUiAction.DeleteAllSavedGames -> {
        viewModelScope.launch { repository.deleteAllSavedGames() }
      }
      is GameUiAction.PlaceMark -> handleHumanMove(action.subBoardIndex, action.cellIndex)
      GameUiAction.RestartCurrentMatch -> restartCurrentMatch()
      GameUiAction.ToggleSoundEnabled -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(soundEnabled = !it.soundEnabled) }
        }
      }
      is GameUiAction.SetSoundEnabled -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(soundEnabled = action.enabled) }
        }
      }
      GameUiAction.ToggleMusicEnabled -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(musicEnabled = !it.musicEnabled) }
        }
      }
      is GameUiAction.SetMusicEnabled -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(musicEnabled = action.enabled) }
        }
      }
      is GameUiAction.SetMusicStyle -> {
        viewModelScope.launch {
          repository.updatePreferences {
            it.copy(musicStyle = action.style, musicEnabled = true)
          }
        }
      }
      is GameUiAction.SetHapticsEnabled -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(hapticsEnabled = action.enabled) }
        }
      }
      is GameUiAction.SetThemePreference -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(themePreference = action.theme) }
        }
      }
      is GameUiAction.SetDynamicColor -> {
        viewModelScope.launch {
          repository.updatePreferences { it.copy(useDynamicColor = action.enabled) }
        }
      }
      GameUiAction.DeleteAllLocalData -> deleteAllLocalData()
    }
  }

  private fun startNewMatch() {
    cpuJob?.cancel()
    _isCpuThinking.value = false
    val prefs = uiState.value.preferences
    val freshState =
      GameEngine.newGame(
        gameMode = prefs.preferredGameMode,
        humanPlayer = prefs.preferredSymbol,
        difficulty = prefs.preferredDifficulty,
        startingPlayer = Player.X,
      )
    _activeGame.value = freshState
    viewModelScope.launch {
      repository.saveInProgressGame(freshState)
      scheduleCpuMoveIfNeeded(freshState)
    }
  }

  private fun resumeSavedMatch() {
    val saved = uiState.value.savedGame ?: return
    cpuJob?.cancel()
    _isCpuThinking.value = false
    _activeGame.value = saved
    scheduleCpuMoveIfNeeded(saved)
  }

  private fun saveCurrentGameLocally(customTitle: String) {
    val current = _activeGame.value
    viewModelScope.launch {
      val savedSlot = repository.saveGameSlot(title = customTitle, state = current)
      _feedbackEvents.tryEmit(GameFeedbackEvent.GameSavedLocally(savedSlot.title))
    }
  }

  private fun loadSavedGameSlot(slot: SavedGameSlot) {
    cpuJob?.cancel()
    _isCpuThinking.value = false
    _activeGame.value = slot.boardState
    viewModelScope.launch {
      repository.saveInProgressGame(slot.boardState)
      scheduleCpuMoveIfNeeded(slot.boardState)
    }
  }

  private fun restartCurrentMatch() {
    cpuJob?.cancel()
    _isCpuThinking.value = false
    val current = _activeGame.value
    val freshState =
      GameEngine.newGame(
        gameMode = current.gameMode,
        humanPlayer = current.humanPlayer,
        difficulty = current.difficulty,
        startingPlayer = Player.X,
      )
    _activeGame.value = freshState
    viewModelScope.launch {
      repository.saveInProgressGame(freshState)
      scheduleCpuMoveIfNeeded(freshState)
    }
  }

  private fun handleHumanMove(subBoardIndex: Int, cellIndex: Int) {
    val current = _activeGame.value
    if (current.isGameOver || current.isCpuTurn || _isCpuThinking.value) return

    val nextState = GameEngine.applyMoveOrNull(current, subBoardIndex, cellIndex) ?: return
    commitMoveState(previous = current, next = nextState, playedSubBoard = subBoardIndex)
    scheduleCpuMoveIfNeeded(nextState)
  }

  private fun scheduleCpuMoveIfNeeded(state: UltimateBoardState) {
    if (!state.isCpuTurn || state.isGameOver) return

    cpuJob?.cancel()
    cpuJob =
      viewModelScope.launch {
        _isCpuThinking.value = true
        var chosenMove: com.example.domain.model.Move? = null
        val computeMs = measureTimeMillis {
          chosenMove = withContext(Dispatchers.Default) { aiEngine.chooseMove(state) }
        }
        val remainingDelay = (CPU_THINK_DELAY_MS - computeMs).coerceAtLeast(0L)
        if (remainingDelay > 0L) {
          delay(remainingDelay)
        }
        val move = chosenMove
        val latest = _activeGame.value
        if (move != null && latest == state && latest.isCpuTurn) {
          val nextState = GameEngine.applyMoveOrNull(latest, move.subBoardIndex, move.cellIndex)
          if (nextState != null) {
            commitMoveState(
              previous = latest,
              next = nextState,
              playedSubBoard = move.subBoardIndex,
            )
          }
        }
        _isCpuThinking.value = false
      }
  }

  private fun commitMoveState(
    previous: UltimateBoardState,
    next: UltimateBoardState,
    playedSubBoard: Int,
  ) {
    _activeGame.value = next
    val subCaptured =
      !previous.subBoards[playedSubBoard].isFinished &&
        next.subBoards[playedSubBoard].winner != null

    when {
      next.isDraw -> _feedbackEvents.tryEmit(GameFeedbackEvent.MatchDraw)
      next.winner != null -> {
        val isCpuWinner = next.gameMode == GameMode.VS_CPU && next.winner != next.humanPlayer
        if (isCpuWinner) {
          _feedbackEvents.tryEmit(GameFeedbackEvent.MatchLostToCpu)
        } else {
          _feedbackEvents.tryEmit(GameFeedbackEvent.MatchWonByHumanOrLocal)
        }
      }
      else -> {
        _feedbackEvents.tryEmit(
          GameFeedbackEvent.MovePlaced(
            player = previous.currentPlayer,
            subBoardCaptured = subCaptured,
          )
        )
      }
    }

    viewModelScope.launch {
      if (next.isGameOver) {
        repository.recordCompletedMatch(next)
      } else {
        repository.saveInProgressGame(next)
      }
    }
  }

  private fun deleteAllLocalData() {
    cpuJob?.cancel()
    _isCpuThinking.value = false
    viewModelScope.launch {
      repository.deleteAllLocalData()
      _activeGame.value = GameEngine.newGame(GameMode.VS_CPU)
      _feedbackEvents.tryEmit(GameFeedbackEvent.DataDeleted)
    }
  }

  private data class PersistenceSnapshot(
    val savedGame: UltimateBoardState?,
    val savedGameSlots: List<SavedGameSlot>,
    val stats: MatchStats,
    val preferences: UserPreferences,
  )

  companion object {
    private const val CPU_THINK_DELAY_MS = 400L
  }
}
