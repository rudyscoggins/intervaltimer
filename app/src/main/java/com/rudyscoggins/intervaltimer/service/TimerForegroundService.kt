package com.rudyscoggins.intervaltimer.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import com.rudyscoggins.intervaltimer.audio.AudioCuePlayer
import com.rudyscoggins.intervaltimer.engine.TimerEngine
import com.rudyscoggins.intervaltimer.model.ActiveTimerState
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import com.rudyscoggins.intervaltimer.model.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class TimerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true }

    private lateinit var notificationManager: TimerNotificationManager
    private lateinit var audioCuePlayer: AudioCuePlayer
    private var wakeLock: PowerManager.WakeLock? = null

    private var engine: TimerEngine? = null
    private var tickerJob: Job? = null
    private var broMode: Boolean = false

    override fun onCreate() {
        super.onCreate()
        notificationManager = TimerNotificationManager(this)
        audioCuePlayer = AudioCuePlayer(this)

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "IntervalTimer:WorkoutWakeLock"
        ).apply {
            setReferenceCounted(false)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val timerJson = intent.getStringExtra(EXTRA_TIMER_JSON)
                broMode = intent.getBooleanExtra(EXTRA_BRO_MODE, false)
                val timer = timerJson?.let {
                    runCatching { json.decodeFromString<IntervalTimer>(it) }.getOrNull()
                }
                if (timer != null) {
                    startWorkout(timer)
                }
            }
            ACTION_PAUSE -> pauseWorkout()
            ACTION_RESUME -> resumeWorkout()
            ACTION_SKIP -> skipStep()
            ACTION_STOP -> stopWorkout()
            ACTION_DISMISS_FINISHED -> {
                if (_activeState.value.status == TimerStatus.FINISHED) {
                    _activeState.value = ActiveTimerState()
                }
                notificationManager.cancelFinishedNotification()
                stopSelf()
            }
            ACTION_UPDATE_BRO_MODE -> {
                broMode = intent.getBooleanExtra(EXTRA_BRO_MODE, broMode)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        releaseWakeLock()
        audioCuePlayer.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startWorkout(timer: IntervalTimer) {
        tickerJob?.cancel()
        notificationManager.cancelFinishedNotification()

        val newEngine = TimerEngine(timer)
        engine = newEngine
        val initialState = newEngine.currentState
        _activeState.value = initialState

        val notification = notificationManager.buildActiveNotification(initialState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                TimerNotificationManager.ACTIVE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(TimerNotificationManager.ACTIVE_NOTIFICATION_ID, notification)
        }

        if (initialState.status == TimerStatus.FINISHED) {
            handleWorkoutFinished(initialState)
        } else {
            acquireWakeLock()
            startTickerLoop()
        }
    }

    private fun pauseWorkout() {
        val currentEngine = engine ?: return
        tickerJob?.cancel()
        releaseWakeLock()
        val pausedState = currentEngine.pause()
        _activeState.value = pausedState
        notificationManager.updateActiveNotification(pausedState)
    }

    private fun resumeWorkout() {
        val currentEngine = engine ?: return
        val resumedState = currentEngine.resume()
        _activeState.value = resumedState
        if (resumedState.status == TimerStatus.RUNNING) {
            notificationManager.updateActiveNotification(resumedState)
            acquireWakeLock()
            startTickerLoop()
        }
    }

    private fun skipStep() {
        val currentEngine = engine ?: return
        val result = currentEngine.skipStep()
        _activeState.value = result.state
        result.cues.forEach { cue -> audioCuePlayer.play(cue, broMode) }

        if (result.state.status == TimerStatus.FINISHED) {
            tickerJob?.cancel()
            handleWorkoutFinished(result.state)
        } else {
            notificationManager.updateActiveNotification(result.state)
            if (result.state.status == TimerStatus.RUNNING) {
                startTickerLoop()
            }
        }
    }

    private fun stopWorkout() {
        tickerJob?.cancel()
        engine = null
        releaseWakeLock()
        _activeState.value = ActiveTimerState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startTickerLoop() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            var nextTickAt = SystemClock.elapsedRealtime() + 1000L
            while (isActive) {
                val waitMs = (nextTickAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                delay(waitMs)
                nextTickAt += 1000L

                val currentEngine = engine ?: break
                val result = currentEngine.tick()
                _activeState.value = result.state
                result.cues.forEach { cue -> audioCuePlayer.play(cue, broMode) }

                if (result.state.status == TimerStatus.FINISHED) {
                    handleWorkoutFinished(result.state)
                    break
                } else {
                    notificationManager.updateActiveNotification(result.state)
                }
            }
        }
    }

    private fun handleWorkoutFinished(state: ActiveTimerState) {
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        notificationManager.showFinishedNotification(state.timer?.name ?: "Workout")
    }

    private fun acquireWakeLock() {
        wakeLock?.let { lock ->
            if (!lock.isHeld) {
                lock.acquire(4 * 60 * 60 * 1000L) // Safety cap: 4 hours
            }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock ->
            if (lock.isHeld) {
                lock.release()
            }
        }
    }

    companion object {
        const val ACTION_START = "com.rudyscoggins.intervaltimer.action.START"
        const val ACTION_PAUSE = "com.rudyscoggins.intervaltimer.action.PAUSE"
        const val ACTION_RESUME = "com.rudyscoggins.intervaltimer.action.RESUME"
        const val ACTION_SKIP = "com.rudyscoggins.intervaltimer.action.SKIP"
        const val ACTION_STOP = "com.rudyscoggins.intervaltimer.action.STOP"
        const val ACTION_DISMISS_FINISHED = "com.rudyscoggins.intervaltimer.action.DISMISS_FINISHED"
        const val ACTION_UPDATE_BRO_MODE = "com.rudyscoggins.intervaltimer.action.UPDATE_BRO_MODE"

        private const val EXTRA_TIMER_JSON = "extra_timer_json"
        private const val EXTRA_BRO_MODE = "extra_bro_mode"

        private val _activeState = MutableStateFlow(ActiveTimerState())
        val activeState: StateFlow<ActiveTimerState> = _activeState.asStateFlow()

        private val codec = Json { ignoreUnknownKeys = true }

        fun start(context: Context, timer: IntervalTimer, broMode: Boolean) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TIMER_JSON, codec.encodeToString(timer))
                putExtra(EXTRA_BRO_MODE, broMode)
            }
            context.startForegroundService(intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }

        fun updateBroMode(context: Context, broMode: Boolean) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                action = ACTION_UPDATE_BRO_MODE
                putExtra(EXTRA_BRO_MODE, broMode)
            }
            context.startService(intent)
        }
    }
}
