// --- Enums ---

export type Shift = "MORNING" | "EVENING";

export type BookingStatus = "PENDING" | "CONFIRMED" | "COMPLETED" | "CANCELLED";

// --- Requests ---

export interface BookingFoodItem {
  foodId: string;
  unitPrice: number;
  quantity: number;
  notes?: string;
  assignedStaffIds?: string[] | null;
}

export interface BookingServiceItem {
  serviceId: string;
  unitPrice: number;
  quantity: number;
  notes?: string;
  assignedStaffIds?: string[] | null;
}

export interface BookingRequest {
  groomName: string;
  brideName: string;
  phone: string;
  hallId: string;
  weddingDate: string;
  shift: Shift;
  tableCount: number;
  reserveTables: number;
  tablePrice: number;
  depositAmount: number;
  notes?: string;
  foods: BookingFoodItem[];
  services: BookingServiceItem[];
  hallAssignedStaffIds?: string[] | null;
}

export interface BookingSearchRequest {
  groomName?: string;
  brideName?: string;
  weddingDate?: string;
  hallId?: string;
  status?: BookingStatus;
}

// --- Responses ---

export interface BookingFoodResponse {
  id: string;
  foodId: string;
  foodName: string;
  foodCode: string;
  unitPrice: number;
  quantity: number;
  amount: number;
  notes: string | null;
  assignedStaffIds?: string[] | null;
}

export interface BookingServiceResponse {
  id: string;
  serviceId: string;
  serviceName: string;
  serviceCode: string;
  unitPrice: number;
  quantity: number;
  amount: number;
  notes: string | null;
  assignedStaffIds?: string[] | null;
}

export interface BookingResponse {
  id: string;
  tenantId: string;
  code: string;
  groomName: string;
  brideName: string;
  phone: string;
  coupleDisplayName: string;
  hallId: string;
  hallName: string;
  hallTypeId: string;
  hallTypeName: string;
  hallTypeCode: string;
  hallMaxTables: number;
  weddingDate: string;
  shift: Shift;
  shiftDisplayName: string;
  weddingDateTimeDisplay: string;
  tableCount: number;
  reserveTables: number;
  totalTables: number;
  tablePrice: number;
  depositAmount: number;
  status: BookingStatus;
  statusDisplayName: string;
  notes: string | null;
  hallAssignedStaffIds?: string[] | null;
  tableAmount: number;
  foodAmount: number;
  serviceAmount: number;
  totalAmount: number;
  remainingAmount: number;
  foods: BookingFoodResponse[];
  services: BookingServiceResponse[];
  createdAt: string;
  updatedAt: string;
}
