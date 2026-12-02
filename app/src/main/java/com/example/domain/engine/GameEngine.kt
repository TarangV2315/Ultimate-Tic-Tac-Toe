package com.example.domain.engine

import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Move
import com.example.domain.model.Player
import com.example.domain.model.SubBoardState
import com.example.domain.model.UltimateBoardState

object GameEngine {
  fun newGame(
    gameMode: GameMode,
    humanPlayer: Player = Player.X,
    difficulty: Difficulty = Difficulty.MEDIUM,
    startingPlayer: Player = Player.X,
  ): UltimateBoardState {
    return UltimateBoardState(
      subBoards = List(9) { SubBoardState() },
      currentPlayer = startingPlayer,
      humanPlayer = humanPlayer,
      gameMode = gameMode,
      difficulty = difficulty,
      // Center-start rule: first move is strictly restricted to center sub-board (index 4)
      activeSubBoardIndex = UltimateBoardState.CENTER_SUB_BOARD_INDEX,
      moveCount = 0,
      lastMove = null,
      winner = null,
      isDraw = false,
      masterWinningLine = null,
    )
  }

  fun applyMoveOrNull(
    state: UltimateBoardState,
    subBoardIndex: Int,
    cellIndex: Int,
  ): UltimateBoardState? {
    if (!MoveValidator.isValidMove(state, subBoardIndex, cellIndex)) return null

    val player = state.currentPlayer
    val targetSubBoard = state.subBoards[subBoardIndex]
    val updatedCells = targetSubBoard.cells.toMutableList().apply { this[cellIndex] = player }
    val evaluatedSubBoard = WinEvaluator.evaluateCells(updatedCells)

    val updatedSubBoards =
      state.subBoards.toMutableList().apply { this[subBoardIndex] = evaluatedSubBoard }

    val masterResult = WinEvaluator.evaluateMasterBoard(updatedSubBoards)
    val isGameOver = masterResult.winner != null || masterResult.isDraw

    // Board-switching rule with Free Move edge case:
    // If target sub-board `cellIndex` is already won or drawn, next player gets a Free Move (null).
    val nextActiveSubBoard =
      when {
        isGameOver -> null
        updatedSubBoards[cellIndex].isFinished -> null
        else -> cellIndex
      }

    return state.copy(
      subBoards = updatedSubBoards,
      currentPlayer = player.opponent(),
      activeSubBoardIndex = nextActiveSubBoard,
      moveCount = state.moveCount + 1,
      lastMove = Move(subBoardIndex, cellIndex, player),
      winner = masterResult.winner,
      isDraw = masterResult.isDraw,
      masterWinningLine = masterResult.winningLine,
    )
  }

  fun applyMove(
    state: UltimateBoardState,
    subBoardIndex: Int,
    cellIndex: Int,
  ): UltimateBoardState {
    return applyMoveOrNull(state, subBoardIndex, cellIndex)
      ?: throw IllegalArgumentException(
        "Illegal move at subBoard=$subBoardIndex, cell=$cellIndex (active=${state.activeSubBoardIndex})"
      )
  }
}
