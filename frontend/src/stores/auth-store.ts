import { create } from "zustand";
import {
  setTokens,
  setTenantId,
  clearTokens,
  getAccessToken,
} from "@/lib/api/client";
import {
  login as apiLogin,
  logout as apiLogout,
  getMe,
} from "@/lib/api/auth";
import type { LoginRequest, UserInfo, UserRole } from "@/types";

interface AuthState {
  user: UserInfo | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (tenantCode: string, credentials: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  hydrate: () => Promise<void>;
  setUser: (user: UserInfo | null) => void;
  hasRole: (roles: UserRole | UserRole[]) => boolean;
}

export const useAuthStore = create<AuthState>((set, get) => ({
  user: null,
  isLoading: true,
  isAuthenticated: false,

  login: async (tenantCode, credentials) => {
    const result = await apiLogin(tenantCode, credentials);
    set({ user: result.user, isAuthenticated: true });
  },

  logout: async () => {
    await apiLogout();
    set({ user: null, isAuthenticated: false });
  },

  hydrate: async () => {
    const token = getAccessToken();
    if (!token) {
      set({ user: null, isAuthenticated: false, isLoading: false });
      return;
    }

    try {
      const user = await getMe();
      set({ user, isAuthenticated: true, isLoading: false });
    } catch {
      clearTokens();
      set({ user: null, isAuthenticated: false, isLoading: false });
    }
  },

  setUser: (user) => {
    set({ user, isAuthenticated: !!user });
  },

  hasRole: (roles) => {
    const { user } = get();
    if (!user) return false;
    const list = Array.isArray(roles) ? roles : [roles];
    return list.includes(user.role);
  },
}));
