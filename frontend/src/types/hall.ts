// --- Hall Type (QD1) ---

export interface HallTypeRequest {
  code: string;
  name: string;
  minTablePrice: number;
}

export interface HallTypeResponse {
  id: string;
  tenantId: string;
  code: string;
  name: string;
  minTablePrice: number;
  formattedPrice: string;
  isActive: boolean;
  hallCount: number;
  displayString: string;
  version: number;
  createdAt: string;
  updatedAt: string;
}

// --- Hall (BM1) ---

export interface HallRequest {
  name: string;
  hallTypeId: string;
  maxTables: number;
  description?: string | null;
  imagePath?: string | null;
  borderColor?: string | null;
  isActive?: boolean;
  qualifiedStaffIds?: string[] | null;
  rating?: number | null;
}

export interface HallResponse {
  id: string;
  tenantId: string;
  hallTypeId: string;
  hallTypeName: string;
  hallTypeCode: string;
  name: string;
  maxTables: number;
  description: string | null;
  imagePath: string | null;
  borderColor: string | null;
  qualifiedStaffIds: string[] | null;
  rating: number | null;
  isActive: boolean;
  displayString: string;
  hasImage: boolean;
  version: number;
  createdById: string;
  createdAt: string;
  updatedAt: string;
}
