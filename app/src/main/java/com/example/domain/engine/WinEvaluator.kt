package com.example.domain.engine

import com.example.domain.model.Player
import com.example.domain.model.SubBoardState
import com.example.domain.model.SubBoardStatus

object WinEvaluator {
  val WINNING_LINES: List<List<Int>> =
    listOf(
      listOf(0, 1, 2),
      listOf(3, 4, 5),
      listOf(6, 7, 8),
      listOf(0, 3, 6),
      listOf(1, 4, 7),
      listOf(2, 5, 8),
      listOf(0, 4, 8),
      listOf(2, 4, 6),
    )

  data class LineResult(val winner: Player?, val winningLine: List<Int>?)

  fun evaluateCells(cells: List<Player?>): SubBoardState {
    val lineResult = findWinner(cells)
    if (lineResult.winner != null) {
      val status =
        if (lineResult.winner == Player.X) SubBoardStatus.WON_X else SubBoardStatus.WON_O
      return SubBoardState(
        cells = cells,
        status = status,
        winningLine = lineResult.winningLine,
      )
    }
    val isFull = cells.all { it != null }
    return SubBoardState(
      cells = cells,
      status = if (isFull) SubBoardStatus.DRAW else SubBoardStatus.IN_PROGRESS,
      winningLine = null,
    )
  }

  fun evaluateMasterBoard(subBoards: List<SubBoardState>): MasterResult {
    val owners = subBoards.map { it.winner }
    val lineResult = findWinner(owners)
    if (lineResult.winner != null) {
      return MasterResult(
        winner = lineResult.winner,
        winningLine = lineResult.winningLine,
        isDraw = false,
      )
    }
    val allFinished = subBoards.all { it.isFinished }
    return MasterResult(
      winner = null,
      winningLine = null,
      isDraw = allFinished,
    )
  }

  private fun findWinner(owners: List<Player?>): LineResult {
    for (line in WINNING_LINES) {
      val first = owners[line[0]]
      if (first != null && first == owners[line[1]] && first == owners[line[2]]) {
        return LineResult(winner = first, winningLine = line)
      }
    }
    return LineResult(winner = null, winningLine = null)
  }

  data class MasterResult(
    val winner: Player?,
    val winningLine: List<Int>?,
    val isDraw: Boolean,
  )
}
