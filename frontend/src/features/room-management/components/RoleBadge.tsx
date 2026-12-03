import { Crown, Disc, Headphones, ShieldAlert } from 'lucide-react';
import type { MemberRole } from '../types/room.types';

const ROLE_CONFIG: Record<
  MemberRole,
  { label: string; className: string; Icon: typeof Crown }
> = {
  HOST: {
    label: 'Host',
    className: 'border-amber-400/35 bg-amber-400/15 text-amber-300',
    Icon: Crown,
  },
  DJ: {
    label: 'DJ',
    className: 'border-emerald-400/35 bg-emerald-400/15 text-emerald-300',
    Icon: Disc,
  },
  LISTENER: {
    label: 'Listener',
    className: 'border-zinc-700 bg-zinc-800/80 text-zinc-300',
    Icon: Headphones,
  },
  ADMIN: {
    label: 'Admin',
    className: 'border-indigo-400/35 bg-indigo-400/15 text-indigo-300',
    Icon: ShieldAlert,
  },
};

export function RoleBadge({ role }: { role: MemberRole }) {
  const { label, className, Icon } = ROLE_CONFIG[role];
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold tracking-wide ${className}`}
    >
      <Icon className="h-3 w-3" />
      {label}
    </span>
  );
}
