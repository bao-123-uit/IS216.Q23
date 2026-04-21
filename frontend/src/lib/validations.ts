import { z } from "zod";

// ── Auth ────────────────────────────────────────────────────────────

export const loginSchema = z.object({
  username: z
    .string()
    .min(1, "Tên đăng nhập không được để trống")
    .max(255, "Tên đăng nhập không được vượt quá 255 ký tự"),
  password: z
    .string()
    .min(6, "Mật khẩu phải từ 6-100 ký tự")
    .max(100, "Mật khẩu phải từ 6-100 ký tự"),
});

const passwordRegex =
  /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$/;
const passwordMessage =
  "Mật khẩu phải chứa ít nhất 1 chữ hoa, 1 chữ thường, 1 số và 1 ký tự đặc biệt (@$!%*?&)";

export const changePasswordSchema = z
  .object({
    oldPassword: z.string().min(1, "Mật khẩu hiện tại không được để trống"),
    newPassword: z
      .string()
      .min(8, "Mật khẩu mới phải từ 8-100 ký tự")
      .max(100, "Mật khẩu mới phải từ 8-100 ký tự")
      .regex(passwordRegex, passwordMessage),
    confirmPassword: z.string().min(1, "Xác nhận mật khẩu không được để trống"),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmPassword"],
  });

// ── User ────────────────────────────────────────────────────────────

export const userSchema = z.object({
  username: z
    .string()
    .min(3, "Tên đăng nhập phải từ 3-50 ký tự")
    .max(50, "Tên đăng nhập phải từ 3-50 ký tự")
    .regex(
      /^[a-zA-Z0-9_]{3,50}$/,
      "Tên đăng nhập chỉ chứa chữ cái, số và dấu gạch dưới"
    ),
  email: z
    .string()
    .min(1, "Email không được để trống")
    .email("Email không hợp lệ")
    .max(255, "Email không được vượt quá 255 ký tự"),
  fullName: z
    .string()
    .max(255, "Họ tên không được vượt quá 255 ký tự")
    .optional(),
  password: z
    .string()
    .min(8, "Mật khẩu phải từ 8-100 ký tự")
    .max(100, "Mật khẩu phải từ 8-100 ký tự")
    .regex(passwordRegex, passwordMessage)
    .optional(),
  role: z.enum(["ADMIN", "MANAGER", "STAFF"] as const, {
    error: "Vai trò không được để trống",
  }),
  isActive: z.boolean().optional(),
});

// ── Hall Type (QD1) ─────────────────────────────────────────────────

export const hallTypeSchema = z.object({
  code: z
    .string()
    .min(1, "Mã loại sảnh không được để trống")
    .max(10, "Mã loại sảnh không được vượt quá 10 ký tự")
    .regex(/^[A-Ea-e]$/, "Mã loại sảnh phải là A, B, C, D hoặc E"),
  name: z
    .string()
    .min(1, "Tên loại sảnh không được để trống")
    .max(100, "Tên loại sảnh không được vượt quá 100 ký tự"),
  minTablePrice: z
    .number({ error: "Đơn giá bàn tối thiểu không hợp lệ" })
    .positive("Đơn giá bàn tối thiểu phải lớn hơn 0"),
});

// ── Hall (BM1) ──────────────────────────────────────────────────────

export const hallSchema = z.object({
  name: z
    .string()
    .min(1, "Tên sảnh không được để trống")
    .max(100, "Tên sảnh không được vượt quá 100 ký tự"),
  hallTypeId: z.string().min(1, "Loại sảnh không được để trống"),
  maxTables: z
    .number({ error: "Số bàn tối đa không hợp lệ" })
    .int()
    .min(1, "Số bàn tối đa phải từ 1 trở lên")
    .max(500, "Số bàn tối đa không được vượt quá 500"),
  description: z
    .string()
    .max(2000, "Ghi chú không được vượt quá 2000 ký tự")
    .optional()
    .nullable(),
  imagePath: z
    .string()
    .max(500, "URL ảnh không được vượt quá 500 ký tự")
    .optional()
    .nullable(),
  borderColor: z
    .string()
    .max(50, "Màu viền không được vượt quá 50 ký tự")
    .optional()
    .nullable(),
  isActive: z.boolean().optional(),
  qualifiedStaffIds: z.array(z.string()).optional().nullable(),
});

// ── Food (QD2) ──────────────────────────────────────────────────────

export const foodSchema = z.object({
  code: z
    .string()
    .min(1, "Mã món ăn không được để trống")
    .max(50, "Mã món ăn không được vượt quá 50 ký tự"),
  name: z
    .string()
    .min(1, "Tên món ăn không được để trống")
    .max(255, "Tên món ăn không được vượt quá 255 ký tự"),
  unitPrice: z
    .number({ error: "Đơn giá không hợp lệ" })
    .positive("Đơn giá phải lớn hơn 0"),
  category: z.enum(["APPETIZER", "MAIN_COURSE", "DESSERT", "BEVERAGE"] as const, {
    error: "Danh mục không được để trống",
  }),
  imagePath: z
    .string()
    .max(500, "URL ảnh không được vượt quá 500 ký tự")
    .optional()
    .nullable(),
  borderColor: z
    .string()
    .max(50, "Màu viền không được vượt quá 50 ký tự")
    .optional()
    .nullable(),
  isActive: z.boolean().optional(),
  qualifiedStaffIds: z.array(z.string()).optional().nullable(),
});

// ── Wedding Service (QD2) ───────────────────────────────────────────

export const weddingServiceSchema = z.object({
  code: z
    .string()
    .min(1, "Mã dịch vụ không được để trống")
    .max(50, "Mã dịch vụ không được vượt quá 50 ký tự"),
  name: z
    .string()
    .min(1, "Tên dịch vụ không được để trống")
    .max(255, "Tên dịch vụ không được vượt quá 255 ký tự"),
  unitPrice: z
    .number({ error: "Đơn giá không hợp lệ" })
    .min(0, "Đơn giá phải lớn hơn hoặc bằng 0"),
  unit: z
    .string()
    .max(50, "Đơn vị tính không được vượt quá 50 ký tự")
    .optional(),
  description: z
    .string()
    .max(2000, "Mô tả không được vượt quá 2000 ký tự")
    .optional()
    .nullable(),
  imagePath: z
    .string()
    .max(500, "URL ảnh không được vượt quá 500 ký tự")
    .optional()
    .nullable(),
  borderColor: z
    .string()
    .max(50, "Màu viền không được vượt quá 50 ký tự")
    .optional()
    .nullable(),
  isActive: z.boolean().optional(),
  qualifiedStaffIds: z.array(z.string()).optional().nullable(),
});

// ── Booking (BM2) ───────────────────────────────────────────────────

const bookingFoodItemSchema = z.object({
  foodId: z.string().min(1, "ID món ăn không được để trống"),
  unitPrice: z.number().min(0, "Đơn giá phải >= 0"),
  quantity: z
    .number({ error: "Số lượng không hợp lệ" })
    .int()
    .min(1, "Số lượng phải ít nhất là 1"),
  notes: z.string().max(500, "Ghi chú không được vượt quá 500 ký tự").optional(),
});

const bookingServiceItemSchema = z.object({
  serviceId: z.string().min(1, "ID dịch vụ không được để trống"),
  unitPrice: z.number().min(0, "Đơn giá phải >= 0"),
  quantity: z
    .number({ error: "Số lượng không hợp lệ" })
    .int()
    .min(1, "Số lượng phải ít nhất là 1"),
  notes: z.string().max(500, "Ghi chú không được vượt quá 500 ký tự").optional(),
});

export const bookingSchema = z.object({
  groomName: z
    .string()
    .min(1, "Tên chú rể không được để trống")
    .max(255, "Tên chú rể không được vượt quá 255 ký tự"),
  brideName: z
    .string()
    .min(1, "Tên cô dâu không được để trống")
    .max(255, "Tên cô dâu không được vượt quá 255 ký tự"),
  phone: z
    .string()
    .min(1, "Số điện thoại không được để trống")
    .max(20, "Số điện thoại không được vượt quá 20 ký tự")
    .regex(/^[0-9+\-\s()]+$/, "Số điện thoại không hợp lệ"),
  hallId: z.string().min(1, "Sảnh tiệc không được để trống"),
  weddingDate: z.string().min(1, "Ngày đãi tiệc không được để trống"),
  shift: z.enum(["MORNING", "EVENING"] as const, {
    error: "Ca tiệc không được để trống",
  }),
  tableCount: z
    .number({ error: "Số lượng bàn không hợp lệ" })
    .int()
    .min(1, "Số lượng bàn phải ít nhất là 1")
    .max(500, "Số lượng bàn không được vượt quá 500"),
  reserveTables: z.number().int().min(0, "Số bàn dự trữ không được âm").default(0),
  tablePrice: z
    .number({ error: "Đơn giá bàn không hợp lệ" })
    .min(0, "Đơn giá bàn phải >= 0"),
  depositAmount: z.number().min(0, "Tiền đặt cọc phải >= 0").default(0),
  notes: z.string().max(2000, "Ghi chú không được vượt quá 2000 ký tự").optional(),
  foods: z.array(bookingFoodItemSchema).default([]),
  services: z.array(bookingServiceItemSchema).default([]),
});

// ── Invoice (BM4) ───────────────────────────────────────────────────

export const invoiceSchema = z.object({
  bookingId: z.string().min(1, "Booking ID không được để trống"),
  paymentDate: z.string().min(1, "Ngày thanh toán không được để trống"),
});

// ── Payment ─────────────────────────────────────────────────────────

export const paymentSchema = z.object({
  amount: z
    .number({ error: "Số tiền không hợp lệ" })
    .positive("Số tiền phải lớn hơn 0"),
  paymentMethod: z.enum(["CASH", "TRANSFER", "VNPAY"] as const, {
    error: "Phương thức thanh toán không được để trống",
  }),
  referenceCode: z
    .string()
    .max(100, "Mã tham chiếu không được vượt quá 100 ký tự")
    .optional(),
  notes: z
    .string()
    .max(500, "Ghi chú không được vượt quá 500 ký tự")
    .optional(),
});

// ── Inferred types ──────────────────────────────────────────────────

export type LoginFormData = z.infer<typeof loginSchema>;
export type ChangePasswordFormData = z.infer<typeof changePasswordSchema>;
export type UserFormData = z.infer<typeof userSchema>;
export type HallTypeFormData = z.infer<typeof hallTypeSchema>;
export type HallFormData = z.infer<typeof hallSchema>;
export type FoodFormData = z.infer<typeof foodSchema>;
export type WeddingServiceFormData = z.infer<typeof weddingServiceSchema>;
export type BookingFormData = z.input<typeof bookingSchema>;
export type InvoiceFormData = z.infer<typeof invoiceSchema>;
export type PaymentFormData = z.infer<typeof paymentSchema>;
