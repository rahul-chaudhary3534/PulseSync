import { ArrowLeft, Disc3 } from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ApiClientError } from '../../../shared/services/apiClient';
import { useToast } from '../../../shared/hooks/useToast';
import { CreateRoomForm } from '../components/CreateRoomForm';
import { roomService } from '../services/roomService';
import type { CreateRoomPayload } from '../types/room.types';

export function CreateRoomPage() {
  const navigate = useNavigate();
  const { addToast } = useToast();
  const [submitting, setSubmitting] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);

  async function handleCreate(payload: CreateRoomPayload) {
    setServerError(null);
    setSubmitting(true);
    try {
      const created = await roomService.createRoom(payload);
      addToast(`Created room "${created.name}" (${created.roomCode})`, { variant: 'success' });
      navigate(`/rooms/${created.id}`);
    } catch (err) {
      setServerError(err instanceof ApiClientError ? err.message : 'Unable to create listening room');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <Link
        to="/"
        className="inline-flex items-center gap-1.5 text-xs font-medium text-zinc-400 hover:text-zinc-200"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        Back to Lobby
      </Link>

      <div className="rounded-3xl border border-zinc-800 bg-zinc-900/75 p-6 sm:p-8 shadow-2xl">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-emerald-500/15 text-emerald-400">
            <Disc3 className="h-6 w-6" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-zinc-100">Create a Listening Room</h1>
            <p className="text-xs text-zinc-400">You will be assigned as the Room Host automatically.</p>
          </div>
        </div>

        <div className="mt-6">
          <CreateRoomForm onSubmit={handleCreate} submitting={submitting} serverError={serverError} />
        </div>
      </div>
    </div>
  );
}
