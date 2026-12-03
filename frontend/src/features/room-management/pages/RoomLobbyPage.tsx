import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Disc3, Plus, Radio, RefreshCw, Sparkles } from 'lucide-react';
import { ApiClientError } from '../../../shared/services/apiClient';
import { useAuth } from '../../../shared/hooks/useAuth';
import { useToast } from '../../../shared/hooks/useToast';
import { LoadingSpinner } from '../../../shared/components/LoadingSpinner';
import { JoinRoomForm } from '../components/JoinRoomForm';
import { RoomCard } from '../components/RoomCard';
import { roomService } from '../services/roomService';
import type { Room } from '../types/room.types';

export function RoomLobbyPage() {
  const { session } = useAuth();
  const { addToast } = useToast();
  const navigate = useNavigate();

  const [publicRooms, setPublicRooms] = useState<Room[]>([]);
  const [recentRooms, setRecentRooms] = useState<Room[]>([]);
  const [loading, setLoading] = useState(true);
  const [joining, setJoining] = useState(false);
  const [joinError, setJoinError] = useState<string | null>(null);

  const loadLobby = useCallback(async () => {
    if (!session) return;
    setLoading(true);
    try {
      const [pubList, recentList] = await Promise.all([
        roomService.listRooms('public'),
        roomService.listRooms('recent'),
      ]);
      setPublicRooms(pubList);
      setRecentRooms(recentList);
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Unable to load rooms', { variant: 'error' });
    } finally {
      setLoading(false);
    }
  }, [session, addToast]);

  useEffect(() => {
    void loadLobby();
  }, [loadLobby]);

  async function handleJoinByCode(roomCode: string) {
    setJoinError(null);
    setJoining(true);
    try {
      const res = await roomService.joinRoom({ roomCode });
      addToast(`Joined ${res.room.name}`, { variant: 'success' });
      navigate(`/rooms/${res.room.id}`);
    } catch (err) {
      if (err instanceof ApiClientError && err.code === 'ALREADY_A_MEMBER') {
        const match = [...publicRooms, ...recentRooms].find(
          (r) => r.roomCode.replace('-', '').toUpperCase() === roomCode.replace('-', '').toUpperCase()
        );
        if (match) {
          navigate(`/rooms/${match.id}`);
          return;
        }
      }
      setJoinError(err instanceof ApiClientError ? err.message : 'Unable to join room');
    } finally {
      setJoining(false);
    }
  }

  async function handleEnterCard(room: Room) {
    if (room.currentUserRole && room.currentUserRole !== 'ADMIN') {
      navigate(`/rooms/${room.id}`);
      return;
    }
    if (room.currentUserRole === 'ADMIN') {
      navigate(`/rooms/${room.id}`);
      return;
    }
    await handleJoinByCode(room.roomCode);
  }

  return (
    <div className="space-y-8">
      {/* Hero & Join by Code */}
      <section className="relative overflow-hidden rounded-3xl border border-zinc-800 bg-gradient-to-br from-zinc-900 via-zinc-900/95 to-zinc-950 p-6 sm:p-8 shadow-2xl">
        <div className="flex flex-col gap-6 lg:flex-row lg:items-center lg:justify-between">
          <div className="max-w-xl">
            <div className="inline-flex items-center gap-2 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3 py-1 text-xs font-semibold text-emerald-300">
              <Sparkles className="h-3.5 w-3.5" />
              Real-Time Collaborative Audio
            </div>
            <h1 className="mt-3 text-3xl font-bold tracking-tight text-zinc-50 sm:text-4xl">
              Listen together, in perfect sync.
            </h1>
            <p className="mt-2 text-sm leading-relaxed text-zinc-400">
              Create a listening room or enter a room code to join friends in real time with shared queues, DJ roles, and live presence.
            </p>
          </div>

          <div className="flex shrink-0 items-center gap-3">
            <Link
              to="/rooms/create"
              className="inline-flex items-center gap-2 rounded-2xl bg-gradient-to-r from-emerald-500 to-teal-400 px-5 py-3 text-sm font-bold text-zinc-950 shadow-lg shadow-emerald-500/20 transition hover:brightness-110"
            >
              <Plus className="h-4 w-4" />
              Create Room
            </Link>
          </div>
        </div>

        <div className="mt-6 border-t border-zinc-800/80 pt-6">
          <p className="mb-2.5 text-xs font-semibold uppercase tracking-wider text-zinc-400">
            Join with Room Code
          </p>
          <JoinRoomForm onJoinByCode={handleJoinByCode} submitting={joining} serverError={joinError} />
        </div>
      </section>

      {loading ? (
        <LoadingSpinner label="Discovering listening rooms..." />
      ) : (
        <>
          {recentRooms.length > 0 && (
            <section className="space-y-4">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Disc3 className="h-4 w-4 text-indigo-400" />
                  <h2 className="text-base font-bold text-zinc-100">Your Recent Rooms</h2>
                </div>
              </div>
              <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
                {recentRooms.map((room) => (
                  <RoomCard key={room.id} room={room} onEnter={(r) => void handleEnterCard(r)} joining={joining} />
                ))}
              </div>
            </section>
          )}

          <section className="space-y-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Radio className="h-4 w-4 text-emerald-400" />
                <h2 className="text-base font-bold text-zinc-100">Public Listening Rooms</h2>
              </div>
              <button
                type="button"
                onClick={() => void loadLobby()}
                className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-900 px-3 py-1.5 text-xs font-medium text-zinc-300 hover:bg-zinc-800"
              >
                <RefreshCw className="h-3.5 w-3.5" />
                Refresh
              </button>
            </div>

            {publicRooms.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-zinc-800 bg-zinc-900/40 px-6 py-12 text-center">
                <p className="text-sm font-medium text-zinc-300">No active public rooms yet</p>
                <p className="mt-1 text-xs text-zinc-500">Create the first listening room to start a session.</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
                {publicRooms.map((room) => (
                  <RoomCard key={room.id} room={room} onEnter={(r) => void handleEnterCard(r)} joining={joining} />
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
