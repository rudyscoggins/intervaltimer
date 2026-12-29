package com.rudyscoggins.intervaltimer.engine

import com.rudyscoggins.intervaltimer.data.DefaultPresets
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import com.rudyscoggins.intervaltimer.model.TimerPhase
import com.rudyscoggins.intervaltimer.model.TimerStatus
import com.rudyscoggins.intervaltimer.model.TimerStep
import com.rudyscoggins.intervaltimer.model.calculateTotalTime
import com.rudyscoggins.intervaltimer.model.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {

    private val standardTimer = IntervalTimer(
        id = "test-1",
        name = "Test Timer",
        reps = 2,
        warmup = 5,
        exerciseTime = 5,
        restTime = 3,
        loops = 1
    )

    @Test
    fun startsWithWarmupAndDoesNotTickInitially() {
        val engine = TimerEngine(standardTimer)
        val state = engine.currentState

        assertEquals(TimerStatus.RUNNING, state.status)
        assertEquals(TimerPhase.WARMUP, state.phase)
        assertEquals(5, state.timeLeftSeconds)
        assertEquals(18, state.totalDurationSeconds)
        assertEquals(0, state.totalElapsedSeconds)
    }

    @Test
    fun switchesToExerciseAfterWarmupWithTicksAndNextExerciseCue() {
        val engine = TimerEngine(standardTimer)
        val collectedCues = mutableListOf<AudioCue>()

        repeat(5) {
            collectedCues.addAll(engine.tick().cues)
        }

        val state = engine.currentState
        assertEquals(TimerPhase.EXERCISE, state.phase)
        assertEquals(5, state.timeLeftSeconds)
        assertEquals(4, collectedCues.count { it == AudioCue.TICK })
        assertEquals(1, collectedCues.count { it == AudioCue.NEXT_EXERCISE })
    }

    @Test
    fun emitsHalfwayCueOnlyDuringExercisePhase() {
        val engine = TimerEngine(standardTimer)

        // Advance through 5s warmup
        val warmupCues = mutableListOf<AudioCue>()
        repeat(5) { warmupCues.addAll(engine.tick().cues) }
        assertFalse(warmupCues.contains(AudioCue.HALFWAY))

        // Exercise is 5s -> halfway = 5 / 2 = 2
        val t1 = engine.tick() // timeLeft = 4
        assertFalse(t1.cues.contains(AudioCue.HALFWAY))
        val t2 = engine.tick() // timeLeft = 3
        assertFalse(t2.cues.contains(AudioCue.HALFWAY))
        val t3 = engine.tick() // timeLeft = 2
        assertTrue(t3.cues.contains(AudioCue.HALFWAY))
    }

    @Test
    fun completesWorkoutAfterAllRepsSkippingFinalRest() {
        val engine = TimerEngine(standardTimer)
        // 5 warmup + 5 exercise + 3 rest + 5 exercise = 18s total
        var lastResult: TickResult? = null
        repeat(18) {
            lastResult = engine.tick()
        }

        assertEquals(TimerStatus.FINISHED, engine.currentState.status)
        assertEquals(0, engine.currentState.timeLeftSeconds)
        assertEquals(18, engine.currentState.totalElapsedSeconds)
        assertTrue(lastResult!!.cues.contains(AudioCue.BEEP))
    }

    @Test
    fun skipsRestWhenRestTimeIsZero() {
        val noRestTimer = IntervalTimer(
            id = "no-rest",
            name = "No Rest",
            reps = 2,
            warmup = 0,
            exerciseTime = 2,
            restTime = 0,
            loops = 2
        )
        val engine = TimerEngine(noRestTimer)
        assertEquals(8, engine.currentState.totalDurationSeconds)

        repeat(2) { engine.tick() }
        assertEquals(TimerPhase.EXERCISE, engine.currentState.phase)
        assertEquals(2, engine.currentState.currentRep)
        assertEquals(1, engine.currentState.currentLoop)

        repeat(2) { engine.tick() }
        assertEquals(TimerPhase.EXERCISE, engine.currentState.phase)
        assertEquals(1, engine.currentState.currentRep)
        assertEquals(2, engine.currentState.currentLoop)
    }

    @Test
    fun playsCustomStepFlowSequentiallyAndCompletes() {
        val customTimer = IntervalTimer(
            id = "custom-1",
            name = "Custom Flow",
            steps = listOf(
                TimerStep(TimerPhase.EXERCISE, 4, "Hold 1"),
                TimerStep(TimerPhase.REST, 2, "Rest"),
                TimerStep(TimerPhase.EXERCISE, 3, "Hold 2")
            )
        )
        val engine = TimerEngine(customTimer)

        assertEquals(0, engine.currentState.stepIndex)
        assertEquals(3, engine.currentState.totalSteps)
        assertEquals("Hold 1", engine.currentState.stageLabel)
        assertEquals("Rest", engine.currentState.nextStageLabel)

        val cuesToRest = mutableListOf<AudioCue>()
        repeat(4) { cuesToRest.addAll(engine.tick().cues) }
        assertEquals(1, engine.currentState.stepIndex)
        assertEquals(TimerPhase.REST, engine.currentState.phase)
        assertTrue(cuesToRest.contains(AudioCue.BEEP))

        val cuesToHold2 = mutableListOf<AudioCue>()
        repeat(2) { cuesToHold2.addAll(engine.tick().cues) }
        assertEquals(2, engine.currentState.stepIndex)
        assertEquals("Hold 2", engine.currentState.stageLabel)
        assertTrue(cuesToHold2.contains(AudioCue.NEXT_EXERCISE))

        repeat(3) { engine.tick() }
        assertEquals(TimerStatus.FINISHED, engine.currentState.status)
    }

    @Test
    fun shoulderPtPresetMatchesExpectedStepsAndDuration() {
        val preset = DefaultPresets.NOV_2026_SHOULDER_PT
        val steps = preset.steps!!
        assertEquals(45, steps.size)
        // 90 + 10 + 90 + 10 + 10*(5+5) + 10 + 10*(5+5) = 200 + 100 + 10 + 100 = 410s
        assertEquals(410, calculateTotalTime(preset))
        assertEquals("6m 50s", formatDuration(calculateTotalTime(preset)))
    }

    @Test
    fun pauseResumeAndSkipWorkDeterministically() {
        val engine = TimerEngine(standardTimer)
        engine.tick() // warmup 4s left
        engine.pause()
        assertEquals(TimerStatus.PAUSED, engine.currentState.status)

        val pausedTick = engine.tick()
        assertEquals(4, pausedTick.state.timeLeftSeconds)
        assertTrue(pausedTick.cues.isEmpty())

        engine.resume()
        assertEquals(TimerStatus.RUNNING, engine.currentState.status)

        val skipped = engine.skipStep()
        assertEquals(TimerPhase.EXERCISE, skipped.state.phase)
        assertEquals(5, skipped.state.timeLeftSeconds)
        assertEquals(5, skipped.state.totalElapsedSeconds)
        assertTrue(skipped.cues.contains(AudioCue.NEXT_EXERCISE))
    }
}
