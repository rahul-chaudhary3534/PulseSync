import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { authService } from '../services/authService';
import { wsClient, type WsConnectionStatus } from '../services/wsClient';
import type { SessionIdentity } from '../types/common.types';

interface AuthContextValue {
  session: SessionIdentity | null;
  loading: boolean;
  wsStatus: WsConnectionStatus;
  signInAsListener: (displayName: string, adminKey?: string) => Promise<SessionIdentity>;
  switchProfile: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<SessionIdentity | null>(() => authService.loadStoredSession());
  const [loading, setLoading] = useState<boolean>(true);
  const [wsStatus, setWsStatus] = useState<WsConnectionStatus>('disconnected');

  useEffect(() => {
    const unsub = wsClient.onStatusChange(setWsStatus);
    return unsub;
  }, []);

  useEffect(() => {
    let cancelled = false;

    async function verify() {
      const stored = authService.loadStoredSession();
      if (!stored) {
        if (!cancelled) setLoading(false);
        return;
      }
      try {
        const verified = await authService.verifySession();
        if (!cancelled) {
          const merged: SessionIdentity = {
            ...stored,
            displayName: verified.displayName,
            globalRole: verified.globalRole,
          };
          authService.saveSession(merged);
          setSession(merged);
          wsClient.connect(merged.token);
        }
      } catch {
        // Backend might have restarted with a new ephemeral secret in dev; re-issue seamlessly if possible
        try {
          const refreshed = await authService.createSession(stored.displayName, stored.userId);
          if (!cancelled) {
            setSession(refreshed);
            wsClient.connect(refreshed.token);
          }
        } catch {
          if (!cancelled) {
            authService.clearSession();
            setSession(null);
          }
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    void verify();
    return () => {
      cancelled = true;
    };
  }, []);

  const signInAsListener = useCallback(async (displayName: string, adminKey?: string) => {
    const created = await authService.createSession(displayName, undefined, adminKey);
    setSession(created);
    wsClient.connect(created.token);
    return created;
  }, []);

  const switchProfile = useCallback(() => {
    wsClient.disconnect();
    authService.clearSession();
    setSession(null);
  }, []);

  return (
    <AuthContext.Provider value={{ session, loading, wsStatus, signInAsListener, switchProfile }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
