// ── GoatAI types ──────────────────────────────────────────────────────

export type AISuggestionType = "HALL" | "FOOD" | "SERVICE";

export interface AISuggestionCard {
  type: AISuggestionType;
  id: string;
  name: string;
  description: string | null;
  price: number | null;
  imagePath: string | null;
  rating: number | null;
  reason: string | null;
  actionLabel: string;
}

export interface AIChatMessage {
  role: "user" | "assistant";
  content: string;
  cards?: AISuggestionCard[];
  timestamp: string;
}

export interface AIChatContext {
  weddingDate?: string;
  shift?: string;
  tableCount?: number;
  budget?: number;
  groomName?: string;
  brideName?: string;
  selectedHallId?: string;
  selectedFoodIds?: string[];
  selectedServiceIds?: string[];
}

export interface AIChatRequest {
  messages: { role: "user" | "assistant"; content: string }[];
  context?: AIChatContext;
}

export interface AIChatResponse {
  message: string;
  cards?: AISuggestionCard[];
}

// ── Dashboard Insights types ────────────────────────────────────────────

export interface HeatmapDay {
  date: string;
  dayOfWeek: string;
  morningTables: number;
  eveningTables: number;
  totalTables: number;
  totalCapacity: number;
  loadPercent: number;
  level: "GREEN" | "YELLOW" | "RED";
  bookingCount: number;
  weekend: boolean;
  holiday: boolean;
  holidayName: string | null;
}

export interface SuggestedStaff {
  id: string;
  name: string;
  staffType: string | null;
  rating: number | null;
}

export interface InsightAlert {
  id: string;
  type: "CAPACITY" | "STAFFING";
  severity: "HIGH" | "MEDIUM";
  date: string;
  shift: string | null;
  title: string;
  message: string;
  requiredStaff: number | null;
  availableStaff: number | null;
  suggestedStaff: SuggestedStaff[];
}

export interface DashboardInsightResponse {
  heatmap: HeatmapDay[];
  alerts: InsightAlert[];
  totalAlerts: number;
  highPriorityAlerts: number;
}

// ── Hall Insights types ─────────────────────────────────────────────

export interface MonthlyStat {
  month: string;         // "2026-03"
  bookingCount: number;
  revenue: number;
  occupancyRate: number; // 0–100
}

export interface HallPerformance {
  id: string;
  name: string;
  hallTypeName: string;
  maxTables: number;
  rating: number | null;
  monthlyStats: MonthlyStat[];
  avgOccupancyRate: number;
  totalRevenue: number;
  trend: "UP" | "DOWN" | "STABLE";
  performanceLevel: "GOOD" | "AVERAGE" | "POOR";
  insights: string[];
  suggestions: string[];
}

export interface HallInsightsResponse {
  halls: HallPerformance[];
  analyzedMonths: number;
  bestHallId: string | null;
  worstHallId: string | null;
  analysisDate: string;
  totalRevenue: number;
  avgOccupancyRate: number;
}

// ── Food Insights types ─────────────────────────────────────────────

export interface ReviewHighlight {
  foodId: string | null;
  foodName: string;
  category: string | null;
  rating: number | null;
  comment: string;
  sentiment: "POSITIVE" | "NEUTRAL" | "NEGATIVE";
}

export interface PriceHistoryPoint {
  date: string;
  price: number;
  reason: string | null;
}

export interface FoodPriceSuggestion {
  foodId: string;
  foodName: string;
  category: string | null;
  imagePath: string | null;
  currentPrice: number;
  suggestedPrice: number;
  changePercent: number;
  direction: "UP" | "DOWN" | "STABLE";
  reason: string;
  avgRating: number;
  bookingCount: number;
  priceHistory: PriceHistoryPoint[];
}

export interface FoodTrendItem {
  foodId: string;
  foodName: string;
  category: string | null;
  imagePath: string | null;
  rank: number;
  totalQuantity: number;
  orderCount: number;
  avgRating: number;
  trendScore: number;
}

export interface FoodInsightsResponse {
  positiveCount: number;
  neutralCount: number;
  negativeCount: number;
  positivePercent: number;
  neutralPercent: number;
  negativePercent: number;
  positiveHighlights: ReviewHighlight[];
  negativeHighlights: ReviewHighlight[];
  priceSuggestions: FoodPriceSuggestion[];
  topFoods: FoodTrendItem[];
  byCategory: Record<string, FoodTrendItem[]>;
  peakSeason: string;
  analyzedFoods: number;
  analyzedReviews: number;
  analysisDate: string;
  analyzedMonths: number;
}

export interface ApplyPriceSuggestionRequest {
  foodId: string;
  newPrice: number;
}

// ── Service Insights types ──────────────────────────────────────────

export interface ServicePriceSuggestion {
  serviceId: string;
  serviceName: string;
  unit: string | null;
  imagePath: string | null;
  currentPrice: number;
  suggestedPrice: number;
  changePercent: number;
  direction: "UP" | "DOWN" | "STABLE";
  reason: string;
  avgRating: number;
  bookingCount: number;
  priceHistory: PriceHistoryPoint[];
}

export interface ServiceInsightsResponse {
  positiveCount: number;
  neutralCount: number;
  negativeCount: number;
  positivePercent: number;
  neutralPercent: number;
  negativePercent: number;
  positiveHighlights: ReviewHighlight[];
  negativeHighlights: ReviewHighlight[];
  priceSuggestions: ServicePriceSuggestion[];
  analyzedServices: number;
  analyzedReviews: number;
  analysisDate: string;
  analyzedMonths: number;
}

export interface ApplyServicePriceRequest {
  serviceId: string;
  newPrice: number;
}

// ── Invoice Anomaly types ───────────────────────────────────────────

export type InvoiceAnomalyType =
  | "TOTAL_SUM_MISMATCH"
  | "FOOD_AMOUNT_MISMATCH"
  | "SERVICE_AMOUNT_MISMATCH"
  | "DEPOSIT_MISMATCH"
  | "OVERPAYMENT"
  | "PENALTY_ERROR";

export interface InvoiceAnomalyField {
  fieldName: string;
  fieldLabel: string;
  anomalyType: InvoiceAnomalyType;
  storedValue: number;
  expectedValue: number;
  deviation: number;
  description: string;
}

export interface InvoiceAnomaly {
  invoiceId: string;
  invoiceCode: string;
  bookingId: string;
  groomName: string;
  brideName: string;
  weddingDate: string;
  hallName: string | null;
  status: string;
  statusDisplayName: string;
  fields: InvoiceAnomalyField[];
  totalDeviation: number;
  severity: "HIGH" | "MEDIUM";
  canAutoSync: boolean;
}

export interface InvoiceAnomalyReport {
  anomalies: InvoiceAnomaly[];
  totalScanned: number;
  anomalyCount: number;
  highCount: number;
  mediumCount: number;
  analysisDate: string;
}

export interface SyncInvoiceRequest {
  invoiceId: string;
}

// ── Report Insight types ────────────────────────────────────────────

export interface RevenueDataPoint {
  label: string;
  month: number;
  year: number;
  revenue: number;
  bookingCount: number;
  isForecast: boolean;
  growthRate: number | null;
}

export interface MarketingStrategy {
  targetMonth: number;
  monthName: string;
  campaignTitle: string;
  seasonType: "PEAK" | "OFF_PEAK" | "HOLIDAY";
  avgBookingCount: number;
  deviation: number;
  suggestion: string;
  badge: string;
  badgeColor: string;
}

export interface TopFood {
  foodName: string;
  category: string;
  totalQuantity: number;
  orderCount: number;
}

export interface ReportInsightResponse {
  reportMonth: number;
  reportYear: number;
  reportLabel: string;
  totalRevenue: number;
  previousMonthRevenue: number;
  revenueGrowthRate: number | null;
  totalBookings: number;
  confirmedBookings: number;
  hallOccupancyRate: number;
  totalHalls: number;
  topFoods: TopFood[];
  narrativeSummary: string;
  summaryBullets: string[];
  hasSignificantChange: boolean;
  revenueChart: RevenueDataPoint[];
  marketingStrategies: MarketingStrategy[];
}

// ── Staff Schedule Optimisation ────────────────────────────────────────────

export type SlotStatus = "UNDERSTAFFED" | "OPTIMAL" | "OVERSTAFFED";
export type ConfidenceLevel = "HIGH" | "MEDIUM" | "LOW";

export interface StaffAssignment {
  staffId: string;
  fullName: string;
  staffType: string | null;
  staffTypeDisplayName: string | null;
  rating: number;
  yearsOfExperience: number;
  assignmentCountInRange: number;
  aiSuggested: boolean;
  suggestionReason: string | null;
}

export interface ShiftSlot {
  date: string;           // ISO date "2026-04-15"
  shift: "MORNING" | "EVENING";
  shiftDisplayName: string;
  bookingId: string;
  bookingCode: string;
  coupleDisplayName: string;
  hallName: string;
  tableCount: number;
  reserveTables: number;
  contractValue: number;
  currentHallStaff: StaffAssignment[];
  aiSuggestedHallStaff: StaffAssignment[];
  requiredHallStaff: number;
  currentKitchenStaff: StaffAssignment[];
  aiSuggestedKitchenStaff: StaffAssignment[];
  requiredKitchenStaff: number;
  slotStatus: SlotStatus;
  availableHallStaffIds: string[];
  availableKitchenStaffIds: string[];
}

export interface StaffScheduleOptimization {
  startDate: string;
  endDate: string;
  slots: ShiftSlot[];
  totalBookings: number;
  understaffedSlots: number;
  optimalSlots: number;
  overstaffedSlots: number;
  warnings: string[];
}

export interface HistoricalAbsenteePoint {
  label: string;      // "T3/2025"
  usageRate: number;  // 0.0 – 1.0
  sampleSize: number;
}

export interface GuestPrediction {
  bookingId: string;
  bookingCode: string;
  coupleDisplayName: string;
  weddingDate: string;
  shift: "MORNING" | "EVENING";
  shiftDisplayName: string;
  hallName: string;
  registeredTables: number;
  reserveTables: number;
  predictedReserveUsageRate: number;
  predictedActualTables: number;
  predictedGuests: number;
  minGuests: number;
  maxGuests: number;
  recommendedFoodPortions: number;
  recommendedServingStaff: number;
  recommendedKitchenStaff: number;
  confidenceLevel: ConfidenceLevel;
  explanation: string;
  historicalData: HistoricalAbsenteePoint[];
}

export interface ApplyScheduleRequest {
  startDate: string;
  endDate: string;
  hallStaffAssignments: Record<string, string[]>;     // bookingId → staffIds
  kitchenStaffAssignments?: Record<string, string[]>; // bookingFoodId → staffIds
}
