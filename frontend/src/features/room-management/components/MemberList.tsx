import { Users } from 'lucide-react';
import type { RoomMember } from '../types/room.types';
import { sortMembersForDisplay } from '../utils/roomHelpers';
import { MemberCard } from './MemberCard';

interface MemberListProps {
  members: RoomMember[];
  currentUserId: string | undefined;
  canManage: boolean;
  roomClosed: boolean;
  maxMembers: number;
  onToggleDj: (member: RoomMember) => void;
  onKick: (member: RoomMember) => void;
  onSelectHandover: (member: RoomMember) => void;
}

export function MemberList({
  members,
  currentUserId,
  canManage,
  roomClosed,
  maxMembers,
  onToggleDj,
  onKick,
  onSelectHandover,
}: MemberListProps) {
  const sorted = sortMembersForDisplay(members);
  const onlineCount = sorted.filter((m) => m.connectionStatus === 'ONLINE').length;

  return (
    <section className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-5 shadow-xl">
      <div className="mb-4 flex items-center justify-between">
        <div className="flex items-center gap-2">
          <Users className="h-4 w-4 text-emerald-400" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-zinc-200">
            Room Members ({sorted.length}/{maxMembers})
          </h2>
        </div>
        <span className="rounded-full bg-emerald-500/10 px-2.5 py-0.5 text-xs font-medium text-emerald-300">
          {onlineCount} online
        </span>
      </div>

      {sorted.length === 0 ? (
        <p className="py-6 text-center text-sm text-zinc-500">No active members in this room yet.</p>
      ) : (
        <div className="space-y-2.5">
          {sorted.map((member) => (
            <MemberCard
              key={member.id}
              member={member}
              isSelf={member.userId === currentUserId}
              canManage={canManage}
              roomClosed={roomClosed}
              onToggleDj={onToggleDj}
              onKick={onKick}
              onSelectHandover={onSelectHandover}
            />
          ))}
        </div>
      )}
    </section>
  );
}
