package com.rudyscoggins.intervaltimer.data

import com.rudyscoggins.intervaltimer.model.IntervalTimer
import com.rudyscoggins.intervaltimer.model.TimerPhase
import com.rudyscoggins.intervaltimer.model.TimerStep

object DefaultPresets {
    private fun buildLoopSteps(
        loopName: String,
        count: Int,
        exerciseSeconds: Int,
        restSeconds: Int
    ): List<TimerStep> = buildList {
        for (i in 1..count) {
            add(TimerStep(TimerPhase.EXERCISE, exerciseSeconds, "$loopName ($i/$count)"))
            add(TimerStep(TimerPhase.REST, restSeconds, "$loopName ($i/$count)"))
        }
    }

    private val shoulderPtSteps: List<TimerStep> = buildList {
        add(TimerStep(TimerPhase.EXERCISE, 90, "Hold 1"))
        add(TimerStep(TimerPhase.REST, 10, "Rest"))
        add(TimerStep(TimerPhase.EXERCISE, 90, "Hold 2"))
        add(TimerStep(TimerPhase.REST, 10, "Rest"))
        addAll(buildLoopSteps("Loop 1", 10, 5, 5))
        add(TimerStep(TimerPhase.REST, 10, "Rest Between Loops"))
        addAll(buildLoopSteps("Loop 2", 10, 5, 5))
    }

    val NOV_2026_SHOULDER_PT = IntervalTimer(
        id = "nov-2026-shoulder-pt",
        name = "Nov 2026 Shoulder PT",
        reps = 1,
        warmup = 0,
        exerciseTime = 90,
        restTime = 10,
        loops = 1,
        steps = shoulderPtSteps,
        description = "2×90s exercise (10s rest) + 10×(5s/5s) + 10s rest + 10×(5s/5s)",
        presetVersion = 1
    )

    val ALL: List<IntervalTimer> = listOf(NOV_2026_SHOULDER_PT)
}
