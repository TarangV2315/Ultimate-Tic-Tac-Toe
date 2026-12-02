package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class Player {
  X,
  O;

  fun opponent(): Player = if (this == X) O else X
}

@Serializable
enum class GameMode {
  VS_CPU,
  LOCAL_TWO_PLAYER,
}

@Serializable
enum class Difficulty {
  EASY,
  MEDIUM,
  HARD,
}

@Serializable
enum class SubBoardStatus {
  IN_PROGRESS,
  WON_X,
  WON_O,
  DRAW;

  val isFinished: Boolean
    get() = this != IN_PROGRESS

  val winner: Player?
    get() =
      when (this) {
        WON_X -> Player.X
        WON_O -> Player.O
        else -> null
      }
}

@Serializable
data class Move(
  val subBoardIndex: Int,
  val cellIndex: Int,
  val player: Player,
)

@Serializable
data class SubBoardState(
  val cells: List<Player?> = List(9) { null },
  val status: SubBoardStatus = SubBoardStatus.IN_PROGRESS,
  val winningLine: List<Int>? = null,
) {
  val isFinished: Boolean
    get() = status.isFinished

  val winner: Player?
    get() = status.winner
}

@Serializable
data class UltimateBoardState(
  val subBoards: List<SubBoardState> = List(9) { SubBoardState() },
  val currentPlayer: Player = Player.X,
  val humanPlayer: Player = Player.X,
  val gameMode: GameMode = GameMode.VS_CPU,
  val difficulty: Difficulty = Difficulty.MEDIUM,
  /**
   * Index of the forced sub-board (0..8), or `null` when the player has a Free Move
   * (or when the game is over). Always starts at `4` (center sub-board) on move 0.
   */
  val activeSubBoardIndex: Int? = CENTER_SUB_BOARD_INDEX,
  val moveCount: Int = 0,
  val lastMove: Move? = null,
  val winner: Player? = null,
  val isDraw: Boolean = false,
  val masterWinningLine: List<Int>? = null,
) {
  val isGameOver: Boolean
    get() = winner != null || isDraw

  val isFreeMove: Boolean
    get() = !isGameOver && activeSubBoardIndex == null

  val isCpuTurn: Boolean
    get() = !isGameOver && gameMode == GameMode.VS_CPU && currentPlayer != humanPlayer

  companion object {
    const val CENTER_SUB_BOARD_INDEX = 4

    fun gridPositionName(index: Int): String =
      when (index) {
        0 -> "Top-Left"
        1 -> "Top-Center"
        2 -> "Top-Right"
        3 -> "Middle-Left"
        4 -> "Center"
        5 -> "Middle-Right"
        6 -> "Bottom-Left"
        7 -> "Bottom-Center"
        8 -> "Bottom-Right"
        else -> "Unknown"
      }
  }
}
