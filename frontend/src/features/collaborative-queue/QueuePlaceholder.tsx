import { ListMusic } from 'lucide-react';

export function QueuePlaceholder({ roomId }: { roomId: string }) {
  return (
    <section
      data-testid="queue-integration-slot"
      className="rounded-2xl border border-dashed border-zinc-800 bg-zinc-900/40 p-6"
    >
      <div className="flex items-center gap-3">
        <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-zinc-800/80 text-indigo-400">
          <ListMusic className="h-5 w-5" />
        </div>
        <div>
          <h3 className="text-sm font-semibold text-zinc-200">Collaborative Queue</h3>
          <p className="text-xs text-zinc-400">
            Phase 3 Integration Slot (`features/collaborative-queue`) · Room {roomId.slice(0, 8)}
          </p>
        </div>
      </div>
    </section>
  );
}
