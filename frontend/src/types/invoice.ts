// --- Enums ---

export type InvoiceStatus = "UNPAID" | "PARTIAL" | "PAID";

// --- PayOS ---

export interface PayOSLinkResponse {
  orderCode: number;
  qrCode: string;
  checkoutUrl: string;
  actualAmount: number;
  invoiceCode: string;
  bookingId: string;
  bookingCode: string;
  groomName: string;
  brideName: string;
  totalAmount: number;
  penaltyAmount: number;
  penaltyDays: number;
  penaltyRate: number;
  grandTotal: number;
  weddingDate: string;
  paymentDate: string;
  late: boolean;
}

export type PaymentMethod = "CASH" | "TRANSFER" | "VNPAY";

// --- Requests ---

export interface InvoiceRequest {
  bookingId: string;
  paymentDate: string;
}

export interface PaymentRequest {
  invoiceId: string;
  amount: number;
  paymentMethod: PaymentMethod;
  referenceCode?: string;
  notes?: string;
}

// --- Responses ---

export interface InvoiceFoodItem {
  foodId: string;
  foodName: string;
  unitPrice: number;
  quantity: number;
  amount: number;
}

export interface InvoiceServiceItem {
  serviceId: string;
  serviceName: string;
  unitPrice: number;
  quantity: number;
  amount: number;
}

export interface PaymentResponse {
  id: string;
  invoiceId: string;
  amount: number;
  paymentMethod: PaymentMethod;
  paymentMethodDisplayName: string;
  paymentDate: string;
  referenceCode: string | null;
  notes: string | null;
  createdById: string;
}

export interface InvoiceResponse {
  id: string;
  invoiceCode: string;
  paymentDate: string;
  status: InvoiceStatus;
  statusDisplayName: string;
  bookingId: string;
  bookingCode: string;
  groomName: string;
  brideName: string;
  phone: string;
  weddingDate: string;
  shift: string;
  shiftDisplayName: string;
  hallId: string;
  hallName: string;
  tableCount: number;
  reserveTables: number;
  tablePrice: number;
  totalTableAmount: number;
  totalServiceAmount: number;
  totalFoodAmount: number;
  totalAmount: number;
  depositAmount: number;
  penaltyDays: number;
  penaltyRate: number;
  penaltyAmount: number;
  remainingAmount: number;
  foods: InvoiceFoodItem[];
  services: InvoiceServiceItem[];
  payments: PaymentResponse[];
  createdAt: string;
  updatedAt: string;
}
