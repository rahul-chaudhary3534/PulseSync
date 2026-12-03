import { useCallback, useEffect, useRef, useState } from 'react';
import { resolveMediaUrl } from '../../../shared/services/apiClient';
import type { WsConnectionStatus } from '../../../shared/services/wsClient';
import { synchronizationService } from '../services/synchronizationService';
import type { PlaybackState, SyncHealthStatus } from '../types/playback.types';
import type { AudioEngineHandle } from './useAudioEngine';

export function usePlaybackSync(
  state: PlaybackState | null,
  clockOffsetMs: number,
  wsStatus: WsConnectionStatus,
  audio: AudioEngineHandle
) {
  const [syncStatus, setSyncStatus] = useState<SyncHealthStatus>('SYNCHRONIZED');
  const [driftMs, setDriftMs] = useState<number>(0);
  const lastAppliedKeyRef = useRef<string>('');

  const synchronizeNow = useCallback(
    async (targetState: PlaybackState, forceSeek = false) => {
      const resolvedUrl = resolveMediaUrl(targetState.trackAudioUrl);
      if (resolvedUrl) {
        audio.loadTrack(resolvedUrl);
      }

      const expected = synchronizationService.getExpectedPosition(targetState, clockOffsetMs);
      const actual = audio.getCurrentTime();
      const diffMs = Math.abs(expected - actual) * 1000;

      if (forceSeek || diffMs > 500) {
        audio.seek(expected);
        audio.setPlaybackRate(targetState.playbackRate || 1.0);
        setDriftMs(0);
        setSyncStatus('SYNCHRONIZED');
      }

      if (targetState.playbackStatus === 'PLAYING') {
        await audio.play();
      } else {
        audio.pause();
        audio.setPlaybackRate(1.0);
        if (Math.abs(expected - audio.getCurrentTime()) * 1000 > 150) {
          audio.seek(expected);
        }
        setDriftMs(0);
        setSyncStatus('SYNCHRONIZED');
      }
    },
    [audio, clockOffsetMs]
  );

  // React to authoritative state updates (late-join, play/pause, seek, track change)
  useEffect(() => {
    if (!state) return;
    const key = `${state.sequenceNumber}:${state.trackId ?? ''}:${state.playbackStatus}:${state.positionSeconds}`;
    if (lastAppliedKeyRef.current === key) return;

    const isMajorChange =
      lastAppliedKeyRef.current === '' ||
      !lastAppliedKeyRef.current.includes(`:${state.trackId ?? ''}:`);
    lastAppliedKeyRef.current = key;

    void synchronizeNow(state, isMajorChange || state.playbackStatus !== 'PLAYING');
  }, [state, synchronizeNow]);

  // Continuous drift monitoring loop while playing
  useEffect(() => {
    if (wsStatus !== 'connected') {
      setSyncStatus('DISCONNECTED');
      return;
    }

    if (audio.isBuffering) {
      setSyncStatus('BUFFERING');
      return;
    }

    if (!state || state.playbackStatus !== 'PLAYING') {
      setSyncStatus('SYNCHRONIZED');
      setDriftMs(0);
      return;
    }

    const timer = window.setInterval(() => {
      if (audio.isBuffering || audio.autoplayBlocked || audio.hasEnded) {
        return;
      }

      const actual = audio.getCurrentTime();
      const evaluation = synchronizationService.measureAndEvaluate(state, actual, clockOffsetMs);
      setDriftMs(evaluation.driftMs);
      setSyncStatus(evaluation.syncStatus);

      if (evaluation.action === 'NONE') {
        audio.setPlaybackRate(state.playbackRate || 1.0);
      } else if (evaluation.action === 'RATE_ADJUST') {
        const applied = audio.setPlaybackRate(evaluation.recommendedRate);
        if (!applied) {
          const expected = synchronizationService.getExpectedPosition(state, clockOffsetMs);
          audio.seek(expected);
        }
      } else if (evaluation.action === 'HARD_SEEK') {
        const expected = synchronizationService.getExpectedPosition(state, clockOffsetMs);
        audio.seek(expected);
        audio.setPlaybackRate(state.playbackRate || 1.0);
      }
    }, 1000);

    return () => {
      window.clearInterval(timer);
    };
  }, [state, clockOffsetMs, wsStatus, audio]);

  return {
    syncStatus,
    driftMs,
    synchronizeNow,
  };
}
