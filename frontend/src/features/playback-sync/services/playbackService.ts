import { apiClient } from '../../../shared/services/apiClient';
import type {
  ClockSyncResponsePayload,
  DemoTrack,
  PlaybackCommandPayload,
  PlaybackState,
} from '../types/playback.types';

export const playbackService = {
  getPlaybackState(roomId: string): Promise<PlaybackState> {
    return apiClient.get<PlaybackState>(`/rooms/${roomId}/playback`);
  },

  sendCommand(roomId: string, command: PlaybackCommandPayload): Promise<PlaybackState> {
    return apiClient.post<PlaybackState>(`/rooms/${roomId}/playback/command`, command);
  },

  requestSync(roomId: string): Promise<PlaybackState> {
    return apiClient.post<PlaybackState>(`/rooms/${roomId}/playback/sync`);
  },

  listDemoTracks(roomId: string): Promise<DemoTrack[]> {
    return apiClient.get<DemoTrack[]>(`/rooms/${roomId}/playback/tracks`);
  },

  syncClock(roomId: string, clientSendTimeMs: number): Promise<ClockSyncResponsePayload> {
    return apiClient.post<ClockSyncResponsePayload>(`/rooms/${roomId}/playback/clock`, {
      clientSendTimeMs,
    });
  },
};
