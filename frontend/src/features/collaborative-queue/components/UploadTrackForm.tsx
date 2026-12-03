import { FileAudio, Upload } from 'lucide-react';
import { useState, type ChangeEvent, type FormEvent } from 'react';
import { formatTrackDuration } from '../utils/queueHelpers';

interface UploadTrackFormProps {
  defaultArtist: string;
  uploading: boolean;
  onUpload: (
    file: File,
    metadata: { title: string; artist: string; durationSeconds: number; autoQueue: boolean }
  ) => Promise<boolean>;
}

const MAX_FILE_BYTES = 25 * 1024 * 1024;

function stripExtension(filename: string): string {
  const dot = filename.lastIndexOf('.');
  return dot > 0 ? filename.slice(0, dot) : filename;
}

function readAudioDuration(file: File): Promise<number> {
  return new Promise((resolve) => {
    if (typeof URL === 'undefined' || typeof URL.createObjectURL !== 'function') {
      resolve(180);
      return;
    }
    const objectUrl = URL.createObjectURL(file);
    const probe = new Audio();
    const cleanup = () => {
      probe.removeAttribute('src');
      URL.revokeObjectURL(objectUrl);
    };

    const timer = window.setTimeout(() => {
      cleanup();
      resolve(180);
    }, 2500);

    probe.onloadedmetadata = () => {
      window.clearTimeout(timer);
      const dur = Number.isFinite(probe.duration) && probe.duration > 0 ? probe.duration : 180;
      cleanup();
      resolve(Math.round(dur));
    };
    probe.onerror = () => {
      window.clearTimeout(timer);
      cleanup();
      resolve(180);
    };
    probe.src = objectUrl;
  });
}

export function UploadTrackForm({ defaultArtist, uploading, onUpload }: UploadTrackFormProps) {
  const [file, setFile] = useState<File | null>(null);
  const [title, setTitle] = useState('');
  const [artist, setArtist] = useState(defaultArtist);
  const [durationSeconds, setDurationSeconds] = useState<number>(180);
  const [error, setError] = useState<string | null>(null);

  async function handleFileChange(e: ChangeEvent<HTMLInputElement>) {
    const selected = e.target.files?.[0] ?? null;
    setError(null);
    if (!selected) {
      setFile(null);
      return;
    }
    if (selected.size > MAX_FILE_BYTES) {
      setError('File size exceeds the 25 MB upload limit.');
      setFile(null);
      return;
    }
    setFile(selected);
    setTitle(stripExtension(selected.name));
    if (!artist.trim()) setArtist(defaultArtist);
    const detected = await readAudioDuration(selected);
    setDurationSeconds(detected);
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!file) {
      setError('Select an audio file first.');
      return;
    }
    if (title.trim().length < 1) {
      setError('Track title is required.');
      return;
    }
    setError(null);
    const ok = await onUpload(file, {
      title: title.trim(),
      artist: artist.trim() || defaultArtist,
      durationSeconds,
      autoQueue: true,
    });
    if (ok) {
      setFile(null);
      setTitle('');
      setDurationSeconds(180);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-3">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <label className="flex flex-1 cursor-pointer items-center gap-3 rounded-xl border border-dashed border-zinc-700 bg-zinc-950 px-4 py-3 text-xs text-zinc-300 transition hover:border-emerald-500/60">
          <FileAudio className="h-5 w-5 shrink-0 text-emerald-400" />
          <div className="min-w-0 flex-1">
            <p className="truncate font-semibold text-zinc-100">
              {file ? file.name : 'Choose an audio file (.mp3, .wav, .ogg, .m4a, .flac)'}
            </p>
            <p className="text-[11px] text-zinc-500">
              {file
                ? `${(file.size / (1024 * 1024)).toFixed(2)} MB · Duration ${formatTrackDuration(durationSeconds)}`
                : 'Max 25 MB · Shared with everyone in synced playback'}
            </p>
          </div>
          <input
            type="file"
            aria-label="Upload audio file"
            accept=".mp3,.wav,.ogg,.m4a,.aac,.webm,.flac,audio/*"
            onChange={(e) => void handleFileChange(e)}
            className="hidden"
          />
        </label>
      </div>

      {file && (
        <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
          <div>
            <label htmlFor="upload-track-title" className="block text-[11px] font-semibold uppercase text-zinc-400">
              Track Title
            </label>
            <input
              id="upload-track-title"
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              maxLength={160}
              className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-xs text-zinc-100 focus:border-emerald-500 focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="upload-track-artist" className="block text-[11px] font-semibold uppercase text-zinc-400">
              Artist
            </label>
            <input
              id="upload-track-artist"
              type="text"
              value={artist}
              onChange={(e) => setArtist(e.target.value)}
              maxLength={120}
              className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-xs text-zinc-100 focus:border-emerald-500 focus:outline-none"
            />
          </div>
        </div>
      )}

      {error && (
        <p role="alert" className="rounded-lg border border-rose-500/35 bg-rose-500/10 px-3 py-2 text-xs text-rose-300">
          {error}
        </p>
      )}

      {file && (
        <button
          type="submit"
          disabled={uploading}
          className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-emerald-500 px-4 py-2 text-xs font-semibold text-zinc-950 transition hover:bg-emerald-400 disabled:opacity-50"
        >
          <Upload className="h-3.5 w-3.5" />
          {uploading ? 'Uploading & Queuing...' : 'Upload & Add to Queue'}
        </button>
      )}
    </form>
  );
}
