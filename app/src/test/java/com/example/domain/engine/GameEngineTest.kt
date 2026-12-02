package com.example.domain.engine

import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.SubBoardState
import com.example.domain.model.SubBoardStatus
import com.example.domain.model.UltimateBoardState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

  @Test
  fun `newGame restricts very first move to center sub-board index 4 regardless of starting player`() {
    val stateXFirst = GameEngine.newGame(GameMode.VS_CPU, humanPlayer = Player.X, startingPlayer = Player.X)
    assertEquals(4, stateXFirst.activeSubBoardIndex)
    assertEquals(setOf(4), MoveValidator.getPlayableSubBoards(stateXFirst))
    assertFalse(MoveValidator.isValidMove(stateXFirst, subBoardIndex = 0, cellIndex = 4))
    assertTrue(MoveValidator.isValidMove(stateXFirst, subBoardIndex = 4, cellIndex = 0))

    val stateOFirst = GameEngine.newGame(GameMode.LOCAL_TWO_PLAYER, humanPlayer = Player.O, startingPlayer = Player.O)
    assertEquals(4, stateOFirst.activeSubBoardIndex)
    assertEquals(setOf(4), MoveValidator.getPlayableSubBoards(stateOFirst))
    assertFalse(MoveValidator.isValidMove(stateOFirst, subBoardIndex = 8, cellIndex = 4))
    assertTrue(MoveValidator.isValidMove(stateOFirst, subBoardIndex = 4, cellIndex = 8))
  }

  @Test
  fun `forced grid switching directs next turn to sub-board matching played cell index`() {
    val initial = GameEngine.newGame(GameMode.LOCAL_TWO_PLAYER)
    // X plays in center sub-board (4), top-right cell (2)
    val afterMove1 = GameEngine.applyMove(initial, subBoardIndex = 4, cellIndex = 2)
    assertEquals(Player.O, afterMove1.currentPlayer)
    assertEquals(2, afterMove1.activeSubBoardIndex)
    assertFalse(afterMove1.isFreeMove)
    assertFalse(MoveValidator.isValidMove(afterMove1, subBoardIndex = 4, cellIndex = 0))
    assertTrue(MoveValidator.isValidMove(afterMove1, subBoardIndex = 2, cellIndex = 7))

    // O plays in sub-board 2, bottom-center cell (7) -> forces X into sub-board 7
    val afterMove2 = GameEngine.applyMove(afterMove1, subBoardIndex = 2, cellIndex = 7)
    assertEquals(Player.X, afterMove2.currentPlayer)
    assertEquals(7, afterMove2.activeSubBoardIndex)
  }

  @Test
  fun `free move granted when target sub-board is already won`() {
    val subBoards = MutableList(9) { SubBoardState() }
    // Sub-board 0 is already won by X
    subBoards[0] =
      SubBoardState(
        cells = listOf(Player.X, Player.X, Player.X, Player.O, Player.O, null, null, null, null),
        status = SubBoardStatus.WON_X,
        winningLine = listOf(0, 1, 2),
      )

    val state =
      UltimateBoardState(
        subBoards = subBoards,
        currentPlayer = Player.O,
        activeSubBoardIndex = 4,
        moveCount = 5,
      )

    // O plays in sub-board 4, cell 0 -> targets won sub-board 0 -> X gets Free Move
    val next = GameEngine.applyMove(state, subBoardIndex = 4, cellIndex = 0)
    assertNull(next.activeSubBoardIndex)
    assertTrue(next.isFreeMove)

    val playableBoards = MoveValidator.getPlayableSubBoards(next)
    assertFalse(playableBoards.contains(0))
    assertEquals((1..8).toSet(), playableBoards)
    assertFalse(MoveValidator.isValidMove(next, subBoardIndex = 0, cellIndex = 5))
    assertTrue(MoveValidator.isValidMove(next, subBoardIndex = 8, cellIndex = 8))
  }

  @Test
  fun `free move granted when target sub-board ended in a draw`() {
    val drawnCells =
      listOf(
        Player.X, Player.O, Player.X,
        Player.X, Player.O, Player.O,
        Player.O, Player.X, Player.X,
      )
    val subBoards = MutableList(9) { SubBoardState() }
    subBoards[3] = WinEvaluator.evaluateCells(drawnCells)
    assertEquals(SubBoardStatus.DRAW, subBoards[3].status)

    val state =
      UltimateBoardState(
        subBoards = subBoards,
        currentPlayer = Player.X,
        activeSubBoardIndex = 4,
        moveCount = 9,
      )

    // X plays in sub-board 4, cell 3 -> targets drawn sub-board 3 -> Free Move for O
    val next = GameEngine.applyMove(state, subBoardIndex = 4, cellIndex = 3)
    assertTrue(next.isFreeMove)
    assertFalse(MoveValidator.getPlayableSubBoards(next).contains(3))
    assertEquals(setOf(0, 1, 2, 4, 5, 6, 7, 8), MoveValidator.getPlayableSubBoards(next))
  }

  @Test
  fun `self-targeting move that completes a sub-board grants Free Move to opponent`() {
    val subBoards = MutableList(9) { SubBoardState() }
    // Sub-board 2 has X at 0 and 1; playing at cell 2 wins sub-board 2 and targets sub-board 2
    subBoards[2] =
      SubBoardState(
        cells = listOf(Player.X, Player.X, null, Player.O, null, null, null, null, null),
        status = SubBoardStatus.IN_PROGRESS,
      )
    val state =
      UltimateBoardState(
        subBoards = subBoards,
        currentPlayer = Player.X,
        activeSubBoardIndex = 2,
        moveCount = 4,
      )

    val next = GameEngine.applyMove(state, subBoardIndex = 2, cellIndex = 2)
    assertEquals(SubBoardStatus.WON_X, next.subBoards[2].status)
    assertNull(next.activeSubBoardIndex)
    assertTrue(next.isFreeMove)
    assertFalse(MoveValidator.getPlayableSubBoards(next).contains(2))
  }

  @Test
  fun `master board win ends match immediately and locks all boards`() {
    val subBoards = MutableList(9) { SubBoardState() }
    subBoards[0] = SubBoardState(status = SubBoardStatus.WON_X, winningLine = listOf(0, 1, 2))
    subBoards[4] = SubBoardState(status = SubBoardStatus.WON_X, winningLine = listOf(3, 4, 5))
    // Sub-board 8 needs one more X at cell 6 to complete diagonal (0, 4, 8)
    subBoards[8] =
      SubBoardState(
        cells = listOf(Player.X, Player.O, null, Player.X, Player.O, null, null, null, null),
        status = SubBoardStatus.IN_PROGRESS,
      )

    val state =
      UltimateBoardState(
        subBoards = subBoards,
        currentPlayer = Player.X,
        activeSubBoardIndex = 8,
        moveCount = 20,
      )

    val finalState = GameEngine.applyMove(state, subBoardIndex = 8, cellIndex = 6)
    assertTrue(finalState.isGameOver)
    assertEquals(Player.X, finalState.winner)
    assertFalse(finalState.isDraw)
    assertEquals(listOf(0, 4, 8), finalState.masterWinningLine)
    assertNull(finalState.activeSubBoardIndex)
    assertTrue(MoveValidator.getValidMoves(finalState).isEmpty())
  }

  @Test
  fun `master draw occurs when all 9 sub-boards finish without master 3-in-a-row`() {
    val subBoards =
      mutableListOf(
        SubBoardState(status = SubBoardStatus.WON_X),
        SubBoardState(status = SubBoardStatus.WON_O),
        SubBoardState(status = SubBoardStatus.WON_X),
        SubBoardState(status = SubBoardStatus.WON_X),
        SubBoardState(status = SubBoardStatus.WON_O),
        SubBoardState(status = SubBoardStatus.WON_O),
        SubBoardState(status = SubBoardStatus.WON_O),
        SubBoardState(status = SubBoardStatus.WON_X),
        // Sub-board 8 has 1 empty cell; filling it creates a sub-board DRAW
        SubBoardState(
          cells = listOf(Player.X, Player.O, Player.X, Player.X, Player.O, Player.O, Player.O, Player.X, null),
          status = SubBoardStatus.IN_PROGRESS,
        ),
      )

    val state =
      UltimateBoardState(
        subBoards = subBoards,
        currentPlayer = Player.X,
        activeSubBoardIndex = 8,
        moveCount = 50,
      )

    val finalState = GameEngine.applyMove(state, subBoardIndex = 8, cellIndex = 8)
    assertEquals(SubBoardStatus.DRAW, finalState.subBoards[8].status)
    assertTrue(finalState.isGameOver)
    assertNull(finalState.winner)
    assertTrue(finalState.isDraw)
    assertNotNull(finalState.lastMove)
  }
}
