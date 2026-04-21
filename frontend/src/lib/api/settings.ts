import apiClient from "./client";
import type { ApiResponse } from "@/types";

const BASE = "/v1/settings";

// ── Types ────────────────────────────────────────────────────────────

export type SettingDataType = "STRING" | "NUMBER" | "BOOLEAN" | "JSON";

export interface SettingResponse {
  id: string;
  settingKey: string;
  settingValue: string;
  dataType: SettingDataType;
  dataTypeDisplayName: string;
  description: string | null;
  tenantId: string;
  version: number;
  updatedAt: string;
  updatedByUsername: string | null;
  updatedByFullName: string | null;
}

export interface PenaltySettingsResponse {
  penaltyEnabled: boolean;
  penaltyRate: number;
}

// ── Queries ──────────────────────────────────────────────────────────

export async function getAllSettings(): Promise<SettingResponse[]> {
  const { data } = await apiClient.get<ApiResponse<SettingResponse[]>>(BASE);
  return data.data;
}

export async function getSettingByKey(key: string): Promise<SettingResponse> {
  const { data } = await apiClient.get<ApiResponse<SettingResponse>>(
    `${BASE}/key/${key}`
  );
  return data.data;
}

export async function getPenaltySettings(): Promise<PenaltySettingsResponse> {
  const { data } = await apiClient.get<ApiResponse<PenaltySettingsResponse>>(
    `${BASE}/penalty`
  );
  return data.data;
}

// ── Mutations ────────────────────────────────────────────────────────

export async function updateSettingValue(
  key: string,
  value: string
): Promise<SettingResponse> {
  const { data } = await apiClient.put<ApiResponse<SettingResponse>>(
    `${BASE}/key/${key}/value`,
    null,
    { params: { value } }
  );
  return data.data;
}
