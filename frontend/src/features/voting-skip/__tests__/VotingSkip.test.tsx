import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { VotingStatus } from '../components/VotingStatus';
import { votingService } from '../services/votingService';
import type { VoteProgressData, VotingStatusData } from '../types/voting.types';

vi.mock('../../../shared/hooks/useAuth', () => ({
  useAuth: () => ({
    session: {
      token: 'test-token',
      userId: 'user-1',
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

vi.mock('../../../shared/services/wsClient', () => ({
  wsClient: {
    connect: vi.fn(),
    subscribe: vi.fn(() => () => {}),
    publish: vi.fn(),
  },
}));

const readyStatus: VotingStatusData = {
  roomId: 'room-1',
  trackPlaying: true,
  currentTrackId: 'track-1',
  currentTrackTitle: 'Horizon Pulse (Demo 1)',
  round: {
    roundId: null,
    roomId: 'room-1',
    trackId: 'track-1',
    trackTitle: 'Horizon Pulse (Demo 1)',
    status: 'READY',
    currentVotes: 0,
    requiredVotes: 2,
    eligibleVoters: 3,
    votesRemaining: 2,
    progressPercent: 0,
    hasCurrentUserVoted: false,
    userEligible: true,
    failureReason: null,
    voters: [],
  },
};

describe('Voting & Skip Frontend', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('renders voting progress, casts a skip vote, and prevents duplicate clicks', async () => {
    const user = userEvent.setup();
    vi.spyOn(votingService, 'getStatus').mockResolvedValue(readyStatus);

    const afterVote: VoteProgressData = {
      roundId: 'round-1',
      roomId: 'room-1',
      trackId: 'track-1',
      trackTitle: 'Horizon Pulse (Demo 1)',
      status: 'ACTIVE',
      currentVotes: 1,
      requiredVotes: 2,
      eligibleVoters: 3,
      votesRemaining: 1,
      progressPercent: 50,
      hasCurrentUserVoted: true,
      userEligible: true,
      failureReason: null,
      voters: [
        {
          memberId: 'm-1',
          userId: 'user-1',
          displayName: 'Alex',
          votedAt: new Date().toISOString(),
        },
      ],
    };
    const castSpy = vi.spyOn(votingService, 'castSkipVote').mockResolvedValue(afterVote);

    render(<VotingStatus roomId="room-1" />);

    expect(await screen.findByText('0 / 2 votes')).toBeInTheDocument();
    expect(screen.getByText('3 eligible listeners')).toBeInTheDocument();

    const voteBtn = screen.getByRole('button', { name: /vote to skip/i });
    await user.click(voteBtn);

    await waitFor(() => {
      expect(castSpy).toHaveBeenCalledWith('room-1', { trackId: 'track-1', roundId: null });
      expect(screen.getByText('1 / 2 votes')).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /you voted to skip/i })).toBeDisabled();
      expect(screen.getByText('Alex')).toBeInTheDocument();
    });
  });

  it('displays skip failure banner when queue advancement fails and locks ineligible late joiners', async () => {
    const failedAndIneligible: VotingStatusData = {
      roomId: 'room-1',
      trackPlaying: true,
      currentTrackId: 'track-1',
      currentTrackTitle: 'Horizon Pulse (Demo 1)',
      round: {
        roundId: 'round-1',
        roomId: 'room-1',
        trackId: 'track-1',
        trackTitle: 'Horizon Pulse (Demo 1)',
        status: 'FAILED',
        currentVotes: 2,
        requiredVotes: 2,
        eligibleVoters: 3,
        votesRemaining: 0,
        progressPercent: 100,
        hasCurrentUserVoted: false,
        userEligible: false,
        failureReason: 'Skip threshold reached, but there is no upcoming track in the queue',
        voters: [],
      },
    };
    vi.spyOn(votingService, 'getStatus').mockResolvedValue(failedAndIneligible);

    render(<VotingStatus roomId="room-1" />);

    expect(await screen.findByText(/no upcoming track in the queue/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /locked until next track/i })).toBeDisabled();
  });

  it('shows idle message when no track is playing', async () => {
    vi.spyOn(votingService, 'getStatus').mockResolvedValue({
      roomId: 'room-1',
      trackPlaying: false,
      currentTrackId: null,
      currentTrackTitle: null,
      round: null,
    });

    render(<VotingStatus roomId="room-1" />);

    expect(await screen.findByText(/no active track is playing right now/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /vote to skip/i })).not.toBeInTheDocument();
  });
});
