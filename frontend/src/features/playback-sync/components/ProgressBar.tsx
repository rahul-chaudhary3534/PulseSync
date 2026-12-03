import { useState } from 'react';
import { formatPlaybackTime } from '../utils/playbackHelpers';

interface ProgressBarProps {
  currentTime: number;
  duration: number;
  canSeek: boolean;
  onSeek: (seconds: number) => void;
}

export function ProgressBar({ currentTime, duration, canSeek, onSeek }: ProgressBarProps) {
  const [draggingValue, setDraggingValue] = useState<number | null>(null);
  const effectiveDuration = duration > 0 ? duration : 100;
  const displayedTime = draggingValue ?? currentTime;
  const percentage = Math.min(100, Math.max(0, (displayedTime / effectiveDuration) * 100));

  return (
    <div className="space-y-1.5">
      <div className="relative flex items-center">
        <div className="h-1.5 w-full overflow-hidden rounded-full bg-zinc-800">
          <div
            className="h-full rounded-full bg-gradient-to-r from-emerald-400 to-teal-400 transition-[width] duration-150"
            style={{ width: `${percentage}%` }}
          />
        </div>
        <input
          type="range"
          aria-label="Playback seek bar"
          min={0}
          max={effectiveDuration}
          step={0.5}
          value={Math.min(displayedTime, effectiveDuration)}
          disabled={!canSeek || duration <= 0}
          onChange={(e) => setDraggingValue(Number(e.target.value))}
          onMouseUp={() => {
            if (draggingValue !== null) {
              onSeek(draggingValue);
              setDraggingValue(null);
            }
          }}
          onTouchEnd={() => {
            if (draggingValue !== null) {
              onSeek(draggingValue);
              setDraggingValue(null);
            }
          }}
          onKeyUp={() => {
            if (draggingValue !== null) {
              onSeek(draggingValue);
              setDraggingValue(null);
            }
          }}
          className={`absolute inset-0 h-full w-full opacity-0 ${canSeek ? 'cursor-pointer' : 'cursor-not-allowed'}`}
        />
      </div>

      <div className="flex items-center justify-between font-mono text-[11px] text-zinc-400">
        <span>{formatPlaybackTime(displayedTime)}</span>
        <span>{formatPlaybackTime(duration)}</span>
      </div>
    </div>
  );
}
