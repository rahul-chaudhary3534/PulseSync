import type { DriftEvaluation, DriftThresholds, PlaybackState } from '../types/playback.types';

export const DEFAULT_DRIFT_THRESHOLDS: DriftThresholds = {
  ignoreBelowMs: 100,
  seekAboveMs: 500,
  maxRateDelta: 0.05,
};

export function computeExpectedPositionSeconds(
  state: PlaybackState,
  estimatedServerNowMs: number
): number {
  const base = Math.max(0, state.positionSeconds);
  if (state.playbackStatus !== 'PLAYING') {
    return clampPosition(base, state.trackDurationSeconds);
  }
  const elapsedSeconds = Math.max(0, (estimatedServerNowMs - state.serverTimestamp) / 1000);
  const expected = base + elapsedSeconds * (state.playbackRate || 1.0);
  return clampPosition(expected, state.trackDurationSeconds);
}

/**
 * Evaluates drift = expectedPosition - actualPosition (in ms):
 *  - |drift| < 100ms: Synchronized (no correction)
 *  - 100ms <= |drift| <= 500ms: Slight drift (gradual playbackRate nudge)
 *  - |drift| > 500ms: Correcting (controlled seek)
 */
export function evaluateDrift(
  expectedPositionSeconds: number,
  actualPositionSeconds: number,
  basePlaybackRate = 1.0,
  thresholds: DriftThresholds = DEFAULT_DRIFT_THRESHOLDS
): DriftEvaluation {
  const driftMs = Math.round((expectedPositionSeconds - actualPositionSeconds) * 1000);
  const absDriftMs = Math.abs(driftMs);

  if (absDriftMs < thresholds.ignoreBelowMs) {
    return {
      driftMs,
      absDriftMs,
      action: 'NONE',
      recommendedRate: basePlaybackRate,
      syncStatus: 'SYNCHRONIZED',
    };
  }

  if (absDriftMs <= thresholds.seekAboveMs) {
    const ratio = Math.min(1, absDriftMs / thresholds.seekAboveMs);
    const delta = Math.max(0.015, thresholds.maxRateDelta * ratio);
    const signedDelta = driftMs > 0 ? delta : -delta;
    return {
      driftMs,
      absDriftMs,
      action: 'RATE_ADJUST',
      recommendedRate: Number((basePlaybackRate + signedDelta).toFixed(3)),
      syncStatus: 'SLIGHT_DRIFT',
    };
  }

  return {
    driftMs,
    absDriftMs,
    action: 'HARD_SEEK',
    recommendedRate: basePlaybackRate,
    syncStatus: 'CORRECTING',
  };
}

function clampPosition(position: number, duration: number): number {
  if (duration <= 0) return Math.max(0, position);
  return Math.min(Math.max(0, position), duration);
}
