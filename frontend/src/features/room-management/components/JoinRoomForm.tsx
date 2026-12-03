import { useState, type FormEvent } from 'react';
import { ArrowRight, KeyRound } from 'lucide-react';
import { formatRoomCodeInput, isValidRoomCodeFormat } from '../utils/roomHelpers';

interface JoinRoomFormProps {
  onJoinByCode: (roomCode: string) => Promise<void>;
  submitting?: boolean;
  serverError?: string | null;
}

export function JoinRoomForm({ onJoinByCode, submitting = false, serverError = null }: JoinRoomFormProps) {
  const [roomCode, setRoomCode] = useState('');
  const [validationError, setValidationError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!isValidRoomCodeFormat(roomCode)) {
      setValidationError('Enter a valid 8-character room code (e.g. ABCD-1234).');
      return;
    }
    setValidationError(null);
    await onJoinByCode(roomCode.trim());
  }

  const displayError = validationError ?? serverError;

  return (
    <form onSubmit={handleSubmit} className="space-y-3" noValidate>
      <div className="flex flex-col gap-2.5 sm:flex-row">
        <div className="relative flex-1">
          <KeyRound className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-zinc-500" />
          <input
            type="text"
            aria-label="Room Code"
            value={roomCode}
            onChange={(e) => setRoomCode(formatRoomCodeInput(e.target.value))}
            placeholder="Enter room code (e.g. K7M2-P9Q4)"
            className="w-full rounded-xl border border-zinc-700 bg-zinc-950 py-2.5 pr-4 pl-10 font-mono text-sm uppercase tracking-wider text-zinc-100 placeholder-zinc-500 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
        </div>
        <button
          type="submit"
          disabled={submitting}
          className="inline-flex items-center justify-center gap-2 rounded-xl bg-zinc-100 px-5 py-2.5 text-sm font-semibold text-zinc-950 transition hover:bg-emerald-400 disabled:opacity-50"
        >
          {submitting ? 'Joining...' : 'Join Room'}
          <ArrowRight className="h-4 w-4" />
        </button>
      </div>

      {displayError && (
        <p role="alert" className="rounded-lg border border-rose-500/35 bg-rose-500/10 px-3 py-2 text-xs text-rose-300">
          {displayError}
        </p>
      )}
    </form>
  );
}
