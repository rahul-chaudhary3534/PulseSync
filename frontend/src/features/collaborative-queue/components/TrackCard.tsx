import { Disc3 } from 'lucide-react';
import type { CatalogTrack } from '../types/queue.types';
import { formatTrackDuration } from '../utils/queueHelpers';
import { AddTrackButton } from './AddTrackButton';

interface TrackCardProps {
  track: CatalogTrack;
  alreadyQueued: boolean;
  disabled: boolean;
  onAdd: (trackId: string) => void;
}

export function TrackCard({ track, alreadyQueued, disabled, onAdd }: TrackCardProps) {
  return (
    <div className="flex items-center justify-between gap-3 rounded-xl border border-zinc-800/80 bg-zinc-950/70 px-3.5 py-2.5 transition hover:border-zinc-700">
      <div className="flex min-w-0 items-center gap-3">
        <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-500/20 to-emerald-500/20 text-emerald-300">
          <Disc3 className="h-5 w-5" />
        </div>
        <div className="min-w-0">
          <p className="truncate text-sm font-semibold text-zinc-100">{track.title}</p>
          <p className="truncate text-xs text-zinc-400">
            {track.artist} · <span className="font-mono">{formatTrackDuration(track.durationSeconds)}</span>
          </p>
        </div>
      </div>

      <AddTrackButton
        alreadyQueued={alreadyQueued}
        disabled={disabled}
        onAdd={() => onAdd(track.id)}
      />
    </div>
  );
}
