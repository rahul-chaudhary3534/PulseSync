export function VotingProgress({
  progressPercent,
  thresholdReached,
  failed,
}: {
  progressPercent: number;
  thresholdReached: boolean;
  failed: boolean;
}) {
  const clamped = Math.min(100, Math.max(0, progressPercent));
  const barColor = failed
    ? 'bg-rose-500'
    : thresholdReached
      ? 'bg-emerald-400'
      : 'bg-gradient-to-r from-amber-400 to-orange-400';

  return (
    <div
      role="progressbar"
      aria-valuenow={Math.round(clamped)}
      aria-valuemin={0}
      aria-valuemax={100}
      className="h-2.5 w-full overflow-hidden rounded-full bg-zinc-800"
    >
      <div
        className={`h-full rounded-full transition-all duration-300 ${barColor}`}
        style={{ width: `${clamped}%` }}
      />
    </div>
  );
}
