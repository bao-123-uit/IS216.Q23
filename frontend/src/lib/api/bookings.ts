import apiClient from "./client";
import type {
  ApiResponse,
  PagedResponse,
  BookingRequest,
  BookingResponse,
  BookingSearchRequest,
  Shift,
} from "@/types";

const BASE = "/v1/bookings";

// ── CRUD ────────────────────────────────────────────────────────────

export async function createBooking(
  request: BookingRequest
): Promise<BookingResponse> {
  const { data } = await apiClient.post<ApiResponse<BookingResponse>>(
    BASE,
    request
  );
  return data.data;
}

export async function getBookingById(id: string): Promise<BookingResponse> {
  const { data } = await apiClient.get<ApiResponse<BookingResponse>>(
    `${BASE}/${id}`
  );
  return data.data;
}

export async function updateBooking(
  id: string,
  request: BookingRequest
): Promise<BookingResponse> {
  const { data } = await apiClient.put<ApiResponse<BookingResponse>>(
    `${BASE}/${id}`,
    request
  );
  return data.data;
}

export async function confirmBooking(id: string): Promise<BookingResponse> {
  const { data } = await apiClient.put<ApiResponse<BookingResponse>>(
    `${BASE}/${id}/confirm`
  );
  return data.data;
}

export async function cancelBooking(id: string): Promise<BookingResponse> {
  const { data } = await apiClient.delete<ApiResponse<BookingResponse>>(
    `${BASE}/${id}`
  );
  return data.data;
}

// ── Search (BM3) ────────────────────────────────────────────────────

export async function searchBookings(
  search?: BookingSearchRequest,
  page = 0,
  size = 10
): Promise<PagedResponse<BookingResponse>> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<BookingResponse>>>(
    BASE,
    {
      params: {
        groomName: search?.groomName,
        brideName: search?.brideName,
        weddingDate: search?.weddingDate,
        hallId: search?.hallId,
        status: search?.status,
        page,
        size,
      },
    }
  );
  return data.data;
}

// ── Staff booking calendar ───────────────────────────────────────────

export interface StaffBookingInfo {
  id: string;
  code: string;
  groomName: string;
  brideName: string;
  coupleDisplayName: string;
  weddingDate: string;
  shift: "MORNING" | "EVENING";
}

export async function getBookingsByStaff(staffId: string): Promise<StaffBookingInfo[]> {
  const { data } = await apiClient.get<ApiResponse<StaffBookingInfo[]>>(
    `${BASE}/by-staff/${staffId}`
  );
  return data.data ?? [];
}

export async function getBookingsByFood(foodId: string): Promise<StaffBookingInfo[]> {
  const { data } = await apiClient.get<ApiResponse<StaffBookingInfo[]>>(
    `${BASE}/by-food/${foodId}`
  );
  return data.data ?? [];
}

export async function getBookingsByService(serviceId: string): Promise<StaffBookingInfo[]> {
  const { data } = await apiClient.get<ApiResponse<StaffBookingInfo[]>>(
    `${BASE}/by-service/${serviceId}`
  );
  return data.data ?? [];
}

// ── Busy hall staff ─────────────────────────────────────────────────

export async function getBusyHallStaff(
  weddingDate: string,
  shift: Shift,
  excludeBookingId?: string
): Promise<string[]> {
  const { data } = await apiClient.get<ApiResponse<string[]>>(
    `${BASE}/busy-hall-staff`,
    { params: { weddingDate, shift, excludeBookingId } }
  );
  return data.data ?? [];
}

// ── Bookings by month (work schedule calendar) ───────────────────────

export async function getBookingsByMonth(
  year: number,
  month: number
): Promise<BookingResponse[]> {
  const { data } = await apiClient.get<ApiResponse<BookingResponse[]>>(
    `${BASE}/by-month`,
    { params: { year, month } }
  );
  return data.data ?? [];
}

// ── Availability ────────────────────────────────────────────────────

export interface AvailabilityResponse {
  hallId: string;
  weddingDate: string;
  shift: Shift;
  available: boolean;
  message: string;
}

export async function checkAvailability(
  hallId: string,
  weddingDate: string,
  shift: Shift
): Promise<AvailabilityResponse> {
  const { data } = await apiClient.get<ApiResponse<AvailabilityResponse>>(
    `${BASE}/availability`,
    { params: { hallId, weddingDate, shift } }
  );
  return data.data;
}
