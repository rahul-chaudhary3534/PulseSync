import { apiClient } from '../../../shared/services/apiClient';
import type {
  CreateRoomPayload,
  InvitationPreview,
  JoinRoomPayload,
  JoinRoomResult,
  LeaveRoomResult,
  MemberRole,
  Room,
  RoomInvitation,
  RoomMember,
  UpdateRoomPayload,
} from '../types/room.types';

export const roomService = {
  listRooms(scope: 'public' | 'joined' | 'recent' | 'all' = 'public'): Promise<Room[]> {
    return apiClient.get<Room[]>(`/rooms?scope=${scope}`);
  },

  createRoom(payload: CreateRoomPayload): Promise<Room> {
    return apiClient.post<Room>('/rooms', payload);
  },

  getRoom(roomId: string): Promise<Room> {
    return apiClient.get<Room>(`/rooms/${roomId}`);
  },

  updateRoom(roomId: string, payload: UpdateRoomPayload): Promise<Room> {
    return apiClient.patch<Room>(`/rooms/${roomId}`, payload);
  },

  joinRoom(payload: JoinRoomPayload): Promise<JoinRoomResult> {
    return apiClient.post<JoinRoomResult>('/rooms/join', payload);
  },

  leaveRoom(roomId: string): Promise<LeaveRoomResult> {
    return apiClient.post<LeaveRoomResult>(`/rooms/${roomId}/leave`);
  },

  closeRoom(roomId: string): Promise<Room> {
    return apiClient.post<Room>(`/rooms/${roomId}/close`);
  },

  getMembers(roomId: string): Promise<RoomMember[]> {
    return apiClient.get<RoomMember[]>(`/rooms/${roomId}/members`);
  },

  updateMemberRole(roomId: string, memberId: string, role: Extract<MemberRole, 'DJ' | 'LISTENER'>): Promise<RoomMember> {
    return apiClient.patch<RoomMember>(`/rooms/${roomId}/members/${memberId}/role`, { role });
  },

  removeMember(roomId: string, memberId: string): Promise<void> {
    return apiClient.delete<void>(`/rooms/${roomId}/members/${memberId}`);
  },

  handoverHost(
    roomId: string,
    targetMemberId: string,
    previousHostNewRole: 'DJ' | 'LISTENER' = 'DJ'
  ): Promise<Room> {
    return apiClient.post<Room>(`/rooms/${roomId}/host-handover`, {
      targetMemberId,
      previousHostNewRole,
    });
  },

  createInvitation(roomId: string, expiresInHours?: number, maxUses?: number | null): Promise<RoomInvitation> {
    return apiClient.post<RoomInvitation>(`/rooms/${roomId}/invitations`, {
      expiresInHours: expiresInHours ?? null,
      maxUses: maxUses ?? null,
    });
  },

  listInvitations(roomId: string): Promise<RoomInvitation[]> {
    return apiClient.get<RoomInvitation[]>(`/rooms/${roomId}/invitations`);
  },

  revokeInvitation(roomId: string, invitationId: string): Promise<void> {
    return apiClient.delete<void>(`/rooms/${roomId}/invitations/${invitationId}`);
  },

  previewInvitation(token: string): Promise<InvitationPreview> {
    return apiClient.get<InvitationPreview>(`/invitations/${encodeURIComponent(token)}`);
  },
};
