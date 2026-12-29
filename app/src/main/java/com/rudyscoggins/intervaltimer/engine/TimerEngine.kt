package com.rudyscoggins.intervaltimer.engine

import com.rudyscoggins.intervaltimer.model.ActiveTimerState
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import com.rudyscoggins.intervaltimer.model.TimerPhase
import com.rudyscoggins.intervaltimer.model.TimerStatus

enum class AudioCue {
    BEEP,
    TICK,
    HALFWAY,
    NEXT_EXERCISE
}

data class TickResult(
    val state: ActiveTimerState,
    val cues: List<AudioCue>
)

private data class ExecutionStep(
    val phase: TimerPhase,
    val duration: Int,
    val label: String?,
    val rep: Int,
    val loop: Int
)

class TimerEngine(private val timer: IntervalTimer) {

    private val isCustomSteps: Boolean = !timer.steps.isNullOrEmpty()
    private val plan: List<ExecutionStep> = buildExecutionPlan(timer)
    private val totalDurationSeconds: Int = plan.sumOf { it.duration }

    private var stepIndex: Int = 0
    private var timeLeftInStep: Int = plan.firstOrNull()?.duration ?: 0
    private var elapsedBeforeCurrentStep: Int = 0
    private var status: TimerStatus = if (plan.isEmpty()) TimerStatus.FINISHED else TimerStatus.RUNNING

    val currentState: ActiveTimerState
        get() = buildState()

    fun tick(): TickResult {
        if (status != TimerStatus.RUNNING) {
            return TickResult(buildState(), emptyList())
        }

        val currentStep = plan.getOrNull(stepIndex)
        if (currentStep == null) {
            status = TimerStatus.FINISHED
            return TickResult(buildState(), listOf(AudioCue.BEEP))
        }

        val cues = mutableListOf<AudioCue>()
        timeLeftInStep = (timeLeftInStep - 1).coerceAtLeast(0)

        if (timeLeftInStep > 0) {
            val halfwayPoint = currentStep.duration / 2
            if (currentStep.phase == TimerPhase.EXERCISE &&
                currentStep.duration > 1 &&
                timeLeftInStep == halfwayPoint
            ) {
                cues.add(AudioCue.HALFWAY)
            }

            if (timeLeftInStep in 1..5 && timeLeftInStep < currentStep.duration) {
                cues.add(AudioCue.TICK)
            }
        } else {
            // Current step finished; advance immediately to next step or finish
            elapsedBeforeCurrentStep += currentStep.duration
            val nextIndex = stepIndex + 1
            if (nextIndex < plan.size) {
                stepIndex = nextIndex
                val nextStep = plan[nextIndex]
                timeLeftInStep = nextStep.duration
                cues.add(
                    if (nextStep.phase == TimerPhase.EXERCISE) {
                        AudioCue.NEXT_EXERCISE
                    } else {
                        AudioCue.BEEP
                    }
                )
            } else {
                status = TimerStatus.FINISHED
                timeLeftInStep = 0
                cues.add(AudioCue.BEEP)
            }
        }

        return TickResult(buildState(), cues)
    }

    fun pause(): ActiveTimerState {
        if (status == TimerStatus.RUNNING) {
            status = TimerStatus.PAUSED
        }
        return buildState()
    }

    fun resume(): ActiveTimerState {
        if (status == TimerStatus.PAUSED) {
            status = TimerStatus.RUNNING
        }
        return buildState()
    }

    fun skipStep(): TickResult {
        if (status == TimerStatus.FINISHED || plan.isEmpty()) {
            return TickResult(buildState(), emptyList())
        }

        val currentStep = plan[stepIndex]
        elapsedBeforeCurrentStep += currentStep.duration
        val nextIndex = stepIndex + 1
        val cues = mutableListOf<AudioCue>()

        if (nextIndex < plan.size) {
            stepIndex = nextIndex
            val nextStep = plan[nextIndex]
            timeLeftInStep = nextStep.duration
            cues.add(
                if (nextStep.phase == TimerPhase.EXERCISE) {
                    AudioCue.NEXT_EXERCISE
                } else {
                    AudioCue.BEEP
                }
            )
        } else {
            timeLeftInStep = 0
            status = TimerStatus.FINISHED
            cues.add(AudioCue.BEEP)
        }

        return TickResult(buildState(), cues)
    }

    private fun buildState(): ActiveTimerState {
        val currentStep = plan.getOrNull(stepIndex)
        val nextStep = plan.getOrNull(stepIndex + 1)
        val elapsedInCurrent = if (currentStep != null && status != TimerStatus.FINISHED) {
            (currentStep.duration - timeLeftInStep).coerceIn(0, currentStep.duration)
        } else {
            0
        }
        val totalElapsed = (elapsedBeforeCurrentStep + elapsedInCurrent).coerceIn(0, totalDurationSeconds)

        val nextStageLabel = nextStep?.let { step ->
            step.label ?: step.phase.displayName
        }

        return ActiveTimerState(
            timer = timer,
            status = status,
            phase = currentStep?.phase ?: TimerPhase.EXERCISE,
            timeLeftSeconds = if (status == TimerStatus.FINISHED) 0 else timeLeftInStep,
            phaseDurationSeconds = currentStep?.duration ?: 0,
            totalElapsedSeconds = totalElapsed,
            totalDurationSeconds = totalDurationSeconds,
            currentRep = currentStep?.rep ?: timer.reps,
            totalReps = timer.reps.coerceAtLeast(1),
            currentLoop = currentStep?.loop ?: timer.loops,
            totalLoops = timer.loops.coerceAtLeast(1),
            stepIndex = stepIndex,
            totalSteps = plan.size,
            isCustomSteps = isCustomSteps,
            stageLabel = currentStep?.label ?: currentStep?.phase?.displayName,
            nextStageLabel = nextStageLabel
        )
    }

    companion object {
        private fun buildExecutionPlan(timer: IntervalTimer): List<ExecutionStep> {
            val customSteps = timer.steps
            if (!customSteps.isNullOrEmpty()) {
                return customSteps
                    .filter { it.duration > 0 }
                    .map { step ->
                        ExecutionStep(
                            phase = step.phase,
                            duration = step.duration,
                            label = step.label,
                            rep = 1,
                            loop = 1
                        )
                    }
            }

            return buildList {
                if (timer.warmup > 0) {
                    add(
                        ExecutionStep(
                            phase = TimerPhase.WARMUP,
                            duration = timer.warmup,
                            label = "Warmup",
                            rep = 1,
                            loop = 1
                        )
                    )
                }

                val loops = timer.loops.coerceAtLeast(0)
                val reps = timer.reps.coerceAtLeast(0)
                for (loop in 1..loops) {
                    for (rep in 1..reps) {
                        if (timer.exerciseTime > 0) {
                            add(
                                ExecutionStep(
                                    phase = TimerPhase.EXERCISE,
                                    duration = timer.exerciseTime,
                                    label = "Exercise",
                                    rep = rep,
                                    loop = loop
                                )
                            )
                        }

                        val isLastRep = rep == reps
                        val isLastLoop = loop == loops
                        if (!(isLastRep && isLastLoop) && timer.restTime > 0) {
                            add(
                                ExecutionStep(
                                    phase = TimerPhase.REST,
                                    duration = timer.restTime,
                                    label = "Rest",
                                    rep = rep,
                                    loop = loop
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
