import { Save, Settings } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import type { Room, RoomVisibility, UpdateRoomPayload } from '../types/room.types';

interface RoomSettingsProps {
  room: Room;
  onSave: (payload: UpdateRoomPayload) => Promise<void>;
}

export function RoomSettings({ room, onSave }: RoomSettingsProps) {
  const [name, setName] = useState(room.name);
  const [description, setDescription] = useState(room.description ?? '');
  const [visibility, setVisibility] = useState<RoomVisibility>(room.visibility);
  const [maxMembers, setMaxMembers] = useState(String(room.maxMembers));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const isClosed = room.status === 'CLOSED';

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (name.trim().length < 2) {
      setError('Room name must be at least 2 characters.');
      return;
    }
    const parsedMax = Number(maxMembers);
    if (!Number.isInteger(parsedMax) || parsedMax < room.activeMemberCount || parsedMax > 200) {
      setError(`Max members must be between ${Math.max(2, room.activeMemberCount)} and 200.`);
      return;
    }

    setError(null);
    setSaving(true);
    try {
      await onSave({
        name: name.trim(),
        description: description.trim(),
        visibility,
        maxMembers: parsedMax,
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save settings.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-5 shadow-xl">
      <div className="flex items-center gap-2">
        <Settings className="h-4 w-4 text-zinc-400" />
        <h2 className="text-sm font-semibold uppercase tracking-wider text-zinc-200">Room Settings</h2>
      </div>

      <form onSubmit={handleSubmit} className="mt-4 space-y-3.5">
        <div>
          <label className="block text-[11px] font-semibold uppercase text-zinc-400">Name</label>
          <input
            type="text"
            value={name}
            disabled={isClosed}
            onChange={(e) => setName(e.target.value)}
            className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-sm text-zinc-100 focus:border-emerald-500 focus:outline-none disabled:opacity-50"
          />
        </div>

        <div>
          <label className="block text-[11px] font-semibold uppercase text-zinc-400">Description</label>
          <textarea
            rows={2}
            value={description}
            disabled={isClosed}
            onChange={(e) => setDescription(e.target.value)}
            className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-sm text-zinc-100 focus:border-emerald-500 focus:outline-none disabled:opacity-50"
          />
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="block text-[11px] font-semibold uppercase text-zinc-400">Visibility</label>
            <select
              value={visibility}
              disabled={isClosed}
              onChange={(e) => setVisibility(e.target.value as RoomVisibility)}
              className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-sm text-zinc-100 focus:border-emerald-500 focus:outline-none"
            >
              <option value="PUBLIC">Public</option>
              <option value="PRIVATE">Private</option>
            </select>
          </div>
          <div>
            <label className="block text-[11px] font-semibold uppercase text-zinc-400">Max Members</label>
            <input
              type="number"
              min={Math.max(2, room.activeMemberCount)}
              max={200}
              value={maxMembers}
              disabled={isClosed}
              onChange={(e) => setMaxMembers(e.target.value)}
              className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-sm text-zinc-100 focus:border-emerald-500 focus:outline-none"
            />
          </div>
        </div>

        {error && <p className="text-xs text-rose-300">{error}</p>}

        <button
          type="submit"
          disabled={saving || isClosed}
          className="inline-flex w-full items-center justify-center gap-2 rounded-xl border border-zinc-700 bg-zinc-800 px-4 py-2 text-xs font-semibold text-zinc-100 transition hover:bg-zinc-700 disabled:opacity-45"
        >
          <Save className="h-3.5 w-3.5" />
          {saving ? 'Saving...' : 'Save Room Settings'}
        </button>
      </form>
    </section>
  );
}
