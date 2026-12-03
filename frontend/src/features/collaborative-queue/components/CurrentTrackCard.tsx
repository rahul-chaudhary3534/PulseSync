import { Radio } from 'lucide-react';
import type { QueueItemData } from '../types/queue.types';
import { formatTrackDuration } from '../utils/queueHelpers';

export function CurrentTrackCard({ item }: { item: QueueItemData | null }) {
  if (!item) return null;

  return (
    <div className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-3.5">
      <div className="flex items-center justify-between gap-2">
        <div className="min-w-0">
          <div className="flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wider text-emerald-300">
            <Radio className="h-3 w-3 animate-pulse" />
            Playing from Queue
          </div>
          <p className="mt-1 truncate text-sm font-bold text-zinc-100">{item.track.title}</p>
          <p className="truncate text-xs text-zinc-400">
            {item.track.artist} · Added by <strong className="text-zinc-200">{item.addedByName}</strong>
          </p>
        </div>
        <span className="shrink-0 font-mono text-xs text-emerald-300">
          {formatTrackDuration(item.track.durationSeconds)}
        </span>
      </div>
    </div>
  );
}
