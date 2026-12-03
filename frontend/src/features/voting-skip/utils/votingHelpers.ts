import type { VoteProgressData } from '../types/voting.types';

export function formatVoteRemainingMessage(round: VoteProgressData): string {
  if (round.status === 'SKIPPED' || round.status === 'THRESHOLD_REACHED') {
    return 'Skip threshold reached — advancing to the next track.';
  }
  if (round.status === 'FAILED') {
    return round.failureReason || 'Skip could not be completed.';
  }
  if (!round.userEligible && !round.hasCurrentUserVoted) {
    return 'You joined after this voting round started. Eligibility unlocks on the next track.';
  }
  if (round.votesRemaining <= 0) {
    return 'Threshold reached.';
  }
  return `Waiting for ${round.votesRemaining} more ${round.votesRemaining === 1 ? 'vote' : 'votes'}...`;
}
