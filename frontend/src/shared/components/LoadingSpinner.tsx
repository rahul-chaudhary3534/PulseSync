import { Loader2 } from 'lucide-react';

export function LoadingSpinner({ label = 'Loading...' }: { label?: string }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-12 text-zinc-400">
      <Loader2 className="h-7 w-7 animate-spin text-emerald-400" />
      <span className="text-sm font-medium">{label}</span>
    </div>
  );
}
