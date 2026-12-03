import type { QueueItemData } from '../types/queue.types';

export function formatTrackDuration(totalSeconds: number): string {
  if (!Number.isFinite(totalSeconds) || totalSeconds < 0) return '0:00';
  const rounded = Math.floor(totalSeconds);
  const mins = Math.floor(rounded / 60);
  const secs = rounded % 60;
  return `${mins}:${secs.toString().padStart(2, '0')}`;
}

export function reorderQueueList(
  items: QueueItemData[],
  fromIndex: number,
  toIndex: number
): QueueItemData[] {
  if (
    fromIndex < 0 ||
    toIndex < 0 ||
    fromIndex >= items.length ||
    toIndex >= items.length ||
    fromIndex === toIndex
  ) {
    return items;
  }
  const copy = [...items];
  const [moved] = copy.splice(fromIndex, 1);
  copy.splice(toIndex, 0, moved);
  return copy.map((item, idx) => ({ ...item, position: idx }));
}

export function canRemoveQueueItem(
  item: QueueItemData,
  currentUserId: string | undefined,
  canManageQueue: boolean
): boolean {
  if (item.status !== 'QUEUED') return false;
  if (canManageQueue) return true;
  return Boolean(currentUserId && item.addedByUserId === currentUserId);
}
