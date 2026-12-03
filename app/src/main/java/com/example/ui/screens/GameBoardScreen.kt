package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.example.R
import com.example.data.MusicStyle
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.UltimateBoardState
import com.example.ui.GameUiAction
import com.example.ui.UltimateTttUiState
import com.example.ui.components.HowToPlayDialog
import com.example.ui.components.PlayerBadgePill
import com.example.ui.components.UltimateBoardGrid
import com.example.ui.theme.LocalGameColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameBoardScreen(
  uiState: UltimateTttUiState,
  onAction: (GameUiAction) -> Unit,
  onNavigateBack: () -> Unit,
) {
  val board = uiState.activeGame
  val soundEnabled = uiState.preferences.soundEnabled
  val musicEnabled = uiState.preferences.musicEnabled
  val musicStyle = uiState.preferences.musicStyle
  var showRulesDialog by remember { mutableStateOf(false) }
  var showRestartConfirm by remember { mutableStateOf(false) }
  var showMusicMenu by remember { mutableStateOf(false) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var saveTitleInput by remember { mutableStateOf("") }

  if (showRulesDialog) {
    HowToPlayDialog(onDismiss = { showRulesDialog = false })
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.BookmarkAdd,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text(text = stringResource(R.string.save_game_dialog_title)) },
      text = {
        OutlinedTextField(
          value = saveTitleInput,
          onValueChange = { saveTitleInput = it.take(48) },
          label = { Text(text = stringResource(R.string.save_game_name_label)) },
          placeholder = { Text(text = stringResource(R.string.save_game_name_hint)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("save_game_name_input"),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showSaveDialog = false
            onAction(GameUiAction.SaveCurrentGameLocally(saveTitleInput))
            saveTitleInput = ""
          },
          modifier = Modifier.testTag("confirm_save_game_button"),
        ) {
          Text(text = stringResource(R.string.save_confirm))
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            showSaveDialog = false
            saveTitleInput = ""
          }
        ) {
          Text(text = stringResource(R.string.cancel))
        }
      },
    )
  }

  if (showRestartConfirm) {
    AlertDialog(
      onDismissRequest = { showRestartConfirm = false },
      title = { Text(text = stringResource(R.string.restart_dialog_title)) },
      text = { Text(text = stringResource(R.string.restart_dialog_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showRestartConfirm = false
            onAction(GameUiAction.RestartCurrentMatch)
          },
          modifier = Modifier.testTag("confirm_restart_button"),
        ) {
          Text(text = stringResource(R.string.restart_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showRestartConfirm = false }) {
          Text(text = stringResource(R.string.cancel))
        }
      },
    )
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = {
          IconButton(
            onClick = onNavigateBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("game_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
            )
          }
        },
        title = {
          val modeTitle =
            if (board.gameMode == GameMode.VS_CPU) {
              "vs CPU • ${board.difficulty.name.lowercase().replaceFirstChar { it.uppercase() }}"
            } else {
              "2P Pass & Play"
            }
          Column {
            Text(
              text = modeTitle,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Move #${board.moveCount}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        },
        actions = {
          IconButton(
            onClick = {
              saveTitleInput = ""
              showSaveDialog = true
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("save_game_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.BookmarkAdd,
              contentDescription = stringResource(R.string.cd_save_game),
            )
          }
          Box {
            IconButton(
              onClick = { showMusicMenu = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("game_music_menu_button"),
            ) {
              Icon(
                imageVector =
                  if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                contentDescription = stringResource(R.string.cd_music_menu),
              )
            }
            DropdownMenu(
              expanded = showMusicMenu,
              onDismissRequest = { showMusicMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text(text = stringResource(R.string.music_soft_piano)) },
                leadingIcon = {
                  if (musicEnabled && musicStyle == MusicStyle.SOFT_PIANO) {
                    Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                  }
                },
                onClick = {
                  showMusicMenu = false
                  onAction(GameUiAction.SetMusicStyle(MusicStyle.SOFT_PIANO))
                },
                modifier = Modifier.testTag("game_music_soft_piano"),
              )
              DropdownMenuItem(
                text = { Text(text = stringResource(R.string.music_slow_jazz)) },
                leadingIcon = {
                  if (musicEnabled && musicStyle == MusicStyle.SLOW_JAZZ) {
                    Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                  }
                },
                onClick = {
                  showMusicMenu = false
                  onAction(GameUiAction.SetMusicStyle(MusicStyle.SLOW_JAZZ))
                },
                modifier = Modifier.testTag("game_music_slow_jazz"),
              )
              HorizontalDivider()
              DropdownMenuItem(
                text = { Text(text = stringResource(R.string.music_off)) },
                leadingIcon = {
                  if (!musicEnabled) {
                    Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                  }
                },
                onClick = {
                  showMusicMenu = false
                  onAction(GameUiAction.SetMusicEnabled(false))
                },
                modifier = Modifier.testTag("game_music_off"),
              )
            }
          }
          IconButton(
            onClick = { onAction(GameUiAction.ToggleSoundEnabled) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("sound_toggle_button"),
          ) {
            Icon(
              imageVector =
                if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                else Icons.AutoMirrored.Rounded.VolumeOff,
              contentDescription =
                if (soundEnabled) stringResource(R.string.cd_sound_on)
                else stringResource(R.string.cd_sound_off),
            )
          }
          IconButton(
            onClick = { showRulesDialog = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("game_rules_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
              contentDescription = stringResource(R.string.cd_rules),
            )
          }
          IconButton(
            onClick = {
              if (board.moveCount == 0 || board.isGameOver) {
                onAction(GameUiAction.RestartCurrentMatch)
              } else {
                showRestartConfirm = true
              }
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("restart_game_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.cd_restart),
            )
          }
        },
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 14.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      val availableWidth = maxWidth
      val availableHeight = maxHeight
      val isWideLandscape = availableWidth >= 720.dp && availableWidth > availableHeight

      if (isWideLandscape) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val boardSize = min(availableWidth * 0.56f, availableHeight - 16.dp)
          UltimateBoardGrid(
            state = board,
            isInputLocked = uiState.isCpuThinking || board.isCpuTurn,
            onCellClick = { subBoardIdx, cellIdx ->
              onAction(GameUiAction.PlaceMark(subBoardIdx, cellIdx))
            },
            modifier = Modifier.size(boardSize),
          )

          Column(
            modifier = Modifier.widthIn(min = 260.dp, max = 380.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
          ) {
            MatchStatusBanner(board = board, isCpuThinking = uiState.isCpuThinking)
            ScoreSummaryRow(board = board)
            if (board.isGameOver) {
              GameOverActions(
                onPlayAgain = { onAction(GameUiAction.RestartCurrentMatch) },
                onBackHome = onNavigateBack,
              )
            }
          }
        }
      } else {
        Column(
          modifier = Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
          MatchStatusBanner(
            board = board,
            isCpuThinking = uiState.isCpuThinking,
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
          )

          val reservedVertical = if (board.isGameOver) 190.dp else 132.dp
          val availableForBoard = (availableHeight - reservedVertical).coerceAtLeast(220.dp)
          val boardSize = min(min(availableWidth, 560.dp), availableForBoard)

          UltimateBoardGrid(
            state = board,
            isInputLocked = uiState.isCpuThinking || board.isCpuTurn,
            onCellClick = { subBoardIdx, cellIdx ->
              onAction(GameUiAction.PlaceMark(subBoardIdx, cellIdx))
            },
            modifier = Modifier.size(boardSize),
          )

          if (board.isGameOver) {
            AnimatedVisibility(
              visible = true,
              enter = fadeIn() + slideInVertically { it / 2 },
            ) {
              GameOverActions(
                onPlayAgain = { onAction(GameUiAction.RestartCurrentMatch) },
                onBackHome = onNavigateBack,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
              )
            }
          } else {
            ScoreSummaryRow(
              board = board,
              modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MatchStatusBanner(
  board: UltimateBoardState,
  isCpuThinking: Boolean,
  modifier: Modifier = Modifier,
) {
  val gameColors = LocalGameColors.current

  val turnHeadline =
    when {
      board.isDraw -> stringResource(R.string.status_master_draw)
      board.winner != null && board.gameMode == GameMode.VS_CPU -> {
        if (board.winner == board.humanPlayer) stringResource(R.string.status_you_win)
        else stringResource(R.string.status_cpu_wins)
      }
      board.winner != null -> stringResource(R.string.status_player_wins, board.winner.name)
      board.gameMode == GameMode.VS_CPU && (isCpuThinking || board.isCpuTurn) ->
        stringResource(R.string.status_cpu_thinking, board.currentPlayer.name)
      board.gameMode == GameMode.VS_CPU ->
        stringResource(R.string.status_your_turn, board.currentPlayer.name)
      else -> stringResource(R.string.status_player_turn, board.currentPlayer.name)
    }

  val targetSubtitle =
    when {
      board.isGameOver -> "Match complete in ${board.moveCount} moves"
      board.isFreeMove -> stringResource(R.string.status_free_move)
      board.moveCount == 0 -> stringResource(R.string.first_move_center_hint)
      board.activeSubBoardIndex != null ->
        stringResource(
          R.string.status_play_in_grid,
          UltimateBoardState.gridPositionName(board.activeSubBoardIndex),
        )
      else -> ""
    }

  val borderColor =
    when {
      board.winner == Player.X -> gameColors.xColor
      board.winner == Player.O -> gameColors.oColor
      board.isFreeMove -> gameColors.freeMoveGlow
      !board.isGameOver -> gameColors.activeBoardGlow.copy(alpha = 0.7f)
      else -> MaterialTheme.colorScheme.outline
    }

  Card(
    modifier = modifier.testTag("game_status_banner"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = turnHeadline,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (!board.isGameOver) {
            Icon(
              imageVector =
                if (board.isFreeMove) Icons.Rounded.AutoAwesome
                else Icons.Rounded.CenterFocusStrong,
              contentDescription = null,
              tint = if (board.isFreeMove) gameColors.freeMoveGlow else gameColors.activeBoardGlow,
              modifier = Modifier.size(16.dp),
            )
          } else if (board.winner != null) {
            Icon(
              imageVector = Icons.Rounded.EmojiEvents,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.size(16.dp),
            )
          }
          Text(
            text = targetSubtitle,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (board.isFreeMove) FontWeight.SemiBold else FontWeight.Normal,
            color =
              if (board.isFreeMove) gameColors.freeMoveGlow
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      if (isCpuThinking) {
        CircularProgressIndicator(
          modifier = Modifier.size(28.dp),
          strokeWidth = 3.dp,
        )
      } else if (!board.isGameOver) {
        PlayerBadgePill(
          player = board.currentPlayer,
          label = board.currentPlayer.name,
        )
      } else if (board.winner != null) {
        PlayerBadgePill(
          player = board.winner,
          label = "${board.winner.name} Won",
        )
      }
    }
  }
}

@Composable
private fun ScoreSummaryRow(
  board: UltimateBoardState,
  modifier: Modifier = Modifier,
) {
  val xWins = board.subBoards.count { it.winner == Player.X }
  val oWins = board.subBoards.count { it.winner == Player.O }
  val gameColors = LocalGameColors.current

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val xLabel =
        if (board.gameMode == GameMode.VS_CPU) {
          if (board.humanPlayer == Player.X) "You (X)" else "CPU (X)"
        } else "Player X"
      val oLabel =
        if (board.gameMode == GameMode.VS_CPU) {
          if (board.humanPlayer == Player.O) "You (O)" else "CPU (O)"
        } else "Player O"

      Text(
        text = "$xLabel: $xWins grids",
        style = MaterialTheme.typography.labelLarge,
        color = gameColors.xColor,
      )
      Text(
        text = "Sub-Boards",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "$oLabel: $oWins grids",
        style = MaterialTheme.typography.labelLarge,
        color = gameColors.oColor,
      )
    }
  }
}

@Composable
private fun GameOverActions(
  onPlayAgain: () -> Unit,
  onBackHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    OutlinedButton(
      onClick = onBackHome,
      modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("game_over_home_button"),
      shape = RoundedCornerShape(14.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Home,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(text = stringResource(R.string.back_to_home))
    }
    Button(
      onClick = onPlayAgain,
      modifier = Modifier.weight(1.3f).heightIn(min = 50.dp).testTag("play_again_button"),
      shape = RoundedCornerShape(14.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Refresh,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(text = stringResource(R.string.play_again))
    }
  }
}
