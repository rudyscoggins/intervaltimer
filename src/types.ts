export interface TimerStep {
  phase: 'warmup' | 'exercise' | 'rest';
  duration: number; // in seconds
  label?: string;
}

export interface IntervalTimer {
  id: string;
  name: string;
  reps: number;
  warmup: number; // in seconds
  exerciseTime: number; // in seconds
  restTime: number; // in seconds
  loops: number;
  steps?: TimerStep[];
  description?: string;
}

export type TimerStatus = 'idle' | 'running' | 'paused' | 'finished';
export type TimerPhase = 'warmup' | 'exercise' | 'rest' | 'cooldown';

export interface TimerState {
  status: TimerStatus;
  phase: TimerPhase;
  currentLoop: number;
  currentRep: number;
  timeLeft: number;
}
