import { PlayCircle } from 'lucide-react';

export function PlaybackPlaceholder({ roomId, canControl }: { roomId: string; canControl: boolean }) {
  return (
    <section
      data-testid="playback-integration-slot"
      className="rounded-2xl border border-dashed border-zinc-800 bg-zinc-900/40 p-6"
    >
      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-zinc-800/80 text-emerald-400">
            <PlayCircle className="h-6 w-6" />
          </div>
          <div>
            <h3 className="text-sm font-semibold text-zinc-200">Synchronized Playback Engine</h3>
            <p className="text-xs text-zinc-400">
              Phase 2 Integration Slot (`features/playback-sync`) · Room {roomId.slice(0, 8)}
            </p>
          </div>
        </div>
        <span className="rounded-full border border-zinc-700 bg-zinc-900 px-3 py-1 text-xs font-medium text-zinc-300">
          {canControl ? 'DJ / Host Controls Unlocked' : 'Listener Sync Mode'}
        </span>
      </div>
    </section>
  );
}
