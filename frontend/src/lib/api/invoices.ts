import apiClient from "./client";
import type {
  ApiResponse,
  PagedResponse,
  InvoiceRequest,
  InvoiceResponse,
  InvoiceStatus,
  PayOSLinkResponse,
  PaymentRequest,
  PaymentResponse,
} from "@/types";

const BASE = "/v1/invoices";

// ── Invoice CRUD ────────────────────────────────────────────────────

export async function createInvoice(
  request: InvoiceRequest
): Promise<InvoiceResponse> {
  const { data } = await apiClient.post<ApiResponse<InvoiceResponse>>(
    BASE,
    request
  );
  return data.data;
}

export async function getInvoiceById(id: string): Promise<InvoiceResponse> {
  const { data } = await apiClient.get<ApiResponse<InvoiceResponse>>(
    `${BASE}/${id}`
  );
  return data.data;
}

export async function getInvoiceByBookingId(
  bookingId: string
): Promise<InvoiceResponse> {
  const { data } = await apiClient.get<ApiResponse<InvoiceResponse>>(
    `${BASE}/booking/${bookingId}`
  );
  return data.data;
}

export async function invoiceExistsByBookingId(
  bookingId: string
): Promise<boolean> {
  const { data } = await apiClient.get<ApiResponse<boolean>>(
    `${BASE}/exists/booking/${bookingId}`
  );
  return data.data;
}

// ── Search ──────────────────────────────────────────────────────────

export interface InvoiceSearchParams {
  status?: InvoiceStatus;
  startDate?: string;
  endDate?: string;
  page?: number;
  size?: number;
}

export async function searchInvoices(
  params?: InvoiceSearchParams
): Promise<PagedResponse<InvoiceResponse>> {
  const { data } = await apiClient.get<ApiResponse<PagedResponse<InvoiceResponse>>>(
    BASE,
    { params }
  );
  return data.data;
}

export async function getAllInvoices(): Promise<InvoiceResponse[]> {
  const { data } = await apiClient.get<ApiResponse<InvoiceResponse[]>>(
    `${BASE}/all`
  );
  return data.data;
}

// ── Payments ────────────────────────────────────────────────────────

export async function addPayment(
  invoiceId: string,
  request: Omit<PaymentRequest, "invoiceId">
): Promise<PaymentResponse> {
  const { data } = await apiClient.post<ApiResponse<PaymentResponse>>(
    `${BASE}/${invoiceId}/payments`,
    request
  );
  return data.data;
}

export async function getPayments(
  invoiceId: string
): Promise<PaymentResponse[]> {
  const { data } = await apiClient.get<ApiResponse<PaymentResponse[]>>(
    `${BASE}/${invoiceId}/payments`
  );
  return data.data;
}

// ── Business operations ─────────────────────────────────────────────

export async function calculatePenalty(
  invoiceId: string,
  paymentDate: string
): Promise<InvoiceResponse> {
  const { data } = await apiClient.post<ApiResponse<InvoiceResponse>>(
    `${BASE}/${invoiceId}/calculate-penalty`,
    null,
    { params: { paymentDate } }
  );
  return data.data;
}

export async function markAsPaid(invoiceId: string): Promise<InvoiceResponse> {
  const { data } = await apiClient.put<ApiResponse<InvoiceResponse>>(
    `${BASE}/${invoiceId}/mark-paid`
  );
  return data.data;
}

// ── PayOS ────────────────────────────────────────────────────────────

export async function createPayOSLink(
  invoiceId: string
): Promise<PayOSLinkResponse> {
  const { data } = await apiClient.post<ApiResponse<PayOSLinkResponse>>(
    `${BASE}/${invoiceId}/payos-link`
  );
  return data.data;
}

/**
 * Asks the backend to call PayOS API and check if the order has been paid.
 * If PayOS confirms payment, the backend records it and returns the updated invoice.
 * This is the primary payment detection mechanism — it works even on localhost
 * where PayOS cannot reach the webhook endpoint.
 */
export async function checkPayosPayment(
  invoiceId: string,
  orderCode: number
): Promise<InvoiceResponse> {
  const { data } = await apiClient.post<ApiResponse<InvoiceResponse>>(
    `${BASE}/${invoiceId}/payos-check`,
    null,
    { params: { orderCode } }
  );
  return data.data;
}
