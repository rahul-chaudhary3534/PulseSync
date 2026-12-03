import { SkipForward } from 'lucide-react';

interface QueueControlsProps {
  canAdvance: boolean;
  hasUpcoming: boolean;
  busy: boolean;
  onAdvance: () => void;
}

export function QueueControls({ canAdvance, hasUpcoming, busy, onAdvance }: QueueControlsProps) {
  if (!canAdvance) return null;

  return (
    <button
      type="button"
      disabled={busy || !hasUpcoming}
      onClick={onAdvance}
      className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-500 px-3.5 py-1.5 text-xs font-semibold text-zinc-950 transition hover:bg-emerald-400 disabled:cursor-not-allowed disabled:opacity-45"
    >
      <SkipForward className="h-3.5 w-3.5" />
      Play Next
    </button>
  );
}
