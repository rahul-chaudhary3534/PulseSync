import { Link, Outlet } from 'react-router-dom';
import { Database, Disc3, LogOut, Plus, Radio, ShieldCheck, Wifi, WifiOff } from 'lucide-react';
import { useAuth } from '../shared/hooks/useAuth';
import { IdentityGateModal } from '../shared/components/IdentityGateModal';
import { LoadingSpinner } from '../shared/components/LoadingSpinner';

export function MainLayout() {
  const { session, loading, wsStatus, switchProfile } = useAuth();

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center">
        <LoadingSpinner label="Restoring listener session..." />
      </div>
    );
  }

  return (
    <div className="min-h-screen text-zinc-100">
      {!session && <IdentityGateModal />}

      <header className="sticky top-0 z-30 border-b border-zinc-800/80 bg-zinc-950/80 backdrop-blur-xl">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6">
          <Link to="/" className="flex items-center gap-3 group">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-emerald-400 to-teal-500 text-zinc-950 shadow-md shadow-emerald-500/20 transition group-hover:scale-105">
              <Disc3 className="h-5 w-5" />
            </div>
            <div>
              <span className="text-base font-bold tracking-tight text-zinc-100">PulseSync</span>
              <span className="ml-2 hidden rounded-md bg-zinc-800 px-1.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-emerald-400 sm:inline">
                Rooms
              </span>
            </div>
          </Link>

          <nav className="flex items-center gap-3">
            <Link
              to="/"
              className="hidden items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium text-zinc-300 transition hover:bg-zinc-900 hover:text-white sm:inline-flex"
            >
              <Radio className="h-4 w-4 text-emerald-400" />
              Lobby
            </Link>
            {(import.meta.env.DEV || session?.globalRole === 'ADMIN') && (
              <Link
                to="/database"
                className="hidden items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium text-zinc-300 transition hover:bg-zinc-900 hover:text-white sm:inline-flex"
              >
                <Database className="h-4 w-4 text-indigo-400" />
                DB Entries
              </Link>
            )}
            <Link
              to="/rooms/create"
              className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-500 px-3.5 py-1.5 text-sm font-semibold text-zinc-950 transition hover:bg-emerald-400"
            >
              <Plus className="h-4 w-4" />
              <span className="hidden sm:inline">Create Room</span>
              <span className="sm:hidden">New</span>
            </Link>

            {session && (
              <div className="flex items-center gap-2 border-l border-zinc-800 pl-3">
                <span
                  title={`WebSocket: ${wsStatus}`}
                  className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-medium ${
                    wsStatus === 'connected'
                      ? 'bg-emerald-500/15 text-emerald-300'
                      : wsStatus === 'reconnecting' || wsStatus === 'connecting'
                        ? 'bg-amber-500/15 text-amber-300'
                        : 'bg-zinc-800 text-zinc-400'
                  }`}
                >
                  {wsStatus === 'connected' ? <Wifi className="h-3 w-3" /> : <WifiOff className="h-3 w-3" />}
                  <span className="hidden md:inline">{wsStatus === 'connected' ? 'Live' : wsStatus}</span>
                </span>

                <div className="flex items-center gap-2 rounded-xl border border-zinc-800 bg-zinc-900/80 px-2.5 py-1">
                  {session.globalRole === 'ADMIN' && (
                    <ShieldCheck className="h-3.5 w-3.5 text-indigo-400" aria-label="Admin oversight" />
                  )}
                  <span className="max-w-[110px] truncate text-xs font-medium text-zinc-200">
                    {session.displayName}
                  </span>
                  <button
                    type="button"
                    onClick={switchProfile}
                    title="Switch listener profile"
                    className="rounded-md p-1 text-zinc-400 hover:bg-zinc-800 hover:text-zinc-200"
                  >
                    <LogOut className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            )}
          </nav>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6 lg:py-8">
        <Outlet />
      </main>
    </div>
  );
}
