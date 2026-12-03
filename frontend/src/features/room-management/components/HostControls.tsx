import { ArrowRightLeft, Crown } from 'lucide-react';
import { useState } from 'react';
import type { RoomMember } from '../types/room.types';

interface HostControlsProps {
  members: RoomMember[];
  roomClosed: boolean;
  onRequestHandover: (targetMember: RoomMember, previousHostNewRole: 'DJ' | 'LISTENER') => void;
}

export function HostControls({ members, roomClosed, onRequestHandover }: HostControlsProps) {
  const eligible = members.filter((m) => m.role !== 'HOST');
  const [selectedId, setSelectedId] = useState<string>('');
  const [previousHostNewRole, setPreviousHostNewRole] = useState<'DJ' | 'LISTENER'>('DJ');

  const effectiveId = eligible.some((m) => m.id === selectedId) ? selectedId : (eligible[0]?.id ?? '');
  const selectedMember = eligible.find((m) => m.id === effectiveId);

  return (
    <section className="rounded-2xl border border-amber-500/25 bg-zinc-900/70 p-5 shadow-xl">
      <div className="flex items-center gap-2">
        <Crown className="h-4 w-4 text-amber-400" />
        <h2 className="text-sm font-semibold uppercase tracking-wider text-zinc-200">Host Handover</h2>
      </div>
      <p className="mt-1.5 text-xs text-zinc-400">
        Transfer room ownership to another active member. This updates roles across the room immediately.
      </p>

      {eligible.length === 0 ? (
        <p className="mt-4 rounded-xl border border-zinc-800 bg-zinc-950/60 px-3 py-3 text-xs text-zinc-500">
          Invite at least one other listener to enable host handover.
        </p>
      ) : (
        <div className="mt-4 space-y-3">
          <div>
            <label htmlFor="handover-target" className="block text-[11px] font-semibold uppercase text-zinc-400">
              Select New Host
            </label>
            <select
              id="handover-target"
              value={effectiveId}
              disabled={roomClosed}
              onChange={(e) => setSelectedId(e.target.value)}
              className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-sm text-zinc-100 focus:border-amber-500 focus:outline-none"
            >
              {eligible.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.displayName} ({m.role} · {m.connectionStatus})
                </option>
              ))}
            </select>
          </div>

          <div>
            <label htmlFor="prev-host-role" className="block text-[11px] font-semibold uppercase text-zinc-400">
              Your Role After Transfer
            </label>
            <select
              id="prev-host-role"
              value={previousHostNewRole}
              disabled={roomClosed}
              onChange={(e) => setPreviousHostNewRole(e.target.value as 'DJ' | 'LISTENER')}
              className="mt-1 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-3 py-2 text-sm text-zinc-100 focus:border-amber-500 focus:outline-none"
            >
              <option value="DJ">DJ (keep playback control)</option>
              <option value="LISTENER">Listener</option>
            </select>
          </div>

          <button
            type="button"
            disabled={roomClosed || !selectedMember}
            onClick={() => {
              if (selectedMember) onRequestHandover(selectedMember, previousHostNewRole);
            }}
            className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-amber-400 px-4 py-2 text-xs font-bold text-zinc-950 transition hover:bg-amber-300 disabled:opacity-45"
          >
            <ArrowRightLeft className="h-3.5 w-3.5" />
            Transfer Host Ownership
          </button>
        </div>
      )}
    </section>
  );
}
