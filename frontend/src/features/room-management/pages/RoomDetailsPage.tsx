import { AlertCircle, ArrowLeft } from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ConfirmDialog } from '../../../shared/components/ConfirmDialog';
import { LoadingSpinner } from '../../../shared/components/LoadingSpinner';
import { useAuth } from '../../../shared/hooks/useAuth';
import { useToast } from '../../../shared/hooks/useToast';
import { ApiClientError } from '../../../shared/services/apiClient';
import { PlaybackPlaceholder } from '../../playback-sync';
import { QueuePlaceholder } from '../../collaborative-queue';
import { VotingPlaceholder } from '../../voting-skip';
import { HostControls } from '../components/HostControls';
import { InviteDialog } from '../components/InviteDialog';
import { MemberList } from '../components/MemberList';
import { RoomHeader } from '../components/RoomHeader';
import { RoomSettings } from '../components/RoomSettings';
import { useRoom } from '../hooks/useRoom';
import { roomService } from '../services/roomService';
import type { RoomMember } from '../types/room.types';

export function RoomDetailsPage() {
  const { roomId } = useParams<{ roomId: string }>();
  const navigate = useNavigate();
  const { session } = useAuth();
  const { addToast } = useToast();

  const {
    room,
    members,
    loading,
    error,
    removedByHost,
    updateRoomSettings,
    updateMemberRole,
    removeMember,
    handoverHost,
    closeRoom,
  } = useRoom(roomId);

  const [inviteOpen, setInviteOpen] = useState(false);
  const [confirmCloseOpen, setConfirmCloseOpen] = useState(false);
  const [confirmLeaveOpen, setConfirmLeaveOpen] = useState(false);
  const [pendingHandover, setPendingHandover] = useState<{
    member: RoomMember;
    previousHostNewRole: 'DJ' | 'LISTENER';
  } | null>(null);
  const [pendingKick, setPendingKick] = useState<RoomMember | null>(null);
  const [actionLoading, setActionLoading] = useState(false);

  if (loading) {
    return <LoadingSpinner label="Connecting to listening room..." />;
  }

  if (removedByHost) {
    return (
      <div className="mx-auto my-12 max-w-md rounded-2xl border border-rose-500/30 bg-zinc-900/80 p-8 text-center">
        <AlertCircle className="mx-auto h-10 w-10 text-rose-400" />
        <h2 className="mt-4 text-lg font-bold text-zinc-100">Removed from Room</h2>
        <p className="mt-2 text-sm text-zinc-400">The room host removed you from this listening session.</p>
        <Link
          to="/"
          className="mt-6 inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-4 py-2 text-sm font-semibold text-zinc-950"
        >
          Return to Lobby
        </Link>
      </div>
    );
  }

  if (error || !room) {
    return (
      <div className="mx-auto my-12 max-w-md rounded-2xl border border-zinc-800 bg-zinc-900/80 p-8 text-center">
        <AlertCircle className="mx-auto h-10 w-10 text-rose-400" />
        <h2 className="mt-4 text-lg font-bold text-zinc-100">Cannot Open Room</h2>
        <p className="mt-2 text-sm text-zinc-400">{error ?? 'Room not found.'}</p>
        <Link
          to="/"
          className="mt-6 inline-flex items-center gap-2 rounded-xl bg-zinc-100 px-4 py-2 text-sm font-semibold text-zinc-950"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to Lobby
        </Link>
      </div>
    );
  }

  const role = room.currentUserRole;
  const isHostOrAdmin = role === 'HOST' || role === 'ADMIN';
  const canControlPlayback = role === 'HOST' || role === 'DJ' || role === 'ADMIN';
  const canInvite = role === 'HOST' || role === 'ADMIN' || (role === 'DJ' && room.visibility === 'PUBLIC');
  const isClosed = room.status === 'CLOSED';
  const hostMember = members.find((m) => m.role === 'HOST' || m.userId === room.hostUserId);

  async function handleToggleDj(member: RoomMember) {
    try {
      await updateMemberRole(member.id, member.role === 'DJ' ? 'LISTENER' : 'DJ');
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Unable to update role', { variant: 'error' });
    }
  }

  async function confirmKick() {
    if (!pendingKick) return;
    setActionLoading(true);
    try {
      await removeMember(pendingKick.id, pendingKick.displayName);
      setPendingKick(null);
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Unable to remove member', { variant: 'error' });
    } finally {
      setActionLoading(false);
    }
  }

  async function confirmHandover() {
    if (!pendingHandover) return;
    setActionLoading(true);
    try {
      await handoverHost(pendingHandover.member.id, pendingHandover.previousHostNewRole);
      setPendingHandover(null);
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Unable to transfer host', { variant: 'error' });
    } finally {
      setActionLoading(false);
    }
  }

  async function confirmLeave() {
    if (!roomId) return;
    setActionLoading(true);
    try {
      const res = await roomService.leaveRoom(roomId);
      addToast(
        res.roomStatus === 'CLOSED'
          ? 'You left and the empty room was closed'
          : 'You left the listening room',
        { variant: 'info' }
      );
      navigate('/');
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Unable to leave room', { variant: 'error' });
    } finally {
      setActionLoading(false);
      setConfirmLeaveOpen(false);
    }
  }

  async function confirmClose() {
    setActionLoading(true);
    try {
      await closeRoom();
      setConfirmCloseOpen(false);
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Unable to close room', { variant: 'error' });
    } finally {
      setActionLoading(false);
    }
  }

  return (
    <div className="space-y-6">
      <Link
        to="/"
        className="inline-flex items-center gap-1.5 text-xs font-medium text-zinc-400 hover:text-zinc-200"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        Back to Lobby
      </Link>

      <RoomHeader
        room={room}
        hostDisplayName={hostMember?.displayName}
        canInvite={canInvite}
        canClose={isHostOrAdmin}
        onOpenInvite={() => setInviteOpen(true)}
        onLeave={() => setConfirmLeaveOpen(true)}
        onCloseRoom={() => setConfirmCloseOpen(true)}
      />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Left column: Integration placeholders for Phases 2, 3, 4 */}
        <div className="space-y-6 lg:col-span-7">
          <PlaybackPlaceholder roomId={room.id} canControl={canControlPlayback} />
          <QueuePlaceholder roomId={room.id} />
          <VotingPlaceholder roomId={room.id} />
        </div>

        {/* Right column: Room Management controls & live member list */}
        <div className="space-y-6 lg:col-span-5">
          <MemberList
            members={members}
            currentUserId={session?.userId}
            canManage={isHostOrAdmin}
            roomClosed={isClosed}
            maxMembers={room.maxMembers}
            onToggleDj={(m) => void handleToggleDj(m)}
            onKick={(m) => setPendingKick(m)}
            onSelectHandover={(m) => setPendingHandover({ member: m, previousHostNewRole: 'DJ' })}
          />

          {isHostOrAdmin && (
            <>
              <HostControls
                members={members}
                roomClosed={isClosed}
                onRequestHandover={(member, previousHostNewRole) =>
                  setPendingHandover({ member, previousHostNewRole })
                }
              />
              <RoomSettings room={room} onSave={updateRoomSettings} />
            </>
          )}
        </div>
      </div>

      <InviteDialog
        open={inviteOpen}
        roomId={room.id}
        canManageInvites={isHostOrAdmin}
        onClose={() => setInviteOpen(false)}
      />

      <ConfirmDialog
        open={pendingHandover !== null}
        title="Confirm Host Handover"
        description={
          pendingHandover
            ? `Transfer host ownership to ${pendingHandover.member.displayName}? Your role will become ${pendingHandover.previousHostNewRole}.`
            : ''
        }
        confirmLabel="Transfer Host"
        loading={actionLoading}
        onConfirm={() => void confirmHandover()}
        onCancel={() => setPendingHandover(null)}
      />

      <ConfirmDialog
        open={pendingKick !== null}
        title="Remove Member"
        description={
          pendingKick
            ? `Remove ${pendingKick.displayName} from "${room.name}"? They will lose access to the room.`
            : ''
        }
        confirmLabel="Remove Member"
        destructive
        loading={actionLoading}
        onConfirm={() => void confirmKick()}
        onCancel={() => setPendingKick(null)}
      />

      <ConfirmDialog
        open={confirmLeaveOpen}
        title="Leave Listening Room"
        description={
          role === 'HOST'
            ? 'You are the current host. Leaving will automatically elect the next eligible member as host (or close the room if empty).'
            : `Leave "${room.name}"? You can rejoin later if the room stays open.`
        }
        confirmLabel="Leave Room"
        loading={actionLoading}
        onConfirm={() => void confirmLeave()}
        onCancel={() => setConfirmLeaveOpen(false)}
      />

      <ConfirmDialog
        open={confirmCloseOpen}
        title="Close Listening Room"
        description={`Closing "${room.name}" will immediately notify all members and prevent anyone else from joining.`}
        confirmLabel="Close Room"
        destructive
        loading={actionLoading}
        onConfirm={() => void confirmClose()}
        onCancel={() => setConfirmCloseOpen(false)}
      />
    </div>
  );
}
