import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CreateRoomForm } from '../components/CreateRoomForm';
import { JoinRoomForm } from '../components/JoinRoomForm';
import { MemberList } from '../components/MemberList';
import { InviteJoinPage } from '../pages/InviteJoinPage';
import { roomService } from '../services/roomService';
import type { RoomMember } from '../types/room.types';

vi.mock('../../../shared/hooks/useAuth', () => ({
  useAuth: () => ({
    session: {
      token: 'test-token',
      userId: 'user-host',
      displayName: 'Alex',
      globalRole: 'USER',
    },
    loading: false,
    wsStatus: 'connected',
    signInAsListener: vi.fn(),
    switchProfile: vi.fn(),
  }),
}));

vi.mock('../../../shared/hooks/useToast', () => ({
  useToast: () => ({
    addToast: vi.fn(),
    dismissToast: vi.fn(),
  }),
}));

const sampleMembers: RoomMember[] = [
  {
    id: 'm-1',
    roomId: 'room-1',
    userId: 'user-host',
    displayName: 'Alex Host',
    role: 'HOST',
    connectionStatus: 'ONLINE',
    membershipStatus: 'ACTIVE',
    joinedAt: new Date().toISOString(),
    lastSeenAt: new Date().toISOString(),
  },
  {
    id: 'm-2',
    roomId: 'room-1',
    userId: 'user-dj',
    displayName: 'Maya DJ',
    role: 'DJ',
    connectionStatus: 'OFFLINE',
    membershipStatus: 'ACTIVE',
    joinedAt: new Date().toISOString(),
    lastSeenAt: new Date().toISOString(),
  },
  {
    id: 'm-3',
    roomId: 'room-1',
    userId: 'user-listener',
    displayName: 'Sam Listener',
    role: 'LISTENER',
    connectionStatus: 'ONLINE',
    membershipStatus: 'ACTIVE',
    joinedAt: new Date().toISOString(),
    lastSeenAt: new Date().toISOString(),
  },
];

describe('Room Management Frontend', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('validates create room form inputs and submits valid payload', async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn().mockResolvedValue(undefined);

    render(<CreateRoomForm onSubmit={onSubmit} />);

    // Empty name triggers validation error
    await user.click(screen.getByRole('button', { name: /create listening room/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/at least 2 characters/i);
    expect(onSubmit).not.toHaveBeenCalled();

    // Valid name + private visibility + custom maxMembers
    await user.type(screen.getByLabelText(/room name/i), 'Synthwave Club');
    await user.click(screen.getByRole('button', { name: /private room/i }));
    const limitInput = screen.getByLabelText(/maximum members/i);
    await user.clear(limitInput);
    await user.type(limitInput, '12');

    await user.click(screen.getByRole('button', { name: /create listening room/i }));

    await waitFor(() => {
      expect(onSubmit).toHaveBeenCalledWith({
        name: 'Synthwave Club',
        description: undefined,
        visibility: 'PRIVATE',
        maxMembers: 12,
      });
    });
  });

  it('validates room code format and formats join code input', async () => {
    const user = userEvent.setup();
    const onJoinByCode = vi.fn().mockResolvedValue(undefined);

    render(<JoinRoomForm onJoinByCode={onJoinByCode} />);

    const input = screen.getByLabelText(/room code/i);
    await user.type(input, 'ABC');
    await user.click(screen.getByRole('button', { name: /join room/i }));

    expect(screen.getByRole('alert')).toHaveTextContent(/valid 8-character room code/i);
    expect(onJoinByCode).not.toHaveBeenCalled();

    await user.clear(input);
    await user.type(input, 'k7m2p9q4');
    expect(input).toHaveValue('K7M2-P9Q4');

    await user.click(screen.getByRole('button', { name: /join room/i }));
    await waitFor(() => {
      expect(onJoinByCode).toHaveBeenCalledWith('K7M2-P9Q4');
    });
  });

  it('renders member list with presence, role badges, and role-based management UI', () => {
    const onToggleDj = vi.fn();
    const onKick = vi.fn();
    const onSelectHandover = vi.fn();

    const { rerender } = render(
      <MemberList
        members={sampleMembers}
        currentUserId="user-host"
        canManage={true}
        roomClosed={false}
        maxMembers={25}
        onToggleDj={onToggleDj}
        onKick={onKick}
        onSelectHandover={onSelectHandover}
      />
    );

    expect(screen.getByText(/Room Members \(3\/25\)/i)).toBeInTheDocument();
    expect(screen.getByText('2 online')).toBeInTheDocument();
    expect(screen.getByText('Alex Host')).toBeInTheDocument();
    expect(screen.getByText('Maya DJ')).toBeInTheDocument();
    expect(screen.getByText('Sam Listener')).toBeInTheDocument();

    // Host sees management controls for non-host members
    expect(screen.getByRole('button', { name: /transfer host to sam listener/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /remove maya dj/i })).toBeInTheDocument();

    // Listener (canManage = false) does not see management buttons
    rerender(
      <MemberList
        members={sampleMembers}
        currentUserId="user-listener"
        canManage={false}
        roomClosed={false}
        maxMembers={25}
        onToggleDj={onToggleDj}
        onKick={onKick}
        onSelectHandover={onSelectHandover}
      />
    );

    expect(screen.queryByRole('button', { name: /remove maya dj/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /transfer host/i })).not.toBeInTheDocument();
  });

  it('validates and accepts invitation links on InviteJoinPage', async () => {
    const user = userEvent.setup();
    vi.spyOn(roomService, 'previewInvitation').mockResolvedValue({
      roomId: 'room-99',
      roomName: 'Private Vinyl Night',
      visibility: 'PRIVATE',
      roomStatus: 'ACTIVE',
      valid: true,
      expiresAt: null,
      reason: null,
    });
    const joinSpy = vi.spyOn(roomService, 'joinRoom').mockResolvedValue({
      room: {
        id: 'room-99',
        roomCode: 'VNYL-2026',
        name: 'Private Vinyl Night',
        description: null,
        visibility: 'PRIVATE',
        status: 'ACTIVE',
        maxMembers: 20,
        hostUserId: 'host-1',
        activeMemberCount: 2,
        onlineMemberCount: 2,
        currentUserRole: 'LISTENER',
        createdAt: new Date().toISOString(),
        closedAt: null,
      },
      member: sampleMembers[2],
    });

    render(
      <MemoryRouter initialEntries={['/invite/opaque-token-123']}>
        <Routes>
          <Route path="/invite/:token" element={<InviteJoinPage />} />
          <Route path="/rooms/:roomId" element={<div>Entered Room View</div>} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('Private Vinyl Night')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /accept & join room/i }));

    await waitFor(() => {
      expect(joinSpy).toHaveBeenCalledWith({ invitationToken: 'opaque-token-123' });
      expect(screen.getByText('Entered Room View')).toBeInTheDocument();
    });
  });
});
