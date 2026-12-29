package com.rudyscoggins.intervaltimer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rudyscoggins.intervaltimer.data.TimerRepository
import com.rudyscoggins.intervaltimer.model.ActiveTimerState
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import com.rudyscoggins.intervaltimer.model.TimerStatus
import com.rudyscoggins.intervaltimer.ota.AppUpdateInfo
import com.rudyscoggins.intervaltimer.ota.AppUpdateManager
import com.rudyscoggins.intervaltimer.ota.WorkoutSyncManager
import com.rudyscoggins.intervaltimer.service.TimerForegroundService
import com.rudyscoggins.intervaltimer.service.TimerNotificationManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val info: AppUpdateInfo) : UpdateUiState
    data class Downloading(val info: AppUpdateInfo, val progress: Float) : UpdateUiState
    data class NeedsInstallPermission(val info: AppUpdateInfo) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

class TimerViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = TimerRepository(appContext)
    private val workoutSyncManager = WorkoutSyncManager(repository)
    private val appUpdateManager = AppUpdateManager(appContext)
    private val notificationManager = TimerNotificationManager(appContext)

    val timers: StateFlow<List<IntervalTimer>> = repository.timersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val broMode: StateFlow<Boolean> = repository.broModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val activeState: StateFlow<ActiveTimerState> = TimerForegroundService.activeState

    private val _isSyncingWorkouts = MutableStateFlow(false)
    val isSyncingWorkouts: StateFlow<Boolean> = _isSyncingWorkouts.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _canPostPromoted = MutableStateFlow(notificationManager.canPostPromotedNotifications())
    val canPostPromoted: StateFlow<Boolean> = _canPostPromoted.asStateFlow()

    private var pendingDownloadedApk: java.io.File? = null

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
            // Perform silent OTA checks on launch
            syncWorkouts(manual = false)
            checkForAppUpdate(manual = false)
        }
    }

    fun refreshPromotedStatus() {
        _canPostPromoted.value = notificationManager.canPostPromotedNotifications()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun toggleBroMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBroMode(enabled)
            if (activeState.value.status == TimerStatus.RUNNING ||
                activeState.value.status == TimerStatus.PAUSED
            ) {
                TimerForegroundService.updateBroMode(appContext, enabled)
            }
        }
    }

    fun saveTimer(timer: IntervalTimer, isEdit: Boolean) {
        viewModelScope.launch {
            if (isEdit) {
                repository.updateTimer(timer)
            } else {
                repository.addTimer(timer)
            }
        }
    }

    fun deleteTimer(timerId: String) {
        viewModelScope.launch {
            repository.deleteTimer(timerId)
        }
    }

    fun startTimer(timer: IntervalTimer) {
        TimerForegroundService.start(appContext, timer, broMode.value)
    }

    fun togglePauseResume() {
        when (activeState.value.status) {
            TimerStatus.RUNNING -> TimerForegroundService.sendAction(appContext, TimerForegroundService.ACTION_PAUSE)
            TimerStatus.PAUSED -> TimerForegroundService.sendAction(appContext, TimerForegroundService.ACTION_RESUME)
            else -> Unit
        }
    }

    fun skipStep() {
        TimerForegroundService.sendAction(appContext, TimerForegroundService.ACTION_SKIP)
    }

    fun stopTimer() {
        val action = if (activeState.value.status == TimerStatus.FINISHED) {
            TimerForegroundService.ACTION_DISMISS_FINISHED
        } else {
            TimerForegroundService.ACTION_STOP
        }
        TimerForegroundService.sendAction(appContext, action)
    }

    fun syncWorkouts(manual: Boolean = true) {
        if (_isSyncingWorkouts.value) return
        viewModelScope.launch {
            _isSyncingWorkouts.value = true
            val result = workoutSyncManager.sync(includeDismissed = manual)
            _isSyncingWorkouts.value = false

            result.onSuccess { sync ->
                if (manual || sync.addedCount > 0 || sync.updatedCount > 0) {
                    _statusMessage.value = when {
                        sync.addedCount > 0 && sync.updatedCount > 0 ->
                            "Synced ${sync.addedCount} new and ${sync.updatedCount} updated workout(s)"
                        sync.addedCount > 0 ->
                            "Added ${sync.addedCount} new workout(s)"
                        sync.updatedCount > 0 ->
                            "Updated ${sync.updatedCount} workout(s)"
                        else ->
                            "Workouts are up to date"
                    }
                }
            }.onFailure { err ->
                if (manual) {
                    _statusMessage.value = "Workout sync failed: ${err.message ?: "network error"}"
                }
            }
        }
    }

    fun checkForAppUpdate(manual: Boolean = true) {
        if (_updateState.value is UpdateUiState.Checking ||
            _updateState.value is UpdateUiState.Downloading
        ) return

        viewModelScope.launch {
            if (manual) {
                _updateState.value = UpdateUiState.Checking
            }
            val result = appUpdateManager.checkForUpdate()
            result.onSuccess { info ->
                if (info != null) {
                    _updateState.value = UpdateUiState.Available(info)
                } else {
                    _updateState.value = UpdateUiState.Idle
                    if (manual) {
                        _statusMessage.value = "You're on the latest version"
                    }
                }
            }.onFailure { err ->
                _updateState.value = UpdateUiState.Idle
                if (manual) {
                    _statusMessage.value = "Update check failed: ${err.message ?: "network error"}"
                }
            }
        }
    }

    fun startUpdateDownload(info: AppUpdateInfo) {
        if (_updateState.value is UpdateUiState.Downloading) return
        viewModelScope.launch {
            _updateState.value = UpdateUiState.Downloading(info, 0f)
            val result = appUpdateManager.downloadApk(info) { progress ->
                _updateState.value = UpdateUiState.Downloading(info, progress)
            }
            result.onSuccess { apkFile ->
                pendingDownloadedApk = apkFile
                if (appUpdateManager.canInstallPackages()) {
                    _updateState.value = UpdateUiState.Available(info)
                    appUpdateManager.launchApkInstaller(apkFile)
                } else {
                    _updateState.value = UpdateUiState.NeedsInstallPermission(info)
                }
            }.onFailure { err ->
                _updateState.value = UpdateUiState.Error(err.message ?: "Download failed")
            }
        }
    }

    fun openInstallPermissionSettings() {
        appContext.startActivity(appUpdateManager.createInstallPermissionIntent())
    }

    fun retryInstallPendingApk() {
        val apk = pendingDownloadedApk ?: return
        val currentInfo = (_updateState.value as? UpdateUiState.NeedsInstallPermission)?.info
        if (apk.exists() && appUpdateManager.canInstallPackages()) {
            if (currentInfo != null) {
                _updateState.value = UpdateUiState.Available(currentInfo)
            } else {
                _updateState.value = UpdateUiState.Idle
            }
            appUpdateManager.launchApkInstaller(apk)
        }
    }

    fun dismissUpdateBanner() {
        _updateState.value = UpdateUiState.Idle
    }
}
