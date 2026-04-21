import apiClient, {
  setTokens,
  setTenantId,
  clearTokens,
  getRefreshToken,
} from "./client";
import type {
  ApiResponse,
  LoginRequest,
  LoginResponse,
  ChangePasswordRequest,
  UserInfo,
} from "@/types";

const AUTH_BASE = "/v1/auth";

// ── Tenant Registration ─────────────────────────────────────────────

export interface TenantRegistrationRequest {
  tenantName: string;
  tenantAddress?: string;
  tenantPhone?: string;
  adminFullName: string;
  adminUsername: string;
  adminEmail: string;
  adminPassword: string;
  adminConfirmPassword: string;
}

export async function registerTenant(
  request: TenantRegistrationRequest
): Promise<LoginResponse> {
  const { data } = await apiClient.post<ApiResponse<LoginResponse>>(
    `${AUTH_BASE}/register`,
    request
  );

  const result = data.data;
  setTokens(result.accessToken, result.refreshToken);
  setTenantId(result.user.tenantId);

  return result;
}

// ── Login ───────────────────────────────────────────────────────────

export async function login(
  tenantCode: string,
  credentials: LoginRequest
): Promise<LoginResponse> {
  const { data } = await apiClient.post<ApiResponse<LoginResponse>>(
    `${AUTH_BASE}/login/${tenantCode}`,
    credentials
  );

  const result = data.data;
  setTokens(result.accessToken, result.refreshToken);
  setTenantId(result.user.tenantId);

  return result;
}

// ── Refresh token ───────────────────────────────────────────────────

export async function refreshToken(): Promise<LoginResponse> {
  const token = getRefreshToken();

  const { data } = await apiClient.post<ApiResponse<LoginResponse>>(
    `${AUTH_BASE}/refresh`,
    { refreshToken: token }
  );

  const result = data.data;
  setTokens(result.accessToken, result.refreshToken);

  return result;
}

// ── Logout ──────────────────────────────────────────────────────────

export async function logout(): Promise<void> {
  try {
    await apiClient.post<ApiResponse<void>>(`${AUTH_BASE}/logout`);
  } finally {
    clearTokens();
  }
}

export async function logoutAllSessions(): Promise<void> {
  try {
    await apiClient.post<ApiResponse<void>>(`${AUTH_BASE}/logout/all`);
  } finally {
    clearTokens();
  }
}

// ── Current user ────────────────────────────────────────────────────

export async function getMe(): Promise<UserInfo> {
  const { data } = await apiClient.get<ApiResponse<UserInfo>>(
    `${AUTH_BASE}/me`
  );
  return data.data;
}

// ── Change password ─────────────────────────────────────────────────

export async function changePassword(
  request: ChangePasswordRequest
): Promise<void> {
  await apiClient.put<ApiResponse<void>>(
    `${AUTH_BASE}/change-password`,
    request
  );
  clearTokens();
}

export async function changePasswordWithTokens(
  request: ChangePasswordRequest
): Promise<LoginResponse> {
  const { data } = await apiClient.put<ApiResponse<LoginResponse>>(
    `${AUTH_BASE}/change-password/with-tokens`,
    request
  );

  const result = data.data;
  setTokens(result.accessToken, result.refreshToken);

  return result;
}
