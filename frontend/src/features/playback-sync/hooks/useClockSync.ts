import { useCallback, useEffect, useRef, useState } from 'react';
import { playbackService } from '../services/playbackService';
import type { ClockSyncMetrics, ClockSyncSample } from '../types/playback.types';
import { computeClockOffsetSample, smoothClockSamples } from '../utils/clockUtils';

export function useClockSync(roomId: string | undefined, enabled: boolean) {
  const samplesRef = useRef<ClockSyncSample[]>([]);
  const [metrics, setMetrics] = useState<ClockSyncMetrics>({
    offsetMs: 0,
    rttMs: 0,
    sampleCount: 0,
    lastSyncedPerfMs: null,
  });

  const sampleOnce = useCallback(async () => {
    if (!roomId || !enabled) return;
    const sendEpochMs = Date.now();
    const perfStart = performance.now();
    try {
      const response = await playbackService.syncClock(roomId, sendEpochMs);
      const perfEnd = performance.now();
      const sample = computeClockOffsetSample(
        sendEpochMs,
        perfStart,
        perfEnd,
        response.serverReceiveTimeMs,
        response.serverSendTimeMs
      );
      samplesRef.current = [...samplesRef.current.slice(-7), sample];
      setMetrics(smoothClockSamples(samplesRef.current));
    } catch {
      // Retain existing offset estimate on transient network failure
    }
  }, [roomId, enabled]);

  const refreshClockSync = useCallback(async () => {
    await sampleOnce();
  }, [sampleOnce]);

  useEffect(() => {
    if (!roomId || !enabled) return;
    let cancelled = false;

    async function bootstrapBurst() {
      for (let i = 0; i < 3; i++) {
        if (cancelled) return;
        await sampleOnce();
      }
    }

    void bootstrapBurst();
    const intervalId = window.setInterval(() => {
      void sampleOnce();
    }, 20000);

    return () => {
      cancelled = true;
      window.clearInterval(intervalId);
    };
  }, [roomId, enabled, sampleOnce]);

  return {
    clockMetrics: metrics,
    refreshClockSync,
  };
}
