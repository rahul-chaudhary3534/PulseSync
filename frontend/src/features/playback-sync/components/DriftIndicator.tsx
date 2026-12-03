import { Clock } from 'lucide-react';
import type { ClockSyncMetrics } from '../types/playback.types';

interface DriftIndicatorProps {
  driftMs: number;
  clockMetrics: ClockSyncMetrics;
}

export function DriftIndicator({ driftMs, clockMetrics }: DriftIndicatorProps) {
  const sign = driftMs > 0 ? '+' : '';
  return (
    <div
      data-testid="drift-indicator"
      title={`Clock offset: ${clockMetrics.offsetMs}ms · RTT: ${clockMetrics.rttMs}ms`}
      className="inline-flex items-center gap-2 rounded-lg border border-zinc-800 bg-zinc-950/80 px-2.5 py-1 font-mono text-[11px] text-zinc-400"
    >
      <Clock className="h-3 w-3 text-zinc-500" />
      <span>
        Drift:{' '}
        <strong className={Math.abs(driftMs) <= 100 ? 'text-emerald-400' : 'text-amber-300'}>
          {sign}
          {driftMs}ms
        </strong>
      </span>
      <span className="hidden text-zinc-600 sm:inline">|</span>
      <span className="hidden text-zinc-500 sm:inline">RTT {clockMetrics.rttMs}ms</span>
    </div>
  );
}
