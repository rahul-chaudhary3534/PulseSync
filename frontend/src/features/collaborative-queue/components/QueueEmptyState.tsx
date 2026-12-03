import { ListMusic } from 'lucide-react';

export function QueueEmptyState() {
  return (
    <div className="rounded-xl border border-dashed border-zinc-800 bg-zinc-950/40 px-4 py-8 text-center">
      <ListMusic className="mx-auto h-7 w-7 text-zinc-600" />
      <p className="mt-2 text-sm font-medium text-zinc-300">The queue is empty</p>
      <p className="mt-1 text-xs text-zinc-500">
        Search the demo catalog above and add tracks for everyone to listen to next.
      </p>
    </div>
  );
}
