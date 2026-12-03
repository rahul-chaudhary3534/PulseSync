export type PlaybackStatus = 'IDLE' | 'PLAYING' | 'PAUSED' | 'BUFFERING';

export type PlaybackCommandType =
  | 'PLAY'
  | 'PAUSE'
  | 'RESUME'
  | 'SEEK'
  | 'TRACK_CHANGE'
  | 'SYNC_REQUEST';

export type SyncHealthStatus =
  | 'SYNCHRONIZED'
  | 'SLIGHT_DRIFT'
  | 'CORRECTING'
  | 'BUFFERING'
  | 'DISCONNECTED';

export interface PlaybackState {
  roomId: string;
  trackId: string | null;
  trackTitle: string | null;
  trackArtist: string | null;
  trackAudioUrl: string | null;
  trackArtworkUrl: string | null;
  trackDurationSeconds: number;
  trackLicenseInfo: string | null;
  playbackStatus: PlaybackStatus;
  positionSeconds: number;
  serverTimestamp: number;
  sequenceNumber: number;
  playbackRate: number;
  computedCurrentPositionSeconds: number;
}

export interface PlaybackCommandPayload {
  commandType: PlaybackCommandType;
  trackId?: string | null;
  positionSeconds?: number | null;
  playbackRate?: number | null;
  clientSequenceNumber?: number | null;
}

export interface PlaybackEventPayload {
  commandType: PlaybackCommandType;
  triggeredByUserId: string;
  triggeredByName: string;
  state: PlaybackState;
}

export interface DemoTrack {
  id: string;
  title: string;
  artist: string;
  durationSeconds: number;
  audioUrl: string;
  artworkUrl: string;
  licenseInfo: string;
}

export interface ClockSyncRequestPayload {
  clientSendTimeMs: number;
}

export interface ClockSyncResponsePayload {
  clientSendTimeMs: number;
  serverReceiveTimeMs: number;
  serverSendTimeMs: number;
}

export interface ClockSyncSample {
  rttMs: number;
  offsetMs: number;
  capturedAtPerfMs: number;
}

export interface ClockSyncMetrics {
  offsetMs: number;
  rttMs: number;
  sampleCount: number;
  lastSyncedPerfMs: number | null;
}

export interface DriftThresholds {
  ignoreBelowMs: number;
  seekAboveMs: number;
  maxRateDelta: number;
}

export type DriftCorrectionAction = 'NONE' | 'RATE_ADJUST' | 'HARD_SEEK';

export interface DriftEvaluation {
  driftMs: number;
  absDriftMs: number;
  action: DriftCorrectionAction;
  recommendedRate: number;
  syncStatus: SyncHealthStatus;
}
