package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MatchStats
import com.example.data.SavedGameSlot
import com.example.domain.model.Difficulty
import com.example.domain.model.GameMode
import com.example.domain.model.Player
import com.example.domain.model.UltimateBoardState
import com.example.ui.GameUiAction
import com.example.ui.UltimateTttUiState
import com.example.ui.components.HowToPlayDialog
import com.example.ui.theme.LocalGameColors
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  uiState: UltimateTttUiState,
  onAction: (GameUiAction) -> Unit,
  onNavigateToGame: () -> Unit,
  onNavigateToSettings: () -> Unit,
) {
  var showRulesDialog by remember { mutableStateOf(false) }
  var showClearSavedGamesConfirm by remember { mutableStateOf(false) }
  val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)

  if (showRulesDialog) {
    HowToPlayDialog(onDismiss = { showRulesDialog = false })
  }

  if (showClearSavedGamesConfirm) {
    AlertDialog(
      onDismissRequest = { showClearSavedGamesConfirm = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.DeleteSweep,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = { Text(text = stringResource(R.string.clear_saved_games_dialog_title)) },
      text = { Text(text = stringResource(R.string.clear_saved_games_dialog_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showClearSavedGamesConfirm = false
            onAction(GameUiAction.DeleteAllSavedGames)
          },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_clear_saved_games_button"),
        ) {
          Text(text = stringResource(R.string.clear_saved_games))
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearSavedGamesConfirm = false }) {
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
        title = {},
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        actions = {
          IconButton(
            onClick = { showRulesDialog = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("home_rules_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
              contentDescription = stringResource(R.string.cd_rules),
            )
          }
          IconButton(
            onClick = onNavigateToSettings,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = stringResource(R.string.cd_settings),
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .drawBehind {
            val step = 48.dp.toPx()
            var x = 0f
            while (x < size.width) {
              drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
              x += step
            }
            var y = 0f
            while (y < size.height) {
              drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
              y += step
            }
          }
          .padding(innerPadding)
    ) {
      BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        val isWideTablet = maxWidth >= 760.dp

        if (isWideTablet) {
          Row(
            modifier =
              Modifier.widthIn(max = 1040.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
              HeroHeader()
              SavedMatchCard(
                savedGame = uiState.savedGame,
                onResume = {
                  onAction(GameUiAction.ResumeSavedMatch)
                  onNavigateToGame()
                },
                onDiscard = { onAction(GameUiAction.DiscardSavedMatch) },
              )
              LocalSavedGamesSection(
                savedSlots = uiState.savedGameSlots,
                onLoadSlot = { slot ->
                  onAction(GameUiAction.LoadSavedGameSlot(slot))
                  onNavigateToGame()
                },
                onDeleteSlot = { slotId -> onAction(GameUiAction.DeleteSavedGameSlot(slotId)) },
                onClearAllRequest = { showClearSavedGamesConfirm = true },
              )
              CareerStatsStrip(stats = uiState.stats)
            }
            Column(
              modifier = Modifier.weight(1.05f),
              verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
              MatchSetupCard(
                uiState = uiState,
                onAction = onAction,
                onStartMatch = {
                  onAction(GameUiAction.StartNewMatch)
                  onNavigateToGame()
                },
              )
            }
          }
        } else {
          Column(
            modifier =
              Modifier.widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
          ) {
            HeroHeader()
            SavedMatchCard(
              savedGame = uiState.savedGame,
              onResume = {
                onAction(GameUiAction.ResumeSavedMatch)
                onNavigateToGame()
              },
              onDiscard = { onAction(GameUiAction.DiscardSavedMatch) },
            )
            MatchSetupCard(
              uiState = uiState,
              onAction = onAction,
              onStartMatch = {
                onAction(GameUiAction.StartNewMatch)
                onNavigateToGame()
              },
            )
            LocalSavedGamesSection(
              savedSlots = uiState.savedGameSlots,
              onLoadSlot = { slot ->
                onAction(GameUiAction.LoadSavedGameSlot(slot))
                onNavigateToGame()
              },
              onDeleteSlot = { slotId -> onAction(GameUiAction.DeleteSavedGameSlot(slotId)) },
              onClearAllRequest = { showClearSavedGamesConfirm = true },
            )
            CareerStatsStrip(stats = uiState.stats)
            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun HeroHeader() {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      shadowElevation = 6.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Image(
        painter = painterResource(id = R.drawable.play_store_icon_1796313071094),
        contentDescription = stringResource(R.string.cd_app_emblem),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(68.dp).clip(RoundedCornerShape(18.dp)),
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = stringResource(R.string.home_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SavedMatchCard(
  savedGame: UltimateBoardState?,
  onResume: () -> Unit,
  onDiscard: () -> Unit,
) {
  AnimatedVisibility(
    visible = savedGame != null && !savedGame.isGameOver,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
  ) {
    if (savedGame != null) {
      Card(
        modifier = Modifier.fillMaxWidth().testTag("resume_match_card"),
        shape = RoundedCornerShape(20.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
          ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(R.string.resume_match_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              val modeLabel =
                if (savedGame.gameMode == GameMode.VS_CPU) {
                  "vs CPU (${savedGame.difficulty.name.lowercase().replaceFirstChar { it.uppercase() }})"
                } else {
                  "2P Local"
                }
              Text(
                text = "$modeLabel • Move ${savedGame.moveCount} • Turn: ${savedGame.currentPlayer.name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onResume,
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("resume_game_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = stringResource(R.string.resume_match_cta))
            }
            OutlinedButton(
              onClick = onDiscard,
              modifier = Modifier.heightIn(min = 48.dp).testTag("discard_saved_game_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.discard_match_cta),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchSetupCard(
  uiState: UltimateTttUiState,
  onAction: (GameUiAction) -> Unit,
  onStartMatch: () -> Unit,
) {
  val prefs = uiState.preferences
  val gameColors = LocalGameColors.current

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Text(
        text = stringResource(R.string.setup_section_title),
        style = MaterialTheme.typography.titleLarge,
      )

      // Game Mode
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.game_mode_label),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          SegmentedButton(
            selected = prefs.preferredGameMode == GameMode.VS_CPU,
            onClick = { onAction(GameUiAction.SelectGameMode(GameMode.VS_CPU)) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            modifier = Modifier.heightIn(min = 48.dp).testTag("mode_vs_cpu"),
            icon = {
              Icon(
                imageVector = Icons.Rounded.SmartToy,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
          ) {
            Text(text = stringResource(R.string.mode_vs_cpu))
          }
          SegmentedButton(
            selected = prefs.preferredGameMode == GameMode.LOCAL_TWO_PLAYER,
            onClick = { onAction(GameUiAction.SelectGameMode(GameMode.LOCAL_TWO_PLAYER)) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            modifier = Modifier.heightIn(min = 48.dp).testTag("mode_local_2p"),
            icon = {
              Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
          ) {
            Text(text = stringResource(R.string.mode_local_2p))
          }
        }
      }

      // Symbol Selection
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text =
            if (prefs.preferredGameMode == GameMode.VS_CPU) {
              stringResource(R.string.symbol_choice_label)
            } else {
              "Player 1 Symbol"
            },
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SymbolChoiceButton(
            label = stringResource(R.string.symbol_x_option),
            selected = prefs.preferredSymbol == Player.X,
            accentColor = gameColors.xColor,
            containerColor = gameColors.xContainer,
            onClick = { onAction(GameUiAction.SelectSymbol(Player.X)) },
            modifier = Modifier.weight(1f).testTag("symbol_x_button"),
          )
          SymbolChoiceButton(
            label = stringResource(R.string.symbol_o_option),
            selected = prefs.preferredSymbol == Player.O,
            accentColor = gameColors.oColor,
            containerColor = gameColors.oContainer,
            onClick = { onAction(GameUiAction.SelectSymbol(Player.O)) },
            modifier = Modifier.weight(1f).testTag("symbol_o_button"),
          )
        }
      }

      // Difficulty Selector (only when VS_CPU)
      AnimatedVisibility(
        visible = prefs.preferredGameMode == GameMode.VS_CPU,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.difficulty_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            Difficulty.entries.forEachIndexed { index, tier ->
              val label =
                when (tier) {
                  Difficulty.EASY -> stringResource(R.string.difficulty_easy)
                  Difficulty.MEDIUM -> stringResource(R.string.difficulty_medium)
                  Difficulty.HARD -> stringResource(R.string.difficulty_hard)
                }
              SegmentedButton(
                selected = prefs.preferredDifficulty == tier,
                onClick = { onAction(GameUiAction.SelectDifficulty(tier)) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                modifier =
                  Modifier.heightIn(min = 48.dp)
                    .testTag("difficulty_${tier.name.lowercase()}"),
              ) {
                Text(text = label)
              }
            }
          }
        }
      }

      Button(
        onClick = onStartMatch,
        modifier =
          Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("start_game_button"),
        shape = RoundedCornerShape(16.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.start_new_match),
          style = MaterialTheme.typography.titleMedium,
        )
      }
    }
  }
}

@Composable
private fun SymbolChoiceButton(
  label: String,
  selected: Boolean,
  accentColor: Color,
  containerColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilledTonalButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = 48.dp),
    shape = RoundedCornerShape(14.dp),
    colors =
      ButtonDefaults.filledTonalButtonColors(
        containerColor =
          if (selected) containerColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
      ),
    border =
      BorderStroke(
        width = if (selected) 2.dp else 1.dp,
        color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant,
      ),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
    )
  }
}

@Composable
private fun CareerStatsStrip(stats: MatchStats) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.EmojiEvents,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.stats_preview_title),
          style = MaterialTheme.typography.titleSmall,
        )
      }

      if (stats.totalCpuGames == 0 && stats.localTwoPlayerGames == 0) {
        Text(
          text = stringResource(R.string.stats_empty_tip),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          StatPill(label = "CPU Wins", value = stats.totalCpuWins.toString())
          StatPill(label = "Draws", value = stats.totalCpuDraws.toString())
          StatPill(label = "Losses", value = stats.totalCpuLosses.toString())
          StatPill(label = "Best Streak", value = stats.overallBestStreak.toString())
        }
      }
    }
  }
}

@Composable
private fun LocalSavedGamesSection(
  savedSlots: List<SavedGameSlot>,
  onLoadSlot: (SavedGameSlot) -> Unit,
  onDeleteSlot: (String) -> Unit,
  onClearAllRequest: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("local_saved_games_section"),
    shape = RoundedCornerShape(20.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Bookmarks,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.saved_games_section_title),
            style = MaterialTheme.typography.titleSmall,
          )
        }
        if (savedSlots.isNotEmpty()) {
          TextButton(
            onClick = onClearAllRequest,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.heightIn(min = 48.dp).testTag("clear_all_saved_games_button"),
          ) {
            Text(text = stringResource(R.string.clear_saved_games))
          }
        }
      }

      if (savedSlots.isEmpty()) {
        Text(
          text = stringResource(R.string.saved_games_empty),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        savedSlots.forEachIndexed { index, slot ->
          if (index > 0) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
          }
          SavedGameSlotRow(
            slot = slot,
            onLoad = { onLoadSlot(slot) },
            onDelete = { onDeleteSlot(slot.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun SavedGameSlotRow(
  slot: SavedGameSlot,
  onLoad: () -> Unit,
  onDelete: () -> Unit,
) {
  val dateLabel =
    remember(slot.savedAtMillis) {
      DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(slot.savedAtMillis))
    }
  val state = slot.boardState
  val statusLabel =
    when {
      state.isDraw -> "Draw"
      state.winner != null -> "${state.winner.name} Won"
      else -> "Turn: ${state.currentPlayer.name}"
    }

  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = slot.title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "Move ${state.moveCount} • $statusLabel • $dateLabel",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    FilledTonalButton(
      onClick = onLoad,
      modifier = Modifier.heightIn(min = 48.dp).testTag("load_saved_slot_${slot.id}"),
      shape = RoundedCornerShape(12.dp),
    ) {
      Text(text = stringResource(R.string.load_saved_game))
    }

    IconButton(
      onClick = onDelete,
      modifier =
        Modifier.minimumInteractiveComponentSize().testTag("delete_saved_slot_${slot.id}"),
    ) {
      Icon(
        imageVector = Icons.Rounded.DeleteOutline,
        contentDescription = stringResource(R.string.delete_saved_game),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun StatPill(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
