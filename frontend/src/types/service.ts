// --- Wedding Service (QD2) ---

export interface WeddingServiceRequest {
  code: string;
  name: string;
  unitPrice: number;
  unit?: string;
  description?: string | null;
  imagePath?: string | null;
  borderColor?: string | null;
  isActive?: boolean;
  qualifiedStaffIds?: string[] | null;
}

export interface WeddingServiceResponse {
  id: string;
  tenantId: string;
  code: string;
  name: string;
  unitPrice: number;
  formattedPrice: string;
  unit: string | null;
  description: string | null;
  imagePath: string | null;
  borderColor: string | null;
  isActive: boolean;
  displayString: string;
  hasUnit: boolean;
  isAvailable: boolean;
  version: number;
  createdAt: string;
  updatedAt: string;
  qualifiedStaffIds: string[] | null;
  rating: number | null;
}

export interface ServiceReviewResponse {
  id: string;
  bookingId: string;
  serviceRating: number | null;
  serviceComment: string | null;
  bookingDate: string | null;
  customerName: string | null;
}
