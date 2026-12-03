import { useCallback, useEffect, useState } from 'react';
import { ApiClientError } from '../../../shared/services/apiClient';
import { useAuth } from '../../../shared/hooks/useAuth';
import { useToast } from '../../../shared/hooks/useToast';
import type { WebSocketEvent } from '../../../shared/types/common.types';
import { roomService } from '../services/roomService';
import type {
  ConnectionStatus,
  MemberRole,
  Room,
  RoomMember,
  UpdateRoomPayload,
} from '../types/room.types';
import { useRoomPresence } from './useRoomPresence';

export function useRoom(roomId: string | undefined) {
  const { session } = useAuth();
  const { addToast } = useToast();
  const [room, setRoom] = useState<Room | null>(null);
  const [members, setMembers] = useState<RoomMember[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [removedByHost, setRemovedByHost] = useState<boolean>(false);

  const loadRoomData = useCallback(async () => {
    if (!roomId || !session) return;
    setLoading(true);
    setError(null);
    try {
      const [roomData, memberList] = await Promise.all([
        roomService.getRoom(roomId),
        roomService.getMembers(roomId),
      ]);
      setRoom(roomData);
      setMembers(memberList);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load listening room');
    } finally {
      setLoading(false);
    }
  }, [roomId, session]);

  useEffect(() => {
    void loadRoomData();
  }, [loadRoomData]);

  const handleWsEvent = useCallback(
    (event: WebSocketEvent<Record<string, unknown>>) => {
      const payload = event.payload;
      switch (event.eventType) {
        case 'MEMBER_JOINED': {
          const joined = payload.member as RoomMember | undefined;
          const activeCount = typeof payload.activeMemberCount === 'number' ? payload.activeMemberCount : undefined;
          if (joined) {
            setMembers((prev) => {
              const without = prev.filter((m) => m.id !== joined.id);
              return [...without, joined];
            });
            setRoom((prev) =>
              prev
                ? {
                    ...prev,
                    activeMemberCount: activeCount ?? prev.activeMemberCount + 1,
                    onlineMemberCount: prev.onlineMemberCount + 1,
                  }
                : prev
            );
            if (joined.userId !== session?.userId) {
              addToast(`${joined.displayName} joined the room`, { variant: 'info' });
            }
          }
          break;
        }

        case 'MEMBER_LEFT':
        case 'MEMBER_REMOVED': {
          const memberId = payload.memberId as string | undefined;
          const userId = payload.userId as string | undefined;
          const displayName = (payload.displayName as string | undefined) ?? 'A member';
          const activeCount = typeof payload.activeMemberCount === 'number' ? payload.activeMemberCount : undefined;

          if (event.eventType === 'MEMBER_REMOVED' && userId === session?.userId) {
            setRemovedByHost(true);
            addToast('You were removed from the room by the host', { variant: 'error' });
            return;
          }

          if (memberId) {
            setMembers((prev) => prev.filter((m) => m.id !== memberId));
            setRoom((prev) =>
              prev
                ? {
                    ...prev,
                    activeMemberCount: activeCount ?? Math.max(0, prev.activeMemberCount - 1),
                  }
                : prev
            );
            if (userId !== session?.userId) {
              addToast(
                event.eventType === 'MEMBER_REMOVED'
                  ? `${displayName} was removed from the room`
                  : `${displayName} left the room`,
                { variant: 'info' }
              );
            }
          }
          break;
        }

        case 'MEMBER_CONNECTED':
        case 'MEMBER_DISCONNECTED': {
          const memberId = payload.memberId as string | undefined;
          const connectionStatus = payload.connectionStatus as ConnectionStatus | undefined;
          const lastSeenAt = payload.lastSeenAt as string | undefined;
          if (memberId && connectionStatus) {
            setMembers((prev) =>
              prev.map((m) =>
                m.id === memberId
                  ? { ...m, connectionStatus, lastSeenAt: lastSeenAt ?? m.lastSeenAt }
                  : m
              )
            );
          }
          break;
        }

        case 'MEMBER_ROLE_UPDATED': {
          const memberId = payload.memberId as string | undefined;
          const userId = payload.userId as string | undefined;
          const newRole = payload.newRole as MemberRole | undefined;
          if (memberId && newRole) {
            setMembers((prev) =>
              prev.map((m) => (m.id === memberId ? { ...m, role: newRole } : m))
            );
            if (userId === session?.userId) {
              setRoom((prev) => (prev ? { ...prev, currentUserRole: newRole } : prev));
              addToast(`Your role was updated to ${newRole}`, { variant: 'info' });
            }
          }
          break;
        }

        case 'HOST_CHANGED': {
          const newHostUserId = payload.newHostUserId as string | undefined;
          const newHostDisplayName = (payload.newHostDisplayName as string | undefined) ?? 'Another member';
          const automatic = Boolean(payload.automatic);
          if (newHostUserId) {
            setRoom((prev) =>
              prev
                ? {
                    ...prev,
                    hostUserId: newHostUserId,
                    currentUserRole:
                      session?.userId === newHostUserId
                        ? 'HOST'
                        : prev.currentUserRole === 'HOST'
                          ? ((payload.previousHostNewRole as MemberRole | undefined) ?? 'DJ')
                          : prev.currentUserRole,
                  }
                : prev
            );
            addToast(
              automatic
                ? `${newHostDisplayName} was automatically elected as the new host`
                : `${newHostDisplayName} is now the room host`,
              { variant: 'success' }
            );
          }
          break;
        }

        case 'ROOM_UPDATED': {
          const updatedRoom = payload.room as Partial<Room> | undefined;
          if (updatedRoom) {
            setRoom((prev) =>
              prev
                ? {
                    ...prev,
                    name: updatedRoom.name ?? prev.name,
                    description: updatedRoom.description ?? prev.description,
                    visibility: updatedRoom.visibility ?? prev.visibility,
                    maxMembers: updatedRoom.maxMembers ?? prev.maxMembers,
                  }
                : prev
            );
          }
          break;
        }

        case 'ROOM_CLOSED': {
          const closedAt = (payload.closedAt as string | undefined) ?? new Date().toISOString();
          setRoom((prev) => (prev ? { ...prev, status: 'CLOSED', closedAt } : prev));
          addToast('This listening room has been closed by the host', { variant: 'warning' });
          break;
        }

        default:
          break;
      }
    },
    [addToast, session?.userId]
  );

  useRoomPresence(roomId, handleWsEvent);

  const updateRoomSettings = async (payload: UpdateRoomPayload) => {
    if (!roomId) return;
    const updated = await roomService.updateRoom(roomId, payload);
    setRoom(updated);
    addToast('Room settings saved', { variant: 'success' });
  };

  const updateMemberRole = async (memberId: string, role: 'DJ' | 'LISTENER') => {
    if (!roomId) return;
    const updated = await roomService.updateMemberRole(roomId, memberId, role);
    setMembers((prev) => prev.map((m) => (m.id === updated.id ? updated : m)));
    addToast(`${updated.displayName} is now ${updated.role}`, { variant: 'success' });
  };

  const removeMember = async (memberId: string, displayName: string) => {
    if (!roomId) return;
    await roomService.removeMember(roomId, memberId);
    setMembers((prev) => prev.filter((m) => m.id !== memberId));
    addToast(`Removed ${displayName} from the room`, { variant: 'info' });
  };

  const handoverHost = async (targetMemberId: string, previousHostNewRole: 'DJ' | 'LISTENER' = 'DJ') => {
    if (!roomId) return;
    const updatedRoom = await roomService.handoverHost(roomId, targetMemberId, previousHostNewRole);
    setRoom(updatedRoom);
    const refreshedMembers = await roomService.getMembers(roomId);
    setMembers(refreshedMembers);
  };

  const closeRoom = async () => {
    if (!roomId) return;
    const closed = await roomService.closeRoom(roomId);
    setRoom(closed);
  };

  return {
    room,
    members,
    loading,
    error,
    removedByHost,
    refresh: loadRoomData,
    updateRoomSettings,
    updateMemberRole,
    removeMember,
    handoverHost,
    closeRoom,
  };
}
