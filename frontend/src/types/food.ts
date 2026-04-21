// --- Enums ---

export type FoodCategory = "APPETIZER" | "MAIN_COURSE" | "DESSERT" | "BEVERAGE";

// --- Food (QD2) ---

export interface FoodRequest {
  code: string;
  name: string;
  unitPrice: number;
  category: FoodCategory;
  imagePath?: string | null;
  borderColor?: string | null;
  qualifiedStaffIds?: string[] | null;
}

export interface FoodResponse {
  id: string;
  tenantId: string;
  code: string;
  name: string;
  unitPrice: number;
  formattedPrice: string;
  category: FoodCategory;
  categoryDisplayName: string;
  imagePath: string | null;
  borderColor: string | null;
  isActive: boolean;
  displayString: string;
  hasImage: boolean;
  qualifiedStaffIds: string[] | null;
  rating: number | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface FoodReviewResponse {
  id: string;
  bookingId: string;
  rating: number | null;
  comment: string | null;
  bookingDate: string | null;
  customerName: string | null;
}
