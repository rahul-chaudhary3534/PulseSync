import { Users } from 'lucide-react';

interface VoteCountProps {
  currentVotes: number;
  requiredVotes: number;
  eligibleVoters: number;
}

export function VoteCount({ currentVotes, requiredVotes, eligibleVoters }: VoteCountProps) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
      <span className="font-mono text-sm font-bold text-zinc-100">
        {currentVotes} / {requiredVotes} votes
      </span>
      <span className="inline-flex items-center gap-1.5 text-zinc-400">
        <Users className="h-3.5 w-3.5 text-zinc-500" />
        {eligibleVoters} eligible {eligibleVoters === 1 ? 'listener' : 'listeners'}
      </span>
    </div>
  );
}
