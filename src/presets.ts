import { IntervalTimer, TimerStep } from '@/types';

const buildLoopSteps = (loopName: string, count: number, exerciseSeconds: number, restSeconds: number): TimerStep[] => {
  const steps: TimerStep[] = [];
  for (let i = 1; i <= count; i++) {
    steps.push({ phase: 'exercise', duration: exerciseSeconds, label: `${loopName} (${i}/${count})` });
    steps.push({ phase: 'rest', duration: restSeconds, label: `${loopName} (${i}/${count})` });
  }
  return steps;
};

const shoulderPtSteps: TimerStep[] = [
  { phase: 'exercise', duration: 90, label: 'Hold 1' },
  { phase: 'rest', duration: 10, label: 'Rest' },
  { phase: 'exercise', duration: 90, label: 'Hold 2' },
  { phase: 'rest', duration: 10, label: 'Rest' },
  ...buildLoopSteps('Loop 1', 10, 5, 5),
  { phase: 'rest', duration: 10, label: 'Rest Between Loops' },
  ...buildLoopSteps('Loop 2', 10, 5, 5),
];

export const DEFAULT_TIMERS: IntervalTimer[] = [
  {
    id: 'nov-2026-shoulder-pt',
    name: 'Nov 2026 Shoulder PT',
    reps: 1,
    warmup: 0,
    exerciseTime: 90,
    restTime: 10,
    loops: 1,
    steps: shoulderPtSteps,
    description: '2×90s exercise (10s rest) + 10×(5s/5s) + 10s rest + 10×(5s/5s)',
  },
];
