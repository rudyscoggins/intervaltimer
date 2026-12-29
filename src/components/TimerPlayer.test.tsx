import { render, screen, act } from '@testing-library/react';
import TimerPlayer from './TimerPlayer';
import { IntervalTimer } from '@/types';
import * as audioUtils from '@/utils/audio';

jest.mock('@/utils/audio', () => ({
  playBeep: jest.fn(),
  playTick: jest.fn(),
  playDing: jest.fn(),
  playHalfway: jest.fn(),
  playNextExercise: jest.fn(),
}));

jest.useFakeTimers();

const mockTimer: IntervalTimer = {
  id: 'test-1',
  name: 'Test Timer',
  reps: 2,
  warmup: 5,
  exerciseTime: 5,
  restTime: 3,
  loops: 1,
};

describe('TimerPlayer', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('starts with warmup phase and correct time', () => {
    render(<TimerPlayer timer={mockTimer} broMode={false} onClose={() => {}} />);
    expect(screen.getByText(/warmup/i)).toBeInTheDocument();
    expect(screen.getByText('5')).toBeInTheDocument();
    // It should NOT tick at 5 because it just started
    expect(audioUtils.playTick).not.toHaveBeenCalled();
  });

  it('switches to exercise phase after warmup and plays ding', () => {
    render(<TimerPlayer timer={mockTimer} broMode={false} onClose={() => {}} />);
    
    // Warmup is 5s. 
    // Ticks at 4, 3, 2, 1.
    for (let i = 0; i < 5; i++) {
      act(() => {
        jest.advanceTimersByTime(1000);
      });
    }

    expect(screen.getByText(/exercise/i)).toBeInTheDocument();
    expect(screen.getByText('5')).toBeInTheDocument();
    expect(audioUtils.playTick).toHaveBeenCalledTimes(4);
    expect(audioUtils.playNextExercise).toHaveBeenCalledTimes(1); // One ding for starting exercise
  });

  it('plays ding at halfway point of exercise', () => {
    render(<TimerPlayer timer={mockTimer} broMode={false} onClose={() => {}} />);
    
    // Fast forward through warmup (5s)
    for (let i = 0; i < 5; i++) {
      act(() => {
        jest.advanceTimersByTime(1000);
      });
    }

    // Now in exercise (5s). playNextExercise count should be 1 (transition).
    expect(audioUtils.playNextExercise).toHaveBeenCalledTimes(1);

    // Now advance to halfway point (timeLeft = 2)
    // floor(5/2) = 2.
    act(() => {
      jest.advanceTimersByTime(1000); // timeLeft 4
      jest.advanceTimersByTime(1000); // timeLeft 3
      jest.advanceTimersByTime(1000); // timeLeft 2
    });

    expect(audioUtils.playHalfway).toHaveBeenCalledTimes(1);
  });

  it('completes the workout after all reps (skipping final rest)', () => {
    render(<TimerPlayer timer={mockTimer} broMode={false} onClose={() => {}} />);
    
    // Total time with skipped final rest: 
    // 5s warmup 
    // + 5s exercise (rep 1)
    // + 3s rest (rep 1)
    // + 5s exercise (rep 2)
    // = 18s
    for (let i = 0; i < 18; i++) {
      act(() => {
        jest.advanceTimersByTime(1000);
      });
    }

    expect(screen.getByText(/workout complete/i)).toBeInTheDocument();
  });

  it('plays custom step flow in sequence and completes', () => {
    const customTimer: IntervalTimer = {
      id: 'custom-1',
      name: 'Custom Flow',
      reps: 1,
      warmup: 0,
      exerciseTime: 4,
      restTime: 2,
      loops: 1,
      steps: [
        { phase: 'exercise', duration: 4, label: 'Hold 1' },
        { phase: 'rest', duration: 2, label: 'Rest' },
        { phase: 'exercise', duration: 3, label: 'Hold 2' },
      ],
    };

    render(<TimerPlayer timer={customTimer} broMode={false} onClose={() => {}} />);

    expect(screen.getByText('1 / 3')).toBeInTheDocument();
    expect(screen.getByText('Hold 1')).toBeInTheDocument();

    // Advance 4s -> transitions to Rest (2s)
    for (let i = 0; i < 4; i++) {
      act(() => {
        jest.advanceTimersByTime(1000);
      });
    }
    expect(screen.getByText('2 / 3')).toBeInTheDocument();
    expect(audioUtils.playBeep).toHaveBeenCalledTimes(1);

    // Advance 2s -> transitions to Hold 2 (3s)
    for (let i = 0; i < 2; i++) {
      act(() => {
        jest.advanceTimersByTime(1000);
      });
    }
    expect(screen.getByText('3 / 3')).toBeInTheDocument();
    expect(screen.getByText('Hold 2')).toBeInTheDocument();
    expect(audioUtils.playNextExercise).toHaveBeenCalledTimes(1);

    // Advance 3s -> completes workout
    for (let i = 0; i < 3; i++) {
      act(() => {
        jest.advanceTimersByTime(1000);
      });
    }
    expect(screen.getByText(/workout complete/i)).toBeInTheDocument();
  });
});
