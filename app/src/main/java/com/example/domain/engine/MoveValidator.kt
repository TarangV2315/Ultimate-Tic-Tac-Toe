package com.example.domain.engine

import com.example.domain.model.Move
import com.example.domain.model.UltimateBoardState

object MoveValidator {
  fun isValidMove(
    state: UltimateBoardState,
    subBoardIndex: Int,
    cellIndex: Int,
  ): Boolean {
    if (state.isGameOver) return false
    if (subBoardIndex !in 0..8 || cellIndex !in 0..8) return false

    val activeSubBoard = state.activeSubBoardIndex
    if (activeSubBoard != null && activeSubBoard != subBoardIndex) return false

    val subBoard = state.subBoards[subBoardIndex]
    if (subBoard.isFinished) return false

    return subBoard.cells[cellIndex] == null
  }

  fun getPlayableSubBoards(state: UltimateBoardState): Set<Int> {
    if (state.isGameOver) return emptySet()
    val active = state.activeSubBoardIndex
    if (active != null) {
      return if (!state.subBoards[active].isFinished) setOf(active) else emptySet()
    }
    return state.subBoards.indices.filter { !state.subBoards[it].isFinished }.toSet()
  }

  fun getValidMoves(state: UltimateBoardState): List<Move> {
    if (state.isGameOver) return emptyList()
    val playableBoards = getPlayableSubBoards(state)
    val moves = mutableListOf<Move>()
    for (boardIdx in playableBoards) {
      val cells = state.subBoards[boardIdx].cells
      for (cellIdx in 0..8) {
        if (cells[cellIdx] == null) {
          moves.add(Move(boardIdx, cellIdx, state.currentPlayer))
        }
      }
    }
    return moves
  }
}
