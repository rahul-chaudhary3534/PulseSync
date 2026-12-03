export function QueuePositionIndicator({ position }: { position: number }) {
  return (
    <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-zinc-800 font-mono text-xs font-bold text-zinc-300">
      {position + 1}
    </span>
  );
}
