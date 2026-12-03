import { Check, SkipForward } from 'lucide-react';

interface SkipVoteButtonProps {
  hasVoted: boolean;
  eligible: boolean;
  disabled: boolean;
  submitting: boolean;
  onVote: () => void;
}

export function SkipVoteButton({
  hasVoted,
  eligible,
  disabled,
  submitting,
  onVote,
}: SkipVoteButtonProps) {
  const isDisabled = disabled || submitting || hasVoted || !eligible;

  return (
    <button
      type="button"
      disabled={isDisabled}
      onClick={onVote}
      className={`inline-flex items-center justify-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold transition ${
        hasVoted
          ? 'border border-emerald-500/40 bg-emerald-500/15 text-emerald-300 cursor-default'
          : 'bg-amber-400 text-zinc-950 hover:bg-amber-300 disabled:cursor-not-allowed disabled:opacity-45'
      }`}
    >
      {hasVoted ? (
        <>
          <Check className="h-3.5 w-3.5" />
          You Voted to Skip
        </>
      ) : (
        <>
          <SkipForward className="h-3.5 w-3.5" />
          {submitting ? 'Submitting Vote...' : !eligible ? 'Locked Until Next Track' : 'Vote to Skip'}
        </>
      )}
    </button>
  );
}
