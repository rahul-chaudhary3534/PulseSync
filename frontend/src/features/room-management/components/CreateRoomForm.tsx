import { useState, type FormEvent } from 'react';
import { Globe, Lock, Sparkles, Users } from 'lucide-react';
import type { CreateRoomPayload, RoomVisibility } from '../types/room.types';

interface CreateRoomFormProps {
  onSubmit: (payload: CreateRoomPayload) => Promise<void>;
  submitting?: boolean;
  serverError?: string | null;
}

export function CreateRoomForm({ onSubmit, submitting = false, serverError = null }: CreateRoomFormProps) {
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [visibility, setVisibility] = useState<RoomVisibility>('PUBLIC');
  const [maxMembers, setMaxMembers] = useState('25');
  const [validationError, setValidationError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmedName = name.trim();
    if (trimmedName.length < 2) {
      setValidationError('Room name must be at least 2 characters.');
      return;
    }
    if (trimmedName.length > 80) {
      setValidationError('Room name cannot exceed 80 characters.');
      return;
    }

    const parsedLimit = Number(maxMembers);
    if (!Number.isInteger(parsedLimit) || parsedLimit < 2 || parsedLimit > 200) {
      setValidationError('Member limit must be a whole number between 2 and 200.');
      return;
    }

    setValidationError(null);
    await onSubmit({
      name: trimmedName,
      description: description.trim() || undefined,
      visibility,
      maxMembers: parsedLimit,
    });
  }

  const displayError = validationError ?? serverError;

  return (
    <form onSubmit={handleSubmit} className="space-y-6" noValidate>
      <div>
        <label htmlFor="room-name" className="block text-xs font-semibold uppercase tracking-wider text-zinc-400">
          Room Name *
        </label>
        <input
          id="room-name"
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="e.g. Midnight Synthwave Sessions"
          maxLength={80}
          className="mt-2 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-4 py-3 text-sm text-zinc-100 placeholder-zinc-500 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
        />
      </div>

      <div>
        <label htmlFor="room-description" className="block text-xs font-semibold uppercase tracking-wider text-zinc-400">
          Description <span className="font-normal text-zinc-500">(optional)</span>
        </label>
        <textarea
          id="room-description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          rows={3}
          maxLength={500}
          placeholder="Set the vibe or share what genres are playing..."
          className="mt-2 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-4 py-3 text-sm text-zinc-100 placeholder-zinc-500 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
        />
      </div>

      <div>
        <span className="block text-xs font-semibold uppercase tracking-wider text-zinc-400">Visibility</span>
        <div className="mt-2 grid grid-cols-1 gap-3 sm:grid-cols-2">
          <button
            type="button"
            onClick={() => setVisibility('PUBLIC')}
            className={`flex items-start gap-3 rounded-xl border p-4 text-left transition ${
              visibility === 'PUBLIC'
                ? 'border-emerald-500/60 bg-emerald-500/10 text-zinc-100'
                : 'border-zinc-800 bg-zinc-950/70 text-zinc-400 hover:border-zinc-700'
            }`}
          >
            <Globe className={`mt-0.5 h-5 w-5 ${visibility === 'PUBLIC' ? 'text-emerald-400' : 'text-zinc-500'}`} />
            <div>
              <p className="text-sm font-semibold">Public Room</p>
              <p className="mt-0.5 text-xs text-zinc-400">Listed in lobby and joinable via room code</p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => setVisibility('PRIVATE')}
            className={`flex items-start gap-3 rounded-xl border p-4 text-left transition ${
              visibility === 'PRIVATE'
                ? 'border-indigo-500/60 bg-indigo-500/10 text-zinc-100'
                : 'border-zinc-800 bg-zinc-950/70 text-zinc-400 hover:border-zinc-700'
            }`}
          >
            <Lock className={`mt-0.5 h-5 w-5 ${visibility === 'PRIVATE' ? 'text-indigo-400' : 'text-zinc-500'}`} />
            <div>
              <p className="text-sm font-semibold">Private Room</p>
              <p className="mt-0.5 text-xs text-zinc-400">Hidden from lobby · invite link required</p>
            </div>
          </button>
        </div>
      </div>

      <div>
        <label htmlFor="max-members" className="block text-xs font-semibold uppercase tracking-wider text-zinc-400">
          Maximum Members
        </label>
        <div className="relative mt-2 max-w-xs">
          <Users className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-zinc-500" />
          <input
            id="max-members"
            type="number"
            min={2}
            max={200}
            value={maxMembers}
            onChange={(e) => setMaxMembers(e.target.value)}
            className="w-full rounded-xl border border-zinc-700 bg-zinc-950 py-2.5 pr-4 pl-10 text-sm text-zinc-100 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
        </div>
        <p className="mt-1 text-xs text-zinc-500">Between 2 and 200 listeners per room.</p>
      </div>

      {displayError && (
        <div role="alert" className="rounded-xl border border-rose-500/35 bg-rose-500/10 px-4 py-3 text-sm text-rose-300">
          {displayError}
        </div>
      )}

      <button
        type="submit"
        disabled={submitting}
        className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-emerald-500 to-teal-400 px-5 py-3 text-sm font-semibold text-zinc-950 shadow-lg shadow-emerald-500/20 transition hover:brightness-110 disabled:opacity-50"
      >
        <Sparkles className="h-4 w-4" />
        {submitting ? 'Creating Room...' : 'Create Listening Room'}
      </button>
    </form>
  );
}
