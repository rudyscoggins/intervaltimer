package com.rudyscoggins.intervaltimer.model

import kotlinx.serialization.Serializable

@Serializable
enum class TimerPhase {
    WARMUP,
    EXERCISE,
    REST;

    val displayName: String
        get() = when (this) {
            WARMUP -> "Warmup"
            EXERCISE -> "Exercise"
            REST -> "Rest"
        }

    val shortChipPrefix: String
        get() = when (this) {
            WARMUP -> "WM"
            EXERCISE -> "EX"
            REST -> "RS"
        }
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    FINISHED
}

@Serializable
data class TimerStep(
    val phase: TimerPhase,
    val duration: Int,
    val label: String? = null
)

@Serializable
data class IntervalTimer(
    val id: String,
    val name: String,
    val reps: Int = 1,
    val warmup: Int = 0,
    val exerciseTime: Int = 30,
    val restTime: Int = 10,
    val loops: Int = 1,
    val steps: List<TimerStep>? = null,
    val description: String? = null,
    val presetVersion: Int? = null
)

data class ActiveTimerState(
    val timer: IntervalTimer? = null,
    val status: TimerStatus = TimerStatus.IDLE,
    val phase: TimerPhase = TimerPhase.EXERCISE,
    val timeLeftSeconds: Int = 0,
    val phaseDurationSeconds: Int = 0,
    val totalElapsedSeconds: Int = 0,
    val totalDurationSeconds: Int = 0,
    val currentRep: Int = 1,
    val totalReps: Int = 1,
    val currentLoop: Int = 1,
    val totalLoops: Int = 1,
    val stepIndex: Int = 0,
    val totalSteps: Int = 0,
    val isCustomSteps: Boolean = false,
    val stageLabel: String? = null,
    val nextStageLabel: String? = null
)

fun calculateTotalTime(timer: IntervalTimer): Int {
    val customSteps = timer.steps
    if (!customSteps.isNullOrEmpty()) {
        return customSteps.sumOf { it.duration.coerceAtLeast(0) }
    }
    val totalSets = timer.reps.coerceAtLeast(0) * timer.loops.coerceAtLeast(0)
    if (totalSets == 0) return timer.warmup.coerceAtLeast(0)

    val totalExercise = timer.exerciseTime.coerceAtLeast(0) * totalSets
    val totalRest = timer.restTime.coerceAtLeast(0) * (totalSets - 1)
    return timer.warmup.coerceAtLeast(0) + totalExercise + totalRest.coerceAtLeast(0)
}

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return when {
        mins == 0 -> "${secs}s"
        secs == 0 -> "${mins}m"
        else -> "${mins}m ${secs}s"
    }
}

fun formatCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return if (mins > 0) {
        "%d:%02d".format(mins, secs)
    } else {
        secs.toString()
    }
}

fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}

fun formatShortTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return if (mins > 0) {
        "%d:%02d".format(mins, secs)
    } else {
        "${secs}s"
    }
}
