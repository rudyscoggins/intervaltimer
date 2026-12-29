package com.rudyscoggins.intervaltimer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import com.rudyscoggins.intervaltimer.model.TimerStatus
import com.rudyscoggins.intervaltimer.service.TimerNotificationManager
import com.rudyscoggins.intervaltimer.ui.TimerViewModel
import com.rudyscoggins.intervaltimer.ui.screens.TimerFormScreen
import com.rudyscoggins.intervaltimer.ui.screens.TimerListScreen
import com.rudyscoggins.intervaltimer.ui.screens.TimerPlayerScreen
import com.rudyscoggins.intervaltimer.ui.theme.IntervalTimerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TimerViewModel by viewModels()
    private val openPlayerTrigger = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(TimerNotificationManager.EXTRA_OPEN_PLAYER, false) == true) {
            openPlayerTrigger.value = true
        }

        setContent {
            IntervalTimerTheme {
                val timers by viewModel.timers.collectAsState()
                val broMode by viewModel.broMode.collectAsState()
                val activeState by viewModel.activeState.collectAsState()
                val isSyncing by viewModel.isSyncingWorkouts.collectAsState()
                val statusMessage by viewModel.statusMessage.collectAsState()
                val updateState by viewModel.updateState.collectAsState()
                val canPostPromoted by viewModel.canPostPromoted.collectAsState()

                var showPlayer by remember { mutableStateOf(false) }
                var editingTimer by remember { mutableStateOf<IntervalTimer?>(null) }
                var isAdding by remember { mutableStateOf(false) }

                var hasNotificationPermission by remember {
                    mutableStateOf(checkNotificationPermission())
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasNotificationPermission = granted
                    viewModel.refreshPromotedStatus()
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasNotificationPermission = checkNotificationPermission()
                            viewModel.refreshPromotedStatus()
                            viewModel.retryInstallPendingApk()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(openPlayerTrigger.value, activeState.status) {
                    if (openPlayerTrigger.value && activeState.status != TimerStatus.IDLE) {
                        showPlayer = true
                        openPlayerTrigger.value = false
                    }
                }

                LaunchedEffect(activeState.status) {
                    if (activeState.status == TimerStatus.IDLE && showPlayer) {
                        showPlayer = false
                    }
                }

                when {
                    showPlayer && activeState.timer != null -> {
                        BackHandler {
                            showPlayer = false
                        }
                        TimerPlayerScreen(
                            state = activeState,
                            onTogglePauseResume = viewModel::togglePauseResume,
                            onSkipStep = viewModel::skipStep,
                            onCloseAndStop = {
                                viewModel.stopTimer()
                                showPlayer = false
                            },
                            onBackToList = {
                                showPlayer = false
                            }
                        )
                    }

                    isAdding || editingTimer != null -> {
                        BackHandler {
                            isAdding = false
                            editingTimer = null
                        }
                        TimerFormScreen(
                            initialData = editingTimer,
                            onSave = { saved ->
                                viewModel.saveTimer(saved, isEdit = editingTimer != null)
                                isAdding = false
                                editingTimer = null
                            },
                            onCancel = {
                                isAdding = false
                                editingTimer = null
                            }
                        )
                    }

                    else -> {
                        TimerListScreen(
                            timers = timers,
                            broMode = broMode,
                            activeState = activeState,
                            isSyncingWorkouts = isSyncing,
                            updateState = updateState,
                            hasNotificationPermission = hasNotificationPermission,
                            canPostPromotedNotifications = canPostPromoted,
                            statusMessage = statusMessage,
                            onConsumeStatusMessage = viewModel::clearStatusMessage,
                            onToggleBroMode = viewModel::toggleBroMode,
                            onStartTimer = { timer ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !checkNotificationPermission()
                                ) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.startTimer(timer)
                                showPlayer = true
                            },
                            onOpenActivePlayer = { showPlayer = true },
                            onAddTimer = { isAdding = true },
                            onEditTimer = { timer -> editingTimer = timer },
                            onDeleteTimer = viewModel::deleteTimer,
                            onSyncWorkouts = { viewModel.syncWorkouts(manual = true) },
                            onCheckForUpdates = { viewModel.checkForAppUpdate(manual = true) },
                            onDownloadUpdate = viewModel::startUpdateDownload,
                            onOpenInstallPermission = viewModel::openInstallPermissionSettings,
                            onRetryInstall = viewModel::retryInstallPendingApk,
                            onDismissUpdate = viewModel::dismissUpdateBanner,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenLiveUpdatesSettings = ::openAppNotificationSettings
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(TimerNotificationManager.EXTRA_OPEN_PLAYER, false)) {
            openPlayerTrigger.value = true
        }
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }.onFailure {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }
}
