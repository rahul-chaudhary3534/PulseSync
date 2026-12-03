import { useEffect } from 'react';
import { useAuth } from '../../../shared/hooks/useAuth';
import { wsClient } from '../../../shared/services/wsClient';
import type { WebSocketEvent } from '../../../shared/types/common.types';
import type { QueueEventPayload, QueueState } from '../types/queue.types';

export function useQueueSocket(
  roomId: string | undefined,
  onQueueUpdated: (queue: QueueState, eventType: string) => void
) {
  const { session } = useAuth();

  useEffect(() => {
    if (!roomId || !session?.token) return;
    wsClient.connect(session.token);

    const seenEvents = new Set<string>();
    return wsClient.subscribe<QueueEventPayload>(
      `/topic/rooms/${roomId}/queue`,
      (event: WebSocketEvent<QueueEventPayload>) => {
        if (!event?.eventId || seenEvents.has(event.eventId)) return;
        seenEvents.add(event.eventId);
        if (seenEvents.size > 150) {
          const oldest = seenEvents.values().next().value;
          if (oldest) seenEvents.delete(oldest);
        }
        if (event.payload?.queue) {
          onQueueUpdated(event.payload.queue, event.eventType);
        }
      }
    );
  }, [roomId, session?.token, onQueueUpdated]);
}
