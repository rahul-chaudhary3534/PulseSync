import { AlertCircle, ArrowRight, Disc3, Lock, Globe } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { LoadingSpinner } from '../../../shared/components/LoadingSpinner';
import { useAuth } from '../../../shared/hooks/useAuth';
import { useToast } from '../../../shared/hooks/useToast';
import { ApiClientError } from '../../../shared/services/apiClient';
import { roomService } from '../services/roomService';
import type { InvitationPreview } from '../types/room.types';

export function InviteJoinPage() {
  const { token } = useParams<{ token: string }>();
  const navigate = useNavigate();
  const { session } = useAuth();
  const { addToast } = useToast();

  const [preview, setPreview] = useState<InvitationPreview | null>(null);
  const [loading, setLoading] = useState(true);
  const [joining, setJoining] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    setLoading(true);
    roomService
      .previewInvitation(token)
      .then((res) => {
        if (!cancelled) setPreview(res);
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err instanceof ApiClientError ? err.message : 'Invitation link is invalid.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [token]);

  async function handleAcceptInvite() {
    if (!token) return;
    setJoining(true);
    setError(null);
    try {
      const res = await roomService.joinRoom({ invitationToken: token });
      addToast(`Joined ${res.room.name}`, { variant: 'success' });
      navigate(`/rooms/${res.room.id}`);
    } catch (err) {
      if (err instanceof ApiClientError && err.code === 'ALREADY_A_MEMBER' && preview) {
        navigate(`/rooms/${preview.roomId}`);
        return;
      }
      setError(err instanceof ApiClientError ? err.message : 'Unable to join via invitation.');
    } finally {
      setJoining(false);
    }
  }

  if (loading) {
    return <LoadingSpinner label="Validating invitation link..." />;
  }

  if (!preview || !preview.valid) {
    return (
      <div className="mx-auto my-12 max-w-md rounded-2xl border border-rose-500/30 bg-zinc-900/80 p-8 text-center shadow-2xl">
        <AlertCircle className="mx-auto h-10 w-10 text-rose-400" />
        <h2 className="mt-4 text-lg font-bold text-zinc-100">Invitation Unavailable</h2>
        <p className="mt-2 text-sm text-zinc-400">
          {error ?? preview?.reason ?? 'This invitation link is no longer valid.'}
        </p>
        <Link
          to="/"
          className="mt-6 inline-flex items-center gap-2 rounded-xl bg-zinc-100 px-4 py-2 text-sm font-semibold text-zinc-950"
        >
          Go to Lobby
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto my-12 max-w-md rounded-3xl border border-zinc-800 bg-zinc-900/85 p-8 text-center shadow-2xl">
      <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-emerald-500/15 text-emerald-400">
        <Disc3 className="h-8 w-8" />
      </div>

      <p className="mt-4 text-xs font-semibold uppercase tracking-wider text-emerald-400">Room Invitation</p>
      <h1 className="mt-1 text-2xl font-bold text-zinc-100">{preview.roomName}</h1>

      <div className="mt-3 inline-flex items-center gap-1.5 rounded-full border border-zinc-700 bg-zinc-950 px-3 py-1 text-xs text-zinc-300">
        {preview.visibility === 'PRIVATE' ? (
          <Lock className="h-3.5 w-3.5 text-indigo-400" />
        ) : (
          <Globe className="h-3.5 w-3.5 text-emerald-400" />
        )}
        {preview.visibility === 'PRIVATE' ? 'Private Room' : 'Public Room'}
      </div>

      {error && (
        <p role="alert" className="mt-4 rounded-xl border border-rose-500/30 bg-rose-500/10 px-3 py-2 text-xs text-rose-300">
          {error}
        </p>
      )}

      <button
        type="button"
        disabled={joining || !session}
        onClick={() => void handleAcceptInvite()}
        className="mt-6 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-emerald-500 to-teal-400 px-5 py-3 text-sm font-bold text-zinc-950 shadow-lg shadow-emerald-500/20 transition hover:brightness-110 disabled:opacity-50"
      >
        {joining ? 'Joining Room...' : 'Accept & Join Room'}
        <ArrowRight className="h-4 w-4" />
      </button>
    </div>
  );
}
