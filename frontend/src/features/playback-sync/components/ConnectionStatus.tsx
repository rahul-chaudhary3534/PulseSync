import { RefreshCw, Wifi, WifiOff } from 'lucide-react';
import type { WsConnectionStatus } from '../../../shared/services/wsClient';

interface ConnectionStatusProps {
  wsStatus: WsConnectionStatus;
  onResync: () => void;
}

export function ConnectionStatus({ wsStatus, onResync }: ConnectionStatusProps) {
  const connected = wsStatus === 'connected';
  return (
    <div className="flex items-center gap-2">
      <span
        className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-medium ${
          connected ? 'bg-emerald-500/10 text-emerald-300' : 'bg-amber-500/15 text-amber-300'
        }`}
      >
        {connected ? <Wifi className="h-3 w-3" /> : <WifiOff className="h-3 w-3" />}
        {connected ? 'Sync Live' : wsStatus}
      </span>

      <button
        type="button"
        onClick={onResync}
        title="Re-synchronize clock and audio position"
        className="inline-flex items-center gap-1 rounded-lg border border-zinc-800 bg-zinc-950 px-2.5 py-1 text-[11px] font-medium text-zinc-300 transition hover:border-emerald-500/40 hover:text-emerald-300"
      >
        <RefreshCw className="h-3 w-3" />
        Re-sync
      </button>
    </div>
  );
}
