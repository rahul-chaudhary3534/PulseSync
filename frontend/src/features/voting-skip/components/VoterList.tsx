import type { VoterInfo } from '../types/voting.types';

export function VoterList({ voters }: { voters: VoterInfo[] }) {
  if (voters.length === 0) return null;

  return (
    <div className="flex flex-wrap items-center gap-1.5 pt-1">
      <span className="text-[11px] text-zinc-500">Voted:</span>
      {voters.map((voter) => (
        <span
          key={voter.memberId}
          className="rounded-full border border-zinc-700/80 bg-zinc-950 px-2.5 py-0.5 text-[11px] font-medium text-zinc-300"
        >
          {voter.displayName}
        </span>
      ))}
    </div>
  );
}
