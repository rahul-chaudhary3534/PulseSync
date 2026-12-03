import { useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from '../../../shared/hooks/useAuth';
import { useToast } from '../../../shared/hooks/useToast';
import { ApiClientError } from '../../../shared/services/apiClient';
import { wsClient } from '../../../shared/services/wsClient';
import { playbackService } from '../services/playbackService';
import { playbackSocketService } from '../services/playbackSocketService';
import type { DemoTrack, PlaybackCommandPayload, PlaybackState } from '../types/playback.types';
import { useAudioEngine } from './useAudioEngine';
import { useClockSync } from './useClockSync';
import { usePlaybackSync } from './usePlaybackSync';

export function usePlayback(roomId: string | undefined, canControl: boolean) {
  const { session, wsStatus } = useAuth();
  const { addToast } = useToast();

  const [state, setState] = useState<PlaybackState | null>(null);
  const [tracks, setTracks] = useState<DemoTrack[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [commandPending, setCommandPending] = useState<boolean>(false);

  const latestSeqRef = useRef<number>(0);
  const prevWsStatusRef = useRef(wsStatus);

  const audio = useAudioEngine();
  const { clockMetrics, refreshClockSync } = useClockSync(roomId, Boolean(session));
  const { syncStatus, driftMs, synchronizeNow } = usePlaybackSync(
    state,
    clockMetrics.offsetMs,
    wsStatus,
    audio
  );

  const applyAuthoritativeState = useCallback((next: PlaybackState) => {
    if (next.sequenceNumber < latestSeqRef.current) {
      return;
    }
    latestSeqRef.current = next.sequenceNumber;
    setState(next);
  }, []);

  const fetchInitialState = useCallback(async () => {
    if (!roomId || !session) return;
    setLoading(true);
    setError(null);
    try {
      const [playbackState, demoTracks] = await Promise.all([
        playbackService.getPlaybackState(roomId),
        playbackService.listDemoTracks(roomId),
      ]);
      applyAuthoritativeState(playbackState);
      setTracks(demoTracks);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load playback state.');
    } finally {
      setLoading(false);
    }
  }, [roomId, session, applyAuthoritativeState]);

  useEffect(() => {
    void fetchInitialState();
  }, [fetchInitialState]);

  // Subscribe to real-time playback updates
  useEffect(() => {
    if (!roomId || !session?.token) return;
    wsClient.connect(session.token);

    return playbackSocketService.subscribeToRoomPlayback({
      roomId,
      getLatestSequence: () => latestSeqRef.current,
      onStateReceived: (nextState, eventType, payload) => {
        applyAuthoritativeState(nextState);
        if (eventType === 'TRACK_CHANGED' && payload.triggeredByUserId !== session.userId) {
          addToast(`${payload.triggeredByName} changed track to ${nextState.trackTitle ?? 'next track'}`, {
            variant: 'info',
          });
        }
      },
    });
  }, [roomId, session?.token, session?.userId, applyAuthoritativeState, addToast]);

  // Automatically resync after WebSocket reconnect
  useEffect(() => {
    const previous = prevWsStatusRef.current;
    prevWsStatusRef.current = wsStatus;
    if (wsStatus === 'connected' && (previous === 'reconnecting' || previous === 'connecting') && roomId && session) {
      void refreshClockSync();
      void playbackService.getPlaybackState(roomId).then((fresh) => {
        applyAuthoritativeState(fresh);
        void synchronizeNow(fresh, true);
      });
    }
  }, [wsStatus, roomId, session, refreshClockSync, applyAuthoritativeState, synchronizeNow]);

  const sendCommand = useCallback(
    async (command: PlaybackCommandPayload) => {
      if (!roomId) return;
      if (!canControl && command.commandType !== 'SYNC_REQUEST') {
        addToast('Only the Host or a DJ can control shared playback', { variant: 'warning' });
        return;
      }

      setCommandPending(true);
      setError(null);
      try {
        const updated = await playbackService.sendCommand(roomId, {
          ...command,
          clientSequenceNumber: latestSeqRef.current,
        });
        applyAuthoritativeState(updated);
      } catch (err) {
        const message = err instanceof ApiClientError ? err.message : 'Playback command failed.';
        setError(message);
        addToast(message, { variant: 'error' });
      } finally {
        setCommandPending(false);
      }
    },
    [roomId, canControl, applyAuthoritativeState, addToast]
  );

  const togglePlayPause = useCallback(async () => {
    if (!state) return;
    if (state.playbackStatus === 'PLAYING') {
      await sendCommand({ commandType: 'PAUSE', positionSeconds: audio.getCurrentTime() });
    } else {
      await sendCommand({ commandType: 'PLAY', positionSeconds: audio.getCurrentTime() });
    }
  }, [state, sendCommand, audio]);

  const seekTo = useCallback(
    async (seconds: number) => {
      await sendCommand({ commandType: 'SEEK', positionSeconds: seconds });
    },
    [sendCommand]
  );

  const changeTrack = useCallback(
    async (trackId: string) => {
      await sendCommand({ commandType: 'TRACK_CHANGE', trackId });
    },
    [sendCommand]
  );

  const requestResync = useCallback(async () => {
    if (!roomId) return;
    await refreshClockSync();
    const fresh = await playbackService.requestSync(roomId);
    applyAuthoritativeState(fresh);
    await synchronizeNow(fresh, true);
    addToast('Playback synchronized with room clock', { variant: 'success' });
  }, [roomId, refreshClockSync, applyAuthoritativeState, synchronizeNow, addToast]);

  return {
    state,
    tracks,
    loading,
    error,
    commandPending,
    audio,
    clockMetrics,
    syncStatus,
    driftMs,
    togglePlayPause,
    seekTo,
    changeTrack,
    requestResync,
  };
}
