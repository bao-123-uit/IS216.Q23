"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
} from "react";
import { useRouter, usePathname } from "next/navigation";
import { getAccessToken } from "@/lib/api/client";
import {
  login as apiLogin,
  logout as apiLogout,
  getMe,
} from "@/lib/api/auth";
import type { LoginRequest, LoginResponse, UserInfo, UserRole } from "@/types";

// ── Context type ────────────────────────────────────────────────────

interface AuthContextValue {
  user: UserInfo | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (tenantCode: string, credentials: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  hasRole: (roles: UserRole | UserRole[]) => boolean;
  setSession: (response: LoginResponse) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

// ── Constants ───────────────────────────────────────────────────────

const PUBLIC_PATHS = ["/login", "/register", "/forgot-password"];

// ── Provider ────────────────────────────────────────────────────────

export default function AuthProvider({
  children,
}: {
  children: React.ReactNode;
}) {
  const [user, setUser] = useState<UserInfo | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const router = useRouter();
  const pathname = usePathname();

  const isAuthenticated = !!user;
  const isPublicPath = PUBLIC_PATHS.some((p) => pathname.startsWith(p));

  // Hydrate user from token on mount
  useEffect(() => {
    const token = getAccessToken();
    if (!token) {
      setIsLoading(false);
      return;
    }

    getMe()
      .then(setUser)
      .catch(() => setUser(null))
      .finally(() => setIsLoading(false));
  }, []);

  // Redirect logic
  useEffect(() => {
    if (isLoading) return;

    if (!isAuthenticated && !isPublicPath) {
      router.replace("/login");
    }

    if (isAuthenticated && isPublicPath) {
      router.replace("/dashboard");
    }
  }, [isLoading, isAuthenticated, isPublicPath, router]);

  const login = useCallback(
    async (tenantCode: string, credentials: LoginRequest) => {
      const result = await apiLogin(tenantCode, credentials);
      setUser(result.user);
      router.replace("/dashboard");
    },
    [router]
  );

  const logout = useCallback(async () => {
    await apiLogout();
    setUser(null);
    router.replace("/login");
  }, [router]);

  const hasRole = useCallback(
    (roles: UserRole | UserRole[]): boolean => {
      if (!user) return false;
      const list = Array.isArray(roles) ? roles : [roles];
      return list.includes(user.role);
    },
    [user]
  );

  const setSession = useCallback((response: LoginResponse) => {
    setUser(response.user);
  }, []);

  // Show nothing while checking auth on protected routes
  if (isLoading) return null;
  if (!isAuthenticated && !isPublicPath) return null;

  return (
    <AuthContext.Provider
      value={{ user, isLoading, isAuthenticated, login, logout, hasRole, setSession }}
    >
      {children}
    </AuthContext.Provider>
  );
}

// ── Hooks ───────────────────────────────────────────────────────────

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used within AuthProvider");
  }
  return context;
}

export function useRequireRole(roles: UserRole | UserRole[]): boolean {
  const { hasRole } = useAuth();
  return hasRole(roles);
}
