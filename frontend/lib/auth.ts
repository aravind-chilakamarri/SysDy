'use client';

import { create } from 'zustand';
import { auth as authApi, User } from './api';

interface AuthState {
  token: string | null;
  user: User | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  needsTotp: boolean;
  tempToken: string | null;

  initialize: () => Promise<void>;
  login: (email: string, password: string, totpCode?: string) => Promise<'ok' | 'requires_totp'>;
  verifyTotp: (code: string) => Promise<void>;
  clearTotpPending: () => void;
  register: (email: string, password: string) => Promise<void>;
  logout: () => void;
  setUser: (user: User) => void;
}

export const useAuthStore = create<AuthState>((set, get) => ({
  token: null,
  user: null,
  isLoading: true,
  isAuthenticated: false,
  needsTotp: false,
  tempToken: null,

  initialize: async () => {
    const token = typeof window !== 'undefined' ? localStorage.getItem('sdd_token') : null;
    if (!token) {
      set({ isLoading: false, isAuthenticated: false });
      return;
    }
    set({ token });
    try {
      const user = await Promise.race([
        authApi.getMe(),
        new Promise<never>((_, reject) =>
          setTimeout(() => reject(new Error('Connection timeout')), 8000),
        ),
      ]);
      set({ user, isAuthenticated: true, isLoading: false });
    } catch {
      localStorage.removeItem('sdd_token');
      set({ token: null, user: null, isAuthenticated: false, isLoading: false });
    }
  },

  login: async (email: string, password: string, totpCode?: string): Promise<'ok' | 'requires_totp'> => {
    set({ needsTotp: false, tempToken: null });
    const res = await authApi.login(email, password, totpCode);
    if (res.requires_totp) {
      set({
        tempToken: res.access_token,
        needsTotp: true,
        user: { id: res.user_id ?? '', email: res.email ?? email },
      });
      return 'requires_totp';
    }
    localStorage.setItem('sdd_token', res.access_token);
    const user: User = {
      id: res.user_id ?? '',
      email: res.email ?? email,
    };
    set({ token: res.access_token, user, isAuthenticated: true });
    return 'ok';
  },

  verifyTotp: async (code: string) => {
    const { tempToken } = get();
    if (!tempToken) throw new Error('No pending 2FA session');
    const res = await authApi.verifyTotp(tempToken, code);
    localStorage.setItem('sdd_token', res.access_token);
    const user: User = {
      id: res.user_id ?? '',
      email: res.email ?? '',
    };
    set({
      token: res.access_token,
      user,
      isAuthenticated: true,
      needsTotp: false,
      tempToken: null,
    });
  },

  clearTotpPending: () => set({ needsTotp: false, tempToken: null }),

  register: async (email: string, password: string) => {
    const res = await authApi.register(email, password);
    localStorage.setItem('sdd_token', res.access_token);
    const user: User = {
      id: res.user_id ?? '',
      email: res.email ?? email,
    };
    set({ token: res.access_token, user, isAuthenticated: true });
  },

  logout: () => {
    localStorage.removeItem('sdd_token');
    set({ token: null, user: null, isAuthenticated: false, needsTotp: false, tempToken: null });
  },

  setUser: (user: User) => set({ user }),
}));
