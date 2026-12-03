import { apiClient } from '../../../shared/services/apiClient';
import type { CatalogTrack, QueueState } from '../types/queue.types';

export interface UploadTrackResponse {
  track: CatalogTrack;
  queue: QueueState;
}

export const queueService = {
  getQueue(roomId: string): Promise<QueueState> {
    return apiClient.get<QueueState>(`/rooms/${roomId}/queue`);
  },

  searchTracks(roomId: string, query = ''): Promise<CatalogTrack[]> {
    const trimmed = query.trim();
    const qs = trimmed ? `?q=${encodeURIComponent(trimmed)}` : '';
    return apiClient.get<CatalogTrack[]>(`/rooms/${roomId}/queue/tracks${qs}`);
  },

  addTrack(roomId: string, trackId: string): Promise<QueueState> {
    return apiClient.post<QueueState>(`/rooms/${roomId}/queue`, { trackId });
  },

  uploadTrack(
    roomId: string,
    file: File,
    metadata: { title: string; artist: string; durationSeconds: number; autoQueue?: boolean }
  ): Promise<UploadTrackResponse> {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('title', metadata.title);
    formData.append('artist', metadata.artist);
    formData.append('durationSeconds', String(metadata.durationSeconds));
    formData.append('autoQueue', String(metadata.autoQueue ?? true));
    return apiClient.upload<UploadTrackResponse>(`/rooms/${roomId}/queue/upload`, formData);
  },

  removeTrack(roomId: string, itemId: string): Promise<QueueState> {
    return apiClient.delete<QueueState>(`/rooms/${roomId}/queue/${itemId}`);
  },

  reorderQueue(roomId: string, itemIds: string[]): Promise<QueueState> {
    return apiClient.patch<QueueState>(`/rooms/${roomId}/queue/reorder`, { itemIds });
  },

  advanceQueue(roomId: string, expectedCurrentItemId?: string | null, skipped = false): Promise<QueueState> {
    return apiClient.post<QueueState>(`/rooms/${roomId}/queue/advance`, {
      expectedCurrentItemId: expectedCurrentItemId ?? null,
      skipped,
    });
  },
};
