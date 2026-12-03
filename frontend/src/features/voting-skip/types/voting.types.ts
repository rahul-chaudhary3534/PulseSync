export type VotingRoundStatus =
  | 'READY'
  | 'ACTIVE'
  | 'THRESHOLD_REACHED'
  | 'SKIPPED'
  | 'RESET'
  | 'FAILED';

export interface VoterInfo {
  memberId: string;
  userId: string;
  displayName: string;
  votedAt: string;
}

export interface VoteProgressData {
  roundId: string | null;
  roomId: string;
  trackId: string;
  trackTitle: string | null;
  status: VotingRoundStatus;
  currentVotes: number;
  requiredVotes: number;
  eligibleVoters: number;
  votesRemaining: number;
  progressPercent: number;
  hasCurrentUserVoted: boolean;
  userEligible: boolean;
  failureReason: string | null;
  voters: VoterInfo[];
}

export interface VotingStatusData {
  roomId: string;
  trackPlaying: boolean;
  currentTrackId: string | null;
  currentTrackTitle: string | null;
  round: VoteProgressData | null;
}

export interface VotingEventPayload {
  progress?: VoteProgressData;
  reason?: string;
}
