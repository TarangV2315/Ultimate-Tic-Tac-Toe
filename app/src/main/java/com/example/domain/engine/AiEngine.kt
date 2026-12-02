package com.example.domain.engine

import com.example.domain.model.Difficulty
import com.example.domain.model.Move
import com.example.domain.model.Player
import com.example.domain.model.SubBoardStatus
import com.example.domain.model.UltimateBoardState
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class AiEngine(private val random: Random = Random.Default) {

  fun chooseMove(state: UltimateBoardState): Move? {
    val validMoves = MoveValidator.getValidMoves(state)
    if (validMoves.isEmpty()) return null
    if (validMoves.size == 1) return validMoves.first()

    return when (state.difficulty) {
      Difficulty.EASY -> chooseEasyMove(validMoves)
      Difficulty.MEDIUM -> chooseMediumMove(state, validMoves)
      Difficulty.HARD -> chooseHardMove(state, validMoves)
    }
  }

  private fun chooseEasyMove(validMoves: List<Move>): Move {
    return validMoves[random.nextInt(validMoves.size)]
  }

  private fun chooseMediumMove(state: UltimateBoardState, validMoves: List<Move>): Move {
    val ai = state.currentPlayer
    val opponent = ai.opponent()

    var bestScore = Int.MIN_VALUE
    val bestMoves = mutableListOf<Move>()

    for (move in validMoves) {
      var score = 0
      val nextState = GameEngine.applyMove(state, move.subBoardIndex, move.cellIndex)

      // 1. Immediate master win
      if (nextState.winner == ai) {
        return move
      }

      // 2. Immediate sub-board win
      val subBefore = state.subBoards[move.subBoardIndex]
      val subAfter = nextState.subBoards[move.subBoardIndex]
      if (!subBefore.isFinished && subAfter.winner == ai) {
        score += 320 + SUB_BOARD_WEIGHTS[move.subBoardIndex] * 15
      }

      // 3. Blocking opponent's immediate sub-board win
      if (wouldOpponentWinSubBoard(subBefore.cells, move.cellIndex, opponent)) {
        score += 220
      }

      // 4. Creating a 2-in-a-row threat inside the sub-board
      score += countTwoInARow(subAfter.cells, ai) * 45

      // 5. Avoid sending opponent to a Free Move board
      if (nextState.activeSubBoardIndex == null && !nextState.isGameOver) {
        score -= 180
      } else if (nextState.activeSubBoardIndex != null) {
        val sentBoard = nextState.subBoards[nextState.activeSubBoardIndex]
        val oppThreats = countTwoInARow(sentBoard.cells, opponent)
        score -= oppThreats * 130
      }

      // 6. Positional cell preference
      score += CELL_WEIGHTS[move.cellIndex] * 8

      if (score > bestScore) {
        bestScore = score
        bestMoves.clear()
        bestMoves.add(move)
      } else if (score == bestScore) {
        bestMoves.add(move)
      }
    }

    return bestMoves[random.nextInt(bestMoves.size)]
  }

  private fun wouldOpponentWinSubBoard(
    cells: List<Player?>,
    cellIndex: Int,
    opponent: Player,
  ): Boolean {
    val hypothetical = cells.toMutableList().apply { this[cellIndex] = opponent }
    return WinEvaluator.evaluateCells(hypothetical).winner == opponent
  }

  private fun countTwoInARow(cells: List<Player?>, player: Player): Int {
    var count = 0
    for (line in WinEvaluator.WINNING_LINES) {
      var playerMarks = 0
      var empty = 0
      for (idx in line) {
        when (cells[idx]) {
          player -> playerMarks++
          null -> empty++
          else -> {}
        }
      }
      if (playerMarks == 2 && empty == 1) count++
    }
    return count
  }

  // --- Hard AI: Fast array-backed Minimax with Alpha-Beta Pruning ---

  private fun chooseHardMove(state: UltimateBoardState, validMoves: List<Move>): Move {
    val fastBoard = FastBoard.fromState(state)
    val aiCode = if (state.currentPlayer == Player.X) X_CODE else O_CODE

    // Adaptive search depth so UI stays snappy even during Free Move turns
    val searchDepth =
      when {
        validMoves.size > 24 -> 4
        validMoves.size > 10 -> 5
        else -> 6
      }

    val orderedMoves = orderMoves(fastBoard, validMoves, aiCode)

    // Quick immediate master-win shortcut
    for (move in orderedMoves) {
      val next = GameEngine.applyMove(state, move.subBoardIndex, move.cellIndex)
      if (next.winner == state.currentPlayer) return move
    }

    var bestScore = Int.MIN_VALUE
    val bestMoves = mutableListOf<Move>()
    var alpha = Int.MIN_VALUE + 1
    val beta = Int.MAX_VALUE - 1
    val budget = NodeBudget(MAX_NODES)

    for (move in orderedMoves) {
      val prevActive = fastBoard.activeBoard
      val prevSubStatus = fastBoard.subStatus[move.subBoardIndex]
      val prevWinner = fastBoard.masterWinner

      fastBoard.makeMove(move.subBoardIndex, move.cellIndex, aiCode)
      val score =
        minimax(
          board = fastBoard,
          depth = searchDepth - 1,
          alpha = alpha,
          beta = beta,
          maximizing = false,
          aiCode = aiCode,
          ply = 1,
          budget = budget,
        )
      fastBoard.undoMove(move.subBoardIndex, move.cellIndex, prevActive, prevSubStatus, prevWinner)

      if (score > bestScore) {
        bestScore = score
        bestMoves.clear()
        bestMoves.add(move)
      } else if (score == bestScore) {
        bestMoves.add(move)
      }
      alpha = max(alpha, bestScore)
    }

    return bestMoves[random.nextInt(bestMoves.size)]
  }

  private fun minimax(
    board: FastBoard,
    depth: Int,
    alpha: Int,
    beta: Int,
    maximizing: Boolean,
    aiCode: Int,
    ply: Int,
    budget: NodeBudget,
  ): Int {
    if (board.masterWinner == aiCode) return WIN_SCORE - ply
    if (board.masterWinner == -aiCode) return -WIN_SCORE + ply
    if (board.isMasterDraw()) return 0
    if (depth <= 0 || budget.remaining <= 0) {
      return evaluateFastBoard(board, aiCode)
    }
    budget.remaining--

    val currentCode = if (maximizing) aiCode else -aiCode
    val moves = board.generateMoves(currentCode)
    if (moves.isEmpty()) return 0

    var a = alpha
    var b = beta

    if (maximizing) {
      var value = Int.MIN_VALUE
      for (packedMove in moves) {
        val sb = packedMove ushr 4
        val cell = packedMove and 0xF
        val prevActive = board.activeBoard
        val prevSubStatus = board.subStatus[sb]
        val prevWinner = board.masterWinner

        board.makeMove(sb, cell, currentCode)
        val childScore = minimax(board, depth - 1, a, b, false, aiCode, ply + 1, budget)
        board.undoMove(sb, cell, prevActive, prevSubStatus, prevWinner)

        value = max(value, childScore)
        a = max(a, value)
        if (a >= b) break
      }
      return value
    } else {
      var value = Int.MAX_VALUE
      for (packedMove in moves) {
        val sb = packedMove ushr 4
        val cell = packedMove and 0xF
        val prevActive = board.activeBoard
        val prevSubStatus = board.subStatus[sb]
        val prevWinner = board.masterWinner

        board.makeMove(sb, cell, currentCode)
        val childScore = minimax(board, depth - 1, a, b, true, aiCode, ply + 1, budget)
        board.undoMove(sb, cell, prevActive, prevSubStatus, prevWinner)

        value = min(value, childScore)
        b = min(b, value)
        if (a >= b) break
      }
      return value
    }
  }

  private fun orderMoves(board: FastBoard, moves: List<Move>, aiCode: Int): List<Move> {
    return moves.sortedByDescending { move ->
      var priority = CELL_WEIGHTS[move.cellIndex] * 10 + SUB_BOARD_WEIGHTS[move.subBoardIndex] * 5
      // Penalize sending opponent to a finished board (Free Move)
      val targetStatus = board.subStatus[move.cellIndex]
      if (targetStatus != IN_PROGRESS_CODE && move.cellIndex != move.subBoardIndex) {
        priority -= 60
      }
      // Bonus if move wins the sub-board
      val offset = move.subBoardIndex * 9
      board.cells[offset + move.cellIndex] = aiCode
      if (board.checkSubBoardWinner(move.subBoardIndex) == aiCode) {
        priority += 250
      }
      board.cells[offset + move.cellIndex] = EMPTY_CODE
      priority
    }
  }

  private fun evaluateFastBoard(board: FastBoard, aiCode: Int): Int {
    val oppCode = -aiCode
    var score = 0

    // 1. Sub-board ownership and strategic weights
    for (sb in 0..8) {
      val status = board.subStatus[sb]
      val w = SUB_BOARD_WEIGHTS[sb]
      when (status) {
        aiCode -> score += w * 320
        oppCode -> score -= w * 320
        IN_PROGRESS_CODE -> {
          score += evaluateSingleSubBoard(board.cells, sb * 9, aiCode) * w * 12
        }
      }
    }

    // 2. Master-board line threats
    for (line in WIN_LINES_ARRAY) {
      var aiCount = 0
      var oppCount = 0
      var drawCount = 0
      for (idx in line) {
        when (board.subStatus[idx]) {
          aiCode -> aiCount++
          oppCode -> oppCount++
          DRAW_CODE -> drawCount++
        }
      }
      if (drawCount == 0) {
        if (oppCount == 0) {
          score +=
            when (aiCount) {
              2 -> 2400
              1 -> 180
              else -> 0
            }
        } else if (aiCount == 0) {
          score -=
            when (oppCount) {
              2 -> 2400
              1 -> 180
              else -> 0
            }
        }
      }
    }

    return score
  }

  private fun evaluateSingleSubBoard(cells: IntArray, offset: Int, aiCode: Int): Int {
    val oppCode = -aiCode
    var subScore = 0
    for (line in WIN_LINES_ARRAY) {
      var aiMarks = 0
      var oppMarks = 0
      for (i in line) {
        val c = cells[offset + i]
        if (c == aiCode) aiMarks++ else if (c == oppCode) oppMarks++
      }
      if (oppMarks == 0 && aiMarks > 0) {
        subScore += if (aiMarks == 2) 12 else 2
      } else if (aiMarks == 0 && oppMarks > 0) {
        subScore -= if (oppMarks == 2) 12 else 2
      }
    }
    return subScore
  }

  private class NodeBudget(var remaining: Int)

  private class FastBoard(
    val cells: IntArray,
    val subStatus: IntArray,
    var activeBoard: Int,
    var masterWinner: Int,
  ) {
    fun makeMove(sb: Int, cell: Int, playerCode: Int) {
      val idx = sb * 9 + cell
      cells[idx] = playerCode

      val subWin = checkSubBoardWinner(sb)
      if (subWin != 0) {
        subStatus[sb] = subWin
        masterWinner = checkMasterWinner()
      } else if (isSubBoardFull(sb)) {
        subStatus[sb] = DRAW_CODE
      }

      activeBoard =
        if (masterWinner != 0 || isMasterDraw()) {
          -1
        } else if (subStatus[cell] != IN_PROGRESS_CODE) {
          -1
        } else {
          cell
        }
    }

    fun undoMove(
      sb: Int,
      cell: Int,
      prevActive: Int,
      prevSubStatus: Int,
      prevMasterWinner: Int,
    ) {
      cells[sb * 9 + cell] = EMPTY_CODE
      subStatus[sb] = prevSubStatus
      activeBoard = prevActive
      masterWinner = prevMasterWinner
    }

    fun checkSubBoardWinner(sb: Int): Int {
      val offset = sb * 9
      for (line in WIN_LINES_ARRAY) {
        val a = cells[offset + line[0]]
        if (a != EMPTY_CODE && a == cells[offset + line[1]] && a == cells[offset + line[2]]) {
          return a
        }
      }
      return 0
    }

    private fun isSubBoardFull(sb: Int): Boolean {
      val offset = sb * 9
      for (i in 0..8) {
        if (cells[offset + i] == EMPTY_CODE) return false
      }
      return true
    }

    private fun checkMasterWinner(): Int {
      for (line in WIN_LINES_ARRAY) {
        val a = subStatus[line[0]]
        if ((a == X_CODE || a == O_CODE) && a == subStatus[line[1]] && a == subStatus[line[2]]) {
          return a
        }
      }
      return 0
    }

    fun isMasterDraw(): Boolean {
      if (masterWinner != 0) return false
      for (i in 0..8) {
        if (subStatus[i] == IN_PROGRESS_CODE) return false
      }
      return true
    }

    fun generateMoves(playerCode: Int): IntArray {
      val temp = IntArray(81)
      var count = 0
      if (activeBoard != -1 && subStatus[activeBoard] == IN_PROGRESS_CODE) {
        val sb = activeBoard
        val offset = sb * 9
        for (c in CELL_ORDER) {
          if (cells[offset + c] == EMPTY_CODE) {
            temp[count++] = (sb shl 4) or c
          }
        }
      } else {
        for (sb in CELL_ORDER) {
          if (subStatus[sb] == IN_PROGRESS_CODE) {
            val offset = sb * 9
            for (c in CELL_ORDER) {
              if (cells[offset + c] == EMPTY_CODE) {
                temp[count++] = (sb shl 4) or c
              }
            }
          }
        }
      }

      // Put immediate sub-board winning moves first for tighter alpha-beta cutoffs
      if (count > 1) {
        var front = 0
        for (i in 0 until count) {
          val packed = temp[i]
          val sb = packed ushr 4
          val cell = packed and 0xF
          val idx = sb * 9 + cell
          cells[idx] = playerCode
          val winsSub = checkSubBoardWinner(sb) == playerCode
          cells[idx] = EMPTY_CODE
          if (winsSub && i != front) {
            temp[i] = temp[front]
            temp[front] = packed
            front++
          } else if (winsSub) {
            front++
          }
        }
      }

      return temp.copyOf(count)
    }

    companion object {
      fun fromState(state: UltimateBoardState): FastBoard {
        val cells = IntArray(81)
        val subStatus = IntArray(9)
        for (sb in 0..8) {
          val subBoard = state.subBoards[sb]
          subStatus[sb] =
            when (subBoard.status) {
              SubBoardStatus.IN_PROGRESS -> IN_PROGRESS_CODE
              SubBoardStatus.WON_X -> X_CODE
              SubBoardStatus.WON_O -> O_CODE
              SubBoardStatus.DRAW -> DRAW_CODE
            }
          val offset = sb * 9
          for (c in 0..8) {
            cells[offset + c] =
              when (subBoard.cells[c]) {
                Player.X -> X_CODE
                Player.O -> O_CODE
                null -> EMPTY_CODE
              }
          }
        }
        val masterWin =
          when (state.winner) {
            Player.X -> X_CODE
            Player.O -> O_CODE
            null -> 0
          }
        return FastBoard(
          cells = cells,
          subStatus = subStatus,
          activeBoard = state.activeSubBoardIndex ?: -1,
          masterWinner = masterWin,
        )
      }
    }
  }

  companion object {
    private const val EMPTY_CODE = 0
    private const val X_CODE = 1
    private const val O_CODE = -1
    private const val IN_PROGRESS_CODE = 0
    private const val DRAW_CODE = 2
    private const val WIN_SCORE = 1_000_000
    private const val MAX_NODES = 65_000

    private val SUB_BOARD_WEIGHTS = intArrayOf(3, 2, 3, 2, 5, 2, 3, 2, 3)
    private val CELL_WEIGHTS = intArrayOf(2, 1, 2, 1, 4, 1, 2, 1, 2)
    private val CELL_ORDER = intArrayOf(4, 0, 2, 6, 8, 1, 3, 5, 7)

    private val WIN_LINES_ARRAY =
      arrayOf(
        intArrayOf(0, 1, 2),
        intArrayOf(3, 4, 5),
        intArrayOf(6, 7, 8),
        intArrayOf(0, 3, 6),
        intArrayOf(1, 4, 7),
        intArrayOf(2, 5, 8),
        intArrayOf(0, 4, 8),
        intArrayOf(2, 4, 6),
      )
  }
}
