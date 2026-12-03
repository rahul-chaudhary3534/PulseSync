import { Check, Plus } from 'lucide-react';

interface AddTrackButtonProps {
  alreadyQueued: boolean;
  disabled: boolean;
  onAdd: () => void;
}

export function AddTrackButton({ alreadyQueued, disabled, onAdd }: AddTrackButtonProps) {
  return (
    <button
      type="button"
      disabled={disabled || alreadyQueued}
      onClick={onAdd}
      className={`inline-flex shrink-0 items-center gap-1.5 rounded-xl px-3 py-1.5 text-xs font-semibold transition ${
        alreadyQueued
          ? 'border border-emerald-500/30 bg-emerald-500/10 text-emerald-300 cursor-default'
          : 'bg-zinc-800 text-zinc-100 hover:bg-emerald-500 hover:text-zinc-950 disabled:opacity-45'
      }`}
    >
      {alreadyQueued ? (
        <>
          <Check className="h-3.5 w-3.5" />
          Queued
        </>
      ) : (
        <>
          <Plus className="h-3.5 w-3.5" />
          Add
        </>
      )}
    </button>
  );
}
