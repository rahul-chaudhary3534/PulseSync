import { apiClient } from './apiClient';
import type { SessionIdentity } from '../types/common.types';

const SESSION_STORAGE_KEY = 'ps06_auth_session';

export const authService = {
  loadStoredSession(): SessionIdentity | null {
    try {
      const raw = localStorage.getItem(SESSION_STORAGE_KEY);
      if (!raw) return null;
      return JSON.parse(raw) as SessionIdentity;
    } catch {
      return null;
    }
  },

  saveSession(session: SessionIdentity): void {
    localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  },

  clearSession(): void {
    localStorage.removeItem(SESSION_STORAGE_KEY);
  },

  async createSession(displayName: string, existingUserId?: string, adminKey?: string): Promise<SessionIdentity> {
    const session = await apiClient.post<SessionIdentity>('/auth/session', {
      userId: existingUserId ?? null,
      displayName,
      adminKey: adminKey || null,
    });
    this.saveSession(session);
    return session;
  },

  async verifySession(): Promise<SessionIdentity> {
    return apiClient.get<SessionIdentity>('/auth/me');
  },
};
