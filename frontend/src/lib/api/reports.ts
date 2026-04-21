import apiClient from "./client";
import type {
  ApiResponse,
  HallRevenueReport,
  MenuServiceReport,
  BookingStatusReport,
  FinancialReport,
  MonthlyRevenueReport,
} from "@/types";

const BASE = "/v1/reports";

export async function getMonthlyRevenue(month: number, year: number): Promise<MonthlyRevenueReport> {
  const { data } = await apiClient.get<ApiResponse<MonthlyRevenueReport>>(
    BASE + "/monthly",
    { params: { month, year } }
  );
  return data.data;
}

export async function getCurrentMonthRevenue(): Promise<MonthlyRevenueReport> {
  const { data } = await apiClient.get<ApiResponse<MonthlyRevenueReport>>(
    BASE + "/monthly/current"
  );
  return data.data;
}

export async function getHallRevenue(month: number, year: number): Promise<HallRevenueReport> {
  const { data } = await apiClient.get<ApiResponse<HallRevenueReport>>(
    BASE + "/halls",
    { params: { month, year } }
  );
  return data.data;
}

export async function getMenuServiceReport(month: number, year: number): Promise<MenuServiceReport> {
  const { data } = await apiClient.get<ApiResponse<MenuServiceReport>>(
    BASE + "/menu",
    { params: { month, year } }
  );
  return data.data;
}

export async function getBookingStatusReport(month: number, year: number): Promise<BookingStatusReport> {
  const { data } = await apiClient.get<ApiResponse<BookingStatusReport>>(
    BASE + "/bookings",
    { params: { month, year } }
  );
  return data.data;
}

export async function getFinancialReport(month: number, year: number): Promise<FinancialReport> {
  const { data } = await apiClient.get<ApiResponse<FinancialReport>>(
    BASE + "/financial",
    { params: { month, year } }
  );
  return data.data;
}
