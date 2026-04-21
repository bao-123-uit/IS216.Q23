import type {
  Shift,
  BookingStatus,
  InvoiceStatus,
  PaymentMethod,
  FoodCategory,
} from "@/types";

// ── Money ───────────────────────────────────────────────────────────

export function formatCurrency(amount: number): string {
  return new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(amount);
}

export function formatNumber(value: number): string {
  return new Intl.NumberFormat("vi-VN").format(value);
}

export function formatPercent(value: number | null | undefined, fractionDigits = 1): string {
  if (value == null) return "0%";
  return `${value.toFixed(fractionDigits)}%`;
}

// ── Date / Time ─────────────────────────────────────────────────────

export function formatDate(dateStr: string): string {
  return new Date(dateStr).toLocaleDateString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  });
}

export function formatDateTime(dateStr: string): string {
  return new Date(dateStr).toLocaleString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function formatMonthYear(month: number, year: number): string {
  return `Tháng ${month}/${year}`;
}

// ── Enum display labels ─────────────────────────────────────────────

const SHIFT_LABELS: Record<Shift, string> = {
  MORNING: "Buổi sáng",
  EVENING: "Buổi tối",
};

const BOOKING_STATUS_LABELS: Record<BookingStatus, string> = {
  PENDING: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  COMPLETED: "Hoàn thành",
  CANCELLED: "Đã hủy",
};

const INVOICE_STATUS_LABELS: Record<InvoiceStatus, string> = {
  UNPAID: "Chưa thanh toán",
  PARTIAL: "Thanh toán một phần",
  PAID: "Đã thanh toán",
};

const PAYMENT_METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: "Tiền mặt",
  TRANSFER: "Chuyển khoản",
  VNPAY: "VNPay",
};

const FOOD_CATEGORY_LABELS: Record<FoodCategory, string> = {
  APPETIZER: "Khai vị",
  MAIN_COURSE: "Món chính",
  DESSERT: "Tráng miệng",
  BEVERAGE: "Đồ uống",
};

export function formatShift(shift: Shift): string {
  return SHIFT_LABELS[shift];
}

export function formatBookingStatus(status: BookingStatus): string {
  return BOOKING_STATUS_LABELS[status];
}

export function formatInvoiceStatus(status: InvoiceStatus): string {
  return INVOICE_STATUS_LABELS[status];
}

export function formatPaymentMethod(method: PaymentMethod): string {
  return PAYMENT_METHOD_LABELS[method];
}

export function formatFoodCategory(category: FoodCategory): string {
  return FOOD_CATEGORY_LABELS[category];
}
