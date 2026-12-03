import { Check, Copy, Globe, Lock, LogOut, Share2, ShieldOff } from 'lucide-react';
import { useState } from 'react';
import type { Room } from '../types/room.types';
import { RoleBadge } from './RoleBadge';

interface RoomHeaderProps {
  room: Room;
  hostDisplayName: string | undefined;
  canInvite: boolean;
  canClose: boolean;
  onOpenInvite: () => void;
  onLeave: () => void;
  onCloseRoom: () => void;
}

export function RoomHeader({
  room,
  hostDisplayName,
  canInvite,
  canClose,
  onOpenInvite,
  onLeave,
  onCloseRoom,
}: RoomHeaderProps) {
  const [copiedCode, setCopiedCode] = useState(false);

  async function copyRoomCode() {
    await navigator.clipboard.writeText(room.roomCode);
    setCopiedCode(true);
    window.setTimeout(() => setCopiedCode(false), 1800);
  }

  const isClosed = room.status === 'CLOSED';

  return (
    <section className="rounded-2xl border border-zinc-800 bg-gradient-to-br from-zinc-900/95 via-zinc-900/80 to-zinc-950 p-6 shadow-2xl">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div>
          <div className="flex flex-wrap items-center gap-2.5">
            <span
              className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                isClosed ? 'bg-rose-500/15 text-rose-300' : 'bg-emerald-500/15 text-emerald-300'
              }`}
            >
              {isClosed ? 'Closed' : 'Active Session'}
            </span>
            <span className="inline-flex items-center gap-1 rounded-full border border-zinc-700 bg-zinc-900 px-2.5 py-0.5 text-xs text-zinc-300">
              {room.visibility === 'PUBLIC' ? (
                <Globe className="h-3 w-3 text-emerald-400" />
              ) : (
                <Lock className="h-3 w-3 text-indigo-400" />
              )}
              {room.visibility === 'PUBLIC' ? 'Public' : 'Private'}
            </span>
            {room.currentUserRole && <RoleBadge role={room.currentUserRole} />}
          </div>

          <h1 className="mt-3 text-2xl font-bold tracking-tight text-zinc-100 sm:text-3xl">{room.name}</h1>
          {room.description && <p className="mt-1.5 max-w-2xl text-sm text-zinc-400">{room.description}</p>}

          <div className="mt-4 flex flex-wrap items-center gap-3 text-xs text-zinc-400">
            <button
              type="button"
              onClick={() => void copyRoomCode()}
              className="inline-flex items-center gap-2 rounded-xl border border-zinc-700/80 bg-zinc-950 px-3 py-1.5 font-mono text-xs font-semibold text-zinc-200 transition hover:border-emerald-500/50"
            >
              <span>Code: {room.roomCode}</span>
              {copiedCode ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5 text-zinc-400" />}
            </button>

            <span>
              Host: <strong className="text-zinc-200">{hostDisplayName ?? 'Room Host'}</strong>
            </span>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          {canInvite && !isClosed && (
            <button
              type="button"
              onClick={onOpenInvite}
              className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-4 py-2 text-sm font-semibold text-zinc-950 transition hover:bg-emerald-400"
            >
              <Share2 className="h-4 w-4" />
              Invite
            </button>
          )}

          <button
            type="button"
            onClick={onLeave}
            className="inline-flex items-center gap-2 rounded-xl border border-zinc-700 bg-zinc-900 px-4 py-2 text-sm font-medium text-zinc-200 transition hover:bg-zinc-800"
          >
            <LogOut className="h-4 w-4" />
            Leave Room
          </button>

          {canClose && !isClosed && (
            <button
              type="button"
              onClick={onCloseRoom}
              className="inline-flex items-center gap-2 rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-2 text-sm font-semibold text-rose-300 transition hover:bg-rose-500/20"
            >
              <ShieldOff className="h-4 w-4" />
              Close Room
            </button>
          )}
        </div>
      </div>
    </section>
  );
}
