package com.rudyscoggins.intervaltimer.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rudyscoggins.intervaltimer.model.ActiveTimerState
import com.rudyscoggins.intervaltimer.model.TimerPhase
import com.rudyscoggins.intervaltimer.model.TimerStatus
import com.rudyscoggins.intervaltimer.model.formatClock
import com.rudyscoggins.intervaltimer.model.formatCountdown
import com.rudyscoggins.intervaltimer.ui.theme.PhaseColors

@Composable
fun TimerPlayerScreen(
    state: ActiveTimerState,
    onTogglePauseResume: () -> Unit,
    onSkipStep: () -> Unit,
    onCloseAndStop: () -> Unit,
    onBackToList: () -> Unit
) {
    val context = LocalContext.current
    val isFinished = state.status == TimerStatus.FINISHED

    DisposableEffect(isFinished) {
        val window = (context as? Activity)?.window
        if (!isFinished) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val targetBg = when {
        isFinished -> PhaseColors.FinishedBgLight
        state.phase == TimerPhase.WARMUP -> PhaseColors.WarmupBgLight
        state.phase == TimerPhase.EXERCISE -> PhaseColors.ExerciseBgLight
        else -> PhaseColors.RestBgLight
    }
    val targetFg = when {
        isFinished -> PhaseColors.FinishedFgLight
        state.phase == TimerPhase.WARMUP -> PhaseColors.WarmupFgLight
        state.phase == TimerPhase.EXERCISE -> PhaseColors.ExerciseFgLight
        else -> PhaseColors.RestFgLight
    }
    val targetAccent = when {
        isFinished -> PhaseColors.FinishedAccent
        state.phase == TimerPhase.WARMUP -> PhaseColors.WarmupAccent
        state.phase == TimerPhase.EXERCISE -> PhaseColors.ExerciseAccent
        else -> PhaseColors.RestAccent
    }

    val animatedBg by animateColorAsState(targetValue = targetBg, label = "phaseBg")
    val animatedFg by animateColorAsState(targetValue = targetFg, label = "phaseFg")

    val phaseProgress = if (state.phaseDurationSeconds > 0 && !isFinished) {
        (state.phaseDurationSeconds - state.timeLeftSeconds).toFloat() / state.phaseDurationSeconds.toFloat()
    } else {
        1f
    }.coerceIn(0f, 1f)

    val totalProgress = if (state.totalDurationSeconds > 0 && !isFinished) {
        state.totalElapsedSeconds.toFloat() / state.totalDurationSeconds.toFloat()
    } else {
        1f
    }.coerceIn(0f, 1f)

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.timer?.name ?: "Interval Timer",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!isFinished) {
                    LinearProgressIndicator(
                        progress = { totalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = targetAccent
                    )
                    Text(
                        text = "${formatClock(state.totalElapsedSeconds)} / ${formatClock(state.totalDurationSeconds)} total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Surface(
                    color = animatedBg,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = when {
                                isFinished -> "WORKOUT COMPLETE!"
                                state.status == TimerStatus.PAUSED -> "PAUSED • ${state.phase.displayName.uppercase()}"
                                else -> state.phase.displayName.uppercase()
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = animatedFg,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = formatCountdown(state.timeLeftSeconds),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 96.sp,
                                fontWeight = FontWeight.Black,
                                fontFeatureSettings = "tnum"
                            ),
                            color = animatedFg,
                            textAlign = TextAlign.Center
                        )

                        if (!isFinished) {
                            LinearProgressIndicator(
                                progress = { phaseProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                color = targetAccent,
                                trackColor = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                }

                if (state.isCustomSteps) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfoBox(
                            label = "STEP",
                            value = "${(state.stepIndex + 1).coerceAtMost(state.totalSteps)} / ${state.totalSteps}",
                            modifier = Modifier.weight(1f)
                        )
                        InfoBox(
                            label = "STAGE",
                            value = state.stageLabel ?: state.phase.displayName,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfoBox(
                            label = "REP",
                            value = "${state.currentRep} / ${state.totalReps}",
                            modifier = Modifier.weight(1f)
                        )
                        InfoBox(
                            label = "LOOP",
                            value = "${state.currentLoop} / ${state.totalLoops}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!isFinished && !state.nextStageLabel.isNullOrBlank()) {
                    Text(
                        text = "Up next: ${state.nextStageLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isFinished) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onTogglePauseResume,
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.status == TimerStatus.RUNNING) {
                                    Color(0xFFD97706)
                                } else {
                                    Color(0xFF16A34A)
                                }
                            )
                        ) {
                            Icon(
                                imageVector = if (state.status == TimerStatus.RUNNING) {
                                    Icons.Default.Pause
                                } else {
                                    Icons.Default.PlayArrow
                                },
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state.status == TimerStatus.RUNNING) "PAUSE" else "RESUME",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onSkipStep,
                            modifier = Modifier.height(60.dp)
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Skip step")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBackToList,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Text("MINIMIZE")
                        }
                        OutlinedButton(
                            onClick = onCloseAndStop,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Text(
                                text = "QUIT",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onCloseAndStop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                    ) {
                        Text(
                            text = "DONE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
