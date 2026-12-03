import { wsClient } from '../../../shared/services/wsClient';
import type { WebSocketEvent } from '../../../shared/types/common.types';
import type { PlaybackCommandPayload, PlaybackEventPayload, PlaybackState } from '../types/playback.types';

export interface PlaybackSubscriptionOptions {
  roomId: string;
  onStateReceived: (state: PlaybackState, eventType: string, payload: PlaybackEventPayload) => void;
  getLatestSequence: () => number;
}

export const playbackSocketService = {
  subscribeToRoomPlayback({
    roomId,
    onStateReceived,
    getLatestSequence,
  }: PlaybackSubscriptionOptions): () => void {
    const seenEventIds = new Set<string>();

    return wsClient.subscribe<PlaybackEventPayload>(
      `/topic/rooms/${roomId}/playback`,
      (event: WebSocketEvent<PlaybackEventPayload>) => {
        if (!event?.eventId || seenEventIds.has(event.eventId)) {
          return;
        }
        seenEventIds.add(event.eventId);
        if (seenEventIds.size > 200) {
          const oldest = seenEventIds.values().next().value;
          if (oldest) seenEventIds.delete(oldest);
        }

        const state = event.payload?.state;
        if (!state) return;

        // Stale event protection: ignore states older than what we already applied
        const currentSeq = getLatestSequence();
        if (state.sequenceNumber < currentSeq) {
          return;
        }

        onStateReceived(state, event.eventType, event.payload);
      }
    );
  },

  publishCommand(roomId: string, command: PlaybackCommandPayload): void {
    wsClient.publish(`/app/rooms/${roomId}/playback`, command);
  },
};
