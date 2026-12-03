import { Disc3, Music2 } from 'lucide-react';
import type { DemoTrack } from '../types/playback.types';

interface TrackInfoProps {
  title: string | null;
  artist: string | null;
  licenseInfo: string | null;
  isPlaying: boolean;
  tracks: DemoTrack[];
  currentTrackId: string | null;
  canControl: boolean;
  onSelectTrack: (trackId: string) => void;
}

export function TrackInfo({
  title,
  artist,
  licenseInfo,
  isPlaying,
  tracks,
  currentTrackId,
  canControl,
  onSelectTrack,
}: TrackInfoProps) {
  return (
    <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div className="flex min-w-0 items-center gap-4">
        <div
          className={`relative flex h-16 w-16 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-emerald-500/25 via-teal-500/15 to-indigo-500/25 border border-emerald-500/30 shadow-lg ${
            isPlaying ? 'ring-2 ring-emerald-400/30' : ''
          }`}
        >
          <Disc3 className={`h-8 w-8 text-emerald-300 ${isPlaying ? 'animate-spin' : ''}`} style={{ animationDuration: '6s' }} />
        </div>

        <div className="min-w-0">
          <div className="flex items-center gap-2">
            <span className="inline-flex items-center gap-1 rounded-md bg-zinc-800 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-emerald-300">
              <Music2 className="h-3 w-3" />
              Now Loaded
            </span>
            {licenseInfo && (
              <span className="hidden truncate text-[11px] text-zinc-500 sm:inline">{licenseInfo}</span>
            )}
          </div>
          <h3 className="mt-1 truncate text-lg font-bold text-zinc-100">
            {title || 'No track selected'}
          </h3>
          <p className="truncate text-xs text-zinc-400">{artist || 'Ready for synced playback'}</p>
        </div>
      </div>

      {canControl && tracks.length > 0 && (
        <div className="shrink-0">
          <label htmlFor="demo-track-select" className="sr-only">
            Select demo track
          </label>
          <select
            id="demo-track-select"
            value={currentTrackId ?? ''}
            onChange={(e) => {
              if (e.target.value) onSelectTrack(e.target.value);
            }}
            className="w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-xs font-medium text-zinc-200 focus:border-emerald-500 focus:outline-none sm:w-52"
          >
            {tracks.map((track) => (
              <option key={track.id} value={track.id}>
                {track.title}
              </option>
            ))}
          </select>
        </div>
      )}
    </div>
  );
}
