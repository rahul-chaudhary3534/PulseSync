import { apiClient } from '../../../shared/services/apiClient';
import type { VoteProgressData, VotingStatusData } from '../types/voting.types';

export const votingService = {
  getVotes(roomId: string): Promise<VotingStatusData> {
    return apiClient.get<VotingStatusData>(`/rooms/${roomId}/votes`);
  },

  getStatus(roomId: string): Promise<VotingStatusData> {
    return apiClient.get<VotingStatusData>(`/rooms/${roomId}/votes/status`);
  },

  castSkipVote(
    roomId: string,
    context?: { trackId?: string | null; roundId?: string | null }
  ): Promise<VoteProgressData> {
    return apiClient.post<VoteProgressData>(`/rooms/${roomId}/votes`, {
      trackId: context?.trackId ?? null,
      roundId: context?.roundId ?? null,
    });
  },
};
