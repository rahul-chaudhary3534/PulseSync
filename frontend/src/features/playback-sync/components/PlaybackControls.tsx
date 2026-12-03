import { Lock, Pause, Play, RotateCcw, RotateCw } from 'lucide-react';

interface PlaybackControlsProps {
  isPlaying: boolean;
  canControl: boolean;
  disabled: boolean;
  currentTime: number;
  duration: number;
  onTogglePlayPause: () => void;
  onSeekOffset: (deltaSeconds: number) => void;
}

export function PlaybackControls({
  isPlaying,
  canControl,
  disabled,
  currentTime,
  duration,
  onTogglePlayPause,
  onSeekOffset,
}: PlaybackControlsProps) {
  const locked = !canControl || disabled;

  return (
    <div className="flex items-center gap-3">
      <button
        type="button"
        disabled={locked || currentTime <= 0}
        onClick={() => onSeekOffset(-10)}
        title={canControl ? 'Seek back 10s' : 'Host or DJ required'}
        aria-label="Seek back 10 seconds"
        className="rounded-xl border border-zinc-800 bg-zinc-950 p-2.5 text-zinc-300 transition hover:border-zinc-700 hover:text-white disabled:cursor-not-allowed disabled:opacity-40"
      >
        <RotateCcw className="h-4 w-4" />
      </button>

      <button
        type="button"
        disabled={locked}
        onClick={onTogglePlayPause}
        aria-label={isPlaying ? 'Pause playback' : 'Play playback'}
        title={canControl ? (isPlaying ? 'Pause for everyone' : 'Play for everyone') : 'Host or DJ required'}
        className="inline-flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-r from-emerald-500 to-teal-400 text-zinc-950 shadow-lg shadow-emerald-500/20 transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-40"
      >
        {isPlaying ? <Pause className="h-5 w-5 fill-current" /> : <Play className="h-5 w-5 fill-current ml-0.5" />}
      </button>

      <button
        type="button"
        disabled={locked || (duration > 0 && currentTime >= duration)}
        onClick={() => onSeekOffset(10)}
        title={canControl ? 'Seek forward 10s' : 'Host or DJ required'}
        aria-label="Seek forward 10 seconds"
        className="rounded-xl border border-zinc-800 bg-zinc-950 p-2.5 text-zinc-300 transition hover:border-zinc-700 hover:text-white disabled:cursor-not-allowed disabled:opacity-40"
      >
        <RotateCw className="h-4 w-4" />
      </button>

      {!canControl && (
        <span className="inline-flex items-center gap-1 rounded-full border border-zinc-800 bg-zinc-950 px-2.5 py-1 text-[11px] font-medium text-zinc-400">
          <Lock className="h-3 w-3 text-zinc-500" />
          Listener Mode
        </span>
      )}
    </div>
  );
}
