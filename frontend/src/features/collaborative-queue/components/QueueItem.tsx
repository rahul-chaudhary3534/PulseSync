import { ArrowDown, ArrowUp, GripVertical, Trash2 } from 'lucide-react';
import type { DragEvent } from 'react';
import type { QueueItemData } from '../types/queue.types';
import { formatTrackDuration } from '../utils/queueHelpers';
import { QueuePositionIndicator } from './QueuePositionIndicator';

interface QueueItemProps {
  item: QueueItemData;
  index: number;
  totalCount: number;
  canReorder: boolean;
  canRemove: boolean;
  onMoveUp: () => void;
  onMoveDown: () => void;
  onRemove: () => void;
  onDragStart: (index: number) => void;
  onDropOnItem: (targetIndex: number) => void;
}

export function QueueItem({
  item,
  index,
  totalCount,
  canReorder,
  canRemove,
  onMoveUp,
  onMoveDown,
  onRemove,
  onDragStart,
  onDropOnItem,
}: QueueItemProps) {
  function handleDragOver(e: DragEvent<HTMLDivElement>) {
    if (!canReorder) return;
    e.preventDefault();
  }

  return (
    <div
      data-testid={`queue-item-${item.id}`}
      draggable={canReorder}
      onDragStart={() => onDragStart(index)}
      onDragOver={handleDragOver}
      onDrop={() => onDropOnItem(index)}
      className="flex items-center justify-between gap-3 rounded-xl border border-zinc-800/90 bg-zinc-900/70 px-3.5 py-2.5 transition hover:border-zinc-700"
    >
      <div className="flex min-w-0 items-center gap-3">
        {canReorder && (
          <span
            className="cursor-grab text-zinc-500 hover:text-zinc-300"
            title="Drag to reorder"
            aria-hidden="true"
          >
            <GripVertical className="h-4 w-4" />
          </span>
        )}
        <QueuePositionIndicator position={index} />

        <div className="min-w-0">
          <p className="truncate text-sm font-semibold text-zinc-100">{item.track.title}</p>
          <p className="truncate text-xs text-zinc-400">
            {item.track.artist} · <span className="font-mono">{formatTrackDuration(item.track.durationSeconds)}</span>
            {' · '}
            Added by <span className="text-zinc-300">{item.addedByName}</span>
          </p>
        </div>
      </div>

      <div className="flex shrink-0 items-center gap-1">
        {canReorder && (
          <>
            <button
              type="button"
              disabled={index === 0}
              onClick={onMoveUp}
              aria-label={`Move ${item.track.title} up`}
              className="rounded-lg p-1.5 text-zinc-400 transition hover:bg-zinc-800 hover:text-zinc-200 disabled:opacity-30"
            >
              <ArrowUp className="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              disabled={index === totalCount - 1}
              onClick={onMoveDown}
              aria-label={`Move ${item.track.title} down`}
              className="rounded-lg p-1.5 text-zinc-400 transition hover:bg-zinc-800 hover:text-zinc-200 disabled:opacity-30"
            >
              <ArrowDown className="h-3.5 w-3.5" />
            </button>
          </>
        )}

        {canRemove && (
          <button
            type="button"
            onClick={onRemove}
            aria-label={`Remove ${item.track.title}`}
            className="rounded-lg p-1.5 text-zinc-400 transition hover:bg-rose-500/15 hover:text-rose-400"
          >
            <Trash2 className="h-3.5 w-3.5" />
          </button>
        )}
      </div>
    </div>
  );
}
