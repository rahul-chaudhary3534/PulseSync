import { Search, X } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import type { CatalogTrack } from '../types/queue.types';
import { TrackCard } from './TrackCard';

interface TrackSearchProps {
  tracks: CatalogTrack[];
  queuedTrackIds: Set<string>;
  searching: boolean;
  mutating: boolean;
  onSearch: (query: string) => Promise<void>;
  onAddTrack: (trackId: string) => Promise<void>;
}

export function TrackSearch({
  tracks,
  queuedTrackIds,
  searching,
  mutating,
  onSearch,
  onAddTrack,
}: TrackSearchProps) {
  const [query, setQuery] = useState('');

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    void onSearch(query);
  }

  function handleClear() {
    setQuery('');
    void onSearch('');
  }

  return (
    <div className="space-y-3">
      <form onSubmit={handleSubmit} className="flex gap-2">
        <div className="relative flex-1">
          <Search className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-zinc-500" />
          <input
            type="text"
            aria-label="Search demo tracks"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              void onSearch(e.target.value);
            }}
            placeholder="Search demo tracks by title or artist..."
            className="w-full rounded-xl border border-zinc-700 bg-zinc-950 py-2 pr-9 pl-10 text-sm text-zinc-100 placeholder-zinc-500 focus:border-emerald-500 focus:outline-none"
          />
          {query && (
            <button
              type="button"
              onClick={handleClear}
              aria-label="Clear search"
              className="absolute top-1/2 right-2.5 -translate-y-1/2 rounded-md p-1 text-zinc-400 hover:text-zinc-200"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          )}
        </div>
      </form>

      <div className="max-h-56 space-y-2 overflow-y-auto pr-1">
        {searching ? (
          <p className="py-4 text-center text-xs text-zinc-500">Searching catalog...</p>
        ) : tracks.length === 0 ? (
          <p className="rounded-xl border border-dashed border-zinc-800 py-6 text-center text-xs text-zinc-500">
            No demo tracks match "{query}".
          </p>
        ) : (
          tracks.map((track) => (
            <TrackCard
              key={track.id}
              track={track}
              alreadyQueued={queuedTrackIds.has(track.id)}
              disabled={mutating}
              onAdd={(id) => void onAddTrack(id)}
            />
          ))
        )}
      </div>
    </div>
  );
}
