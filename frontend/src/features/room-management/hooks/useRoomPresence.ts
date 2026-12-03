import { useEffect } from 'react';
import { wsClient } from '../../../shared/services/wsClient';
import { useAuth } from '../../../shared/hooks/useAuth';
import type { WebSocketEvent } from '../../../shared/types/common.types';

export function useRoomPresence(
  roomId: string | undefined,
  onEvent: (event: WebSocketEvent<Record<string, unknown>>) => void
) {
  const { session } = useAuth();

  useEffect(() => {
    if (!roomId || !session?.token) return;

    wsClient.connect(session.token);
    const unsubscribe = wsClient.subscribe<Record<string, unknown>>(
      `/topic/rooms/${roomId}/members`,
      onEvent
    );

    const heartbeat = window.setInterval(() => {
      wsClient.publish(`/app/rooms/${roomId}/presence`, {});
    }, 30000);

    return () => {
      window.clearInterval(heartbeat);
      unsubscribe();
    };
  }, [roomId, session?.token, onEvent]);
}
