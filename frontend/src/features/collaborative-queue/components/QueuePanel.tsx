import { AlertCircle, ListMusic, PlusCircle, Upload } from 'lucide-react';
import { useMemo, useRef, useState } from 'react';
import { LoadingSpinner } from '../../../shared/components/LoadingSpinner';
import { useQueue } from '../hooks/useQueue';
import { canRemoveQueueItem } from '../utils/queueHelpers';
import { CurrentTrackCard } from './CurrentTrackCard';
import { QueueControls } from './QueueControls';
import { QueueEmptyState } from './QueueEmptyState';
import { QueueItem } from './QueueItem';
import { TrackSearch } from './TrackSearch';
import { UploadTrackForm } from './UploadTrackForm';

export function QueuePanel({ roomId }: { roomId: string }) {
  const {
    queue,
    tracks,
    loading,
    searching,
    mutating,
    uploading,
    error,
    canManageQueue,
    currentUserId,
    defaultArtistName,
    searchTracks,
    addTrack,
    uploadTrack,
    removeTrack,
    moveItem,
    advanceQueue,
  } = useQueue(roomId);

  const [catalogOpen, setCatalogOpen] = useState(true);
  const [uploadOpen, setUploadOpen] = useState(false);
  const dragIndexRef = useRef<number | null>(null);

  const queuedTrackIds = useMemo(() => {
    const ids = new Set<string>();
    if (queue?.currentItem) ids.add(queue.currentItem.track.id);
    queue?.upcoming.forEach((item) => ids.add(item.track.id));
    return ids;
  }, [queue]);

  if (loading && !queue) {
    return (
      <section className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-6 shadow-xl">
        <LoadingSpinner label="Loading collaborative queue..." />
      </section>
    );
  }

  return (
    <section
      data-testid="collaborative-queue-panel"
      className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-6 shadow-xl space-y-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <ListMusic className="h-5 w-5 text-indigo-400" />
          <div>
            <h2 className="text-base font-bold text-zinc-100">
              Collaborative Queue ({queue?.totalUpcomingCount ?? 0} upcoming)
            </h2>
            <p className="text-xs text-zinc-400">
              Search the catalog or upload your own audio files to listen together.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setUploadOpen((prev) => !prev)}
            className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium transition ${
              uploadOpen
                ? 'border-emerald-500/50 bg-emerald-500/15 text-emerald-300'
                : 'border-zinc-700 bg-zinc-950 text-zinc-200 hover:bg-zinc-800'
            }`}
          >
            <Upload className="h-3.5 w-3.5 text-emerald-400" />
            Upload Audio
          </button>

          <button
            type="button"
            onClick={() => setCatalogOpen((prev) => !prev)}
            className="inline-flex items-center gap-1.5 rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-1.5 text-xs font-medium text-zinc-200 hover:bg-zinc-800"
          >
            <PlusCircle className="h-3.5 w-3.5 text-indigo-400" />
            {catalogOpen ? 'Hide Catalog' : 'Add Tracks'}
          </button>

          <QueueControls
            canAdvance={canManageQueue}
            hasUpcoming={(queue?.upcoming.length ?? 0) > 0}
            busy={mutating}
            onAdvance={() => void advanceQueue(false, queue?.currentItem?.id)}
          />
        </div>
      </div>

      {error && (
        <div role="alert" className="flex items-center gap-2 rounded-xl border border-rose-500/35 bg-rose-500/10 px-4 py-3 text-xs text-rose-300">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {uploadOpen && (
        <div className="rounded-2xl border border-emerald-500/30 bg-zinc-950/75 p-4">
          <UploadTrackForm
            defaultArtist={defaultArtistName}
            uploading={uploading}
            onUpload={async (file, meta) => {
              const ok = await uploadTrack(file, meta);
              if (ok) setUploadOpen(false);
              return ok;
            }}
          />
        </div>
      )}

      {catalogOpen && (
        <div className="rounded-2xl border border-zinc-800 bg-zinc-950/60 p-4">
          <TrackSearch
            tracks={tracks}
            queuedTrackIds={queuedTrackIds}
            searching={searching}
            mutating={mutating}
            onSearch={searchTracks}
            onAddTrack={addTrack}
          />
        </div>
      )}

      <CurrentTrackCard item={queue?.currentItem ?? null} />

      <div className="space-y-2.5">
        <h3 className="text-xs font-semibold uppercase tracking-wider text-zinc-400">Up Next</h3>
        {!queue || queue.upcoming.length === 0 ? (
          <QueueEmptyState />
        ) : (
          <div className="space-y-2">
            {queue.upcoming.map((item, idx) => (
              <QueueItem
                key={item.id}
                item={item}
                index={idx}
                totalCount={queue.upcoming.length}
                canReorder={canManageQueue}
                canRemove={canRemoveQueueItem(item, currentUserId, canManageQueue)}
                onMoveUp={() => void moveItem(idx, idx - 1)}
                onMoveDown={() => void moveItem(idx, idx + 1)}
                onRemove={() => void removeTrack(item.id)}
                onDragStart={(startIdx) => {
                  dragIndexRef.current = startIdx;
                }}
                onDropOnItem={(targetIdx) => {
                  if (dragIndexRef.current !== null && dragIndexRef.current !== targetIdx) {
                    void moveItem(dragIndexRef.current, targetIdx);
                  }
                  dragIndexRef.current = null;
                }}
              />
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
