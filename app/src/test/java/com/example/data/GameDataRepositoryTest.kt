package com.example.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.domain.engine.GameEngine
import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.SubBoardState
import com.example.domain.model.SubBoardStatus
import com.example.domain.model.UltimateBoardState
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameDataRepositoryTest {

  @get:Rule val tmpFolder = TemporaryFolder()

  private fun createRepo(scope: CoroutineScope): GameDataRepository {
    val file = File(tmpFolder.newFolder(), "test_prefs.preferences_pb")
    val dataStore =
      PreferenceDataStoreFactory.create(
        scope = scope,
        produceFile = { file },
      )
    return GameDataRepository(dataStore)
  }

  @Test
  fun `auto-save persists in-progress game and deleteAllLocalData wipes everything`() = runTest {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val repo = createRepo(scope)

      // 1. Save preferences and an in-progress match
      repo.updatePreferences {
        it.copy(
          preferredSymbol = Player.O,
          preferredDifficulty = Difficulty.HARD,
          soundEnabled = false,
          themePreference = ThemePreference.DARK,
        )
      }

      val started = GameEngine.newGame(GameMode.VS_CPU, Player.O, Difficulty.HARD)
      val moved = GameEngine.applyMove(started, subBoardIndex = 4, cellIndex = 2)
      repo.saveInProgressGame(moved)

      // 2. Record a completed win
      val wonBoards = MutableList(9) { SubBoardState() }
      wonBoards[0] = SubBoardState(status = SubBoardStatus.WON_X)
      wonBoards[1] = SubBoardState(status = SubBoardStatus.WON_X)
      wonBoards[2] = SubBoardState(status = SubBoardStatus.WON_X)
      val completedWin =
        UltimateBoardState(
          subBoards = wonBoards,
          humanPlayer = Player.X,
          gameMode = GameMode.VS_CPU,
          difficulty = Difficulty.MEDIUM,
          winner = Player.X,
          masterWinningLine = listOf(0, 1, 2),
          activeSubBoardIndex = null,
        )
      repo.recordCompletedMatch(completedWin)

      // Re-save another in-progress game so savedGame, stats, and prefs are all populated
      repo.saveInProgressGame(moved)

      // Save a named local slot as well
      val slot = repo.saveGameSlot(title = "Midgame Snapshot", state = moved, savedAtMillis = 1_000L)
      assertEquals("Midgame Snapshot", slot.title)

      assertNotNull(repo.savedGameFlow.first())
      assertEquals(1, repo.savedGameSlotsFlow.first().size)
      assertEquals(1, repo.matchStatsFlow.first().medium.wins)
      assertEquals(ThemePreference.DARK, repo.userPreferencesFlow.first().themePreference)
      assertEquals(false, repo.userPreferencesFlow.first().soundEnabled)

      // 3. Wipe all local data
      repo.deleteAllLocalData()

      assertNull(repo.savedGameFlow.first())
      assertTrue(repo.savedGameSlotsFlow.first().isEmpty())
      assertEquals(MatchStats(), repo.matchStatsFlow.first())
      assertEquals(UserPreferences(), repo.userPreferencesFlow.first())
      assertTrue(repo.userPreferencesFlow.first().soundEnabled)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `multi-slot local saves preserve newest-first ordering and support individual or full deletion`() =
    runTest {
      val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
      try {
        val repo = createRepo(scope)

        val g1 = GameEngine.applyMove(GameEngine.newGame(GameMode.VS_CPU, Player.X, Difficulty.EASY), 4, 0)
        val g2 = GameEngine.applyMove(g1, 0, 4)

        val slot1 = repo.saveGameSlot(title = "", state = g1, savedAtMillis = 10_000L)
        val slot2 = repo.saveGameSlot(title = "Opening Gambit", state = g2, savedAtMillis = 20_000L)

        val slots = repo.savedGameSlotsFlow.first()
        assertEquals(2, slots.size)
        assertEquals(slot2.id, slots[0].id)
        assertEquals("Opening Gambit", slots[0].title)
        assertEquals(slot1.id, slots[1].id)
        assertTrue(slots[1].title.contains("Move 1"))

        // Delete one slot; other remains
        repo.deleteSavedGameSlot(slot2.id)
        val afterSingleDelete = repo.savedGameSlotsFlow.first()
        assertEquals(1, afterSingleDelete.size)
        assertEquals(slot1.id, afterSingleDelete.first().id)

        // Delete all saved games (keeps preferences intact)
        repo.updatePreferences { it.copy(soundEnabled = false) }
        repo.saveInProgressGame(g2)
        repo.deleteAllSavedGames()
        assertNull(repo.savedGameFlow.first())
        assertTrue(repo.savedGameSlotsFlow.first().isEmpty())
        assertEquals(false, repo.userPreferencesFlow.first().soundEnabled)
      } finally {
        scope.cancel()
      }
    }
}
