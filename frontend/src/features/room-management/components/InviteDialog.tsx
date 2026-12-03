import { Check, Copy, Link2, Plus, Trash2, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import { ApiClientError } from '../../../shared/services/apiClient';
import { useToast } from '../../../shared/hooks/useToast';
import { roomService } from '../services/roomService';
import type { RoomInvitation } from '../types/room.types';
import { buildInviteUrl } from '../utils/roomHelpers';

interface InviteDialogProps {
  open: boolean;
  roomId: string;
  canManageInvites: boolean;
  onClose: () => void;
}

export function InviteDialog({ open, roomId, canManageInvites, onClose }: InviteDialogProps) {
  const { addToast } = useToast();
  const [invitations, setInvitations] = useState<RoomInvitation[]>([]);
  const [loading, setLoading] = useState(false);
  const [creating, setCreating] = useState(false);
  const [expiresInHours, setExpiresInHours] = useState('24');
  const [maxUses, setMaxUses] = useState('');
  const [copiedId, setCopiedId] = useState<string | null>(null);

  useEffect(() => {
    if (!open || !canManageInvites) return;
    let cancelled = false;
    setLoading(true);
    roomService
      .listInvitations(roomId)
      .then((list) => {
        if (!cancelled) setInvitations(list);
      })
      .catch(() => {
        // Non-host DJs may create invites without listing all historical ones
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [open, roomId, canManageInvites]);

  if (!open) return null;

  async function handleCreate() {
    setCreating(true);
    try {
      const hours = Number(expiresInHours) || 24;
      const limit = maxUses.trim() ? Number(maxUses) : null;
      const created = await roomService.createInvitation(roomId, hours, limit);
      setInvitations((prev) => [created, ...prev]);
      addToast('Invitation link created', { variant: 'success' });
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Unable to create invitation', { variant: 'error' });
    } finally {
      setCreating(false);
    }
  }

  async function handleCopy(invite: RoomInvitation) {
    const url = buildInviteUrl(invite.invitePath);
    await navigator.clipboard.writeText(url);
    setCopiedId(invite.id);
    addToast('Invitation URL copied to clipboard', { variant: 'success' });
    window.setTimeout(() => setCopiedId(null), 1800);
  }

  async function handleRevoke(invitationId: string) {
    try {
      await roomService.revokeInvitation(roomId, invitationId);
      setInvitations((prev) =>
        prev.map((inv) => (inv.id === invitationId ? { ...inv, revoked: true } : inv))
      );
      addToast('Invitation revoked', { variant: 'info' });
    } catch (err) {
      addToast(err instanceof ApiClientError ? err.message : 'Failed to revoke invitation', { variant: 'error' });
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm">
      <div role="dialog" aria-modal="true" className="w-full max-w-lg rounded-2xl border border-zinc-800 bg-zinc-900 p-6 shadow-2xl">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <Link2 className="h-5 w-5 text-emerald-400" />
            <h3 className="text-base font-bold text-zinc-100">Invite Listeners</h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1.5 text-zinc-400 hover:bg-zinc-800 hover:text-zinc-200"
            aria-label="Close invite dialog"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <p className="mt-1.5 text-xs text-zinc-400">
          Generate secure shareable invite URLs without exposing private room details.
        </p>

        <div className="mt-4 grid grid-cols-2 gap-3 rounded-xl border border-zinc-800 bg-zinc-950/70 p-3.5">
          <div>
            <label className="block text-[11px] font-semibold uppercase text-zinc-400">Expires (hours)</label>
            <input
              type="number"
              min={1}
              max={720}
              value={expiresInHours}
              onChange={(e) => setExpiresInHours(e.target.value)}
              className="mt-1 w-full rounded-lg border border-zinc-700 bg-zinc-900 px-2.5 py-1.5 text-xs text-zinc-100 focus:border-emerald-500 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold uppercase text-zinc-400">Max uses (optional)</label>
            <input
              type="number"
              min={1}
              max={1000}
              value={maxUses}
              onChange={(e) => setMaxUses(e.target.value)}
              placeholder="Unlimited"
              className="mt-1 w-full rounded-lg border border-zinc-700 bg-zinc-900 px-2.5 py-1.5 text-xs text-zinc-100 placeholder-zinc-500 focus:border-emerald-500 focus:outline-none"
            />
          </div>
          <button
            type="button"
            onClick={() => void handleCreate()}
            disabled={creating}
            className="col-span-2 inline-flex items-center justify-center gap-1.5 rounded-xl bg-emerald-500 px-4 py-2 text-xs font-semibold text-zinc-950 transition hover:bg-emerald-400 disabled:opacity-50"
          >
            <Plus className="h-3.5 w-3.5" />
            {creating ? 'Generating Link...' : 'Generate Invitation Link'}
          </button>
        </div>

        <div className="mt-4 max-h-60 space-y-2 overflow-y-auto">
          {loading ? (
            <p className="py-4 text-center text-xs text-zinc-500">Loading active invitations...</p>
          ) : invitations.length === 0 ? (
            <p className="py-4 text-center text-xs text-zinc-500">No invitation links created yet.</p>
          ) : (
            invitations.map((inv) => {
              const url = buildInviteUrl(inv.invitePath);
              return (
                <div
                  key={inv.id}
                  className="flex items-center justify-between gap-2 rounded-xl border border-zinc-800 bg-zinc-950/60 px-3 py-2.5"
                >
                  <div className="min-w-0 flex-1">
                    <p className={`truncate font-mono text-xs ${inv.revoked ? 'line-through text-zinc-500' : 'text-zinc-200'}`}>
                      {url}
                    </p>
                    <p className="mt-0.5 text-[11px] text-zinc-500">
                      Uses: {inv.useCount}
                      {inv.maxUses ? `/${inv.maxUses}` : ''}
                      {inv.revoked ? ' · Revoked' : ''}
                    </p>
                  </div>
                  <div className="flex items-center gap-1">
                    {!inv.revoked && (
                      <button
                        type="button"
                        onClick={() => void handleCopy(inv)}
                        className="rounded-lg bg-zinc-800 px-2.5 py-1.5 text-xs font-medium text-zinc-200 hover:bg-zinc-700"
                        aria-label="Copy invite link"
                      >
                        {copiedId === inv.id ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
                      </button>
                    )}
                    {canManageInvites && !inv.revoked && (
                      <button
                        type="button"
                        onClick={() => void handleRevoke(inv.id)}
                        className="rounded-lg p-1.5 text-zinc-400 hover:bg-rose-500/15 hover:text-rose-400"
                        title="Revoke invitation"
                        aria-label="Revoke invitation"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    )}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
}
