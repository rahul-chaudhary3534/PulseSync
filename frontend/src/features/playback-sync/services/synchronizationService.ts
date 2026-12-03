import type { DriftEvaluation, DriftThresholds, PlaybackState } from '../types/playback.types';
import { estimateServerNowMs } from '../utils/clockUtils';
import {
  computeExpectedPositionSeconds,
  DEFAULT_DRIFT_THRESHOLDS,
  evaluateDrift,
} from '../utils/driftCalculator';

export const synchronizationService = {
  getExpectedPosition(state: PlaybackState, clockOffsetMs: number): number {
    const serverNowMs = estimateServerNowMs(clockOffsetMs);
    return computeExpectedPositionSeconds(state, serverNowMs);
  },

  measureAndEvaluate(
    state: PlaybackState,
    actualPositionSeconds: number,
    clockOffsetMs: number,
    thresholds: DriftThresholds = DEFAULT_DRIFT_THRESHOLDS
  ): DriftEvaluation {
    const expected = this.getExpectedPosition(state, clockOffsetMs);
    return evaluateDrift(expected, actualPositionSeconds, state.playbackRate || 1.0, thresholds);
  },
};
