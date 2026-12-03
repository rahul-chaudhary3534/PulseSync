import { ArrowRightLeft, Disc, UserMinus } from 'lucide-react';
import type { RoomMember } from '../types/room.types';
import { formatRelativeJoinTime } from '../utils/roomHelpers';
import { RoleBadge } from './RoleBadge';

interface MemberCardProps {
  member: RoomMember;
  isSelf: boolean;
  canManage: boolean;
  roomClosed: boolean;
  onToggleDj: (member: RoomMember) => void;
  onKick: (member: RoomMember) => void;
  onSelectHandover: (member: RoomMember) => void;
}

export function MemberCard({
  member,
  isSelf,
  canManage,
  roomClosed,
  onToggleDj,
  onKick,
  onSelectHandover,
}: MemberCardProps) {
  const isOnline = member.connectionStatus === 'ONLINE';
  const showActions = canManage && !roomClosed && member.role !== 'HOST' && !isSelf;

  return (
    <div
      data-testid={`member-card-${member.id}`}
      className="flex items-center justify-between gap-3 rounded-xl border border-zinc-800/90 bg-zinc-900/70 px-3.5 py-3 transition hover:border-zinc-700"
    >
      <div className="flex min-w-0 items-center gap-3">
        <div className="relative flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-zinc-700 to-zinc-800 text-xs font-bold uppercase text-zinc-100">
          {member.displayName.slice(0, 2)}
          <span
            title={isOnline ? 'Online' : 'Offline'}
            aria-label={isOnline ? 'Online' : 'Offline'}
            className={`absolute -right-0.5 -bottom-0.5 h-3 w-3 rounded-full border-2 border-zinc-900 ${
              isOnline ? 'bg-emerald-400' : 'bg-zinc-500'
            }`}
          />
        </div>

        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="truncate text-sm font-semibold text-zinc-100">
              {member.displayName}
              {isSelf && <span className="ml-1.5 text-xs font-normal text-zinc-400">(You)</span>}
            </span>
            <RoleBadge role={member.role} />
          </div>
          <p className="mt-0.5 text-[11px] text-zinc-400">
            <span className={isOnline ? 'text-emerald-400' : 'text-zinc-500'}>
              {isOnline ? 'Online' : 'Offline'}
            </span>
            {' · '}
            {formatRelativeJoinTime(member.joinedAt)}
          </p>
        </div>
      </div>

      {showActions && (
        <div className="flex shrink-0 items-center gap-1">
          <button
            type="button"
            onClick={() => onToggleDj(member)}
            title={member.role === 'DJ' ? 'Demote to Listener' : 'Promote to DJ'}
            className="rounded-lg border border-zinc-700/80 bg-zinc-800/70 px-2 py-1 text-[11px] font-medium text-zinc-200 transition hover:border-emerald-500/40 hover:text-emerald-300"
          >
            <span className="inline-flex items-center gap-1">
              <Disc className="h-3 w-3" />
              {member.role === 'DJ' ? 'Unset DJ' : 'Make DJ'}
            </span>
          </button>

          <button
            type="button"
            onClick={() => onSelectHandover(member)}
            title="Transfer Host Ownership"
            className="rounded-lg p-1.5 text-zinc-400 transition hover:bg-amber-500/15 hover:text-amber-300"
            aria-label={`Transfer host to ${member.displayName}`}
          >
            <ArrowRightLeft className="h-3.5 w-3.5" />
          </button>

          <button
            type="button"
            onClick={() => onKick(member)}
            title="Remove Member"
            className="rounded-lg p-1.5 text-zinc-400 transition hover:bg-rose-500/15 hover:text-rose-400"
            aria-label={`Remove ${member.displayName}`}
          >
            <UserMinus className="h-3.5 w-3.5" />
          </button>
        </div>
      )}
    </div>
  );
}
