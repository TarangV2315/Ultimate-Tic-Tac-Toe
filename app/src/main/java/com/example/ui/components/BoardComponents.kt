package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.MoveValidator
import com.example.domain.model.Player
import com.example.domain.model.SubBoardState
import com.example.domain.model.SubBoardStatus
import com.example.domain.model.UltimateBoardState
import com.example.ui.gl.GlBoardBackdrop
import com.example.ui.gl.GlBoardVisualState
import com.example.ui.theme.LocalGameColors

@Composable
fun UltimateBoardGrid(
  state: UltimateBoardState,
  isInputLocked: Boolean,
  onCellClick: (subBoardIndex: Int, cellIndex: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val gameColors = LocalGameColors.current
  val playableSubBoards = remember(state) { MoveValidator.getPlayableSubBoards(state) }

  val infiniteTransition = rememberInfiniteTransition(label = "active_board_pulse")
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.55f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )

  val finishedMask =
    remember(state.subBoards) {
      var mask = 0
      state.subBoards.forEachIndexed { idx, sub ->
        if (sub.isFinished) mask = mask or (1 shl idx)
      }
      mask
    }
  val isDarkSurface = isSystemInDarkTheme() || MaterialTheme.colorScheme.background.red < 0.25f

  Surface(
    modifier = modifier.aspectRatio(1f),
    shape = RoundedCornerShape(18.dp),
    color = Color.Transparent,
    tonalElevation = 4.dp,
    shadowElevation = 8.dp,
    border = BorderStroke(2.5.dp, gameColors.masterDivider),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      GlBoardBackdrop(
        visualState =
          GlBoardVisualState(
            isDarkTheme = isDarkSurface,
            activeSubBoardIndex = state.activeSubBoardIndex,
            isFreeMove = state.isFreeMove,
            isGameOver = state.isGameOver,
            winner = state.winner,
            finishedMask = finishedMask,
          ),
        lastMove = state.lastMove,
        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)),
      )

      Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
      Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        for (masterRow in 0..2) {
          Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            for (masterCol in 0..2) {
              val subIndex = masterRow * 3 + masterCol
              val subBoard = state.subBoards[subIndex]
              val isPlayable = !state.isGameOver && subIndex in playableSubBoards
              val isDimmed =
                !state.isGameOver && !isPlayable && !subBoard.isFinished

              SubBoardGrid(
                subBoardIndex = subIndex,
                subBoard = subBoard,
                isPlayable = isPlayable,
                isFreeMove = state.isFreeMove,
                isDimmed = isDimmed,
                isInputLocked = isInputLocked,
                pulseAlpha = pulseAlpha,
                lastMoveCellIndex =
                  if (state.lastMove?.subBoardIndex == subIndex) state.lastMove.cellIndex else null,
                onCellClick = { cellIndex -> onCellClick(subIndex, cellIndex) },
                modifier = Modifier.weight(1f).fillMaxSize(),
              )
            }
          }
        }
      }

      // Draw crisp Master Grid dividers between the 3x3 sub-boards
      Canvas(modifier = Modifier.fillMaxSize()) {
        val strokeWidth = 3.dp.toPx()
        val thirdW = size.width / 3f
        val thirdH = size.height / 3f
        val dividerColor = gameColors.masterDivider

        for (i in 1..2) {
          drawLine(
            color = dividerColor,
            start = Offset(thirdW * i, 4.dp.toPx()),
            end = Offset(thirdW * i, size.height - 4.dp.toPx()),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = dividerColor,
            start = Offset(4.dp.toPx(), thirdH * i),
            end = Offset(size.width - 4.dp.toPx(), thirdH * i),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
          )
        }
      }

      // Animated Master Win Line drawn across winning sub-boards
      val masterLine = state.masterWinningLine
      val winner = state.winner
      if (masterLine != null && winner != null) {
        MasterWinLineOverlay(
          winningLine = masterLine,
          lineColor = if (winner == Player.X) gameColors.xColor else gameColors.oColor,
        )
      }
      }
    }
  }
}

@Composable
private fun SubBoardGrid(
  subBoardIndex: Int,
  subBoard: SubBoardState,
  isPlayable: Boolean,
  isFreeMove: Boolean,
  isDimmed: Boolean,
  isInputLocked: Boolean,
  pulseAlpha: Float,
  lastMoveCellIndex: Int?,
  onCellClick: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val gameColors = LocalGameColors.current
  val targetAlpha by
    animateFloatAsState(
      targetValue = if (isDimmed) 0.44f else 1.0f,
      animationSpec = tween(durationMillis = 220),
      label = "subboard_dim_alpha",
    )

  val highlightColor =
    when {
      isPlayable && isFreeMove -> gameColors.freeMoveGlow.copy(alpha = pulseAlpha)
      isPlayable -> gameColors.activeBoardGlow.copy(alpha = pulseAlpha)
      subBoard.winner == Player.X -> gameColors.xColor.copy(alpha = 0.55f)
      subBoard.winner == Player.O -> gameColors.oColor.copy(alpha = 0.55f)
      else -> MaterialTheme.colorScheme.outlineVariant
    }

  val bgColor =
    when {
      subBoard.winner == Player.X -> gameColors.xContainer.copy(alpha = 0.42f)
      subBoard.winner == Player.O -> gameColors.oContainer.copy(alpha = 0.42f)
      subBoard.status == SubBoardStatus.DRAW ->
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
      isPlayable && isFreeMove -> gameColors.freeMoveGlow.copy(alpha = 0.08f)
      isPlayable -> gameColors.activeBoardGlow.copy(alpha = 0.08f)
      else -> Color.Transparent
    }

  val borderWidth = if (isPlayable) 2.2.dp else 1.dp

  Box(
    modifier =
      modifier
        .alpha(targetAlpha)
        .clip(RoundedCornerShape(10.dp))
        .background(bgColor)
        .border(borderWidth, highlightColor, RoundedCornerShape(10.dp))
        .padding(3.dp)
        .testTag("sub_board_$subBoardIndex")
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      for (row in 0..2) {
        Row(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          for (col in 0..2) {
            val cellIndex = row * 3 + col
            val cellOwner = subBoard.cells[cellIndex]
            val canTap = isPlayable && !isInputLocked && !subBoard.isFinished && cellOwner == null
            val isLastMove = lastMoveCellIndex == cellIndex

            CellTile(
              subBoardIndex = subBoardIndex,
              cellIndex = cellIndex,
              owner = cellOwner,
              canTap = canTap,
              isLastMove = isLastMove,
              onClick = { onCellClick(cellIndex) },
              modifier = Modifier.weight(1f).fillMaxSize(),
            )
          }
        }
      }
    }

    // Large Animated Sub-Board Capture Overlay or Draw Indicator
    AnimatedVisibility(
      visible = subBoard.isFinished,
      enter = fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.68f), initialScale = 0.72f),
      modifier = Modifier.fillMaxSize(),
    ) {
      SubBoardOverlay(subBoard = subBoard)
    }
  }
}

@Composable
private fun CellTile(
  subBoardIndex: Int,
  cellIndex: Int,
  owner: Player?,
  canTap: Boolean,
  isLastMove: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val gameColors = LocalGameColors.current
  val cellShape = RoundedCornerShape(5.dp)
  val interactionSource = remember { MutableInteractionSource() }

  val cellBg =
    when {
      isLastMove -> gameColors.lastMoveHighlight
      canTap -> MaterialTheme.colorScheme.surface.copy(alpha = 0.34f)
      else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.16f)
    }

  val boardLabel = UltimateBoardState.gridPositionName(subBoardIndex)
  val cellLabel = UltimateBoardState.gridPositionName(cellIndex)
  val desc =
    if (owner != null) "$boardLabel grid, $cellLabel cell, marked ${owner.name}"
    else "$boardLabel grid, $cellLabel cell, empty"

  Box(
    modifier =
      modifier
        .clip(cellShape)
        .background(cellBg)
        .border(
          width = 0.75.dp,
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
          shape = cellShape,
        )
        .clickable(
          enabled = canTap,
          interactionSource = interactionSource,
          indication = ripple(bounded = true),
          role = Role.Button,
          onClick = onClick,
        )
        .semantics { contentDescription = desc }
        .testTag("cell_${subBoardIndex}_$cellIndex"),
    contentAlignment = Alignment.Center,
  ) {
    if (owner != null) {
      AnimatedMarkSymbol(
        player = owner,
        color = if (owner == Player.X) gameColors.xColor else gameColors.oColor,
        strokeWidth = 2.6.dp,
        modifier = Modifier.fillMaxSize(0.62f),
      )
    }
  }
}

@Composable
private fun SubBoardOverlay(subBoard: SubBoardState) {
  val gameColors = LocalGameColors.current
  val winner = subBoard.winner

  Box(
    modifier =
      Modifier.fillMaxSize()
        .clip(RoundedCornerShape(8.dp))
        .background(
          when (winner) {
            Player.X -> gameColors.xContainer.copy(alpha = 0.76f)
            Player.O -> gameColors.oContainer.copy(alpha = 0.76f)
            null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.80f)
          }
        ),
    contentAlignment = Alignment.Center,
  ) {
    if (winner != null) {
      AnimatedMarkSymbol(
        player = winner,
        color = if (winner == Player.X) gameColors.xColor else gameColors.oColor,
        strokeWidth = 6.5.dp,
        modifier = Modifier.fillMaxSize(0.62f),
      )
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Balance,
          contentDescription = "Sub-board draw",
          tint = gameColors.drawBadge,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "TIE",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = gameColors.drawBadge,
        )
      }
    }
  }
}

@Composable
fun AnimatedMarkSymbol(
  player: Player,
  color: Color,
  strokeWidth: Dp,
  modifier: Modifier = Modifier,
) {
  val progress = remember(player) { Animatable(0f) }
  LaunchedEffect(player) {
    progress.snapTo(0f)
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
    )
  }

  Canvas(modifier = modifier) {
    val strokePx = strokeWidth.toPx()
    val haloPx = strokePx * 1.9f
    val haloColor = color.copy(alpha = 0.22f)
    val p = progress.value
    if (player == Player.X) {
      val firstLeg = (p * 2f).coerceIn(0f, 1f)
      val secondLeg = ((p - 0.5f) * 2f).coerceIn(0f, 1f)

      if (firstLeg > 0f) {
        drawLine(
          color = haloColor,
          start = Offset(0f, 0f),
          end = Offset(size.width * firstLeg, size.height * firstLeg),
          strokeWidth = haloPx,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = color,
          start = Offset(0f, 0f),
          end = Offset(size.width * firstLeg, size.height * firstLeg),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
      }
      if (secondLeg > 0f) {
        drawLine(
          color = haloColor,
          start = Offset(size.width, 0f),
          end = Offset(size.width * (1f - secondLeg), size.height * secondLeg),
          strokeWidth = haloPx,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = color,
          start = Offset(size.width, 0f),
          end = Offset(size.width * (1f - secondLeg), size.height * secondLeg),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
      }
    } else {
      drawArc(
        color = haloColor,
        startAngle = -90f,
        sweepAngle = 360f * p,
        useCenter = false,
        style = Stroke(width = haloPx, cap = StrokeCap.Round),
      )
      drawArc(
        color = color,
        startAngle = -90f,
        sweepAngle = 360f * p,
        useCenter = false,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )
    }
  }
}

@Composable
private fun MasterWinLineOverlay(
  winningLine: List<Int>,
  lineColor: Color,
) {
  val lineProgress = remember(winningLine) { Animatable(0f) }
  LaunchedEffect(winningLine) {
    lineProgress.snapTo(0f)
    lineProgress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
    )
  }

  Canvas(modifier = Modifier.fillMaxSize()) {
    val startIdx = winningLine.first()
    val endIdx = winningLine.last()
    val cellW = size.width / 3f
    val cellH = size.height / 3f

    val startOffset =
      Offset(
        x = (startIdx % 3 + 0.5f) * cellW,
        y = (startIdx / 3 + 0.5f) * cellH,
      )
    val endOffset =
      Offset(
        x = (endIdx % 3 + 0.5f) * cellW,
        y = (endIdx / 3 + 0.5f) * cellH,
      )
    val currentEnd =
      Offset(
        x = startOffset.x + (endOffset.x - startOffset.x) * lineProgress.value,
        y = startOffset.y + (endOffset.y - startOffset.y) * lineProgress.value,
      )

    drawLine(
      color = lineColor.copy(alpha = 0.25f),
      start = startOffset,
      end = currentEnd,
      strokeWidth = 18.dp.toPx(),
      cap = StrokeCap.Round,
    )
    drawLine(
      color = lineColor,
      start = startOffset,
      end = currentEnd,
      strokeWidth = 7.dp.toPx(),
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun PlayerBadgePill(
  player: Player,
  label: String,
  modifier: Modifier = Modifier,
) {
  val gameColors = LocalGameColors.current
  val fg = if (player == Player.X) gameColors.xColor else gameColors.oColor
  val bg = if (player == Player.X) gameColors.xContainer else gameColors.oContainer

  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier.size(10.dp).clip(CircleShape).background(fg)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = fg,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
fun HowToPlayDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.rules_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        RuleBlock(
          title = stringResource(R.string.rules_point_1_title),
          body = stringResource(R.string.rules_point_1_body),
        )
        RuleBlock(
          title = stringResource(R.string.rules_point_2_title),
          body = stringResource(R.string.rules_point_2_body),
        )
        RuleBlock(
          title = stringResource(R.string.rules_point_3_title),
          body = stringResource(R.string.rules_point_3_body),
        )
        RuleBlock(
          title = stringResource(R.string.rules_point_4_title),
          body = stringResource(R.string.rules_point_4_body),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("rules_got_it_button"),
      ) {
        Text(text = stringResource(R.string.got_it))
      }
    },
  )
}

@Composable
private fun RuleBlock(title: String, body: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = body,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
