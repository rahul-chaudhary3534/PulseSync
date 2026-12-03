import { AlertTriangle, CheckCircle2, Info } from 'lucide-react';

interface SkipResultBannerProps {
  kind: 'success' | 'error' | 'info';
  text: string;
}

export function SkipResultBanner({ kind, text }: SkipResultBannerProps) {
  const styles =
    kind === 'success'
      ? 'border-emerald-500/35 bg-emerald-500/10 text-emerald-300'
      : kind === 'error'
        ? 'border-rose-500/35 bg-rose-500/10 text-rose-300'
        : 'border-indigo-500/35 bg-indigo-500/10 text-indigo-300';

  return (
    <div role="status" className={`flex items-center gap-2 rounded-xl border px-3.5 py-2.5 text-xs ${styles}`}>
      {kind === 'success' && <CheckCircle2 className="h-4 w-4 shrink-0" />}
      {kind === 'error' && <AlertTriangle className="h-4 w-4 shrink-0" />}
      {kind === 'info' && <Info className="h-4 w-4 shrink-0" />}
      <span>{text}</span>
    </div>
  );
}
