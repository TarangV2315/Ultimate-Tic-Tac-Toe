package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.UltimateBoardState
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.gamePreferencesDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "ultimate_tic_tac_toe_prefs")

class GameDataRepository(private val dataStore: DataStore<Preferences>) {

  constructor(context: Context) : this(context.applicationContext.gamePreferencesDataStore)

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val preferencesFlow: Flow<Preferences> =
    dataStore.data.catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }

  val savedGameFlow: Flow<UltimateBoardState?> =
    preferencesFlow.map { prefs ->
      val raw = prefs[KEY_SAVED_GAME] ?: return@map null
      runCatching { json.decodeFromString<UltimateBoardState>(raw) }.getOrNull()
    }

  val savedGameSlotsFlow: Flow<List<SavedGameSlot>> =
    preferencesFlow.map { prefs ->
      val raw = prefs[KEY_SAVED_GAMES_LIST] ?: return@map emptyList()
      runCatching { json.decodeFromString<List<SavedGameSlot>>(raw) }
        .getOrDefault(emptyList())
        .sortedByDescending { it.savedAtMillis }
    }

  val matchStatsFlow: Flow<MatchStats> =
    preferencesFlow.map { prefs ->
      val raw = prefs[KEY_MATCH_STATS] ?: return@map MatchStats()
      runCatching { json.decodeFromString<MatchStats>(raw) }.getOrDefault(MatchStats())
    }

  val userPreferencesFlow: Flow<UserPreferences> =
    preferencesFlow.map { prefs ->
      val raw = prefs[KEY_USER_PREFERENCES] ?: return@map UserPreferences()
      runCatching { json.decodeFromString<UserPreferences>(raw) }.getOrDefault(UserPreferences())
    }

  suspend fun saveInProgressGame(state: UltimateBoardState) {
    dataStore.edit { prefs ->
      if (state.isGameOver) {
        prefs.remove(KEY_SAVED_GAME)
      } else {
        prefs[KEY_SAVED_GAME] = json.encodeToString(state)
      }
    }
  }

  suspend fun clearInProgressGame() {
    dataStore.edit { prefs -> prefs.remove(KEY_SAVED_GAME) }
  }

  suspend fun saveGameSlot(
    title: String,
    state: UltimateBoardState,
    existingSlotId: String? = null,
    savedAtMillis: Long = System.currentTimeMillis(),
  ): SavedGameSlot {
    val cleanTitle = title.trim().ifEmpty { defaultSlotTitle(state) }.take(MAX_SLOT_TITLE_LENGTH)
    val slotId = existingSlotId ?: UUID.randomUUID().toString()
    val newSlot =
      SavedGameSlot(
        id = slotId,
        title = cleanTitle,
        boardState = state,
        savedAtMillis = savedAtMillis,
      )

    dataStore.edit { prefs ->
      val current =
        prefs[KEY_SAVED_GAMES_LIST]?.let {
          runCatching { json.decodeFromString<List<SavedGameSlot>>(it) }.getOrNull()
        } ?: emptyList()

      val updated =
        (listOf(newSlot) + current.filterNot { it.id == slotId })
          .sortedByDescending { it.savedAtMillis }
          .take(MAX_SAVED_SLOTS)

      prefs[KEY_SAVED_GAMES_LIST] = json.encodeToString(updated)
    }
    return newSlot
  }

  suspend fun deleteSavedGameSlot(slotId: String) {
    dataStore.edit { prefs ->
      val current =
        prefs[KEY_SAVED_GAMES_LIST]?.let {
          runCatching { json.decodeFromString<List<SavedGameSlot>>(it) }.getOrNull()
        } ?: return@edit
      val remaining = current.filterNot { it.id == slotId }
      if (remaining.isEmpty()) {
        prefs.remove(KEY_SAVED_GAMES_LIST)
      } else {
        prefs[KEY_SAVED_GAMES_LIST] = json.encodeToString(remaining)
      }
    }
  }

  suspend fun deleteAllSavedGames() {
    dataStore.edit { prefs ->
      prefs.remove(KEY_SAVED_GAME)
      prefs.remove(KEY_SAVED_GAMES_LIST)
    }
  }

  suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
    dataStore.edit { prefs ->
      val current =
        prefs[KEY_USER_PREFERENCES]?.let {
          runCatching { json.decodeFromString<UserPreferences>(it) }.getOrNull()
        } ?: UserPreferences()
      val updated = transform(current)
      prefs[KEY_USER_PREFERENCES] = json.encodeToString(updated)
    }
  }

  suspend fun recordCompletedMatch(finalState: UltimateBoardState) {
    if (!finalState.isGameOver) return

    dataStore.edit { prefs ->
      prefs.remove(KEY_SAVED_GAME)

      val currentStats =
        prefs[KEY_MATCH_STATS]?.let {
          runCatching { json.decodeFromString<MatchStats>(it) }.getOrNull()
        } ?: MatchStats()

      val updatedStats =
        when (finalState.gameMode) {
          GameMode.VS_CPU -> {
            val outcome =
              when {
                finalState.isDraw -> CpuMatchOutcome.DRAW
                finalState.winner == finalState.humanPlayer -> CpuMatchOutcome.WIN
                else -> CpuMatchOutcome.LOSS
              }
            val updatedTier = updateDifficultyStats(currentStats.statsFor(finalState.difficulty), outcome)
            when (finalState.difficulty) {
              Difficulty.EASY -> currentStats.copy(easy = updatedTier)
              Difficulty.MEDIUM -> currentStats.copy(medium = updatedTier)
              Difficulty.HARD -> currentStats.copy(hard = updatedTier)
            }
          }
          GameMode.LOCAL_TWO_PLAYER -> {
            currentStats.copy(
              localTwoPlayerGames = currentStats.localTwoPlayerGames + 1,
              localXWins = currentStats.localXWins + if (finalState.winner == Player.X) 1 else 0,
              localOWins = currentStats.localOWins + if (finalState.winner == Player.O) 1 else 0,
              localDraws = currentStats.localDraws + if (finalState.isDraw) 1 else 0,
            )
          }
        }

      prefs[KEY_MATCH_STATS] = json.encodeToString(updatedStats)
    }
  }

  /**
   * Permanently wipes all locally stored active games, saved game slots, match statistics,
   * and user preferences, returning the app cleanly to its initial state.
   */
  suspend fun deleteAllLocalData() {
    dataStore.edit { prefs -> prefs.clear() }
  }

  private fun defaultSlotTitle(state: UltimateBoardState): String {
    val modeLabel =
      if (state.gameMode == GameMode.VS_CPU) {
        "vs CPU (${state.difficulty.name.lowercase().replaceFirstChar { it.uppercase() }})"
      } else {
        "2P Local"
      }
    return "$modeLabel • Move ${state.moveCount}"
  }

  private fun updateDifficultyStats(
    current: DifficultyStats,
    outcome: CpuMatchOutcome,
  ): DifficultyStats {
    return when (outcome) {
      CpuMatchOutcome.WIN -> {
        val nextStreak = current.currentStreak + 1
        current.copy(
          wins = current.wins + 1,
          currentStreak = nextStreak,
          bestStreak = maxOf(current.bestStreak, nextStreak),
        )
      }
      CpuMatchOutcome.LOSS -> current.copy(losses = current.losses + 1, currentStreak = 0)
      CpuMatchOutcome.DRAW -> current.copy(draws = current.draws + 1, currentStreak = 0)
    }
  }

  private enum class CpuMatchOutcome {
    WIN,
    LOSS,
    DRAW,
  }

  companion object {
    private const val MAX_SAVED_SLOTS = 20
    private const val MAX_SLOT_TITLE_LENGTH = 48
    private val KEY_SAVED_GAME = stringPreferencesKey("saved_game_json")
    private val KEY_SAVED_GAMES_LIST = stringPreferencesKey("saved_games_list_json")
    private val KEY_MATCH_STATS = stringPreferencesKey("match_stats_json")
    private val KEY_USER_PREFERENCES = stringPreferencesKey("user_preferences_json")
  }
}
