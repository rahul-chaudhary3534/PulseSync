import { AlertCircle, SkipForward } from 'lucide-react';
import { LoadingSpinner } from '../../../shared/components/LoadingSpinner';
import { useSkipVoting } from '../hooks/useSkipVoting';
import { formatVoteRemainingMessage } from '../utils/votingHelpers';
import { SkipResultBanner } from './SkipResultBanner';
import { SkipVoteButton } from './SkipVoteButton';
import { VoteCount } from './VoteCount';
import { VoterList } from './VoterList';
import { VotingProgress } from './VotingProgress';

export function VotingStatus({ roomId }: { roomId: string }) {
  const { statusData, loading, submitting, error, bannerMessage, castVote } = useSkipVoting(roomId);

  if (loading && !statusData) {
    return (
      <section className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-6 shadow-xl">
        <LoadingSpinner label="Loading skip vote status..." />
      </section>
    );
  }

  const round = statusData?.round ?? null;
  const trackPlaying = Boolean(statusData?.trackPlaying && round);

  return (
    <section
      data-testid="voting-skip-panel"
      className="rounded-2xl border border-zinc-800 bg-zinc-900/60 p-6 shadow-xl space-y-4"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-500/15 text-amber-400">
            <SkipForward className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-sm font-bold text-zinc-100">Vote to Skip</h2>
            <p className="text-xs text-zinc-400">
              {trackPlaying
                ? `Current track: ${statusData?.currentTrackTitle ?? 'Playing Track'}`
                : 'Start playing a track to open skip voting.'}
            </p>
          </div>
        </div>

        {trackPlaying && round && (
          <SkipVoteButton
            hasVoted={round.hasCurrentUserVoted}
            eligible={round.userEligible}
            disabled={round.status === 'SKIPPED' || round.status === 'THRESHOLD_REACHED'}
            submitting={submitting}
            onVote={() => void castVote()}
          />
        )}
      </div>

      {bannerMessage && <SkipResultBanner kind={bannerMessage.kind} text={bannerMessage.text} />}

      {error && (
        <div role="alert" className="flex items-center gap-2 rounded-xl border border-rose-500/35 bg-rose-500/10 px-3.5 py-2.5 text-xs text-rose-300">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {trackPlaying && round ? (
        <div className="space-y-3 rounded-xl border border-zinc-800/90 bg-zinc-950/60 p-4">
          <VoteCount
            currentVotes={round.currentVotes}
            requiredVotes={round.requiredVotes}
            eligibleVoters={round.eligibleVoters}
          />
          <VotingProgress
            progressPercent={round.progressPercent}
            thresholdReached={round.status === 'SKIPPED' || round.status === 'THRESHOLD_REACHED'}
            failed={round.status === 'FAILED'}
          />
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-xs text-zinc-400">{formatVoteRemainingMessage(round)}</p>
            <span className="rounded-md bg-zinc-800 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-zinc-300">
              {round.status}
            </span>
          </div>
          <VoterList voters={round.voters} />
        </div>
      ) : (
        <p className="rounded-xl border border-dashed border-zinc-800 px-4 py-5 text-center text-xs text-zinc-500">
          No active track is playing right now.
        </p>
      )}
    </section>
  );
}
