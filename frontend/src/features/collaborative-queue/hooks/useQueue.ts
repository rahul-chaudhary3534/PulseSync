import { useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from '../../../shared/hooks/useAuth';
import { useToast } from '../../../shared/hooks/useToast';
import { apiClient, ApiClientError } from '../../../shared/services/apiClient';
import { wsClient } from '../../../shared/services/wsClient';
import { queueService } from '../services/queueService';
import type { CatalogTrack, QueueState } from '../types/queue.types';
import { reorderQueueList } from '../utils/queueHelpers';
import { useQueueSocket } from './useQueueSocket';

interface RoomRoleSnapshot {
  currentUserRole: 'HOST' | 'DJ' | 'LISTENER' | 'ADMIN' | null;
}

interface PlaybackTimingSnapshot {
  playbackStatus: 'IDLE' | 'PLAYING' | 'PAUSED' | 'BUFFERING';
  positionSeconds: number;
  serverTimestamp: number;
  trackDurationSeconds: number;
  playbackRate: number;
}

export function useQueue(roomId: string | undefined) {
  const { session } = useAuth();
  const { addToast } = useToast();

  const [queue, setQueue] = useState<QueueState | null>(null);
  const [tracks, setTracks] = useState<CatalogTrack[]>([]);
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(true);
  const [searching, setSearching] = useState<boolean>(false);
  const [mutating, setMutating] = useState<boolean>(false);
  const [uploading, setUploading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [canManageQueue, setCanManageQueue] = useState<boolean>(false);
  const playbackSnapshotRef = useRef<PlaybackTimingSnapshot | null>(null);
  const autoAdvanceLockRef = useRef<string | null>(null);

  const userId = session?.userId;
  const token = session?.token;

  const loadInitial = useCallback(async () => {
    if (!roomId || !userId || !token) return;
    setLoading(true);
    setError(null);
    try {
      const [queueData, catalog, roomMeta, playbackMeta] = await Promise.all([
        queueService.getQueue(roomId),
        queueService.searchTracks(roomId, ''),
        apiClient.get<RoomRoleSnapshot>(`/rooms/${roomId}`),
        apiClient.get<PlaybackTimingSnapshot>(`/rooms/${roomId}/playback`).catch(() => null),
      ]);
      setQueue(queueData);
      setTracks(catalog);
      setCanManageQueue(
        roomMeta.currentUserRole === 'HOST' ||
          roomMeta.currentUserRole === 'DJ' ||
          roomMeta.currentUserRole === 'ADMIN'
      );
      if (playbackMeta) {
        playbackSnapshotRef.current = playbackMeta;
      }
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load room queue.');
    } finally {
      setLoading(false);
    }
  }, [roomId, userId, token]);

  useEffect(() => {
    void loadInitial();
  }, [loadInitial]);

  const handleQueueSocketUpdate = useCallback((nextQueue: QueueState) => {
    setQueue(nextQueue);
    autoAdvanceLockRef.current = null;
  }, []);

  useQueueSocket(roomId, handleQueueSocketUpdate);

  // Keep role & playback timing synced via public room/playback topics without cross-feature imports
  useEffect(() => {
    if (!roomId || !session?.token) return;
    const unsubMembers = wsClient.subscribe<Record<string, unknown>>(
      `/topic/rooms/${roomId}/members`,
      () => {
        void apiClient
          .get<RoomRoleSnapshot>(`/rooms/${roomId}`)
          .then((meta) => {
            setCanManageQueue(
              meta.currentUserRole === 'HOST' ||
                meta.currentUserRole === 'DJ' ||
                meta.currentUserRole === 'ADMIN'
            );
          })
          .catch(() => {});
      }
    );
    const unsubPlayback = wsClient.subscribe<{ state?: PlaybackTimingSnapshot }>(
      `/topic/rooms/${roomId}/playback`,
      (event) => {
        if (event.payload?.state) {
          playbackSnapshotRef.current = event.payload.state;
        }
      }
    );
    return () => {
      unsubMembers();
      unsubPlayback();
    };
  }, [roomId, session?.token]);

  const searchTracks = useCallback(
    async (query: string) => {
      if (!roomId) return;
      setSearchQuery(query);
      setSearching(true);
      try {
        const results = await queueService.searchTracks(roomId, query);
        setTracks(results);
      } catch (err) {
        addToast(err instanceof ApiClientError ? err.message : 'Track search failed', { variant: 'error' });
      } finally {
        setSearching(false);
      }
    },
    [roomId, addToast]
  );

  const addTrack = useCallback(
    async (trackId: string) => {
      if (!roomId) return;
      setMutating(true);
      try {
        const updated = await queueService.addTrack(roomId, trackId);
        setQueue(updated);
        addToast('Track added to queue', { variant: 'success' });
      } catch (err) {
        addToast(err instanceof ApiClientError ? err.message : 'Could not add track', { variant: 'error' });
      } finally {
        setMutating(false);
      }
    },
    [roomId, addToast]
  );

  const uploadTrack = useCallback(
    async (
      file: File,
      metadata: { title: string; artist: string; durationSeconds: number; autoQueue?: boolean }
    ) => {
      if (!roomId) return false;
      setUploading(true);
      try {
        const res = await queueService.uploadTrack(roomId, file, metadata);
        setQueue(res.queue);
        setTracks((prev) => [res.track, ...prev.filter((t) => t.id !== res.track.id)]);
        addToast(`Uploaded "${res.track.title}" and added to queue`, { variant: 'success' });
        return true;
      } catch (err) {
        addToast(err instanceof ApiClientError ? err.message : 'Audio upload failed', { variant: 'error' });
        return false;
      } finally {
        setUploading(false);
      }
    },
    [roomId, addToast]
  );

  const removeTrack = useCallback(
    async (itemId: string) => {
      if (!roomId) return;
      setMutating(true);
      try {
        const updated = await queueService.removeTrack(roomId, itemId);
        setQueue(updated);
        addToast('Removed track from queue', { variant: 'info' });
      } catch (err) {
        addToast(err instanceof ApiClientError ? err.message : 'Could not remove track', { variant: 'error' });
      } finally {
        setMutating(false);
      }
    },
    [roomId, addToast]
  );

  const moveItem = useCallback(
    async (fromIndex: number, toIndex: number) => {
      if (!roomId || !queue) return;
      const reordered = reorderQueueList(queue.upcoming, fromIndex, toIndex);
      if (reordered === queue.upcoming) return;

      const previous = queue;
      setQueue({ ...queue, upcoming: reordered });
      try {
        const updated = await queueService.reorderQueue(
          roomId,
          reordered.map((i) => i.id)
        );
        setQueue(updated);
      } catch (err) {
        setQueue(previous);
        addToast(err instanceof ApiClientError ? err.message : 'Unable to reorder queue', { variant: 'error' });
      }
    },
    [roomId, queue, addToast]
  );

  const advanceQueue = useCallback(
    async (skipped = false, expectedCurrentItemId?: string | null) => {
      if (!roomId) return;
      setMutating(true);
      try {
        const updated = await queueService.advanceQueue(roomId, expectedCurrentItemId, skipped);
        setQueue(updated);
      } catch (err) {
        addToast(err instanceof ApiClientError ? err.message : 'Unable to advance queue', { variant: 'error' });
      } finally {
        setMutating(false);
      }
    },
    [roomId, addToast]
  );

  // Automatic track advancement when the active queued track reaches its duration
  useEffect(() => {
    if (!roomId || !canManageQueue || !queue?.currentItem) return;
    const currentId = queue.currentItem.id;
    const durationSec = queue.currentItem.track.durationSeconds;

    const timer = window.setInterval(() => {
      const snap = playbackSnapshotRef.current;
      if (!snap || snap.playbackStatus !== 'PLAYING' || durationSec <= 0) return;

      const elapsed = Math.max(0, (Date.now() - snap.serverTimestamp) / 1000);
      const estimatedPos = snap.positionSeconds + elapsed * (snap.playbackRate || 1);
      if (estimatedPos >= durationSec && autoAdvanceLockRef.current !== currentId) {
        autoAdvanceLockRef.current = currentId;
        void advanceQueue(false, currentId);
      }
    }, 1000);

    return () => {
      window.clearInterval(timer);
    };
  }, [roomId, canManageQueue, queue?.currentItem, advanceQueue]);

  return {
    queue,
    tracks,
    searchQuery,
    loading,
    searching,
    mutating,
    uploading,
    error,
    canManageQueue,
    currentUserId: session?.userId,
    defaultArtistName: session?.displayName ?? 'Listener',
    searchTracks,
    addTrack,
    uploadTrack,
    removeTrack,
    moveItem,
    advanceQueue,
    refreshQueue: loadInitial,
  };
}
