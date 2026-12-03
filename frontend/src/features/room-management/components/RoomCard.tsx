import { ArrowRight, Globe, Lock, Radio, Users } from 'lucide-react';
import type { Room } from '../types/room.types';
import { RoleBadge } from './RoleBadge';

interface RoomCardProps {
  room: Room;
  onEnter: (room: Room) => void;
  joining?: boolean;
}

export function RoomCard({ room, onEnter, joining = false }: RoomCardProps) {
  const isMember = room.currentUserRole !== null && room.currentUserRole !== 'ADMIN';
  const isFull = room.activeMemberCount >= room.maxMembers;
  const isClosed = room.status === 'CLOSED';

  return (
    <div className="group flex flex-col justify-between rounded-2xl border border-zinc-800/90 bg-zinc-900/70 p-5 shadow-lg transition hover:-translate-y-0.5 hover:border-zinc-700 hover:bg-zinc-900">
      <div>
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <span className="inline-flex items-center gap-1 rounded-md bg-zinc-800 px-2 py-0.5 font-mono text-[11px] font-semibold text-zinc-300">
              {room.visibility === 'PUBLIC' ? (
                <Globe className="h-3 w-3 text-emerald-400" />
              ) : (
                <Lock className="h-3 w-3 text-indigo-400" />
              )}
              {room.roomCode}
            </span>
            {isClosed ? (
              <span className="rounded-full bg-rose-500/15 px-2 py-0.5 text-[10px] font-semibold uppercase text-rose-300">
                Closed
              </span>
            ) : (
              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/15 px-2 py-0.5 text-[10px] font-semibold uppercase text-emerald-300">
                <Radio className="h-2.5 w-2.5 animate-pulse" />
                Live
              </span>
            )}
          </div>
          {room.currentUserRole && <RoleBadge role={room.currentUserRole} />}
        </div>

        <h3 className="mt-3 text-base font-bold text-zinc-100 group-hover:text-emerald-300 transition">
          {room.name}
        </h3>
        <p className="mt-1 line-clamp-2 text-xs leading-relaxed text-zinc-400">
          {room.description || 'Collaborative synced listening session.'}
        </p>
      </div>

      <div className="mt-5 flex items-center justify-between border-t border-zinc-800/80 pt-3.5">
        <div className="flex items-center gap-1.5 text-xs text-zinc-400">
          <Users className="h-3.5 w-3.5 text-zinc-500" />
          <span>
            <strong className="text-zinc-200">{room.activeMemberCount}</strong> / {room.maxMembers}
          </span>
          <span className="text-zinc-600">·</span>
          <span className="text-emerald-400">{room.onlineMemberCount} online</span>
        </div>

        <button
          type="button"
          disabled={joining || (!isMember && (isFull || isClosed))}
          onClick={() => onEnter(room)}
          className="inline-flex items-center gap-1.5 rounded-xl bg-zinc-800 px-3.5 py-1.5 text-xs font-semibold text-zinc-100 transition hover:bg-emerald-500 hover:text-zinc-950 disabled:cursor-not-allowed disabled:opacity-45"
        >
          {isMember ? 'Enter' : isClosed ? 'Closed' : isFull ? 'Full' : 'Join'}
          <ArrowRight className="h-3.5 w-3.5" />
        </button>
      </div>
    </div>
  );
}
