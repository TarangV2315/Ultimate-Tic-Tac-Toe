package com.example.update

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AppUpdateUiStatus {
  data object Idle : AppUpdateUiStatus
  data object Checking : AppUpdateUiStatus
  data object Downloading : AppUpdateUiStatus
  data object DownloadedReadyToInstall : AppUpdateUiStatus
  data object UpToDate : AppUpdateUiStatus
  data object PlayServiceUnavailable : AppUpdateUiStatus
}

/**
 * Coordinates Google Play In-App Updates so users running an earlier app or .aab bundle
 * seamlessly receive replacement updates (Flexible or high-priority Immediate) while preserving
 * full offline tolerance when Google Play Services is unavailable.
 */
class AppUpdateCoordinator(context: Context) {
  private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)

  private val _status = MutableStateFlow<AppUpdateUiStatus>(AppUpdateUiStatus.Idle)
  val status: StateFlow<AppUpdateUiStatus> = _status.asStateFlow()

  private var activeLauncher: ActivityResultLauncher<IntentSenderRequest>? = null

  private val installListener = InstallStateUpdatedListener { state ->
    when (state.installStatus()) {
      InstallStatus.DOWNLOADING,
      InstallStatus.PENDING -> _status.value = AppUpdateUiStatus.Downloading
      InstallStatus.DOWNLOADED -> _status.value = AppUpdateUiStatus.DownloadedReadyToInstall
      InstallStatus.INSTALLED,
      InstallStatus.CANCELED,
      InstallStatus.FAILED -> {
        if (_status.value == AppUpdateUiStatus.Downloading) {
          _status.value = AppUpdateUiStatus.Idle
        }
      }
      else -> Unit
    }
  }

  fun attach(launcher: ActivityResultLauncher<IntentSenderRequest>) {
    activeLauncher = launcher
    runCatching { appUpdateManager.registerListener(installListener) }
  }

  fun detach() {
    activeLauncher = null
    runCatching { appUpdateManager.unregisterListener(installListener) }
  }

  fun checkForUpdates(userInitiated: Boolean = false) {
    if (userInitiated) {
      _status.value = AppUpdateUiStatus.Checking
    }
    runCatching {
      appUpdateManager.appUpdateInfo
        .addOnSuccessListener { info -> handleAppUpdateInfo(info, userInitiated) }
        .addOnFailureListener {
          _status.value =
            if (userInitiated) AppUpdateUiStatus.PlayServiceUnavailable else AppUpdateUiStatus.Idle
        }
    }.onFailure {
      _status.value =
        if (userInitiated) AppUpdateUiStatus.PlayServiceUnavailable else AppUpdateUiStatus.Idle
    }
  }

  fun resumeStalledUpdateIfNeeded() {
    runCatching {
      appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
          _status.value = AppUpdateUiStatus.DownloadedReadyToInstall
        } else if (
          info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
        ) {
          startFlow(info, AppUpdateType.IMMEDIATE)
        }
      }
    }
  }

  fun completeFlexibleUpdate() {
    runCatching { appUpdateManager.completeUpdate() }
  }

  fun clearTransientStatus() {
    if (
      _status.value == AppUpdateUiStatus.UpToDate ||
        _status.value == AppUpdateUiStatus.PlayServiceUnavailable
    ) {
      _status.value = AppUpdateUiStatus.Idle
    }
  }

  private fun handleAppUpdateInfo(info: AppUpdateInfo, userInitiated: Boolean) {
    when {
      info.installStatus() == InstallStatus.DOWNLOADED -> {
        _status.value = AppUpdateUiStatus.DownloadedReadyToInstall
      }
      info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
        startFlow(info, AppUpdateType.IMMEDIATE)
      }
      info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE -> {
        val preferImmediate =
          info.updatePriority() >= HIGH_PRIORITY_THRESHOLD &&
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
        val updateType =
          when {
            preferImmediate -> AppUpdateType.IMMEDIATE
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> null
          }
        if (updateType != null) {
          startFlow(info, updateType)
        } else if (userInitiated) {
          _status.value = AppUpdateUiStatus.UpToDate
        }
      }
      else -> {
        _status.value = if (userInitiated) AppUpdateUiStatus.UpToDate else AppUpdateUiStatus.Idle
      }
    }
  }

  private fun startFlow(info: AppUpdateInfo, updateType: Int) {
    val launcher = activeLauncher ?: return
    runCatching {
      appUpdateManager.startUpdateFlowForResult(
        info,
        launcher,
        AppUpdateOptions.newBuilder(updateType).build(),
      )
    }
  }

  companion object {
    private const val HIGH_PRIORITY_THRESHOLD = 4
  }
}
