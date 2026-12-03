package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.DifficultyStats
import com.example.data.MatchStats
import com.example.data.MusicStyle
import com.example.data.ThemePreference
import com.example.ui.GameUiAction
import com.example.ui.UltimateTttUiState
import com.example.update.AppUpdateUiStatus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  uiState: UltimateTttUiState,
  onAction: (GameUiAction) -> Unit,
  appUpdateStatus: AppUpdateUiStatus = AppUpdateUiStatus.Idle,
  onCheckForUpdates: () -> Unit = {},
  onCompleteUpdate: () -> Unit = {},
  onNavigateBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val prefs = uiState.preferences

  var showOfflinePrivacyDialog by remember { mutableStateOf(false) }
  var showDeleteConfirmDialog by remember { mutableStateOf(false) }

  val privacyUrl = stringResource(R.string.privacy_policy_url)
  val dataDeletedMsg = stringResource(R.string.data_deleted_snackbar)

  if (showOfflinePrivacyDialog) {
    AlertDialog(
      onDismissRequest = { showOfflinePrivacyDialog = false },
      icon = { Icon(imageVector = Icons.Rounded.Shield, contentDescription = null) },
      title = { Text(text = stringResource(R.string.offline_privacy_title)) },
      text = { Text(text = stringResource(R.string.offline_privacy_dialog_body)) },
      confirmButton = {
        TextButton(
          onClick = { showOfflinePrivacyDialog = false },
          modifier = Modifier.testTag("offline_privacy_ok_button"),
        ) {
          Text(text = stringResource(R.string.got_it))
        }
      },
    )
  }

  if (showDeleteConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirmDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.DeleteForever,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = { Text(text = stringResource(R.string.delete_all_data_dialog_title)) },
      text = { Text(text = stringResource(R.string.delete_all_data_dialog_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteConfirmDialog = false
            onAction(GameUiAction.DeleteAllLocalData)
            scope.launch { snackbarHostState.showSnackbar(dataDeletedMsg) }
          },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_delete_data_button"),
        ) {
          Text(text = stringResource(R.string.delete_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirmDialog = false }) {
          Text(text = stringResource(R.string.cancel))
        }
      },
    )
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.settings_title)) },
        navigationIcon = {
          IconButton(
            onClick = onNavigateBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 640.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        // Appearance Section
        SectionCard(title = stringResource(R.string.settings_appearance_section)) {
          Text(
            text = stringResource(R.string.settings_theme_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ThemePreference.entries.forEachIndexed { idx, theme ->
              val label =
                when (theme) {
                  ThemePreference.SYSTEM -> stringResource(R.string.theme_system)
                  ThemePreference.LIGHT -> stringResource(R.string.theme_light)
                  ThemePreference.DARK -> stringResource(R.string.theme_dark)
                }
              SegmentedButton(
                selected = prefs.themePreference == theme,
                onClick = { onAction(GameUiAction.SetThemePreference(theme)) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                modifier =
                  Modifier.heightIn(min = 48.dp)
                    .testTag("theme_${theme.name.lowercase()}"),
              ) {
                Text(text = label)
              }
            }
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow(
              title = stringResource(R.string.settings_dynamic_color),
              subtitle = stringResource(R.string.settings_dynamic_color_desc),
              checked = prefs.useDynamicColor,
              onCheckedChange = { onAction(GameUiAction.SetDynamicColor(it)) },
              testTag = "settings_dynamic_color_switch",
            )
          }
        }

        // Audio & Haptics Section
        SectionCard(title = stringResource(R.string.settings_feedback_section)) {
          SwitchRow(
            title = stringResource(R.string.settings_music),
            subtitle = stringResource(R.string.settings_music_desc),
            checked = prefs.musicEnabled,
            onCheckedChange = { onAction(GameUiAction.SetMusicEnabled(it)) },
            testTag = "settings_music_switch",
          )
          Text(
            text = stringResource(R.string.settings_music_style),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            MusicStyle.entries.forEachIndexed { idx, style ->
              val label =
                when (style) {
                  MusicStyle.SOFT_PIANO -> stringResource(R.string.music_soft_piano)
                  MusicStyle.SLOW_JAZZ -> stringResource(R.string.music_slow_jazz)
                }
              SegmentedButton(
                selected = prefs.musicStyle == style,
                onClick = { onAction(GameUiAction.SetMusicStyle(style)) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                modifier =
                  Modifier.heightIn(min = 48.dp)
                    .testTag("music_style_${style.name.lowercase()}"),
              ) {
                Text(text = label)
              }
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          SwitchRow(
            title = stringResource(R.string.settings_sound),
            subtitle = stringResource(R.string.settings_sound_desc),
            checked = prefs.soundEnabled,
            onCheckedChange = { onAction(GameUiAction.SetSoundEnabled(it)) },
            testTag = "settings_sound_switch",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          SwitchRow(
            title = stringResource(R.string.settings_haptics),
            subtitle = stringResource(R.string.settings_haptics_desc),
            checked = prefs.hapticsEnabled,
            onCheckedChange = { onAction(GameUiAction.SetHapticsEnabled(it)) },
            testTag = "settings_haptics_switch",
          )
        }

        // Match Statistics Section
        SectionCard(title = stringResource(R.string.settings_stats_section)) {
          MatchStatisticsBreakdown(stats = uiState.stats)
        }

        // Privacy & Data Deletion (Google Play Compliance)
        SectionCard(title = stringResource(R.string.settings_privacy_section)) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { openPrivacyPolicy(context, privacyUrl) }
                .padding(vertical = 4.dp)
                .testTag("privacy_policy_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PrivacyTip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column {
                Text(
                  text = stringResource(R.string.privacy_policy_title),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.privacy_policy_subtitle),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { showOfflinePrivacyDialog = true }
                .padding(vertical = 4.dp)
                .testTag("offline_privacy_summary_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.tertiary,
            )
            Column {
              Text(
                text = stringResource(R.string.offline_privacy_title),
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = stringResource(R.string.offline_privacy_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          val updateSubtitle =
            when (appUpdateStatus) {
              AppUpdateUiStatus.Checking -> stringResource(R.string.app_updates_checking)
              AppUpdateUiStatus.Downloading -> stringResource(R.string.app_updates_downloading)
              AppUpdateUiStatus.DownloadedReadyToInstall ->
                stringResource(R.string.app_updates_ready)
              AppUpdateUiStatus.UpToDate -> stringResource(R.string.app_updates_up_to_date)
              AppUpdateUiStatus.PlayServiceUnavailable ->
                stringResource(R.string.app_updates_unavailable)
              AppUpdateUiStatus.Idle ->
                stringResource(
                  R.string.app_updates_subtitle,
                  BuildConfig.VERSION_NAME,
                  BuildConfig.VERSION_CODE,
                )
            }

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable {
                  if (appUpdateStatus == AppUpdateUiStatus.DownloadedReadyToInstall) {
                    onCompleteUpdate()
                  } else {
                    onCheckForUpdates()
                  }
                }
                .padding(vertical = 4.dp)
                .testTag("check_app_updates_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column {
                Text(
                  text = stringResource(R.string.app_updates_title),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = updateSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            if (appUpdateStatus == AppUpdateUiStatus.DownloadedReadyToInstall) {
              TextButton(onClick = onCompleteUpdate) {
                Text(text = stringResource(R.string.app_updates_restart))
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          Text(
            text = stringResource(R.string.delete_all_data_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedButton(
            onClick = { showDeleteConfirmDialog = true },
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("delete_all_data_button"),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteForever,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.delete_all_data_title))
          }
        }

        Text(
          text =
            stringResource(
              R.string.app_version_footer,
              BuildConfig.VERSION_NAME,
              BuildConfig.VERSION_CODE,
            ),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp),
        )
      }
    }
  }
}

@Composable
private fun SectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
      )
      content()
    }
  }
}

@Composable
private fun SwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun MatchStatisticsBreakdown(stats: MatchStats) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    DifficultyStatRow(label = "CPU • Easy", stats = stats.easy)
    DifficultyStatRow(label = "CPU • Medium", stats = stats.medium)
    DifficultyStatRow(label = "CPU • Hard", stats = stats.hard)

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "2P Local Matches",
        style = MaterialTheme.typography.titleSmall,
      )
      Text(
        text =
          "${stats.localTwoPlayerGames} played (X: ${stats.localXWins} • O: ${stats.localOWins} • Tie: ${stats.localDraws})",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun DifficultyStatRow(label: String, stats: DifficultyStats) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
    )
    Text(
      text = "W ${stats.wins} / L ${stats.losses} / D ${stats.draws} • Streak ${stats.bestStreak}",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

private fun openPrivacyPolicy(context: Context, url: String) {
  val uri = Uri.parse(url)
  runCatching {
    CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
  }.onFailure {
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
  }
}
