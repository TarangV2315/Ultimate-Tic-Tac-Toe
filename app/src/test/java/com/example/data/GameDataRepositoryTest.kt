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

      assertNotNull(repo.savedGameFlow.first())
      assertEquals(1, repo.matchStatsFlow.first().medium.wins)
      assertEquals(ThemePreference.DARK, repo.userPreferencesFlow.first().themePreference)
      assertEquals(false, repo.userPreferencesFlow.first().soundEnabled)

      // 3. Wipe all local data
      repo.deleteAllLocalData()

      assertNull(repo.savedGameFlow.first())
      assertEquals(MatchStats(), repo.matchStatsFlow.first())
      assertEquals(UserPreferences(), repo.userPreferencesFlow.first())
      assertTrue(repo.userPreferencesFlow.first().soundEnabled)
    } finally {
      scope.cancel()
    }
  }
}
