'use client';

import { useState, useEffect, useCallback } from 'react';
import { IntervalTimer, TimerStatus, TimerPhase } from '@/types';
import { playBeep, playTick, playDing, playHalfway, playNextExercise } from '@/utils/audio';

interface TimerPlayerProps {
  timer: IntervalTimer;
  broMode: boolean;
  onClose: () => void;
}

export default function TimerPlayer({ timer, broMode, onClose }: TimerPlayerProps) {
  const customSteps = timer.steps && timer.steps.length > 0 ? timer.steps : null;
  const [status, setStatus] = useState<TimerStatus>('running');
  const [stepIndex, setStepIndex] = useState(0);
  const [phase, setPhase] = useState<TimerPhase>(
    customSteps ? customSteps[0].phase : (timer.warmup > 0 ? 'warmup' : 'exercise')
  );
  const [currentLoop, setCurrentLoop] = useState(1);
  const [currentRep, setCurrentRep] = useState(1);
  const [timeLeft, setTimeLeft] = useState(
    customSteps ? customSteps[0].duration : (timer.warmup > 0 ? timer.warmup : timer.exerciseTime)
  );

  const handleNextPhase = useCallback(() => {
    if (customSteps) {
      const nextIndex = stepIndex + 1;
      if (nextIndex < customSteps.length) {
        const nextStep = customSteps[nextIndex];
        if (nextStep.phase === 'exercise') {
          playNextExercise(broMode);
        } else {
          playBeep();
        }
        setStepIndex(nextIndex);
        setPhase(nextStep.phase);
        setTimeLeft(nextStep.duration);
      } else {
        playBeep();
        setStatus('finished');
      }
      return;
    }

    if (phase === 'warmup') {
      playNextExercise(broMode);
      setPhase('exercise');
      setTimeLeft(timer.exerciseTime);
    } else if (phase === 'exercise') {
      const isLastRep = currentRep === timer.reps;
      const isLastLoop = currentLoop === timer.loops;

      if (isLastRep && isLastLoop) {
        playBeep();
        setStatus('finished');
      } else if (timer.restTime > 0) {
        playBeep();
        setPhase('rest');
        setTimeLeft(timer.restTime);
      } else {
        // Skip rest if restTime is 0 and it's not the final rep/loop
        if (currentRep < timer.reps) {
          playNextExercise(broMode);
          setCurrentRep((r) => r + 1);
          setPhase('exercise');
          setTimeLeft(timer.exerciseTime);
        } else if (currentLoop < timer.loops) {
          playNextExercise(broMode);
          setCurrentLoop((l) => l + 1);
          setCurrentRep(1);
          setPhase('exercise');
          setTimeLeft(timer.exerciseTime);
        }
      }
    } else {
      // End of rest
      if (currentRep < timer.reps) {
        playNextExercise(broMode);
        setCurrentRep((r) => r + 1);
        setPhase('exercise');
        setTimeLeft(timer.exerciseTime);
      } else if (currentLoop < timer.loops) {
        playNextExercise(broMode);
        setCurrentLoop((l) => l + 1);
        setCurrentRep(1);
        setPhase('exercise');
        setTimeLeft(timer.exerciseTime);
      } else {
        playBeep();
        setStatus('finished');
      }
    }
  }, [phase, currentRep, currentLoop, timer, broMode, customSteps, stepIndex]);

  useEffect(() => {
    let interval: NodeJS.Timeout;

    if (status === 'running' && timeLeft > 0) {
      const totalPhaseTime = customSteps
        ? customSteps[stepIndex].duration
        : (phase === 'warmup' ? timer.warmup : (phase === 'exercise' ? timer.exerciseTime : timer.restTime));
      const halfwayPoint = Math.floor(totalPhaseTime / 2);

      if (phase === 'exercise' && timeLeft === halfwayPoint && totalPhaseTime > 1) {
        playHalfway(broMode);
      }

      if (timeLeft <= 5 && timeLeft < totalPhaseTime) {
        playTick();
      }
      interval = setInterval(() => {
        setTimeLeft((prev) => prev - 1);
      }, 1000);
    } else if (status === 'running' && timeLeft === 0) {
      handleNextPhase();
    }

    return () => clearInterval(interval);
  }, [status, timeLeft, handleNextPhase, phase, timer, customSteps, stepIndex]);

  const togglePause = () => {
    setStatus((prev) => (prev === 'running' ? 'paused' : 'running'));
  };

  const getPhaseColor = () => {
    if (status === 'finished') return 'bg-green-100 text-green-800';
    if (phase === 'warmup') return 'bg-yellow-100 text-yellow-800';
    return phase === 'exercise' ? 'bg-orange-100 text-orange-800' : 'bg-blue-100 text-blue-800';
  };

  return (
    <div className="fixed inset-0 bg-white z-50 flex flex-col items-center justify-center p-6">
      <div className="w-full max-w-md space-y-8 text-center">
        <h2 className="text-3xl font-bold text-gray-900">{timer.name}</h2>
        
        <div className={`rounded-2xl p-8 ${getPhaseColor()} transition-colors duration-500`}>
          <p className="text-xl font-medium uppercase tracking-widest mb-2">
            {status === 'finished' ? 'Workout Complete!' : phase}
          </p>
          <p className="text-8xl font-black tabular-nums">
            {timeLeft}
          </p>
        </div>

        {customSteps ? (
          <div className="grid grid-cols-2 gap-4 text-gray-600">
            <div className="bg-gray-100 p-4 rounded-xl">
              <p className="text-sm uppercase">Step</p>
              <p className="text-2xl font-bold">{stepIndex + 1} / {customSteps.length}</p>
            </div>
            <div className="bg-gray-100 p-4 rounded-xl">
              <p className="text-sm uppercase">Stage</p>
              <p className="text-lg font-bold truncate">{customSteps[stepIndex].label || phase}</p>
            </div>
          </div>
        ) : (
          <div className="grid grid-cols-2 gap-4 text-gray-600">
            <div className="bg-gray-100 p-4 rounded-xl">
              <p className="text-sm uppercase">Rep</p>
              <p className="text-2xl font-bold">{currentRep} / {timer.reps}</p>
            </div>
            <div className="bg-gray-100 p-4 rounded-xl">
              <p className="text-sm uppercase">Loop</p>
              <p className="text-2xl font-bold">{currentLoop} / {timer.loops}</p>
            </div>
          </div>
        )}

        <div className="flex space-x-4">
          {status !== 'finished' && (
            <button
              onClick={togglePause}
              className={`flex-1 py-4 rounded-xl text-xl font-bold text-white shadow-lg transition transform active:scale-95 ${
                status === 'running' ? 'bg-yellow-500' : 'bg-green-600'
              }`}
            >
              {status === 'running' ? 'PAUSE' : 'RESUME'}
            </button>
          )}
          <button
            onClick={onClose}
            className="flex-1 py-4 rounded-xl text-xl font-bold bg-gray-200 text-gray-800 hover:bg-gray-300 transition transform active:scale-95"
          >
            {status === 'finished' ? 'DONE' : 'QUIT'}
          </button>
        </div>
      </div>
    </div>
  );
}
