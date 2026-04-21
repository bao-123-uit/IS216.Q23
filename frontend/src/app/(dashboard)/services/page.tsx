"use client";

import { useState, useCallback, useRef } from "react";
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
  BellRing,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Power,
  PowerOff,
  Star,
  X,
  Users,
  Download,
  Upload,
  FileSpreadsheet,
  ChevronDown,
  CheckCircle2,
  Sparkles,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import {
  getServices,
  deleteService,
  activateService,
  deactivateService,
  createService,
  checkServiceDuplicates,
} from "@/lib/api/services";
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

import type { WeddingServiceResponse, UserResponse } from "@/types";
import GoatAIServiceInsightsDrawer from "@/components/bookings/GoatAIServiceInsightsDrawer";

const PAGE_SIZE = 10;

const STATUS_OPTIONS = [
  { value: "", label: "Tất cả trạng thái" },
  { value: "active", label: "Hoạt động" },
  { value: "inactive", label: "Ngừng" },
];

const SORT_OPTIONS = [
  { value: "newest", label: "Mới nhất" },
  { value: "oldest", label: "Cũ nhất" },
  { value: "price_asc", label: "Giá tăng dần" },
  { value: "price_desc", label: "Giá giảm dần" },
];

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
  "bg-rose-400",
  "bg-blue-400",
  "bg-green-500",
  "bg-purple-400",
  "bg-amber-400",
  "bg-teal-400",
  "bg-pink-400",
  "bg-indigo-400",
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

// ── Staff Avatar ──────────────────────────────────────────────────────

function StaffAvatarBubble({
  user,
  size = "sm",
}: {
  user: UserResponse;
  size?: "sm" | "md";
}) {
  const sizeClass = size === "sm" ? "h-7 w-7 text-[11px]" : "h-9 w-9 text-xs";
  return (
    <div
      title={user.fullName}
      className={cn(
        "rounded-full flex items-center justify-center text-white font-semibold shrink-0 ring-2 ring-white",
        getAvatarColor(user.fullName),
        sizeClass
      )}
    >
      {getInitials(user.fullName)}
    </div>
  );
}

// ── Star rating ───────────────────────────────────────────────────────

function StarRating({ rating }: { rating: number | null }) {
  if (rating == null) return <span className="text-gray-400 text-xs">—</span>;
  const rounded = Math.round(rating * 2) / 2;
  return (
    <div className="flex items-center gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star
          key={i}
          className={cn(
            "h-3.5 w-3.5",
            i < rounded
              ? "text-amber-400 fill-amber-400"
              : "text-gray-300"
          )}
        />
      ))}
      <span className="ml-1 text-xs text-gray-600 font-medium">
        {rating.toFixed(1)}
      </span>
    </div>
  );
}

// ── Excel helpers ─────────────────────────────────────────────────────

const SVC_XLSX_HEADERS = [
  "STT", "Mã dịch vụ", "Tên dịch vụ", "Đơn vị tính", "Đơn giá", "Đường dẫn ảnh", "Đánh giá sao dịch vụ",
];
const SVC_COL_WIDTHS = [
  { wch: 5 }, { wch: 13 }, { wch: 30 }, { wch: 13 }, { wch: 14 }, { wch: 52 }, { wch: 22 },
];

async function downloadServiceTemplate() {
  const ExcelJS = (await import("exceljs")).default;
  const wb = new ExcelJS.Workbook();
  const ws = wb.addWorksheet("Dịch vụ");
  ws.columns = [
    { header: "STT",                      key: "stt",     width: 6  },
    { header: "Mã dịch vụ",               key: "code",    width: 14 },
    { header: "Tên dịch vụ",              key: "name",    width: 32 },
    { header: "Đơn vị tính",              key: "unit",    width: 14 },
    { header: "Đơn giá",                  key: "price",   width: 15 },
    { header: "Đường dẫn ảnh",            key: "image",   width: 54 },
    { header: "Đánh giá sao dịch vụ",     key: "rating",  width: 24 },
  ];
  ws.addRow([
    1, "DVHD007", "Tung hoa hồng", "lần", 75000,
    "https://i.pinimg.com/736x/ae/35/a9/ae35a9b85e1b7b308e2c0affbbfb5165.jpg",
    2.5,
  ]);
  const buffer = await wb.xlsx.writeBuffer();
  const blob = new Blob([buffer], {
    type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
  });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "Mau_Them_Dich_Vu_GoatWeddings.xlsx";
  a.click();
  URL.revokeObjectURL(url);
}

async function exportServiceList(services: import("@/types").WeddingServiceResponse[]) {
  const XLSX = await import("xlsx");
  const wb = XLSX.utils.book_new();
  const rows = services.map((s, i) => [
    i + 1, s.code, s.name, s.unit ?? "", s.unitPrice, s.imagePath ?? "", s.rating ?? "",
  ]);
  const ws = XLSX.utils.aoa_to_sheet([SVC_XLSX_HEADERS, ...rows]);
  ws["!cols"] = SVC_COL_WIDTHS;
  XLSX.utils.book_append_sheet(wb, ws, "Dịch vụ");
  const today = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  XLSX.writeFile(wb, `Danh_Sach_Dich_Vu_GoatWeddings_${today}.xlsx`);
}

interface ServiceImportRow {
  rowNum: number;
  code: string;
  name: string;
  unit: string;
  unitPrice: number | null;
  imagePath: string;
  rating: number | null;
}

async function parseServiceXlsxFile(file: File): Promise<ServiceImportRow[]> {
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
      const rawPrice  = r[4];
      const rawRating = r[6];
      return {
        rowNum:    i + 2,
        code:      String(r[1] ?? "").trim(),
        name:      String(r[2] ?? "").trim(),
        unit:      String(r[3] ?? "").trim(),
        unitPrice: rawPrice  != null && rawPrice  !== "" ? Number(rawPrice)  : null,
        imagePath: String(r[5] ?? "").trim(),
        rating:    rawRating != null && rawRating !== "" ? Number(rawRating) : null,
      };
    })
    .filter((r) => r.code || r.name || r.unit || r.imagePath);
}

function validateServiceRows(rows: ServiceImportRow[]): { errors: string[]; invalidRowNums: Set<number> } {
  const errors: string[] = [];
  const invalidRowNums = new Set<number>();
  const namesSeen  = new Map<string, number>();
  const pathsSeen  = new Map<string, number>();

  for (const row of rows) {
    const rowErrs: string[] = [];

    if (!row.code) rowErrs.push("Mã dịch vụ để trống");

    if (!row.name) {
      rowErrs.push("Tên dịch vụ để trống");
    } else {
      const key = row.name.toLowerCase();
      if (namesSeen.has(key)) rowErrs.push(`Tên dịch vụ trùng với dòng ${namesSeen.get(key)} trong file`);
      else namesSeen.set(key, row.rowNum);
    }

    if (!row.unit) rowErrs.push("Đơn vị tính để trống");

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

function ImportServiceXlsxModal({
  onClose,
  onImported,
}: {
  onClose: () => void;
  onImported: () => void;
}) {
  const [rows, setRows] = useState<ServiceImportRow[]>([]);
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

    let parsed: ServiceImportRow[];
    try {
      parsed = await parseServiceXlsxFile(f);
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

    const { errors: localErrors, invalidRowNums } = validateServiceRows(parsed);
    const validRows = parsed.filter((r) => !invalidRowNums.has(r.rowNum));

    setStatus("checking");
    let dbFailed = false;
    try {
      const codes      = validRows.map((r) => r.code);
      const names      = validRows.map((r) => r.name);
      const imagePaths = validRows.map((r) => r.imagePath).filter(Boolean);
      const dupes = await checkServiceDuplicates(codes, names, imagePaths);

      const dupCodeSet = new Set(dupes.duplicateCodes);
      const dupNameSet = new Set(dupes.duplicateNames);
      const dupPathSet = new Set(dupes.duplicateImagePaths);

      for (const row of validRows) {
        const errs: string[] = [];
        if (dupCodeSet.has(row.code.toLowerCase())) errs.push("Mã dịch vụ đã tồn tại trong hệ thống");
        if (dupNameSet.has(row.name.toLowerCase())) errs.push("Tên dịch vụ đã tồn tại trong hệ thống");
        if (row.imagePath && dupPathSet.has(row.imagePath.toLowerCase())) errs.push("Đường dẫn ảnh đã tồn tại trong hệ thống");
        if (errs.length > 0) {
          localErrors.push(`Dòng ${row.rowNum} (${row.name || row.code}): ${errs.join("; ")}`);
          invalidRowNums.add(row.rowNum);
        }
      }
    } catch {
      dbFailed = true;
    }

    const finalValid = parsed.filter((r) => !invalidRowNums.has(r.rowNum));
    setRows(finalValid);
    setValidationErrors(localErrors);
    setDbCheckFailed(dbFailed);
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
        await createService({
          code:      row.code,
          name:      row.name,
          unit:      row.unit || undefined,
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

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      <div className="absolute inset-0 bg-black/50" onClick={status === "idle" ? onClose : undefined} />
      <div className="relative z-10 w-full max-w-lg rounded-lg bg-white shadow-xl">
        <div className="flex items-center justify-between border-b px-5 py-4">
          <div className="flex items-center gap-2">
            <FileSpreadsheet className="h-5 w-5 text-rose-500" />
            <h2 className="font-semibold text-gray-900">Thêm dịch vụ bằng .xlsx</h2>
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
                  {results.success} dịch vụ đã được tạo thành công
                </span>
              </div>
              {results.errors.length > 0 && (
                <div className="rounded-lg border border-red-200 bg-red-50 p-3">
                  <p className="text-xs font-semibold text-red-700 mb-2">{results.errors.length} dòng thất bại:</p>
                  <ul className="space-y-1 max-h-40 overflow-y-auto">
                    {results.errors.map((e, i) => <li key={i} className="text-xs text-red-600">• {e}</li>)}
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

              {dbCheckFailed && (
                <div className="flex items-start gap-2 rounded-lg border border-yellow-300 bg-yellow-50 px-3 py-2 text-sm text-yellow-800">
                  <AlertCircle className="h-4 w-4 shrink-0 mt-0.5 text-yellow-500" />
                  <span>
                    <span className="font-semibold">Không thể kiểm tra trùng lặp với hệ thống</span> — backend chưa phản hồi.
                    Dữ liệu trùng sẽ bị từ chối khi nhập thực tế.
                  </span>
                </div>
              )}

              {parseError && (
                <div className="flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                  <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
                  {parseError}
                </div>
              )}

              {validationErrors.length > 0 && (
                <div className="rounded-lg border border-red-200 bg-red-50 p-3">
                  <p className="text-xs font-semibold text-red-700 mb-2">{validationErrors.length} dòng có lỗi (sẽ bị bỏ qua):</p>
                  <ul className="space-y-1 max-h-36 overflow-y-auto">
                    {validationErrors.map((e, i) => <li key={i} className="text-xs text-red-600">• {e}</li>)}
                  </ul>
                </div>
              )}

              {file && !parseError && status === "idle" && rows.length > 0 && (
                <div className="rounded-lg border border-green-200 bg-green-50 px-4 py-3">
                  <p className="text-sm font-semibold text-green-800">{rows.length} dòng hợp lệ</p>
                  <p className="text-xs text-green-600">Sẽ được nhập vào hệ thống</p>
                </div>
              )}
              {file && !parseError && status === "idle" && rows.length === 0 && validationErrors.length === 0 && (
                <div className="rounded-lg border border-yellow-200 bg-yellow-50 px-4 py-3 text-sm text-yellow-700">
                  Không có dòng hợp lệ để nhập.
                </div>
              )}

              {(status === "parsing" || status === "checking" || status === "creating") && (
                <div className="space-y-2">
                  <div className="h-2 w-full rounded-full bg-gray-200 overflow-hidden">
                    <div className="h-full rounded-full bg-rose-500 transition-all"
                      style={{ width: status === "creating" ? `${(progress.current / progress.total) * 100}%` : "100%" }} />
                  </div>
                  <p className="text-center text-xs text-gray-500">
                    {status === "parsing"   && "Đang đọc file..."}
                    {status === "checking"  && "Đang kiểm tra trùng lặp với hệ thống..."}
                    {status === "creating"  && `Đang tạo... ${progress.current}/${progress.total}`}
                  </p>
                </div>
              )}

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

// ── Main page ──────────────────────────────────────────────────────────

export default function ServicesPage() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const canManage = hasRole(["ADMIN", "MANAGER"]);
  const canDelete = hasRole("ADMIN");

  // ── Filters ────────────────────────────────────────────────────────

  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [sortBy, setSortBy] = useState("newest");
  const [minPrice, setMinPrice] = useState("");
  const [maxPrice, setMaxPrice] = useState("");

  // ── Delete confirm ─────────────────────────────────────────────────

  const [deleteTarget, setDeleteTarget] = useState<WeddingServiceResponse | null>(null);
  const [aiOpen, setAiOpen] = useState(false);

  // ── Import modal ───────────────────────────────────────────────────

  const [showImportModal, setShowImportModal] = useState(false);

  // ── Staff popup ────────────────────────────────────────────────────

  const [staffPopupService, setStaffPopupService] = useState<WeddingServiceResponse | null>(null);

  // ── Queries ────────────────────────────────────────────────────────

  const servicesQuery = useQuery({
    queryKey: ["services", page, PAGE_SIZE],
    queryFn: () => getServices({ page, size: PAGE_SIZE }),
  });

  const usersQuery = useQuery({
    queryKey: ["users", "active-staff"],
    queryFn: getActiveStaffUsers,
  });

  // ── Mutations ──────────────────────────────────────────────────────

  const deleteMutation = useMutation({
    mutationFn: deleteService,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["services"] });
      setDeleteTarget(null);
    },
  });

  const toggleActiveMutation = useMutation({
    mutationFn: ({ id, isActive }: { id: string; isActive: boolean }) =>
      isActive ? deactivateService(id) : activateService(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["services"] });
    },
  });

  // ── Derived data ───────────────────────────────────────────────────

  const services = servicesQuery.data;
  const allUsers = usersQuery.data ?? [];

  const userMap = new Map<string, UserResponse>(allUsers.map((u) => [u.id, u]));

  function getStaffForService(svc: WeddingServiceResponse): UserResponse[] {
    if (!svc.qualifiedStaffIds?.length) return [];
    return svc.qualifiedStaffIds
      .map((id) => userMap.get(id))
      .filter((u): u is UserResponse => u !== undefined);
  }

  const min = minPrice !== "" ? Number(minPrice) : null;
  const max = maxPrice !== "" ? Number(maxPrice) : null;

  const filtered = (services?.content ?? [])
    .filter((s) => {
      const matchSearch =
        !search ||
        s.name.toLowerCase().includes(search.toLowerCase()) ||
        s.code.toLowerCase().includes(search.toLowerCase());
      const matchStatus =
        !statusFilter ||
        (statusFilter === "active" && s.isActive) ||
        (statusFilter === "inactive" && !s.isActive);
      const matchMin = min === null || s.unitPrice >= min;
      const matchMax = max === null || s.unitPrice <= max;
      return matchSearch && matchStatus && matchMin && matchMax;
    })
    .sort((a, b) => {
      if (sortBy === "oldest") return new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime();
      if (sortBy === "price_asc") return a.unitPrice - b.unitPrice;
      if (sortBy === "price_desc") return b.unitPrice - a.unitPrice;
      return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
    });

  // ── Handlers ───────────────────────────────────────────────────────

  const handleDelete = useCallback(() => {
    if (deleteTarget) deleteMutation.mutate(deleteTarget.id);
  }, [deleteTarget, deleteMutation]);

  const popupStaff = staffPopupService ? getStaffForService(staffPopupService) : [];

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Danh sách dịch vụ
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Quản lý dịch vụ tiệc cưới trong hệ thống.
          </p>
        </div>
        <div className="flex items-center gap-2">
          {canManage && (
            <Button
              variant="outline"
              className="gap-2"
              onClick={() => exportServiceList(services?.content ?? [])}
            >
              <Download className="h-4 w-4" />
              Xuất danh sách
            </Button>
          )}
          {canManage && (
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                  <Plus className="h-4 w-4" />
                  Thêm dịch vụ
                  <ChevronDown className="h-4 w-4" />
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end">
                <DropdownMenuItem onClick={() => router.push("/services/new")}>
                  <Plus className="mr-2 h-4 w-4" />
                  Thêm dịch vụ thủ công
                </DropdownMenuItem>
                <DropdownMenuItem onClick={() => setShowImportModal(true)}>
                  <Upload className="mr-2 h-4 w-4" />
                  Thêm dịch vụ bằng .xlsx
                </DropdownMenuItem>
                <DropdownMenuSeparator />
                <DropdownMenuItem onClick={downloadServiceTemplate}>
                  <FileSpreadsheet className="mr-2 h-4 w-4" />
                  Mẫu file .xlsx thêm dịch vụ
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          )}
        </div>
      </div>

      {/* Filters */}
      <Card>
        <CardContent className="p-4">
          <div className="flex flex-col gap-3">
            <div className="flex flex-col gap-3 sm:flex-row">
              <div className="relative flex-1">
                <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
                <Input
                  placeholder="Tìm kiếm theo tên hoặc mã dịch vụ..."
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                  className="pl-9"
                />
              </div>
              <select
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value);
                  setPage(0);
                }}
                className="h-10 rounded-md border border-gray-300 bg-white px-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
              >
                {STATUS_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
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
                className="h-10 gap-2 border-sky-200 text-sky-700 hover:bg-sky-50 hover:border-sky-300 shrink-0"
              >
                <Sparkles className="h-4 w-4" />
                AI Insights
              </Button>
            </div>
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
      {servicesQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải danh sách dịch vụ. Vui lòng thử lại sau.
        </div>
      )}

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {servicesQuery.isLoading ? (
            <TableSkeleton />
          ) : filtered.length > 0 ? (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-12">#</TableHead>
                    <TableHead className="w-16 text-center">Ảnh</TableHead>
                    <TableHead>Mã</TableHead>
                    <TableHead>Tên dịch vụ</TableHead>
                    <TableHead className="text-right">Đơn giá</TableHead>
                    <TableHead>Đơn vị</TableHead>
                    <TableHead className="text-center">Trạng thái</TableHead>
                    <TableHead className="text-center">Đội ngũ</TableHead>
                    <TableHead className="text-center">Đánh giá</TableHead>
                    {canManage && (
                      <TableHead className="w-16 text-center">Thao tác</TableHead>
                    )}
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {filtered.map((svc, idx) => {
                    const staff = getStaffForService(svc);
                    const visibleStaff = staff.slice(0, 3);
                    const extraCount = staff.length - visibleStaff.length;
                    return (
                      <TableRow key={svc.id}>
                        <TableCell className="text-gray-500">
                          {page * PAGE_SIZE + idx + 1}
                        </TableCell>
                        <TableCell className="text-center">
                          <ServiceImageFrame
                            imagePath={svc.imagePath}
                            borderColor={svc.borderColor}
                            name={svc.name}
                            size="sm"
                          />
                        </TableCell>
                        <TableCell>
                          <span className="font-mono text-xs text-gray-500">
                            {svc.code}
                          </span>
                        </TableCell>
                        <TableCell>
                          <Link
                            href={`/services/${svc.id}`}
                            className="font-medium text-gray-900 hover:text-rose-600 hover:underline"
                          >
                            {svc.name}
                          </Link>
                        </TableCell>
                        <TableCell className="text-right font-medium">
                          {svc.formattedPrice}
                        </TableCell>
                        <TableCell className="text-gray-500">
                          {svc.unit || "—"}
                        </TableCell>
                        <TableCell className="text-center">
                          <Badge variant={svc.isActive ? "success" : "secondary"}>
                            {svc.isActive ? "Hoạt động" : "Ngừng"}
                          </Badge>
                        </TableCell>

                        {/* Đội ngũ chuyên môn */}
                        <TableCell className="text-center">
                          {staff.length === 0 ? (
                            <span className="text-gray-400 text-xs">—</span>
                          ) : (
                            <button
                              type="button"
                              onClick={() => setStaffPopupService(svc)}
                              className="inline-flex items-center hover:opacity-75 transition-opacity"
                              title={`${staff.length} nhân viên — nhấn để xem`}
                            >
                              <div className="flex -space-x-1.5">
                                {visibleStaff.map((u) => (
                                  <StaffAvatarBubble key={u.id} user={u} size="sm" />
                                ))}
                                {extraCount > 0 && (
                                  <div className="h-7 w-7 rounded-full bg-gray-200 ring-2 ring-white flex items-center justify-center text-[10px] font-semibold text-gray-600">
                                    +{extraCount}
                                  </div>
                                )}
                              </div>
                            </button>
                          )}
                        </TableCell>

                        {/* Đánh giá */}
                        <TableCell className="text-center">
                          <StarRating rating={svc.rating} />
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
                                  onClick={() => router.push(`/services/${svc.id}`)}
                                >
                                  <Eye className="mr-2 h-4 w-4" />
                                  Xem chi tiết
                                </DropdownMenuItem>
                                <DropdownMenuItem
                                  onClick={() => router.push(`/services/${svc.id}?edit=true`)}
                                >
                                  <Pencil className="mr-2 h-4 w-4" />
                                  Chỉnh sửa
                                </DropdownMenuItem>
                                <DropdownMenuItem
                                  onClick={() =>
                                    toggleActiveMutation.mutate({
                                      id: svc.id,
                                      isActive: svc.isActive,
                                    })
                                  }
                                >
                                  {svc.isActive ? (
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
                                      onClick={() => setDeleteTarget(svc)}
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
              {services && services.totalPages > 1 && (
                <div className="flex items-center justify-between border-t border-gray-200 px-4 py-3">
                  <p className="text-sm text-gray-500">
                    Hiển thị{" "}
                    <span className="font-medium">{page * PAGE_SIZE + 1}</span>{" "}
                    -{" "}
                    <span className="font-medium">
                      {Math.min((page + 1) * PAGE_SIZE, services.totalElements)}
                    </span>{" "}
                    trên{" "}
                    <span className="font-medium">{services.totalElements}</span>{" "}
                    dịch vụ
                  </p>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={services.first}
                      onClick={() => setPage((p) => p - 1)}
                    >
                      <ChevronLeft className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={services.last}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      <ChevronRight className="h-4 w-4" />
                    </Button>
                  </div>
                </div>
              )}
            </>
          ) : (
            <div className="flex flex-col items-center justify-center py-16">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-gray-100">
                <BellRing className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {search || statusFilter
                  ? "Không tìm thấy dịch vụ nào"
                  : "Chưa có dịch vụ nào"}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {search || statusFilter
                  ? "Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm."
                  : "Bắt đầu bằng cách thêm dịch vụ mới vào hệ thống."}
              </p>
              {canManage && !search && !statusFilter && (
                <Link href="/services/new" className="mt-4">
                  <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                    <Plus className="h-4 w-4" />
                    Thêm dịch vụ
                  </Button>
                </Link>
              )}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Staff popup */}
      {staffPopupService && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setStaffPopupService(null)}
          />
          <div className="relative z-10 w-full max-w-md rounded-xl bg-white shadow-2xl">
            <div className="flex items-center justify-between border-b border-gray-100 px-5 py-4">
              <div className="flex items-center gap-2">
                <Users className="h-4 w-4 text-rose-500" />
                <h3 className="text-sm font-semibold text-gray-900">
                  Đội ngũ chuyên môn — {staffPopupService.name}
                </h3>
              </div>
              <button
                type="button"
                onClick={() => setStaffPopupService(null)}
                className="rounded-md p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="max-h-80 overflow-y-auto p-4">
              {popupStaff.length === 0 ? (
                <p className="py-6 text-center text-sm text-gray-400">
                  Chưa có nhân viên nào được chỉ định.
                </p>
              ) : (
                <div className="space-y-2">
                  {popupStaff.map((u) => (
                    <div
                      key={u.id}
                      className="flex items-center gap-3 rounded-lg border border-gray-100 bg-gray-50 px-3 py-2.5"
                    >
                      <StaffAvatarBubble user={u} size="md" />
                      <div className="flex-1 min-w-0">
                        <p className="text-sm font-medium text-gray-900 truncate">
                          {u.fullName}
                        </p>
                        <div className="flex items-center gap-2 mt-0.5">
                          {u.staffType && (
                            <span className="text-xs text-gray-500">
                              {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                            </span>
                          )}
                          <span
                            className={cn(
                              "inline-flex items-center gap-1 text-xs",
                              u.isActive ? "text-emerald-600" : "text-gray-400"
                            )}
                          >
                            <span
                              className={cn(
                                "h-1.5 w-1.5 rounded-full",
                                u.isActive ? "bg-emerald-500" : "bg-gray-400"
                              )}
                            />
                            {u.isActive ? "Đang làm" : "Nghỉ"}
                          </span>
                        </div>
                      </div>
                      {u.rating != null && (
                        <div className="flex items-center gap-0.5 shrink-0">
                          <Star className="h-3.5 w-3.5 text-amber-400 fill-amber-400" />
                          <span className="text-xs font-medium text-gray-700">
                            {u.rating.toFixed(1)}
                          </span>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
            <div className="border-t border-gray-100 px-5 py-3 text-xs text-gray-400 text-right">
              {popupStaff.length} nhân viên
            </div>
          </div>
        </div>
      )}

      {/* Import xlsx modal */}
      {/* GoatAI Service Insights */}
      <GoatAIServiceInsightsDrawer isOpen={aiOpen} onClose={() => setAiOpen(false)} />

      {showImportModal && (
        <ImportServiceXlsxModal
          onClose={() => setShowImportModal(false)}
          onImported={() => {
            queryClient.invalidateQueries({ queryKey: ["services"] });
            setShowImportModal(false);
          }}
        />
      )}

      {/* Delete confirmation dialog */}
      {deleteTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setDeleteTarget(null)}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">
              Xác nhận xóa dịch vụ
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xóa dịch vụ{" "}
              <span className="font-semibold">{deleteTarget.name}</span> (
              {deleteTarget.code})? Hành động này không thể hoàn tác.
            </p>

            {deleteMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xóa thất bại. Dịch vụ có thể đang được sử dụng trong đặt tiệc.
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

// ── Service Image Frame ──────────────────────────────────────────────

function ServiceImageFrame({
  imagePath,
  borderColor,
  name,
  size = "sm",
}: {
  imagePath: string | null;
  borderColor: string | null;
  name: string;
  size?: "sm" | "md" | "lg";
}) {
  const sizeClasses = {
    sm: "h-10 w-10",
    md: "h-16 w-16",
    lg: "h-24 w-24",
  };

  const border = borderColor
    ? { borderColor, borderWidth: "2px", borderStyle: "solid" }
    : { borderColor: "#e5e7eb", borderWidth: "2px", borderStyle: "solid" };

  if (imagePath) {
    return (
      <div
        className={cn("inline-flex shrink-0 overflow-hidden rounded-md", sizeClasses[size])}
        style={border}
      >
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img
          src={imagePath}
          alt={name}
          className="h-full w-full object-cover"
          onError={(e) => {
            (e.currentTarget as HTMLImageElement).style.display = "none";
            const parent = e.currentTarget.parentElement;
            if (parent) {
              parent.innerHTML = `<span class="flex h-full w-full items-center justify-center text-gray-400 text-xs">?</span>`;
            }
          }}
        />
      </div>
    );
  }

  return (
    <div
      className={cn(
        "inline-flex shrink-0 items-center justify-center rounded-md bg-gray-50",
        sizeClasses[size]
      )}
      style={border}
    >
      <span className="text-gray-300 text-xs">—</span>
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
          <div className="h-10 w-10 animate-pulse rounded-md bg-gray-100" />
          <div className="h-4 w-16 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-44 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-24 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-16 animate-pulse rounded bg-gray-100" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
          <div className="h-4 w-16 animate-pulse rounded bg-gray-100" />
        </div>
      ))}
    </div>
  );
}
