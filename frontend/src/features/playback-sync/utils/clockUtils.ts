import type { ClockSyncMetrics, ClockSyncSample } from '../types/playback.types';

/**
 * Computes an NTP-style clock offset sample using monotonic performance.now()
 * for local RTT elapsed measurement so local wall-clock jitter does not skew RTT.
 */
export function computeClockOffsetSample(
  clientSendEpochMs: number,
  clientPerfStartMs: number,
  clientPerfEndMs: number,
  serverReceiveMs: number,
  serverSendMs: number
): ClockSyncSample {
  const totalRttMs = Math.max(0, clientPerfEndMs - clientPerfStartMs);
  const serverProcessingMs = Math.max(0, serverSendMs - serverReceiveMs);
  const networkRttMs = Math.max(0, totalRttMs - serverProcessingMs);
  const clientMidpointEpochMs = clientSendEpochMs + totalRttMs / 2;
  const serverMidpointMs = (serverReceiveMs + serverSendMs) / 2;

  return {
    rttMs: networkRttMs,
    offsetMs: serverMidpointMs - clientMidpointEpochMs,
    capturedAtPerfMs: clientPerfEndMs,
  };
}

/**
 * Filters high-RTT outliers (keeping the fastest 60% of samples) and averages
 * the remaining offsets to produce a stable clock offset estimate.
 */
export function smoothClockSamples(samples: ClockSyncSample[], maxSamples = 6): ClockSyncMetrics {
  if (samples.length === 0) {
    return {
      offsetMs: 0,
      rttMs: 0,
      sampleCount: 0,
      lastSyncedPerfMs: null,
    };
  }

  const recent = samples.slice(-maxSamples);
  const sortedByRtt = [...recent].sort((a, b) => a.rttMs - b.rttMs);
  const keepCount = Math.max(1, Math.ceil(sortedByRtt.length * 0.6));
  const best = sortedByRtt.slice(0, keepCount);

  const avgOffset = best.reduce((acc, s) => acc + s.offsetMs, 0) / best.length;
  const avgRtt = best.reduce((acc, s) => acc + s.rttMs, 0) / best.length;

  return {
    offsetMs: Math.round(avgOffset),
    rttMs: Math.round(avgRtt),
    sampleCount: recent.length,
    lastSyncedPerfMs: recent[recent.length - 1].capturedAtPerfMs,
  };
}

export function estimateServerNowMs(offsetMs: number): number {
  return Date.now() + offsetMs;
}
