import { Activity, CheckCircle2, Loader2, WifiOff, Zap } from 'lucide-react';
import type { SyncHealthStatus } from '../types/playback.types';

const STATUS_META: Record<
  SyncHealthStatus,
  { label: string; className: string; Icon: typeof CheckCircle2 }
> = {
  SYNCHRONIZED: {
    label: 'Synchronized',
    className: 'border-emerald-500/35 bg-emerald-500/15 text-emerald-300',
    Icon: CheckCircle2,
  },
  SLIGHT_DRIFT: {
    label: 'Slight drift',
    className: 'border-amber-500/35 bg-amber-500/15 text-amber-300',
    Icon: Activity,
  },
  CORRECTING: {
    label: 'Correcting',
    className: 'border-indigo-500/35 bg-indigo-500/15 text-indigo-300',
    Icon: Zap,
  },
  BUFFERING: {
    label: 'Buffering',
    className: 'border-amber-500/35 bg-amber-500/15 text-amber-200',
    Icon: Loader2,
  },
  DISCONNECTED: {
    label: 'Disconnected',
    className: 'border-rose-500/35 bg-rose-500/15 text-rose-300',
    Icon: WifiOff,
  },
};

export function SyncStatusIndicator({ status }: { status: SyncHealthStatus }) {
  const { label, className, Icon } = STATUS_META[status];
  return (
    <span
      data-testid="sync-status-indicator"
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${className}`}
    >
      <Icon className={`h-3 w-3 ${status === 'BUFFERING' ? 'animate-spin' : ''}`} />
      {label}
    </span>
  );
}
