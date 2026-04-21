import apiClient from "./client";
import type {
  ApiResponse,
  PagedResponse,
  PaginationParams,
  FoodRequest,
  FoodResponse,
  FoodReviewResponse,
  FoodCategory,
} from "@/types";

const BASE = "/v1/foods";

// ── CRUD ────────────────────────────────────────────────────────────

export async function getFoods(
  params?: PaginationParams
): Promise<PagedResponse<FoodResponse>> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<FoodResponse>>>(
    BASE,
    { params }
  );
  return data.data;
}

export async function getFoodById(id: string): Promise<FoodResponse> {
  const { data } = await apiClient.get<ApiResponse<FoodResponse>>(
    `${BASE}/${id}`
  );
  return data.data;
}

export async function createFood(request: FoodRequest): Promise<FoodResponse> {
  const { data } = await apiClient.post<ApiResponse<FoodResponse>>(
    BASE,
    request
  );
  return data.data;
}

export async function updateFood(
  id: string,
  request: FoodRequest
): Promise<FoodResponse> {
  const { data } = await apiClient.put<ApiResponse<FoodResponse>>(
    `${BASE}/${id}`,
    request
  );
  return data.data;
}

export async function deleteFood(id: string): Promise<void> {
  await apiClient.delete<ApiResponse<void>>(`${BASE}/${id}`);
}

// ── Query ───────────────────────────────────────────────────────────

export async function getFoodsList(): Promise<FoodResponse[]> {
  const { data } = await apiClient.get<ApiResponse<FoodResponse[]>>(
    `${BASE}/list`
  );
  return data.data;
}

export async function getActiveFoods(): Promise<FoodResponse[]> {
  const { data } = await apiClient.get<ApiResponse<FoodResponse[]>>(
    `${BASE}/active`
  );
  return data.data;
}

export async function getFoodByCode(code: string): Promise<FoodResponse> {
  const { data } = await apiClient.get<ApiResponse<FoodResponse>>(
    `${BASE}/code/${code}`
  );
  return data.data;
}

export async function getFoodsByCategory(
  category: FoodCategory
): Promise<FoodResponse[]> {
  const { data } = await apiClient.get<ApiResponse<FoodResponse[]>>(
    `${BASE}/category/${category}`
  );
  return data.data;
}

export async function getActiveFoodsByCategory(
  category: FoodCategory
): Promise<FoodResponse[]> {
  const { data } = await apiClient.get<ApiResponse<FoodResponse[]>>(
    `${BASE}/category/${category}/active`
  );
  return data.data;
}

export async function searchFoods(name: string): Promise<FoodResponse[]> {
  const { data } = await apiClient.get<ApiResponse<FoodResponse[]>>(
    `${BASE}/search`,
    { params: { name } }
  );
  return data.data;
}

export async function checkFoodCodeExists(
  code: string,
  excludeId?: string
): Promise<boolean> {
  const { data } = await apiClient.get<ApiResponse<boolean>>(
    `${BASE}/check-code`,
    { params: { code, excludeId } }
  );
  return data.data;
}

export async function getFoodsCount(): Promise<number> {
  const { data } = await apiClient.get<ApiResponse<number>>(
    `${BASE}/count`
  );
  return data.data;
}

export async function canAddMoreFoods(): Promise<boolean> {
  const { data } = await apiClient.get<ApiResponse<boolean>>(
    `${BASE}/can-add`
  );
  return data.data;
}

// ── Business operations ─────────────────────────────────────────────

export async function activateFood(id: string): Promise<FoodResponse> {
  const { data } = await apiClient.patch<ApiResponse<FoodResponse>>(
    `${BASE}/${id}/activate`
  );
  return data.data;
}

export async function deactivateFood(id: string): Promise<FoodResponse> {
  const { data } = await apiClient.patch<ApiResponse<FoodResponse>>(
    `${BASE}/${id}/deactivate`
  );
  return data.data;
}

export async function updateFoodPrice(
  id: string,
  price: number
): Promise<FoodResponse> {
  const { data } = await apiClient.patch<ApiResponse<FoodResponse>>(
    `${BASE}/${id}/price`,
    null,
    { params: { price } }
  );
  return data.data;
}

export async function updateFoodCategory(
  id: string,
  category: FoodCategory
): Promise<FoodResponse> {
  const { data } = await apiClient.patch<ApiResponse<FoodResponse>>(
    `${BASE}/${id}/category`,
    null,
    { params: { category } }
  );
  return data.data;
}

export async function getFoodReviews(id: string): Promise<FoodReviewResponse[]> {
  const { data } = await apiClient.get<ApiResponse<FoodReviewResponse[]>>(
    `${BASE}/${id}/reviews`
  );
  return data.data;
}

export async function checkFoodDuplicates(
  codes: string[],
  names: string[],
  imagePaths: string[]
): Promise<{ duplicateCodes: string[]; duplicateNames: string[]; duplicateImagePaths: string[] }> {
  const { data } = await apiClient.post<
    ApiResponse<{ duplicateCodes: string[]; duplicateNames: string[]; duplicateImagePaths: string[] }>
  >(`${BASE}/check-duplicates`, { codes, names, imagePaths });
  return data.data;
}
