import { useState, type FormEvent } from 'react';
import { Headphones, Shield, Sparkles } from 'lucide-react';
import { useAuth } from '../hooks/useAuth';
import { ApiClientError } from '../services/apiClient';

export function IdentityGateModal() {
  const { signInAsListener } = useAuth();
  const [displayName, setDisplayName] = useState('');
  const [adminKey, setAdminKey] = useState('');
  const [showAdmin, setShowAdmin] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = displayName.trim();
    if (trimmed.length < 2) {
      setError('Display name must be at least 2 characters.');
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      await signInAsListener(trimmed, showAdmin ? adminKey.trim() : undefined);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to start listener session.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-zinc-950/90 p-4 backdrop-blur-md">
      <div className="w-full max-w-md rounded-2xl border border-zinc-800 bg-zinc-900/95 p-7 shadow-2xl">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-gradient-to-br from-emerald-400 to-teal-500 text-zinc-950 shadow-lg shadow-emerald-500/20">
            <Headphones className="h-6 w-6" />
          </div>
          <div>
            <h1 className="text-xl font-bold tracking-tight text-zinc-100">Welcome to PulseSync</h1>
            <p className="text-xs text-zinc-400">Choose a display name to join listening rooms</p>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="mt-6 space-y-4">
          <div>
            <label htmlFor="displayName" className="block text-xs font-semibold uppercase tracking-wider text-zinc-400">
              Listener Name
            </label>
            <input
              id="displayName"
              type="text"
              value={displayName}
              onChange={(e) => setDisplayName(e.target.value)}
              placeholder="e.g. Alex, Nova, MidnightDJ"
              maxLength={50}
              autoFocus
              className="mt-1.5 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-4 py-2.5 text-sm text-zinc-100 placeholder-zinc-500 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
            />
          </div>

          <div>
            <button
              type="button"
              onClick={() => setShowAdmin((prev) => !prev)}
              className="inline-flex items-center gap-1.5 text-xs text-zinc-400 hover:text-zinc-200"
            >
              <Shield className="h-3.5 w-3.5" />
              {showAdmin ? 'Hide admin key' : 'Have an admin oversight key?'}
            </button>
            {showAdmin && (
              <input
                type="password"
                value={adminKey}
                onChange={(e) => setAdminKey(e.target.value)}
                placeholder="Optional admin bootstrap key"
                className="mt-2 w-full rounded-xl border border-zinc-700 bg-zinc-950 px-4 py-2 text-sm text-zinc-100 placeholder-zinc-500 focus:border-indigo-500 focus:outline-none"
              />
            )}
          </div>

          {error && (
            <p className="rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2 text-xs text-rose-300">
              {error}
            </p>
          )}

          <button
            type="submit"
            disabled={submitting}
            className="flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-emerald-500 to-teal-400 px-4 py-2.5 text-sm font-semibold text-zinc-950 shadow-lg shadow-emerald-500/20 transition hover:brightness-110 disabled:opacity-50"
          >
            <Sparkles className="h-4 w-4" />
            {submitting ? 'Starting session...' : 'Enter Listening Rooms'}
          </button>
        </form>
      </div>
    </div>
  );
}
