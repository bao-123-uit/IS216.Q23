"use client";

import { useState, useCallback } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  Plus,
  Search,
  MoreHorizontal,
  Eye,
  Pencil,
  Trash2,
  UtensilsCrossed,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Power,
  PowerOff,
  Star,
  Users,
  X,
  Download,
  Upload,
  FileSpreadsheet,
  ChevronDown,
  CheckCircle2,
  Sparkles,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import {
  getFoods,
  deleteFood,
  activateFood,
  deactivateFood,
  createFood,
  checkFoodDuplicates,
} from "@/lib/api/foods";
import { getActiveStaffUsers } from "@/lib/api/users";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent } from "@/components/ui/card";
import {
  Table,
  TableHeader,
  TableBody,
  TableRow,
  TableHead,
  TableCell,
} from "@/components/ui/table";
import {
  DropdownMenu,
  DropdownMenuTrigger,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
} from "@/components/ui/dropdown-menu";
import { useRef } from "react";

import type { FoodCategory, FoodResponse, UserResponse } from "@/types";
import GoatAIFoodInsightsDrawer from "@/components/bookings/GoatAIFoodInsightsDrawer";

// ── Constants ────────────────────────────────────────────────────────

const PAGE_SIZE = 10;

const CATEGORIES: { value: FoodCategory | ""; label: string }[] = [
  { value: "", label: "Tất cả danh mục" },
  { value: "APPETIZER", label: "Khai vị" },
  { value: "MAIN_COURSE", label: "Món chính" },
  { value: "DESSERT", label: "Tráng miệng" },
  { value: "BEVERAGE", label: "Đồ uống" },
];

const SORT_OPTIONS = [
  { value: "newest", label: "Mới nhất" },
  { value: "oldest", label: "Cũ nhất" },
  { value: "price_asc", label: "Giá tăng dần" },
  { value: "price_desc", label: "Giá giảm dần" },
];

const categoryStyles: Record<FoodCategory, string> = {
  APPETIZER: "bg-orange-100 text-orange-700",
  MAIN_COURSE: "bg-blue-100 text-blue-700",
  DESSERT: "bg-pink-100 text-pink-700",
  BEVERAGE: "bg-cyan-100 text-cyan-700",
};

const STAFF_TYPE_LABELS: Record<string, string> = {
  WAITSTAFF: "Phục vụ bàn",
  RUNNER: "Chạy bàn",
  RECEPTIONIST: "Lễ tân",
  PG_PB: "PG/PB",
  BARTENDER: "Pha chế",
  KITCHEN_STAFF: "Bếp",
  DECORATOR: "Trang trí",
  HOUSEKEEPING: "Dọn dẹp",
  SECURITY_VALET: "Bảo vệ/Giữ xe",
  SOUND_LIGHTING_TECHNICIAN: "Âm thanh/Ánh sáng",
  MC: "MC",
  MUSICIANS_BAND: "Ban nhạc",
  PHOTOGRAPHER: "Nhiếp ảnh",
  VIDEOGRAPHER: "Quay phim",
  MAKEUP_ARTIST: "Trang điểm",
  CHAUFFEUR_DRIVER: "Lái xe",
  BAKER_PASTRY_CHEF: "Bánh cưới",
};

const AVATAR_COLORS = [
  "bg-rose-400", "bg-blue-400", "bg-green-500", "bg-purple-400",
  "bg-amber-400", "bg-teal-400", "bg-pink-400", "bg-indigo-400",
];

function getAvatarColor(name: string) {
  const code = name.charCodeAt(0) + (name.charCodeAt(name.length - 1) || 0);
  return AVATAR_COLORS[code % AVATAR_COLORS.length];
}

function getInitials(fullName: string) {
  const parts = fullName.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[parts.length - 2][0] + parts[parts.length - 1][0]).toUpperCase();
}

// ── Sub-components ───────────────────────────────────────────────────

function StaffAvatarBubble({ user }: { user: UserResponse }) {
  return (
    <div
      title={user.fullName}
      className={cn(
        "h-7 w-7 rounded-full flex items-center justify-center text-white text-[10px] font-semibold ring-2 ring-white shrink-0",
        getAvatarColor(user.fullName)
      )}
    >
      {getInitials(user.fullName)}
    </div>
  );
}

function StarRating({ rating }: { rating: number | null }) {
  if (rating == null) return <span className="text-xs text-gray-400">—</span>;
  const full = Math.round(rating);
  return (
    <div className="flex items-center gap-1">
      <div className="flex">
        {Array.from({ length: 5 }).map((_, i) => (
          <Star
            key={i}
            className={cn(
              "h-3 w-3",
              i < full ? "fill-amber-400 text-amber-400" : "fill-gray-200 text-gray-200"
            )}
          />
        ))}
      </div>
      <span className="text-xs text-gray-500">{rating.toFixed(1)}</span>
    </div>
  );
}

// ── Excel helpers ─────────────────────────────────────────────────────

const FOOD_CATEGORY_VI_VALUES = ["Khai vị", "Món chính", "Tráng miệng", "Đồ uống"];

const CATEGORY_VI_TO_ENUM: Record<string, string> = {
  "Khai vị": "APPETIZER",
  "Món chính": "MAIN_COURSE",
  "Tráng miệng": "DESSERT",
  "Đồ uống": "BEVERAGE",
};

const CATEGORY_ENUM_TO_VI: Record<string, string> = {
  APPETIZER: "Khai vị",
  MAIN_COURSE: "Món chính",
  DESSERT: "Tráng miệng",
  BEVERAGE: "Đồ uống",
};

const FOOD_XLSX_HEADERS = [
  "STT", "Mã món ăn", "Tên món ăn", "Danh mục", "Đơn giá (VNĐ/bàn)", "Đường dẫn ảnh", "Đánh giá sao món ăn",
];

const FOOD_COL_WIDTHS = [
  { wch: 5 }, { wch: 12 }, { wch: 28 }, { wch: 14 }, { wch: 20 }, { wch: 50 }, { wch: 20 },
];

async function downloadFoodTemplate() {
  const ExcelJS = (await import("exceljs")).default;
  const wb = new ExcelJS.Workbook();

  const ws = wb.addWorksheet("Món ăn");
  ws.columns = [
    { header: "STT",                    key: "stt",       width: 6  },
    { header: "Mã món ăn",              key: "code",      width: 13 },
    { header: "Tên món ăn",             key: "name",      width: 30 },
    { header: "Danh mục",               key: "category",  width: 15 },
    { header: "Đơn giá (VNĐ/bàn)",     key: "price",     width: 22 },
    { header: "Đường dẫn ảnh",          key: "image",     width: 52 },
    { header: "Đánh giá sao món ăn",    key: "rating",    width: 22 },
  ];

  ws.addRow([
    1, "HD001", "Thịt dê nướng", "Món chính", 350000,
    "https://i.pinimg.com/736x/e0/56/8e/e0568e7b6508910ff040792f9e39b6b9.jpg",
    2.5,
  ]);

  // Dropdown for "Danh mục" (column D = 4th), rows 2–10000
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  (ws as any).dataValidations.add("D2:D10000", {
    type: "list",
    allowBlank: false,
    formulae: [`"${FOOD_CATEGORY_VI_VALUES.join(",")}"`],
    showErrorMessage: true,
    errorStyle: "error",
    errorTitle: "Danh muc khong hop le",
    error: "Vui long chon gia tri tu danh sach",
  });

  const wsRef = wb.addWorksheet("Tham khảo");
  wsRef.columns = [{ header: "Giá trị hợp lệ cho cột \"Danh mục\"", key: "v", width: 20 }];
  FOOD_CATEGORY_VI_VALUES.forEach((v) => wsRef.addRow([v]));

  const buffer = await wb.xlsx.writeBuffer();
  const blob = new Blob([buffer], {
    type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
  });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "Mau_Them_Mon_An_GoatWeddings.xlsx";
  a.click();
  URL.revokeObjectURL(url);
}

async function exportFoodList(foods: import("@/types").FoodResponse[]) {
  const XLSX = await import("xlsx");
  const wb = XLSX.utils.book_new();

  const rows = foods.map((f, i) => [
    i + 1,
    f.code,
    f.name,
    CATEGORY_ENUM_TO_VI[f.category] ?? f.category,
    f.unitPrice,
    f.imagePath ?? "",
    f.rating ?? "",
  ]);

  const ws = XLSX.utils.aoa_to_sheet([FOOD_XLSX_HEADERS, ...rows]);
  ws["!cols"] = FOOD_COL_WIDTHS;
  XLSX.utils.book_append_sheet(wb, ws, "Món ăn");

  const today = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  XLSX.writeFile(wb, `Danh_Sach_Mon_An_GoatWeddings_${today}.xlsx`);
}

interface FoodImportRow {
  rowNum: number;
  code: string;
  name: string;
  categoryRaw: string;
  categoryEnum: string | null;
  unitPrice: number | null;
  imagePath: string;
  rating: number | null;
}

async function parseFoodXlsxFile(file: File): Promise<FoodImportRow[]> {
  const XLSX = await import("xlsx");
  const buffer = await file.arrayBuffer();
  const wb = XLSX.read(buffer, { type: "array" });
  const ws = wb.Sheets[wb.SheetNames[0]];
  const allRows = XLSX.utils.sheet_to_json<unknown[]>(ws, { header: 1 }) as unknown[][];

  return allRows
    .slice(1)
    .map((row, i) => {
      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      const r = row as any;
      const categoryRaw = r[3] ? String(r[3]).trim() : "";
      const rawPrice = r[4];
      const rawRating = r[6];
      return {
        rowNum: i + 2,
        code:         String(r[1] ?? "").trim(),
        name:         String(r[2] ?? "").trim(),
        categoryRaw,
        categoryEnum: CATEGORY_VI_TO_ENUM[categoryRaw] ?? null,
        unitPrice:    rawPrice != null && rawPrice !== "" ? Number(rawPrice) : null,
        imagePath:    String(r[5] ?? "").trim(),
        rating:       rawRating != null && rawRating !== "" ? Number(rawRating) : null,
      };
    })
    .filter((r) => r.code || r.name || r.categoryRaw || r.imagePath);
}

function validateFoodRows(rows: FoodImportRow[]): { errors: string[]; invalidRowNums: Set<number> } {
  const errors: string[] = [];
  const invalidRowNums = new Set<number>();
  const namesSeen = new Map<string, number>();
  const pathsSeen = new Map<string, number>();

  for (const row of rows) {
    const rowErrs: string[] = [];

    if (!row.code) rowErrs.push("Mã món ăn để trống");
    if (!row.name) {
      rowErrs.push("Tên món ăn để trống");
    } else {
      const key = row.name.toLowerCase();
      if (namesSeen.has(key)) rowErrs.push(`Tên món ăn trùng với dòng ${namesSeen.get(key)} trong file`);
      else namesSeen.set(key, row.rowNum);
    }
    if (!row.categoryRaw) {
      rowErrs.push("Danh mục để trống");
    } else if (!row.categoryEnum) {
      rowErrs.push(`Danh mục "${row.categoryRaw}" không hợp lệ`);
    }
    if (row.unitPrice === null) {
      rowErrs.push("Đơn giá để trống");
    } else if (isNaN(row.unitPrice) || row.unitPrice <= 0) {
      rowErrs.push("Đơn giá phải là số dương");
    }
    if (!row.imagePath) {
      rowErrs.push("Đường dẫn ảnh để trống");
    } else {
      const key = row.imagePath.toLowerCase();
      if (pathsSeen.has(key)) rowErrs.push(`Đường dẫn ảnh trùng với dòng ${pathsSeen.get(key)} trong file`);
      else pathsSeen.set(key, row.rowNum);
    }
    if (row.rating !== null) {
      if (isNaN(row.rating)) rowErrs.push("Đánh giá không phải số");
      else if (row.rating < 0 || row.rating > 5) rowErrs.push("Đánh giá phải từ 0 đến 5");
    }

    if (rowErrs.length > 0) {
      errors.push(`Dòng ${row.rowNum} (${row.name || row.code || "—"}): ${rowErrs.join("; ")}`);
      invalidRowNums.add(row.rowNum);
    }
  }

  return { errors, invalidRowNums };
}

// ── Import xlsx modal ──────────────────────────────────────────────────

function ImportFoodXlsxModal({
  onClose,
  onImported,
}: {
  onClose: () => void;
  onImported: () => void;
}) {
  const [rows, setRows] = useState<FoodImportRow[]>([]);
  const [file, setFile] = useState<File | null>(null);
  const [parseError, setParseError] = useState("");
  const [validationErrors, setValidationErrors] = useState<string[]>([]);
  const [dbCheckFailed, setDbCheckFailed] = useState(false);
  const [isDragging, setIsDragging] = useState(false);
  const [status, setStatus] = useState<"idle" | "parsing" | "checking" | "creating" | "done">("idle");
  const [progress, setProgress] = useState({ current: 0, total: 0 });
  const [results, setResults] = useState<{ success: number; errors: string[] }>({ success: 0, errors: [] });
  const fileInputRef = useRef<HTMLInputElement>(null);

  async function handleFile(f: File) {
    if (!f.name.toLowerCase().endsWith(".xlsx")) {
      setParseError("Chỉ hỗ trợ file .xlsx");
      return;
    }
    if (f.size === 0) {
      setParseError("File rỗng (0 byte)");
      return;
    }
    setFile(f);
    setParseError("");
    setValidationErrors([]);
    setDbCheckFailed(false);
    setRows([]);
    setStatus("parsing");

    let parsed: FoodImportRow[];
    try {
      parsed = await parseFoodXlsxFile(f);
    } catch {
      setParseError("Không thể đọc file. Vui lòng kiểm tra đúng định dạng mẫu.");
      setStatus("idle");
      return;
    }

    if (parsed.length === 0) {
      setParseError("File không có dòng dữ liệu nào ngoài header.");
      setStatus("idle");
      return;
    }

    // Local validation
    const { errors: localErrors, invalidRowNums } = validateFoodRows(parsed);
    const validRows = parsed.filter((r) => !invalidRowNums.has(r.rowNum));

    // DB duplicate pre-check
    setStatus("checking");
    let dbCheckFailed = false;
    try {
      const codes = validRows.map((r) => r.code);
      const names = validRows.map((r) => r.name);
      const imagePaths = validRows.map((r) => r.imagePath).filter(Boolean);
      const dupes = await checkFoodDuplicates(codes, names, imagePaths);

      const dupCodeSet = new Set(dupes.duplicateCodes);
      const dupNameSet = new Set(dupes.duplicateNames);
      const dupPathSet = new Set(dupes.duplicateImagePaths);

      for (const row of validRows) {
        const errs: string[] = [];
        if (dupCodeSet.has(row.code.toLowerCase())) errs.push("Mã món ăn đã tồn tại trong hệ thống");
        if (dupNameSet.has(row.name.toLowerCase())) errs.push("Tên món ăn đã tồn tại trong hệ thống");
        if (row.imagePath && dupPathSet.has(row.imagePath.toLowerCase())) errs.push("Đường dẫn ảnh đã tồn tại trong hệ thống");
        if (errs.length > 0) {
          localErrors.push(`Dòng ${row.rowNum} (${row.name || row.code}): ${errs.join("; ")}`);
          invalidRowNums.add(row.rowNum);
        }
      }
    } catch {
      dbCheckFailed = true;
    }

    const finalValid = parsed.filter((r) => !invalidRowNums.has(r.rowNum));
    setRows(finalValid);
    setValidationErrors(localErrors);
    setDbCheckFailed(dbCheckFailed);
    setStatus("idle");
  }

  async function handleImport() {
    if (!rows.length) return;
    setStatus("creating");
    setProgress({ current: 0, total: rows.length });
    const errors: string[] = [];
    let success = 0;

    for (let i = 0; i < rows.length; i++) {
      const row = rows[i];
      try {
        await createFood({
          code: row.code,
          name: row.name,
          category: row.categoryEnum as import("@/types").FoodCategory,
          unitPrice: row.unitPrice!,
          imagePath: row.imagePath || null,
        });
        success++;
      } catch (e: unknown) {
        const msg = (e as { response?: { data?: { message?: string } }; message?: string })
          ?.response?.data?.message ?? (e as Error)?.message ?? "Lỗi không xác định";
        errors.push(`Dòng ${row.rowNum} (${row.name}): ${msg}`);
      }
      setProgress({ current: i + 1, total: rows.length });
    }

    setResults({ success, errors });
    setStatus("done");
    if (success > 0) onImported();
  }

  const allErrors = [...validationErrors];


  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      <div className="absolute inset-0 bg-black/50" onClick={status === "idle" ? onClose : undefined} />
      <div className="relative z-10 w-full max-w-lg rounded-lg bg-white shadow-xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b px-5 py-4">
          <div className="flex items-center gap-2">
            <FileSpreadsheet className="h-5 w-5 text-rose-500" />
            <h2 className="font-semibold text-gray-900">Thêm món ăn bằng .xlsx</h2>
          </div>
          <button onClick={onClose} className="rounded p-1 hover:bg-gray-100">
            <X className="h-4 w-4 text-gray-500" />
          </button>
        </div>

        <div className="p-5 space-y-4">
          {status === "done" ? (
            <div className="space-y-3">
              <div className="flex items-center gap-2 rounded-lg bg-green-50 border border-green-200 px-4 py-3">
                <CheckCircle2 className="h-5 w-5 text-green-600 shrink-0" />
                <span className="text-sm font-medium text-green-800">
                  {results.success} món ăn đã được tạo thành công
                </span>
              </div>
              {results.errors.length > 0 && (
                <div className="rounded-lg border border-red-200 bg-red-50 p-3">
                  <p className="text-xs font-semibold text-red-700 mb-2">{results.errors.length} dòng thất bại:</p>
                  <ul className="space-y-1 max-h-40 overflow-y-auto">
                    {results.errors.map((e, i) => (
                      <li key={i} className="text-xs text-red-600">• {e}</li>
                    ))}
                  </ul>
                </div>
              )}
              <button onClick={onClose} className="w-full rounded-md bg-rose-600 px-4 py-2 text-sm font-medium text-white hover:bg-rose-700">
                Đóng
              </button>
            </div>
          ) : (
            <>
              {/* Drop zone */}
              <div
                className={`relative flex flex-col items-center justify-center rounded-lg border-2 border-dashed px-6 py-8 cursor-pointer transition-colors ${
                  isDragging ? "border-rose-400 bg-rose-50" : file ? "border-green-400 bg-green-50" : "border-gray-300 hover:border-gray-400"
                }`}
                onClick={() => fileInputRef.current?.click()}
                onDragOver={(e) => { e.preventDefault(); setIsDragging(true); }}
                onDragLeave={() => setIsDragging(false)}
                onDrop={(e) => { e.preventDefault(); setIsDragging(false); const f = e.dataTransfer.files[0]; if (f) handleFile(f); }}
              >
                <Upload className={`h-8 w-8 mb-2 ${file ? "text-green-500" : "text-gray-400"}`} />
                {file ? (
                  <p className="text-sm font-medium text-green-700">{file.name}</p>
                ) : (
                  <>
                    <p className="text-sm text-gray-600">Kéo thả hoặc <span className="text-rose-600 font-medium">chọn file .xlsx</span></p>
                    <p className="text-xs text-gray-400 mt-1">Chỉ hỗ trợ định dạng .xlsx</p>
                  </>
                )}
                <input ref={fileInputRef} type="file" accept=".xlsx" className="hidden"
                  onChange={(e) => { const f = e.target.files?.[0]; if (f) handleFile(f); e.target.value = ""; }} />
              </div>

              {/* DB check failed warning */}
              {dbCheckFailed && (
                <div className="flex items-start gap-2 rounded-lg border border-yellow-300 bg-yellow-50 px-3 py-2 text-sm text-yellow-800">
                  <AlertCircle className="h-4 w-4 shrink-0 mt-0.5 text-yellow-500" />
                  <span>
                    <span className="font-semibold">Không thể kiểm tra trùng lặp với hệ thống</span> — backend chưa phản hồi.
                    Dữ liệu trùng (mã, tên, ảnh) sẽ bị từ chối khi nhập thực tế.
                  </span>
                </div>
              )}

              {/* Parse error */}
              {parseError && (
                <div className="flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                  <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
                  {parseError}
                </div>
              )}

              {/* Validation errors */}
              {allErrors.length > 0 && (
                <div className="rounded-lg border border-red-200 bg-red-50 p-3">
                  <p className="text-xs font-semibold text-red-700 mb-2">{allErrors.length} dòng có lỗi (sẽ bị bỏ qua):</p>
                  <ul className="space-y-1 max-h-36 overflow-y-auto">
                    {allErrors.map((e, i) => (
                      <li key={i} className="text-xs text-red-600">• {e}</li>
                    ))}
                  </ul>
                </div>
              )}

              {/* Valid row summary */}
              {file && !parseError && status === "idle" && rows.length > 0 && (
                <div className="rounded-lg border border-green-200 bg-green-50 px-4 py-3">
                  <p className="text-sm font-semibold text-green-800">{rows.length} dòng hợp lệ</p>
                  <p className="text-xs text-green-600">Sẽ được nhập vào hệ thống</p>
                </div>
              )}
              {file && !parseError && status === "idle" && rows.length === 0 && allErrors.length === 0 && (
                <div className="rounded-lg border border-yellow-200 bg-yellow-50 px-4 py-3 text-sm text-yellow-700">
                  Không có dòng hợp lệ để nhập.
                </div>
              )}

              {/* Progress */}
              {(status === "parsing" || status === "checking" || status === "creating") && (
                <div className="space-y-2">
                  <div className="h-2 w-full rounded-full bg-gray-200 overflow-hidden">
                    <div
                      className="h-full rounded-full bg-rose-500 transition-all"
                      style={{ width: status === "creating" ? `${(progress.current / progress.total) * 100}%` : "100%" }}
                    />
                  </div>
                  <p className="text-center text-xs text-gray-500">
                    {status === "parsing" && "Đang đọc file..."}
                    {status === "checking" && "Đang kiểm tra trùng lặp với hệ thống..."}
                    {status === "creating" && `Đang tạo... ${progress.current}/${progress.total}`}
                  </p>
                </div>
              )}

              {/* Buttons */}
              <div className="flex justify-end gap-3 pt-1">
                <button onClick={onClose} className="rounded-md border border-gray-300 px-4 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50">
                  Hủy
                </button>
                <button
                  onClick={handleImport}
                  disabled={!rows.length || status !== "idle"}
                  className="rounded-md bg-rose-600 px-4 py-2 text-sm font-medium text-white hover:bg-rose-700 disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  Nhập {rows.length > 0 ? `${rows.length} dòng hợp lệ` : "dữ liệu"}
                </button>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}

// ── Main page ────────────────────────────────────────────────────────

export default function FoodsPage() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const canManage = hasRole(["ADMIN", "MANAGER"]);
  const canDelete = hasRole("ADMIN");

  // ── Filters ────────────────────────────────────────────────────────

  const [page, setPage] = useState(0);
  const [borderColors] = useState<Record<string, string>>(() => {
    if (typeof window === "undefined") return {};
    try {
      const stored = localStorage.getItem("food-border-colors");
      return stored ? JSON.parse(stored) : {};
    } catch {
      return {};
    }
  });
  const [search, setSearch] = useState("");
  const [categoryFilter, setCategoryFilter] = useState<FoodCategory | "">("");
  const [sortBy, setSortBy] = useState("newest");
  const [minPrice, setMinPrice] = useState("");
  const [maxPrice, setMaxPrice] = useState("");
  const [aiOpen, setAiOpen] = useState(false);

  // ── Import modal ───────────────────────────────────────────────────

  const [showImportModal, setShowImportModal] = useState(false);

  // ── Delete confirm ─────────────────────────────────────────────────

  const [deleteTarget, setDeleteTarget] = useState<FoodResponse | null>(null);

  // ── Staff popup ────────────────────────────────────────────────────

  const [staffPopupFood, setStaffPopupFood] = useState<FoodResponse | null>(null);

  // ── Queries ────────────────────────────────────────────────────────

  const foodsQuery = useQuery({
    queryKey: ["foods", page, PAGE_SIZE],
    queryFn: () => getFoods({ page, size: PAGE_SIZE }),
  });

  const usersQuery = useQuery({
    queryKey: ["users", "active-staff"],
    queryFn: getActiveStaffUsers,
  });

  // ── Derived data ───────────────────────────────────────────────────

  const allUsers = usersQuery.data ?? [];
  const userMap = new Map<string, UserResponse>(allUsers.map((u) => [u.id, u]));

  function getStaffForFood(food: FoodResponse): UserResponse[] {
    if (!food.qualifiedStaffIds?.length) return [];
    return food.qualifiedStaffIds
      .map((id) => userMap.get(id))
      .filter((u): u is UserResponse => u !== undefined);
  }

  const foods = foodsQuery.data;

  const min = minPrice !== "" ? Number(minPrice) : null;
  const max = maxPrice !== "" ? Number(maxPrice) : null;

  const filtered = (foods?.content ?? [])
    .filter((f) => {
      const matchSearch =
        !search ||
        f.name.toLowerCase().includes(search.toLowerCase()) ||
        f.code.toLowerCase().includes(search.toLowerCase());
      const matchCategory = !categoryFilter || f.category === categoryFilter;
      const matchMin = min === null || f.unitPrice >= min;
      const matchMax = max === null || f.unitPrice <= max;
      return matchSearch && matchCategory && matchMin && matchMax;
    })
    .sort((a, b) => {
      if (sortBy === "oldest") return new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime();
      if (sortBy === "price_asc") return a.unitPrice - b.unitPrice;
      if (sortBy === "price_desc") return b.unitPrice - a.unitPrice;
      return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
    });

  // ── Mutations ──────────────────────────────────────────────────────

  const deleteMutation = useMutation({
    mutationFn: deleteFood,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["foods"] });
      setDeleteTarget(null);
    },
  });

  const toggleActiveMutation = useMutation({
    mutationFn: ({ id, isActive }: { id: string; isActive: boolean }) =>
      isActive ? deactivateFood(id) : activateFood(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["foods"] });
    },
  });

  // ── Handlers ───────────────────────────────────────────────────────

  const handleDelete = useCallback(() => {
    if (deleteTarget) deleteMutation.mutate(deleteTarget.id);
  }, [deleteTarget, deleteMutation]);

  // ── Staff popup staff list ─────────────────────────────────────────

  const popupStaff = staffPopupFood ? getStaffForFood(staffPopupFood) : [];

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Danh sách món ăn
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Quản lý thực đơn tiệc cưới trong hệ thống.
          </p>
        </div>
        {canManage && (
          <div className="flex items-center gap-2">
            <Button variant="outline" className="gap-2" onClick={() => exportFoodList(filtered)}>
              <Download className="h-4 w-4" />
              Xuất danh sách
            </Button>
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                  <Plus className="h-4 w-4" />
                  Thêm món ăn
                  <ChevronDown className="h-3.5 w-3.5" />
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end" className="w-56">
                <DropdownMenuItem asChild>
                  <Link href="/foods/new">
                    <Pencil className="mr-2 h-4 w-4" />
                    Thêm món ăn thủ công
                  </Link>
                </DropdownMenuItem>
                <DropdownMenuItem onClick={() => setShowImportModal(true)}>
                  <Upload className="mr-2 h-4 w-4" />
                  Thêm món ăn bằng .xlsx
                </DropdownMenuItem>
                <DropdownMenuItem onClick={downloadFoodTemplate}>
                  <FileSpreadsheet className="mr-2 h-4 w-4" />
                  Mẫu file .xlsx thêm món ăn
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        )}
      </div>

      {/* Filters */}
      <Card>
        <CardContent className="p-4">
          <div className="flex flex-col gap-3">
            {/* Row 1: search + category + sort */}
            <div className="flex flex-col gap-3 sm:flex-row">
              <div className="relative flex-1">
                <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
                <Input
                  placeholder="Tìm kiếm theo tên hoặc mã món ăn..."
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                  className="pl-9"
                />
              </div>
              <select
                value={categoryFilter}
                onChange={(e) => {
                  setCategoryFilter(e.target.value as FoodCategory | "");
                  setPage(0);
                }}
                className="h-10 rounded-md border border-gray-300 bg-white px-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
              >
                {CATEGORIES.map((c) => (
                  <option key={c.value} value={c.value}>
                    {c.label}
                  </option>
                ))}
              </select>
              <select
                value={sortBy}
                onChange={(e) => {
                  setSortBy(e.target.value);
                  setPage(0);
                }}
                className="h-10 rounded-md border border-gray-300 bg-white px-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
              >
                {SORT_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
              <Button
                variant="outline"
                onClick={() => setAiOpen(true)}
                className="h-10 gap-2 border-violet-200 text-violet-700 hover:bg-violet-50 hover:border-violet-300 shrink-0"
              >
                <Sparkles className="h-4 w-4" />
                AI Insights
              </Button>
            </div>
            {/* Row 2: price range */}
            <div className="flex items-center gap-2">
              <span className="shrink-0 text-sm text-gray-500">Khoảng giá:</span>
              <Input
                type="number"
                min={0}
                placeholder="Từ (VND)"
                value={minPrice}
                onChange={(e) => {
                  setMinPrice(e.target.value);
                  setPage(0);
                }}
                className="w-36"
              />
              <span className="text-gray-400">—</span>
              <Input
                type="number"
                min={0}
                placeholder="Đến (VND)"
                value={maxPrice}
                onChange={(e) => {
                  setMaxPrice(e.target.value);
                  setPage(0);
                }}
                className="w-36"
              />
              {(minPrice || maxPrice) && (
                <button
                  type="button"
                  onClick={() => {
                    setMinPrice("");
                    setMaxPrice("");
                    setPage(0);
                  }}
                  className="text-xs text-gray-400 hover:text-gray-600 underline"
                >
                  Xóa
                </button>
              )}
            </div>
          </div>
        </CardContent>
      </Card>

      {/* Error */}
      {foodsQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải danh sách món ăn. Vui lòng thử lại sau.
        </div>
      )}

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {foodsQuery.isLoading ? (
            <TableSkeleton />
          ) : filtered.length > 0 ? (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-12">#</TableHead>
                    <TableHead className="w-16">Ảnh</TableHead>
                    <TableHead>Mã</TableHead>
                    <TableHead>Tên món ăn</TableHead>
                    <TableHead>Danh mục</TableHead>
                    <TableHead className="text-right">Đơn giá</TableHead>
                    <TableHead className="text-center">Trạng thái</TableHead>
                    <TableHead className="w-32">Đội ngũ chuyên môn</TableHead>
                    <TableHead className="w-32">Đánh giá</TableHead>
                    {canManage && (
                      <TableHead className="w-16 text-center">
                        Thao tác
                      </TableHead>
                    )}
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {filtered.map((food, idx) => {
                    const staffList = getStaffForFood(food);
                    const visibleStaff = staffList.slice(0, 3);
                    const extraCount = staffList.length - visibleStaff.length;

                    return (
                      <TableRow key={food.id}>
                        <TableCell className="text-gray-500">
                          {page * PAGE_SIZE + idx + 1}
                        </TableCell>
                        <TableCell>
                          <div
                            className="h-10 w-10 overflow-hidden rounded-md border-2"
                            style={{
                              borderColor: borderColors[food.id] ?? "#9ca3af",
                            }}
                          >
                            {food.imagePath ? (
                              <img
                                src={food.imagePath}
                                alt={food.name}
                                className="h-full w-full object-cover"
                                onError={(e) => {
                                  (e.target as HTMLImageElement).style.display =
                                    "none";
                                }}
                              />
                            ) : (
                              <div className="flex h-full w-full items-center justify-center bg-gray-50">
                                <UtensilsCrossed className="h-4 w-4 text-gray-300" />
                              </div>
                            )}
                          </div>
                        </TableCell>
                        <TableCell>
                          <span className="font-mono text-xs text-gray-500">
                            {food.code}
                          </span>
                        </TableCell>
                        <TableCell>
                          <Link
                            href={`/foods/${food.id}`}
                            className="font-medium text-gray-900 hover:text-rose-600 hover:underline"
                          >
                            {food.name}
                          </Link>
                        </TableCell>
                        <TableCell>
                          <Badge className={categoryStyles[food.category]}>
                            {food.categoryDisplayName}
                          </Badge>
                        </TableCell>
                        <TableCell className="text-right font-medium">
                          {food.formattedPrice}
                        </TableCell>

                        <TableCell className="text-center">
                          <Badge
                            variant={food.isActive ? "success" : "secondary"}
                          >
                            {food.isActive ? "Hoạt động" : "Ngừng"}
                          </Badge>
                        </TableCell>

                        {/* Đội ngũ chuyên môn */}
                        <TableCell>
                          {staffList.length === 0 ? (
                            <span className="text-xs text-gray-400">—</span>
                          ) : (
                            <button
                              type="button"
                              onClick={() => setStaffPopupFood(food)}
                              className="flex items-center gap-1 hover:opacity-80 transition-opacity"
                              title="Xem danh sách nhân viên"
                            >
                              <div className="flex -space-x-1.5">
                                {visibleStaff.map((u) => (
                                  <StaffAvatarBubble key={u.id} user={u} />
                                ))}
                              </div>
                              {extraCount > 0 && (
                                <span className="ml-1 flex h-7 w-7 items-center justify-center rounded-full bg-gray-200 text-[10px] font-semibold text-gray-600 ring-2 ring-white">
                                  +{extraCount}
                                </span>
                              )}
                            </button>
                          )}
                        </TableCell>

                        {/* Đánh giá */}
                        <TableCell>
                          <StarRating rating={food.rating} />
                        </TableCell>
                        {canManage && (
                          <TableCell className="text-center">
                            <DropdownMenu>
                              <DropdownMenuTrigger asChild>
                                <Button variant="ghost" size="icon">
                                  <MoreHorizontal className="h-4 w-4" />
                                </Button>
                              </DropdownMenuTrigger>
                              <DropdownMenuContent align="end">
                                <DropdownMenuItem
                                  onClick={() =>
                                    router.push(`/foods/${food.id}`)
                                  }
                                >
                                  <Eye className="mr-2 h-4 w-4" />
                                  Xem chi tiết
                                </DropdownMenuItem>
                                <DropdownMenuItem
                                  onClick={() =>
                                    router.push(
                                      `/foods/${food.id}?edit=true`
                                    )
                                  }
                                >
                                  <Pencil className="mr-2 h-4 w-4" />
                                  Chỉnh sửa
                                </DropdownMenuItem>
                                <DropdownMenuItem
                                  onClick={() =>
                                    toggleActiveMutation.mutate({
                                      id: food.id,
                                      isActive: food.isActive,
                                    })
                                  }
                                >
                                  {food.isActive ? (
                                    <>
                                      <PowerOff className="mr-2 h-4 w-4" />
                                      Ngừng hoạt động
                                    </>
                                  ) : (
                                    <>
                                      <Power className="mr-2 h-4 w-4" />
                                      Kích hoạt
                                    </>
                                  )}
                                </DropdownMenuItem>
                                {canDelete && (
                                  <>
                                    <DropdownMenuSeparator />
                                    <DropdownMenuItem
                                      className="text-red-600 focus:bg-red-50 focus:text-red-600"
                                      onClick={() => setDeleteTarget(food)}
                                    >
                                      <Trash2 className="mr-2 h-4 w-4" />
                                      Xóa
                                    </DropdownMenuItem>
                                  </>
                                )}
                              </DropdownMenuContent>
                            </DropdownMenu>
                          </TableCell>
                        )}
                      </TableRow>
                    );
                  })}
                </TableBody>
              </Table>

              {/* Pagination */}
              {foods && foods.totalPages > 1 && (
                <div className="flex items-center justify-between border-t border-gray-200 px-4 py-3">
                  <p className="text-sm text-gray-500">
                    Hiển thị{" "}
                    <span className="font-medium">
                      {page * PAGE_SIZE + 1}
                    </span>{" "}
                    -{" "}
                    <span className="font-medium">
                      {Math.min(
                        (page + 1) * PAGE_SIZE,
                        foods.totalElements
                      )}
                    </span>{" "}
                    trên{" "}
                    <span className="font-medium">
                      {foods.totalElements}
                    </span>{" "}
                    món ăn
                  </p>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={foods.first}
                      onClick={() => setPage((p) => p - 1)}
                    >
                      <ChevronLeft className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={foods.last}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      <ChevronRight className="h-4 w-4" />
                    </Button>
                  </div>
                </div>
              )}
            </>
          ) : (
            /* Empty state */
            <div className="flex flex-col items-center justify-center py-16">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-gray-100">
                <UtensilsCrossed className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {search || categoryFilter
                  ? "Không tìm thấy món ăn nào"
                  : "Chưa có món ăn nào"}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {search || categoryFilter
                  ? "Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm."
                  : "Bắt đầu bằng cách thêm món ăn mới vào thực đơn."}
              </p>
              {canManage && !search && !categoryFilter && (
                <Link href="/foods/new" className="mt-4">
                  <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                    <Plus className="h-4 w-4" />
                    Thêm món ăn
                  </Button>
                </Link>
              )}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Staff popup modal */}
      {staffPopupFood && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setStaffPopupFood(null)}
          />
          <div className="relative z-10 w-full max-w-sm rounded-lg bg-white p-5 shadow-xl">
            <div className="mb-4 flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Users className="h-4 w-4 text-rose-500" />
                <h3 className="font-semibold text-gray-900">Nhân viên đề cử</h3>
              </div>
              <button
                onClick={() => setStaffPopupFood(null)}
                className="rounded p-1 hover:bg-gray-100"
              >
                <X className="h-4 w-4 text-gray-500" />
              </button>
            </div>
            <p className="mb-3 text-xs text-gray-500">
              Món: <span className="font-medium text-gray-700">{staffPopupFood.name}</span>
            </p>
            {popupStaff.length === 0 ? (
              <p className="py-4 text-center text-sm text-gray-400">
                Chưa có nhân viên nào được đề cử.
              </p>
            ) : (
              <ul className="space-y-2 max-h-72 overflow-y-auto">
                {popupStaff.map((u) => (
                  <li key={u.id} className="flex items-center gap-3 rounded-lg border border-gray-100 p-2">
                    <div
                      className={cn(
                        "h-8 w-8 rounded-full flex items-center justify-center text-white text-xs font-semibold shrink-0",
                        getAvatarColor(u.fullName)
                      )}
                    >
                      {getInitials(u.fullName)}
                    </div>
                    <div className="flex-1 min-w-0">
                      <p className="text-sm font-medium text-gray-900 truncate">{u.fullName}</p>
                      {u.staffType && (
                        <p className="text-xs text-gray-500">
                          {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                        </p>
                      )}
                    </div>
                    {u.rating != null && (
                      <span className="flex items-center gap-0.5 text-xs text-gray-500 shrink-0">
                        <Star className="h-3 w-3 fill-amber-400 text-amber-400" />
                        {u.rating.toFixed(1)}
                      </span>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      )}

      {/* Import modal */}
      {showImportModal && (
        <ImportFoodXlsxModal
          onClose={() => setShowImportModal(false)}
          onImported={() => {
            queryClient.invalidateQueries({ queryKey: ["foods"] });
            setShowImportModal(false);
          }}
        />
      )}

      {/* GoatAI Food Insights */}
      <GoatAIFoodInsightsDrawer isOpen={aiOpen} onClose={() => setAiOpen(false)} />

      {/* Delete confirmation dialog */}
      {deleteTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setDeleteTarget(null)}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">
              Xác nhận xóa món ăn
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xóa món{" "}
              <span className="font-semibold">{deleteTarget.name}</span> (
              {deleteTarget.code})? Hành động này không thể hoàn tác.
            </p>

            {deleteMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xóa thất bại. Món ăn có thể đang được sử dụng trong đặt tiệc.
              </div>
            )}

            <div className="mt-5 flex justify-end gap-3">
              <Button
                variant="outline"
                onClick={() => {
                  setDeleteTarget(null);
                  deleteMutation.reset();
                }}
              >
                Hủy
              </Button>
              <Button
                variant="destructive"
                isLoading={deleteMutation.isPending}
                onClick={handleDelete}
              >
                Xóa
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

// ── Table skeleton ──────────────────────────────────────────────────

function TableSkeleton() {
  return (
    <div className="p-4 space-y-3">
      {Array.from({ length: 5 }).map((_, i) => (
        <div key={i} className="flex items-center gap-4">
          <div className="h-4 w-8 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-16 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-40 animate-pulse rounded bg-gray-200" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
          <div className="h-4 w-24 animate-pulse rounded bg-gray-200" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
        </div>
      ))}
    </div>
  );
}
