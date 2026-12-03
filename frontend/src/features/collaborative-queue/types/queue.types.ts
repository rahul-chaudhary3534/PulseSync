export type QueueItemStatus = 'QUEUED' | 'PLAYING' | 'PLAYED' | 'SKIPPED';

export interface CatalogTrack {
  id: string;
  title: string;
  artist: string;
  album: string | null;
  durationSeconds: number;
  audioUrl: string;
  artworkUrl: string | null;
  source: string;
  licenseInfo: string;
  available: boolean;
}

export interface QueueItemData {
  id: string;
  roomId: string;
  track: CatalogTrack;
  position: number;
  addedByUserId: string;
  addedByName: string;
  status: QueueItemStatus;
  createdAt: string;
  playedAt: string | null;
}

export interface QueueState {
  roomId: string;
  currentItem: QueueItemData | null;
  upcoming: QueueItemData[];
  history: QueueItemData[];
  totalUpcomingCount: number;
}

export interface QueueEventPayload {
  queue: QueueState;
}
