export type RoomVisibility = 'PUBLIC' | 'PRIVATE';
export type RoomStatus = 'ACTIVE' | 'CLOSED';
export type MemberRole = 'HOST' | 'DJ' | 'LISTENER' | 'ADMIN';
export type ConnectionStatus = 'ONLINE' | 'OFFLINE';
export type MembershipStatus = 'ACTIVE' | 'LEFT' | 'REMOVED';

export interface Room {
  id: string;
  roomCode: string;
  name: string;
  description: string | null;
  visibility: RoomVisibility;
  status: RoomStatus;
  maxMembers: number;
  hostUserId: string;
  activeMemberCount: number;
  onlineMemberCount: number;
  currentUserRole: MemberRole | null;
  createdAt: string;
  closedAt: string | null;
}

export interface RoomMember {
  id: string;
  roomId: string;
  userId: string;
  displayName: string;
  role: MemberRole;
  connectionStatus: ConnectionStatus;
  membershipStatus: MembershipStatus;
  joinedAt: string;
  lastSeenAt: string;
}

export interface CreateRoomPayload {
  name: string;
  description?: string;
  visibility: RoomVisibility;
  maxMembers?: number;
}

export interface UpdateRoomPayload {
  name?: string;
  description?: string;
  visibility?: RoomVisibility;
  maxMembers?: number;
}

export interface JoinRoomPayload {
  roomCode?: string;
  invitationToken?: string;
}

export interface JoinRoomResult {
  room: Room;
  member: RoomMember;
}

export interface LeaveRoomResult {
  roomId: string;
  roomStatus: RoomStatus;
  newHostUserId: string | null;
}

export interface RoomInvitation {
  id: string;
  roomId: string;
  token: string;
  invitePath: string;
  expiresAt: string | null;
  maxUses: number | null;
  useCount: number;
  revoked: boolean;
  createdAt: string;
}

export interface InvitationPreview {
  roomId: string;
  roomName: string;
  visibility: RoomVisibility;
  roomStatus: RoomStatus;
  valid: boolean;
  expiresAt: string | null;
  reason: string | null;
}
