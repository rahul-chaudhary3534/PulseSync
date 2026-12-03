import type { MemberRole, RoomMember } from '../types/room.types';

export function formatRoomCodeInput(value: string): string {
  const cleaned = value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 8);
  if (cleaned.length > 4) {
    return `${cleaned.slice(0, 4)}-${cleaned.slice(4)}`;
  }
  return cleaned;
}

export function isValidRoomCodeFormat(value: string): boolean {
  const cleaned = value.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
  return cleaned.length === 8;
}

export function formatRelativeJoinTime(isoString: string): string {
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return 'Just now';

  const diffSeconds = Math.max(0, Math.floor((Date.now() - date.getTime()) / 1000));
  if (diffSeconds < 60) return 'Joined just now';
  const diffMinutes = Math.floor(diffSeconds / 60);
  if (diffMinutes < 60) return `Joined ${diffMinutes}m ago`;
  const diffHours = Math.floor(diffMinutes / 60);
  if (diffHours < 24) return `Joined ${diffHours}h ago`;
  return `Joined ${date.toLocaleDateString()}`;
}

export function sortMembersForDisplay(members: RoomMember[]): RoomMember[] {
  const roleRank: Record<MemberRole, number> = {
    HOST: 0,
    ADMIN: 1,
    DJ: 2,
    LISTENER: 3,
  };
  return [...members].sort((a, b) => {
    const rankDiff = roleRank[a.role] - roleRank[b.role];
    if (rankDiff !== 0) return rankDiff;
    if (a.connectionStatus !== b.connectionStatus) {
      return a.connectionStatus === 'ONLINE' ? -1 : 1;
    }
    return new Date(a.joinedAt).getTime() - new Date(b.joinedAt).getTime();
  });
}

export function buildInviteUrl(invitePath: string): string {
  return `${window.location.origin}${invitePath}`;
}
