// --- Hall Revenue Report ---

export interface HallRevenueRow {
  stt: number;
  hallId: string;
  hallName: string;
  maxTables: number;
  totalWeddings: number;
  avgTableCount: number;
  totalRevenue: number;
  avgRevenuePerWedding: number;
  revenuePercent: number;
}

export interface HallRevenueReport {
  month: number;
  year: number;
  reportMonthDisplay: string;
  halls: HallRevenueRow[];
  monthlyTotal: number;
  totalWeddingCount: number;
}

// --- Menu & Service Report ---

export interface FoodRow {
  stt: number;
  foodId: string;
  foodName: string;
  category: string;
  unitPrice: number;
  orderCount: number;
  totalQuantity: number;
  totalRevenue: number;
  revenuePercent: number;
}

export interface ServiceRow {
  stt: number;
  serviceId: string;
  serviceName: string;
  unit: string;
  unitPrice: number;
  orderCount: number;
  totalQuantity: number;
  totalRevenue: number;
  revenuePercent: number;
}

export interface MenuServiceReport {
  month: number;
  year: number;
  reportMonthDisplay: string;
  foods: FoodRow[];
  services: ServiceRow[];
  totalFoodRevenue: number;
  totalServiceRevenue: number;
  totalFoodOrderCount: number;
  totalServiceOrderCount: number;
}

// --- Booking Status Report ---

export interface BookingStatusRow {
  status: string;
  statusDisplay: string;
  count: number;
  percent: number;
}

export interface BookingShiftRow {
  shift: string;
  shiftDisplay: string;
  count: number;
  percent: number;
}

export interface BookingStatusReport {
  month: number;
  year: number;
  reportMonthDisplay: string;
  totalBookings: number;
  pendingCount: number;
  confirmedCount: number;
  completedCount: number;
  cancelledCount: number;
  morningCount: number;
  eveningCount: number;
  statusRows: BookingStatusRow[];
  shiftRows: BookingShiftRow[];
}

// --- Financial Report ---

export interface InvoiceStatusRow {
  status: string;
  statusDisplay: string;
  count: number;
  totalAmount: number;
  totalCollected: number;
  totalRemaining: number;
  countPercent: number;
}

export interface PaymentMethodRow {
  method: string;
  methodDisplay: string;
  paymentCount: number;
  totalAmount: number;
  amountPercent: number;
}

export interface FinancialReport {
  month: number;
  year: number;
  reportMonthDisplay: string;
  totalInvoiceCount: number;
  paidCount: number;
  partialCount: number;
  unpaidCount: number;
  totalInvoiced: number;
  totalCollected: number;
  totalRemaining: number;
  totalPenalty: number;
  collectionRate: number;
  invoiceStatusRows: InvoiceStatusRow[];
  paymentMethodRows: PaymentMethodRow[];
}

// --- BM5: Monthly Revenue Report ---

export interface DailyRevenueRow {
  stt: number;
  paymentDate: string;
  paymentDateDisplay: string;
  weddingCount: number;
  dailyRevenue: number;
  revenuePercent: number;
}

export interface MonthlyRevenueReport {
  reportMonth: string;
  reportMonthDisplay: string;
  dailyReports: DailyRevenueRow[];
  monthlyTotal: number;
  totalWeddingCount: number;
  averageRevenuePerWedding: number;
}
