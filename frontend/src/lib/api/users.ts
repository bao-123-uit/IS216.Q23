import apiClient from "./client";
import type {
  ApiResponse,
  OffScheduleEntry,
  PagedResponse,
  UserRequest,
  UserResponse,
} from "@/types";

const BASE = "/v1/users";

// ── Queries ──────────────────────────────────────────────────────────

export async function getUsers(
  page = 0,
  size = 10
): Promise<PagedResponse<UserResponse>> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<UserResponse>>>(
    BASE,
    { params: { page, size } }
  );
  return data.data;
}

export async function getUserById(id: string): Promise<UserResponse> {
  const { data } = await apiClient.get<ApiResponse<UserResponse>>(
    `${BASE}/${id}`
  );
  return data.data;
}

export async function searchUsers(
  keyword: string,
  page = 0,
  size = 10
): Promise<PagedResponse<UserResponse>> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<UserResponse>>>(
    `${BASE}/search`,
    { params: { keyword, page, size } }
  );
  return data.data;
}

/** Fetch ALL users (up to 500) — used for staff management list view */
export async function getAllUsers(): Promise<UserResponse[]> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<UserResponse>>>(
    BASE,
    { params: { page: 0, size: 500 } }
  );
  return data.data.content;
}

// ── Mutations ────────────────────────────────────────────────────────

export async function createUser(request: UserRequest): Promise<UserResponse> {
  const { data } = await apiClient.post<ApiResponse<UserResponse>>(
    BASE,
    request
  );
  return data.data;
}

export async function updateUser(
  id: string,
  request: UserRequest
): Promise<UserResponse> {
  const { data } = await apiClient.put<ApiResponse<UserResponse>>(
    `${BASE}/${id}`,
    request
  );
  return data.data;
}

export async function deleteUser(id: string): Promise<void> {
  await apiClient.delete<ApiResponse<void>>(`${BASE}/${id}`);
}

export async function activateUser(id: string): Promise<UserResponse> {
  const { data } = await apiClient.put<ApiResponse<UserResponse>>(
    `${BASE}/${id}/activate`
  );
  return data.data;
}

export async function deactivateUser(id: string): Promise<UserResponse> {
  const { data } = await apiClient.put<ApiResponse<UserResponse>>(
    `${BASE}/${id}/deactivate`
  );
  return data.data;
}

export async function unlockUser(id: string): Promise<UserResponse> {
  const { data } = await apiClient.put<ApiResponse<UserResponse>>(
    `${BASE}/${id}/unlock`
  );
  return data.data;
}

export async function getActiveStaffUsers(): Promise<UserResponse[]> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<UserResponse>>>(
    BASE,
    { params: { page: 0, size: 500 } }
  );
  return data.data.content.filter((u) => u.isActive);
}

/**
 * Update only the off-schedule list for a staff member.
 * Sends the full PUT request keeping all existing user fields intact.
 */
/**
 * Batch-checks which emails/usernames already exist in the tenant DB.
 * Returns lowercase duplicates only — call before bulk import.
 */
export async function checkDuplicates(
  emails: string[],
  usernames: string[]
): Promise<{ duplicateEmails: string[]; duplicateUsernames: string[] }> {
  const { data } = await apiClient.post<
    ApiResponse<{ duplicateEmails: string[]; duplicateUsernames: string[] }>
  >(`${BASE}/check-duplicates`, { emails, usernames });
  return data.data;
}

export async function updateOffSchedules(
  user: UserResponse,
  offSchedules: OffScheduleEntry[]
): Promise<UserResponse> {
  const { data } = await apiClient.put<ApiResponse<UserResponse>>(
    `${BASE}/${user.id}`,
    {
      username: user.username,
      email: user.email,
      fullName: user.fullName,
      role: user.role,
      isActive: user.isActive,
      staffType: user.staffType,
      yearsOfExperience: user.yearsOfExperience,
      notes: user.notes,
      offSchedules: JSON.stringify(offSchedules),
    } satisfies UserRequest
  );
  return data.data;
}
