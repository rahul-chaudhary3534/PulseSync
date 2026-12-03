import { AlertTriangle, Volume2 } from 'lucide-react';
import { LoadingSpinner } from '../../../shared/components/LoadingSpinner';
import { useAuth } from '../../../shared/hooks/useAuth';
import { usePlayback } from '../hooks/usePlayback';
import { ConnectionStatus } from './ConnectionStatus';
import { DriftIndicator } from './DriftIndicator';
import { PlaybackControls } from './PlaybackControls';
import { ProgressBar } from './ProgressBar';
import { SyncStatusIndicator } from './SyncStatusIndicator';
import { TrackInfo } from './TrackInfo';
import { VolumeControl } from './VolumeControl';

export interface MusicPlayerProps {
  roomId: string;
  canControl: boolean;
}

export function MusicPlayer({ roomId, canControl }: MusicPlayerProps) {
  const { wsStatus } = useAuth();
  const {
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
  } = usePlayback(roomId, canControl);

  if (loading && !state) {
    return (
      <section className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-6 shadow-xl">
        <LoadingSpinner label="Synchronizing playback state..." />
      </section>
    );
  }

  const effectiveDuration = audio.duration > 0 ? audio.duration : (state?.trackDurationSeconds ?? 0);
  const displayedPosition = audio.currentTime > 0 ? audio.currentTime : (state?.computedCurrentPositionSeconds ?? 0);
  const isPlaying = state?.playbackStatus === 'PLAYING';

  return (
    <section
      data-testid="music-player"
      className="rounded-2xl border border-zinc-800 bg-gradient-to-br from-zinc-900/90 via-zinc-900/75 to-zinc-950 p-6 shadow-2xl space-y-5"
    >
      {/* Top Status Bar */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-zinc-800/80 pb-4">
        <div className="flex flex-wrap items-center gap-2">
          <SyncStatusIndicator status={syncStatus} />
          <DriftIndicator driftMs={driftMs} clockMetrics={clockMetrics} />
        </div>
        <ConnectionStatus wsStatus={wsStatus} onResync={() => void requestResync()} />
      </div>

      {/* Autoplay Permission Banner */}
      {audio.autoplayBlocked && isPlaying && (
        <div
          role="status"
          className="flex flex-col gap-3 rounded-xl border border-emerald-500/40 bg-emerald-500/10 p-4 sm:flex-row sm:items-center sm:justify-between"
        >
          <div className="flex items-center gap-3">
            <Volume2 className="h-5 w-5 shrink-0 text-emerald-400" />
            <div>
              <p className="text-sm font-semibold text-emerald-200">Audio playback paused by browser autoplay policy</p>
              <p className="text-xs text-emerald-300/80">
                Click below to start listening in sync at the current room position.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => void requestResync()}
            className="shrink-0 rounded-xl bg-emerald-500 px-4 py-2 text-xs font-bold text-zinc-950 transition hover:bg-emerald-400"
          >
            Enable Synced Audio
          </button>
        </div>
      )}

      {/* Error Banner */}
      {(error || audio.audioError) && (
        <div
          role="alert"
          className="flex items-center gap-2.5 rounded-xl border border-rose-500/35 bg-rose-500/10 px-4 py-3 text-xs text-rose-300"
        >
          <AlertTriangle className="h-4 w-4 shrink-0 text-rose-400" />
          <span>{audio.audioError ?? error}</span>
        </div>
      )}

      {/* Track Info & Track Switcher */}
      <TrackInfo
        title={state?.trackTitle ?? null}
        artist={state?.trackArtist ?? null}
        licenseInfo={state?.trackLicenseInfo ?? null}
        isPlaying={Boolean(isPlaying && !audio.isBuffering && !audio.autoplayBlocked)}
        tracks={tracks}
        currentTrackId={state?.trackId ?? null}
        canControl={canControl}
        onSelectTrack={(id) => void changeTrack(id)}
      />

      {/* Seek & Progress Bar */}
      <ProgressBar
        currentTime={displayedPosition}
        duration={effectiveDuration}
        canSeek={canControl && !commandPending}
        onSeek={(seconds) => void seekTo(seconds)}
      />

      {/* Playback Controls & Volume */}
      <div className="flex flex-wrap items-center justify-between gap-4 pt-1">
        <PlaybackControls
          isPlaying={Boolean(isPlaying)}
          canControl={canControl}
          disabled={commandPending || !state}
          currentTime={displayedPosition}
          duration={effectiveDuration}
          onTogglePlayPause={() => void togglePlayPause()}
          onSeekOffset={(delta) =>
            void seekTo(Math.min(effectiveDuration || 0, Math.max(0, displayedPosition + delta)))
          }
        />

        <VolumeControl
          volume={audio.volume}
          muted={audio.muted}
          onChangeVolume={audio.setVolume}
          onToggleMute={audio.toggleMute}
        />
      </div>
    </section>
  );
}
