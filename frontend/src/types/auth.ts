// --- Enums ---

export type UserRole = "ADMIN" | "MANAGER" | "STAFF";

export type ShiftType = "MORNING" | "EVENING";

export interface OffScheduleEntry {
  date: string;   // "YYYY-MM-DD"
  shift: ShiftType;
}

// --- Requests ---

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RefreshTokenRequest {
  refreshToken: string;
}

export interface ChangePasswordRequest {
  oldPassword: string;
  newPassword: string;
  confirmPassword: string;
}

// --- Responses ---

export interface UserInfo {
  id: string;
  username: string;
  email: string;
  fullName: string;
  role: UserRole;
  tenantId: string;
  tenantName: string;
  tenantCode: string;
}

export interface LoginResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  refreshExpiresIn: number;
  user: UserInfo;
}

// --- User management ---

export interface UserRequest {
  tenantId?: string;
  username: string;
  email: string;
  fullName: string;
  password?: string;
  role: UserRole;
  isActive?: boolean;
  // Staff-specific
  staffType?: string | null;
  yearsOfExperience?: number | null;
  notes?: string | null;
  offSchedules?: string | null; // JSON.stringify(OffScheduleEntry[])
}

export interface UserResponse {
  id: string;
  username: string;
  email: string;
  fullName: string;
  role: UserRole;
  roleDisplayName: string;
  isActive: boolean;
  isLocked: boolean;
  lastLoginAt: string | null;
  passwordChangedAt: string | null;
  tenantId: string;
  tenantCode: string;
  tenantName: string;
  createdAt: string;
  updatedAt: string;
  // Staff-specific fields
  staffType: string | null;
  yearsOfExperience: number | null;
  rating: number | null;
  notes: string | null;
  offSchedules: OffScheduleEntry[] | null;
}
