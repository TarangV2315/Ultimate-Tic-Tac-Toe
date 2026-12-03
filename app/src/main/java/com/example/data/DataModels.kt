package com.example.data

import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.UltimateBoardState
import kotlinx.serialization.Serializable

@Serializable
enum class ThemePreference {
  SYSTEM,
  LIGHT,
  DARK,
}

@Serializable
enum class MusicStyle {
  SOFT_PIANO,
  SLOW_JAZZ,
}

@Serializable
data class UserPreferences(
  val preferredSymbol: Player = Player.X,
  val preferredGameMode: GameMode = GameMode.VS_CPU,
  val preferredDifficulty: Difficulty = Difficulty.MEDIUM,
  val themePreference: ThemePreference = ThemePreference.SYSTEM,
  val useDynamicColor: Boolean = false,
  val soundEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val musicEnabled: Boolean = true,
  val musicStyle: MusicStyle = MusicStyle.SOFT_PIANO,
)

@Serializable
data class DifficultyStats(
  val wins: Int = 0,
  val losses: Int = 0,
  val draws: Int = 0,
  val currentStreak: Int = 0,
  val bestStreak: Int = 0,
) {
  val totalGames: Int
    get() = wins + losses + draws
}

@Serializable
data class SavedGameSlot(
  val id: String,
  val title: String,
  val boardState: UltimateBoardState,
  val savedAtMillis: Long,
)

@Serializable
data class MatchStats(
  val easy: DifficultyStats = DifficultyStats(),
  val medium: DifficultyStats = DifficultyStats(),
  val hard: DifficultyStats = DifficultyStats(),
  val localTwoPlayerGames: Int = 0,
  val localXWins: Int = 0,
  val localOWins: Int = 0,
  val localDraws: Int = 0,
) {
  val totalCpuWins: Int
    get() = easy.wins + medium.wins + hard.wins

  val totalCpuLosses: Int
    get() = easy.losses + medium.losses + hard.losses

  val totalCpuDraws: Int
    get() = easy.draws + medium.draws + hard.draws

  val totalCpuGames: Int
    get() = totalCpuWins + totalCpuLosses + totalCpuDraws

  val overallBestStreak: Int
    get() = maxOf(easy.bestStreak, medium.bestStreak, hard.bestStreak)

  fun statsFor(difficulty: Difficulty): DifficultyStats =
    when (difficulty) {
      Difficulty.EASY -> easy
      Difficulty.MEDIUM -> medium
      Difficulty.HARD -> hard
    }
}
