import apiClient from "./client";
import type { ApiResponse, AIChatRequest, AIChatResponse, DashboardInsightResponse, HallInsightsResponse, FoodInsightsResponse, ApplyPriceSuggestionRequest, ServiceInsightsResponse, ApplyServicePriceRequest, InvoiceAnomalyReport, SyncInvoiceRequest, ReportInsightResponse, StaffScheduleOptimization, GuestPrediction, ApplyScheduleRequest } from "@/types";

const BASE = "/v1/ai";

export async function sendGoatAIChat(
  request: AIChatRequest
): Promise<AIChatResponse> {
  const { data } = await apiClient.post<ApiResponse<AIChatResponse>>(
    `${BASE}/chat`,
    request
  );
  return data.data;
}

export async function getDashboardInsights(): Promise<DashboardInsightResponse> {
  const { data } = await apiClient.get<ApiResponse<DashboardInsightResponse>>(
    `${BASE}/insights`
  );
  return data.data;
}

export async function getHallInsights(): Promise<HallInsightsResponse> {
  const { data } = await apiClient.get<ApiResponse<HallInsightsResponse>>(
    `${BASE}/hall-insights`
  );
  return data.data;
}

export async function getFoodInsights(): Promise<FoodInsightsResponse> {
  const { data } = await apiClient.get<ApiResponse<FoodInsightsResponse>>(
    `${BASE}/food-insights`
  );
  return data.data;
}

export async function applyFoodPrice(
  request: ApplyPriceSuggestionRequest
): Promise<void> {
  await apiClient.patch(`${BASE}/food-insights/apply-price`, request);
}

export async function getServiceInsights(): Promise<ServiceInsightsResponse> {
  const { data } = await apiClient.get<ApiResponse<ServiceInsightsResponse>>(
    `${BASE}/service-insights`
  );
  return data.data;
}

export async function applyServicePrice(
  request: ApplyServicePriceRequest
): Promise<void> {
  await apiClient.patch(`${BASE}/service-insights/apply-price`, request);
}

export async function getInvoiceAnomalyReport(): Promise<InvoiceAnomalyReport> {
  const { data } = await apiClient.get<ApiResponse<InvoiceAnomalyReport>>(
    `${BASE}/invoice-anomalies`
  );
  return data.data;
}

export async function syncInvoice(request: SyncInvoiceRequest): Promise<void> {
  await apiClient.patch(`${BASE}/invoice-anomalies/sync`, request);
}

export async function getReportInsights(
  month: number,
  year: number
): Promise<ReportInsightResponse> {
  const { data } = await apiClient.get<ApiResponse<ReportInsightResponse>>(
    `${BASE}/report-insights`,
    { params: { month, year } }
  );
  return data.data;
}

export async function getStaffSchedule(
  startDate: string,
  endDate: string
): Promise<StaffScheduleOptimization> {
  const { data } = await apiClient.get<ApiResponse<StaffScheduleOptimization>>(
    `${BASE}/staff-schedule`,
    { params: { startDate, endDate } }
  );
  return data.data;
}

export async function getGuestPrediction(
  startDate: string,
  endDate: string
): Promise<GuestPrediction[]> {
  const { data } = await apiClient.get<ApiResponse<GuestPrediction[]>>(
    `${BASE}/guest-prediction`,
    { params: { startDate, endDate } }
  );
  return data.data;
}

export async function applyStaffSchedule(
  request: ApplyScheduleRequest
): Promise<void> {
  await apiClient.post(`${BASE}/staff-schedule/apply`, request);
}
