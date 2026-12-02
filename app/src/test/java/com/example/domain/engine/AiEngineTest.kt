package com.example.domain.engine

import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.SubBoardState
import com.example.domain.model.SubBoardStatus
import com.example.domain.model.UltimateBoardState
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEngineTest {

  @Test
  fun `all difficulty tiers respect center-start rule on first move`() {
    for (difficulty in Difficulty.entries) {
      val engine = AiEngine(Random(42))
      val state =
        GameEngine.newGame(
          gameMode = GameMode.VS_CPU,
          humanPlayer = Player.O,
          difficulty = difficulty,
        )
      val move = engine.chooseMove(state)
      assertNotNull(move)
      assertEquals(4, move!!.subBoardIndex)
      assertTrue(MoveValidator.isValidMove(state, move.subBoardIndex, move.cellIndex))
    }
  }

  @Test
  fun `medium and hard AI always take immediate master winning move`() {
    for (difficulty in listOf(Difficulty.MEDIUM, Difficulty.HARD)) {
      val subBoards = MutableList(9) { SubBoardState() }
      subBoards[0] = SubBoardState(status = SubBoardStatus.WON_O)
      subBoards[1] = SubBoardState(status = SubBoardStatus.WON_O)
      subBoards[2] =
        SubBoardState(
          cells = listOf(Player.O, Player.O, null, Player.X, Player.X, null, null, null, null),
          status = SubBoardStatus.IN_PROGRESS,
        )

      val state =
        UltimateBoardState(
          subBoards = subBoards,
          currentPlayer = Player.O,
          humanPlayer = Player.X,
          gameMode = GameMode.VS_CPU,
          difficulty = difficulty,
          activeSubBoardIndex = 2,
          moveCount = 14,
        )

      val move = AiEngine(Random(7)).chooseMove(state)
      assertNotNull(move)
      assertEquals(2, move!!.subBoardIndex)
      assertEquals(2, move.cellIndex)
    }
  }

  @Test
  fun `hard AI completes search during Free Move without invalid moves`() {
    val subBoards = MutableList(9) { SubBoardState() }
    subBoards[4] = SubBoardState(status = SubBoardStatus.WON_X)
    val state =
      UltimateBoardState(
        subBoards = subBoards,
        currentPlayer = Player.O,
        humanPlayer = Player.X,
        gameMode = GameMode.VS_CPU,
        difficulty = Difficulty.HARD,
        activeSubBoardIndex = null,
        moveCount = 6,
      )

    val move = AiEngine(Random(1)).chooseMove(state)
    assertNotNull(move)
    assertTrue(MoveValidator.isValidMove(state, move!!.subBoardIndex, move.cellIndex))
  }
}
