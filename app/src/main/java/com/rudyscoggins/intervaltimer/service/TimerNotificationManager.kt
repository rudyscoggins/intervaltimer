package com.rudyscoggins.intervaltimer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import com.rudyscoggins.intervaltimer.MainActivity
import com.rudyscoggins.intervaltimer.R
import com.rudyscoggins.intervaltimer.model.ActiveTimerState
import com.rudyscoggins.intervaltimer.model.TimerPhase
import com.rudyscoggins.intervaltimer.model.TimerStatus
import com.rudyscoggins.intervaltimer.model.formatClock
import com.rudyscoggins.intervaltimer.model.formatShortTime

class TimerNotificationManager(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        val activeChannel = NotificationChannel(
            CHANNEL_LIVE_ID,
            "Active Interval Timer",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Live countdown status shown in the status bar header and shade"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val finishedChannel = NotificationChannel(
            CHANNEL_FINISHED_ID,
            "Workout Complete",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Shown when an interval workout finishes"
            setShowBadge(true)
        }

        notificationManager.createNotificationChannel(activeChannel)
        notificationManager.createNotificationChannel(finishedChannel)
    }

    fun buildActiveNotification(state: ActiveTimerState): Notification {
        val isPaused = state.status == TimerStatus.PAUSED
        val timerName = state.timer?.name ?: "Interval Timer"
        val countdown = formatClock(state.timeLeftSeconds)
        val shortChip = shortChipText(state)

        val title = if (isPaused) {
            "PAUSED • ${state.phase.displayName.uppercase()} • $countdown"
        } else {
            "${state.phase.displayName.uppercase()} • $countdown"
        }

        val contentText = if (state.isCustomSteps) {
            val stage = state.stageLabel ?: state.phase.displayName
            "$timerName — $stage (${(state.stepIndex + 1).coerceAtMost(state.totalSteps)}/${state.totalSteps})"
        } else {
            "$timerName — Rep ${state.currentRep}/${state.totalReps} • Loop ${state.currentLoop}/${state.totalLoops}"
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_PLAYER,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_PLAYER, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (isPaused) {
            NotificationCompat.Action.Builder(
                0,
                "Resume",
                servicePendingIntent(REQ_RESUME, TimerForegroundService.ACTION_RESUME)
            ).build()
        } else {
            NotificationCompat.Action.Builder(
                0,
                "Pause",
                servicePendingIntent(REQ_PAUSE, TimerForegroundService.ACTION_PAUSE)
            ).build()
        }

        val stopAction = NotificationCompat.Action.Builder(
            0,
            "Stop",
            servicePendingIntent(REQ_STOP, TimerForegroundService.ACTION_STOP)
        ).build()

        val total = state.totalDurationSeconds.coerceAtLeast(1)
        val elapsed = state.totalElapsedSeconds.coerceIn(0, total)
        val phaseColor = when {
            isPaused -> Color.parseColor("#64748B")
            state.phase == TimerPhase.WARMUP -> Color.parseColor("#F59E0B")
            state.phase == TimerPhase.EXERCISE -> Color.parseColor("#EA580C")
            else -> Color.parseColor("#2563EB")
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_LIVE_ID)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(shortChip)
            .addAction(toggleAction)
            .addAction(stopAction)

        if (Build.VERSION.SDK_INT >= 36) {
            val progressStyle = NotificationCompat.ProgressStyle()
                .setProgress(elapsed)
                .setProgressSegments(
                    listOf(
                        NotificationCompat.ProgressStyle.Segment(total).setColor(phaseColor)
                    )
                )
            builder.setStyle(progressStyle)
        } else {
            builder.setProgress(total, elapsed, false)
        }

        return builder.build()
    }

    fun updateActiveNotification(state: ActiveTimerState) {
        notificationManager.notify(ACTIVE_NOTIFICATION_ID, buildActiveNotification(state))
    }

    fun showFinishedNotification(timerName: String) {
        val contentIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_FINISHED,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_FINISHED_ID)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle("Workout Complete!")
            .setContentText("$timerName finished")
            .setContentIntent(contentIntent)
            .setOngoing(false)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        notificationManager.notify(FINISHED_NOTIFICATION_ID, notification)
    }

    fun cancelFinishedNotification() {
        notificationManager.cancel(FINISHED_NOTIFICATION_ID)
    }

    fun canPostPromotedNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= 36) {
            notificationManager.canPostPromotedNotifications()
        } else {
            true
        }
    }

    private fun shortChipText(state: ActiveTimerState): String {
        if (state.status == TimerStatus.PAUSED) return "PAUSED"
        return "${state.phase.shortChipPrefix} ${formatShortTime(state.timeLeftSeconds)}"
    }

    private fun servicePendingIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(context, TimerForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_LIVE_ID = "interval_timer_live_v1"
        const val CHANNEL_FINISHED_ID = "interval_timer_finished_v1"
        const val ACTIVE_NOTIFICATION_ID = 1001
        const val FINISHED_NOTIFICATION_ID = 1002
        const val EXTRA_OPEN_PLAYER = "extra_open_player"

        private const val REQ_OPEN_PLAYER = 1
        private const val REQ_OPEN_FINISHED = 2
        private const val REQ_PAUSE = 3
        private const val REQ_RESUME = 4
        private const val REQ_STOP = 5
    }
}
