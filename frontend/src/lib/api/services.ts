import apiClient from "./client";
import type {
  ApiResponse,
  PagedResponse,
  PaginationParams,
  WeddingServiceRequest,
  WeddingServiceResponse,
  ServiceReviewResponse,
} from "@/types";

const BASE = "/v1/services";

// ── CRUD ────────────────────────────────────────────────────────────

export async function getServices(
  params?: PaginationParams
): Promise<PagedResponse<WeddingServiceResponse>> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<WeddingServiceResponse>>>(
    BASE,
    { params }
  );
  return data.data;
}

export async function getServiceById(
  id: string
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.get<ApiResponse<WeddingServiceResponse>>(
    `${BASE}/${id}`
  );
  return data.data;
}

export async function createService(
  request: WeddingServiceRequest
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.post<ApiResponse<WeddingServiceResponse>>(
    BASE,
    request
  );
  return data.data;
}

export async function updateService(
  id: string,
  request: WeddingServiceRequest
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.put<ApiResponse<WeddingServiceResponse>>(
    `${BASE}/${id}`,
    request
  );
  return data.data;
}

export async function deleteService(id: string): Promise<void> {
  await apiClient.delete<ApiResponse<void>>(`${BASE}/${id}`);
}

// ── Query ───────────────────────────────────────────────────────────

export async function getServicesList(): Promise<WeddingServiceResponse[]> {
  const { data } = await apiClient.get<ApiResponse<WeddingServiceResponse[]>>(
    `${BASE}/list`
  );
  return data.data;
}

export async function getActiveServices(): Promise<WeddingServiceResponse[]> {
  const { data } = await apiClient.get<ApiResponse<WeddingServiceResponse[]>>(
    `${BASE}/active`
  );
  return data.data;
}

export async function getServiceByCode(
  code: string
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.get<ApiResponse<WeddingServiceResponse>>(
    `${BASE}/code/${code}`
  );
  return data.data;
}

export async function searchServices(
  name: string
): Promise<WeddingServiceResponse[]> {
  const { data } = await apiClient.get<ApiResponse<WeddingServiceResponse[]>>(
    `${BASE}/search`,
    { params: { name } }
  );
  return data.data;
}

export async function checkServiceCodeExists(
  code: string,
  excludeId?: string
): Promise<boolean> {
  const { data } = await apiClient.get<ApiResponse<boolean>>(
    `${BASE}/check-code`,
    { params: { code, excludeId } }
  );
  return data.data;
}

export async function getServicesCount(): Promise<number> {
  const { data } = await apiClient.get<ApiResponse<number>>(
    `${BASE}/count`
  );
  return data.data;
}

export async function canAddMoreServices(): Promise<boolean> {
  const { data } = await apiClient.get<ApiResponse<boolean>>(
    `${BASE}/can-add`
  );
  return data.data;
}

export async function getRemainingCapacity(): Promise<number> {
  const { data } = await apiClient.get<ApiResponse<number>>(
    `${BASE}/remaining-capacity`
  );
  return data.data;
}

// ── Business operations ─────────────────────────────────────────────

export async function activateService(
  id: string
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.patch<ApiResponse<WeddingServiceResponse>>(
    `${BASE}/${id}/activate`
  );
  return data.data;
}

export async function deactivateService(
  id: string
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.patch<ApiResponse<WeddingServiceResponse>>(
    `${BASE}/${id}/deactivate`
  );
  return data.data;
}

export async function updateServicePrice(
  id: string,
  price: number
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.patch<ApiResponse<WeddingServiceResponse>>(
    `${BASE}/${id}/price`,
    null,
    { params: { price } }
  );
  return data.data;
}

export async function updateServiceUnit(
  id: string,
  unit?: string
): Promise<WeddingServiceResponse> {
  const { data } = await apiClient.patch<ApiResponse<WeddingServiceResponse>>(
    `${BASE}/${id}/unit`,
    null,
    { params: { unit } }
  );
  return data.data;
}

// ── Batch ───────────────────────────────────────────────────────────

export async function getServicesByIds(
  ids: string[]
): Promise<WeddingServiceResponse[]> {
  const { data } = await apiClient.post<ApiResponse<WeddingServiceResponse[]>>(
    `${BASE}/by-ids`,
    ids
  );
  return data.data;
}

export async function getActiveServicesByIds(
  ids: string[]
): Promise<WeddingServiceResponse[]> {
  const { data } = await apiClient.post<ApiResponse<WeddingServiceResponse[]>>(
    `${BASE}/active-by-ids`,
    ids
  );
  return data.data;
}

export async function calculateServicePrice(
  id: string,
  quantity: number
): Promise<number> {
  const { data } = await apiClient.get<ApiResponse<number>>(
    `${BASE}/${id}/calculate-price`,
    { params: { quantity } }
  );
  return data.data;
}

export async function getServiceReviews(
  id: string
): Promise<ServiceReviewResponse[]> {
  const { data } = await apiClient.get<ApiResponse<ServiceReviewResponse[]>>(
    `${BASE}/${id}/reviews`
  );
  return data.data;
}

export async function checkServiceDuplicates(
  codes: string[],
  names: string[],
  imagePaths: string[]
): Promise<{ duplicateCodes: string[]; duplicateNames: string[]; duplicateImagePaths: string[] }> {
  const { data } = await apiClient.post<
    ApiResponse<{ duplicateCodes: string[]; duplicateNames: string[]; duplicateImagePaths: string[] }>
  >(`${BASE}/check-duplicates`, { codes, names, imagePaths });
  return data.data;
}
