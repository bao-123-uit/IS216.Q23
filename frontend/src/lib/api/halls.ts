import apiClient from "./client";
import type {
  ApiResponse,
  PagedResponse,
  PaginationParams,
  HallRequest,
  HallResponse,
  HallTypeRequest,
  HallTypeResponse,
} from "@/types";

// ── Halls (BM1) ─────────────────────────────────────────────────────

export async function getHalls(
  params?: PaginationParams
): Promise<PagedResponse<HallResponse>> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<HallResponse>>>(
    "/v1/halls",
    { params }
  );
  return data.data;
}

export async function getHallById(id: string): Promise<HallResponse> {
  const { data } = await apiClient.get<ApiResponse<HallResponse>>(
    `/v1/halls/${id}`
  );
  return data.data;
}

export async function getActiveHalls(): Promise<HallResponse[]> {
  const { data } = await apiClient.get<ApiResponse<HallResponse[]>>(
    "/v1/halls/active"
  );
  return data.data;
}

export async function createHall(request: HallRequest): Promise<HallResponse> {
  const { data } = await apiClient.post<ApiResponse<HallResponse>>(
    "/v1/halls",
    request
  );
  return data.data;
}

export async function updateHall(
  id: string,
  request: HallRequest
): Promise<HallResponse> {
  const { data } = await apiClient.put<ApiResponse<HallResponse>>(
    `/v1/halls/${id}`,
    request
  );
  return data.data;
}

export async function deleteHall(id: string): Promise<void> {
  await apiClient.delete<ApiResponse<void>>(`/v1/halls/${id}`);
}

// ── Hall Types (QD1) ────────────────────────────────────────────────

export async function getHallTypes(): Promise<HallTypeResponse[]> {
  const { data } = await apiClient.get<ApiResponse<HallTypeResponse[]>>(
    "/v1/hall-types"
  );
  return data.data;
}

export async function getHallTypeById(id: string): Promise<HallTypeResponse> {
  const { data } = await apiClient.get<ApiResponse<HallTypeResponse>>(
    `/v1/hall-types/${id}`
  );
  return data.data;
}

export async function getActiveHallTypes(): Promise<HallTypeResponse[]> {
  const { data } = await apiClient.get<ApiResponse<HallTypeResponse[]>>(
    "/v1/hall-types/active"
  );
  return data.data;
}

export async function createHallType(
  request: HallTypeRequest
): Promise<HallTypeResponse> {
  const { data } = await apiClient.post<ApiResponse<HallTypeResponse>>(
    "/v1/hall-types",
    request
  );
  return data.data;
}

export async function updateHallType(
  id: string,
  request: HallTypeRequest
): Promise<HallTypeResponse> {
  const { data } = await apiClient.put<ApiResponse<HallTypeResponse>>(
    `/v1/hall-types/${id}`,
    request
  );
  return data.data;
}

export async function deleteHallType(id: string): Promise<void> {
  await apiClient.delete<ApiResponse<void>>(`/v1/hall-types/${id}`);
}

export async function createDefaultHallTypes(): Promise<HallTypeResponse[]> {
  const { data } = await apiClient.post<ApiResponse<HallTypeResponse[]>>(
    "/v1/hall-types/defaults"
  );
  return data.data;
}
