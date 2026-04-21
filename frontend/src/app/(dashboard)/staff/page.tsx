"use client";

import { useState, useMemo, useRef, useEffect } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  Plus,
  Search,
  MoreHorizontal,
  Pencil,
  Power,
  PowerOff,
  Briefcase,
  Star,
  CalendarOff,
  Users,
  Calendar,
  CalendarHeart,
  ChevronLeft,
  ChevronRight,
  X,
  Download,
  Upload,
  FileSpreadsheet,
  ChevronDown,
  CheckCircle2,
  AlertCircle,
  Sparkles,
} from "lucide-react";

import { getAllUsers, activateUser, deactivateUser, createUser, checkDuplicates } from "@/lib/api/users";
import { getBookingsByStaff, type StaffBookingInfo } from "@/lib/api/bookings";
import { cn } from "@/lib/utils";
import { useAuth } from "@/providers/auth-provider";
import GoatAIStaffSchedulePanel from "@/components/bookings/GoatAIStaffSchedulePanel";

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
} from "@/components/ui/dropdown-menu";

import type { UserResponse } from "@/types";

// ── Staff type labels (Vietnamese) ───────────────────────────────────

const STAFF_TYPE_LABELS: Record<string, string> = {
  WAITSTAFF: "Phục vụ bàn",
  RUNNER: "Truyền đồ ăn",
  RECEPTIONIST: "Lễ tân",
  PG_PB: "PG / PB",
  BARTENDER: "Pha chế",
  KITCHEN_STAFF: "Bếp",
  DECORATOR: "Trang trí",
  HOUSEKEEPING: "Vệ sinh",
  SECURITY_VALET: "Bảo vệ / Giữ xe",
  SOUND_LIGHTING_TECHNICIAN: "Âm thanh / Ánh sáng",
  MC: "MC",
  MUSICIANS_BAND: "Ban nhạc",
  PHOTOGRAPHER: "Nhiếp ảnh",
  VIDEOGRAPHER: "Quay phim",
  MAKEUP_ARTIST: "Trang điểm",
  CHAUFFEUR_DRIVER: "Tài xế",
  BAKER_PASTRY_CHEF: "Làm bánh",
};

const STAFF_TYPE_OPTIONS = Object.entries(STAFF_TYPE_LABELS).map(
  ([value, label]) => ({ value, label })
);

// ── Star rating component ─────────────────────────────────────────────

function StarRating({ value }: { value: number | null }) {
  if (value === null || value === undefined) {
    return <span className="text-gray-400 text-xs">—</span>;
  }
  const full = Math.floor(value);
  const hasHalf = value - full >= 0.5;
  return (
    <div className="flex items-center gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star
          key={i}
          className={cn(
            "h-3.5 w-3.5",
            i < full
              ? "fill-yellow-400 text-yellow-400"
              : i === full && hasHalf
              ? "fill-yellow-200 text-yellow-400"
              : "text-gray-300"
          )}
        />
      ))}
      <span className="ml-1 text-xs text-gray-500">{value.toFixed(1)}</span>
    </div>
  );
}

// ── Off-schedule bubble summary ────────────────────────────────────────

function OffScheduleSummary({ user }: { user: UserResponse }) {
  const entries = user.offSchedules ?? [];
  if (entries.length === 0) {
    return <span className="text-gray-400 text-xs">Không có</span>;
  }
  return (
    <div className="flex items-center gap-1">
      <CalendarOff className="h-3.5 w-3.5 text-orange-500" />
      <span className="text-xs text-orange-600 font-medium">
        {entries.length} ca
      </span>
    </div>
  );
}

// ── Work schedule calendar popup ───────────────────────────────────────

const MONTH_NAMES_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];

const DAY_NAMES_VI = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];

function WorkSchedulePopup({
  user,
  assignedBookings,
  onClose,
}: {
  user: UserResponse;
  assignedBookings: StaffBookingInfo[];
  onClose: () => void;
}) {
  const router = useRouter();
  const today = new Date();
  const [viewYear, setViewYear] = useState(today.getFullYear());
  const [viewMonth, setViewMonth] = useState(today.getMonth());
  const [popupDate, setPopupDate] = useState<string | null>(null);
  const [popupAnchor, setPopupAnchor] = useState<{ top: number; left: number } | null>(null);
  const popupRef = useRef<HTMLDivElement>(null);

  // Close booking sub-popup when clicking outside
  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (popupRef.current && !popupRef.current.contains(e.target as Node)) {
        setPopupDate(null);
      }
    }
    if (popupDate) document.addEventListener("mousedown", handleClick);
    return () => document.removeEventListener("mousedown", handleClick);
  }, [popupDate]);

  const offSet = useMemo(() => {
    const s = new Set<string>();
    for (const e of user.offSchedules ?? []) s.add(`${e.date}_${e.shift}`);
    return s;
  }, [user.offSchedules]);

  const bookingMap = useMemo(() => {
    const m = new Map<string, StaffBookingInfo[]>();
    for (const b of assignedBookings) {
      const list = m.get(b.weddingDate) ?? [];
      list.push(b);
      m.set(b.weddingDate, list);
    }
    return m;
  }, [assignedBookings]);

  const firstDay = new Date(viewYear, viewMonth, 1);
  const startOffset = (firstDay.getDay() + 6) % 7;
  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
  const totalCells = Math.ceil((startOffset + daysInMonth) / 7) * 7;
  const todayStr = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;

  function prevMonth() {
    if (viewMonth === 0) { setViewMonth(11); setViewYear((y) => y - 1); }
    else setViewMonth((m) => m - 1);
  }
  function nextMonth() {
    if (viewMonth === 11) { setViewMonth(0); setViewYear((y) => y + 1); }
    else setViewMonth((m) => m + 1);
  }
  function goToday() {
    setViewYear(today.getFullYear());
    setViewMonth(today.getMonth());
  }

  const monthOffCount = (user.offSchedules ?? []).filter((e) => {
    const d = new Date(e.date);
    return d.getFullYear() === viewYear && d.getMonth() === viewMonth;
  }).length;

  const monthBookingCount = assignedBookings.filter((b) => {
    const d = new Date(b.weddingDate);
    return d.getFullYear() === viewYear && d.getMonth() === viewMonth;
  }).length;

  function handleDayClick(dateStr: string, e: React.MouseEvent<HTMLDivElement>) {
    const bookings = bookingMap.get(dateStr);
    if (!bookings?.length) return;
    const rect = (e.currentTarget as HTMLDivElement).getBoundingClientRect();
    const containerRect = (e.currentTarget.closest(".calendar-popup-container") as HTMLElement)?.getBoundingClientRect();
    setPopupDate(dateStr);
    setPopupAnchor({
      top: rect.bottom - (containerRect?.top ?? 0) + 4,
      left: rect.left - (containerRect?.left ?? 0),
    });
  }

  const popupBookings = popupDate ? (bookingMap.get(popupDate) ?? []) : [];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-black/50" onClick={onClose} />
      <div className="relative z-10 w-full max-w-sm rounded-xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b px-4 py-3">
          <div>
            <h3 className="text-sm font-semibold text-gray-900">
              Lịch làm việc — {user.fullName || user.username}
            </h3>
            <p className="text-xs text-gray-500 mt-0.5 flex gap-2">
              {monthOffCount > 0 && (
                <span className="text-orange-600">{monthOffCount} ca nghỉ</span>
              )}
              {monthBookingCount > 0 && (
                <span className="text-rose-600 flex items-center gap-0.5">
                  <CalendarHeart className="h-3 w-3" />
                  {monthBookingCount} tiệc
                </span>
              )}
              {monthOffCount === 0 && monthBookingCount === 0 && "Không có lịch"}
            </p>
          </div>
          <button
            onClick={onClose}
            className="rounded-md p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Month nav */}
        <div className="flex items-center justify-between px-4 py-2">
          <button onClick={prevMonth} className="rounded p-1 hover:bg-gray-100 text-gray-600">
            <ChevronLeft className="h-4 w-4" />
          </button>
          <div className="flex items-center gap-2">
            <span className="text-sm font-medium text-gray-800">
              {MONTH_NAMES_VI[viewMonth]} {viewYear}
            </span>
            {(viewYear !== today.getFullYear() || viewMonth !== today.getMonth()) && (
              <button type="button" onClick={goToday} className="text-[10px] text-blue-500 hover:underline">
                Hôm nay
              </button>
            )}
          </div>
          <button onClick={nextMonth} className="rounded p-1 hover:bg-gray-100 text-gray-600">
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>

        {/* Calendar */}
        <div className="px-3 pb-4 calendar-popup-container relative">
          {/* Day headers */}
          <div className="grid grid-cols-7 mb-1">
            {DAY_NAMES_VI.map((d) => (
              <div key={d} className="text-center text-[10px] font-medium text-gray-400 py-1">
                {d}
              </div>
            ))}
          </div>

          {/* Day cells */}
          <div className="grid grid-cols-7 gap-0.5">
            {Array.from({ length: totalCells }).map((_, i) => {
              const dayNum = i - startOffset + 1;
              if (dayNum < 1 || dayNum > daysInMonth) return <div key={i} className="h-11" />;

              const dateStr = `${viewYear}-${String(viewMonth + 1).padStart(2, "0")}-${String(dayNum).padStart(2, "0")}`;
              const isToday = dateStr === todayStr;
              const hasMorningOff = offSet.has(`${dateStr}_MORNING`);
              const hasEveningOff = offSet.has(`${dateStr}_EVENING`);
              const hasAnyOff = hasMorningOff || hasEveningOff;
              const dayBookings = bookingMap.get(dateStr) ?? [];
              const hasBooking = dayBookings.length > 0;
              const isPopupOpen = popupDate === dateStr;

              return (
                <div
                  key={i}
                  onClick={(e) => handleDayClick(dateStr, e)}
                  className={cn(
                    "h-11 flex flex-col items-center justify-center rounded-md text-xs relative gap-0.5 transition-colors",
                    isToday && "bg-pink-100 ring-1 ring-pink-300",
                    !isToday && hasAnyOff && "bg-red-50",
                    !isToday && !hasAnyOff && !hasBooking && "hover:bg-gray-50",
                    hasBooking && !isToday && "hover:bg-rose-50 cursor-pointer",
                    isPopupOpen && "ring-2 ring-rose-400"
                  )}
                >
                  <span className={cn(
                    "text-xs leading-none",
                    isToday ? "text-pink-700 font-bold"
                      : hasAnyOff ? "text-red-700 font-medium"
                      : "text-gray-700"
                  )}>
                    {dayNum}
                  </span>

                  {/* Shift dots */}
                  <div className="flex gap-0.5 items-center">
                    {hasMorningOff
                      ? <span className="h-1.5 w-1.5 rounded-full bg-red-500" title="Ca sáng nghỉ" />
                      : <span className="h-1.5 w-1.5 rounded-full bg-blue-300" title="Ca sáng: có thể làm" />}
                    {hasEveningOff
                      ? <span className="h-1.5 w-1.5 rounded-full bg-orange-400" title="Ca tối nghỉ" />
                      : <span className="h-1.5 w-1.5 rounded-full bg-blue-300" title="Ca tối: có thể làm" />}
                  </div>

                  {/* Booking dot */}
                  {hasBooking && (
                    <span className="h-1.5 w-1.5 rounded-full bg-rose-500" title={`${dayBookings.length} tiệc được giao`} />
                  )}
                </div>
              );
            })}
          </div>

          {/* Booking sub-popup */}
          {popupDate && popupAnchor && popupBookings.length > 0 && (
            <div
              ref={popupRef}
              style={{ top: popupAnchor.top, left: popupAnchor.left }}
              className="absolute z-50 bg-white border border-gray-200 rounded-lg shadow-lg p-3 min-w-[200px] max-w-[260px]"
            >
              <p className="text-xs font-semibold text-gray-500 mb-2">
                Tiệc ngày {new Date(popupDate + "T00:00:00").toLocaleDateString("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric" })}
              </p>
              <div className="space-y-1.5">
                {popupBookings.map((b) => (
                  <button
                    key={b.id}
                    type="button"
                    onClick={() => { onClose(); router.push(`/bookings/${b.id}`); }}
                    className="w-full text-left rounded-md hover:bg-rose-50 px-2 py-1.5 transition-colors group"
                  >
                    <div className="flex items-center gap-1.5">
                      <CalendarHeart className="h-3.5 w-3.5 text-rose-400 shrink-0" />
                      <span className="text-xs font-medium text-gray-800 group-hover:text-rose-700 truncate">
                        {b.coupleDisplayName}
                      </span>
                    </div>
                    <div className="ml-5 flex gap-2 mt-0.5">
                      <span className="text-[10px] text-gray-400">{b.code}</span>
                      <span className="text-[10px] text-gray-400">
                        {b.shift === "MORNING" ? "Ca sáng" : "Ca tối"}
                      </span>
                    </div>
                  </button>
                ))}
              </div>
            </div>
          )}

          {/* Legend */}
          <div className="mt-3 flex flex-wrap items-center gap-3 border-t border-gray-100 pt-2 text-[10px] text-gray-500">
            <div className="flex items-center gap-1">
              <span className="h-2 w-2 rounded-full bg-blue-300" />
              Ca có thể làm
            </div>
            <div className="flex items-center gap-1">
              <span className="h-2 w-2 rounded-full bg-red-500" />
              Nghỉ ca sáng
            </div>
            <div className="flex items-center gap-1">
              <span className="h-2 w-2 rounded-full bg-orange-400" />
              Nghỉ ca tối
            </div>
            <div className="flex items-center gap-1">
              <span className="h-2 w-2 rounded-full bg-rose-500" />
              Có tiệc được giao
            </div>
            <div className="flex items-center gap-1">
              <span className="h-2 w-2 rounded-full bg-pink-400" />
              Hôm nay
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

// ── Work schedule cell ─────────────────────────────────────────────────

function WorkScheduleCell({ user }: { user: UserResponse }) {
  const [open, setOpen] = useState(false);

  const today = new Date();
  const todayStr = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;

  const { data: assignedBookings = [] } = useQuery({
    queryKey: ["staff-bookings", user.id],
    queryFn: () => getBookingsByStaff(user.id),
    enabled: !!user.id,
  });

  // Count bookings from today onwards
  const upcomingCount = assignedBookings.filter(
    (b) => b.weddingDate >= todayStr
  ).length;

  return (
    <>
      <button
        type="button"
        onClick={(e) => {
          e.stopPropagation();
          setOpen(true);
        }}
        className="flex items-center gap-1.5 rounded-md px-2 py-1 text-xs hover:bg-gray-100 transition-colors"
        title="Xem lịch làm việc"
      >
        <Calendar className="h-3.5 w-3.5 text-blue-500 shrink-0" />
        {upcomingCount > 0 ? (
          <span className="text-rose-600 font-medium">
            {upcomingCount} ca sắp tới
          </span>
        ) : (
          <span className="text-gray-400">Không có ca</span>
        )}
      </button>
      {open && (
        <WorkSchedulePopup
          user={user}
          assignedBookings={assignedBookings}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  );
}

// ── Excel helpers ─────────────────────────────────────────────────────

const STAFF_TYPE_VALUES = [
  "NULL", "WAITSTAFF", "RUNNER", "RECEPTIONIST", "PG_PB",
  "BARTENDER", "KITCHEN_STAFF", "DECORATOR", "HOUSEKEEPING",
  "SECURITY_VALET", "SOUND_LIGHTING_TECHNICIAN", "MC",
  "MUSICIANS_BAND", "PHOTOGRAPHER", "VIDEOGRAPHER",
  "MAKEUP_ARTIST", "CHAUFFEUR_DRIVER", "BAKER_PASTRY_CHEF",
];

const XLSX_COL_HEADERS = [
  "STT", "Họ & Tên", "Email", "Tên đăng nhập", "Mật khẩu", "Loại nhân viên", "Kinh nghiệm", "Đánh giá",
];

const XLSX_COL_WIDTHS = [
  { wch: 5 }, { wch: 25 }, { wch: 30 }, { wch: 18 }, { wch: 15 }, { wch: 30 }, { wch: 12 }, { wch: 10 },
];

async function downloadTemplate() {
  const ExcelJS = (await import("exceljs")).default;
  const wb = new ExcelJS.Workbook();

  // ── Sheet 1: Nhân viên ─────────────────────────────────────────────
  const ws = wb.addWorksheet("Nhân viên");

  ws.columns = [
    { header: "STT",             key: "stt",        width: 6  },
    { header: "Họ & Tên",        key: "fullName",   width: 26 },
    { header: "Email",           key: "email",      width: 32 },
    { header: "Tên đăng nhập",   key: "username",   width: 20 },
    { header: "Mật khẩu",        key: "password",   width: 16 },
    { header: "Loại nhân viên",  key: "staffType",  width: 32 },
    { header: "Kinh nghiệm",     key: "exp",        width: 13 },
    { header: "Đánh giá",        key: "rating",     width: 11 },
  ];

  // Sample row
  ws.addRow([1, "Phạm Công A", "phamconga@gmail.com", "admin02010", "Admin@123", "WAITSTAFF", 1, 2.5]);

  // Dropdown for "Loại nhân viên" (column F), rows 2–10000
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  (ws as any).dataValidations.add("F2:F10000", {
    type: "list",
    allowBlank: true,
    formulae: [`"${STAFF_TYPE_VALUES.join(",")}"`],
    showErrorMessage: true,
    errorStyle: "error",
    errorTitle: "Loai nhan vien khong hop le",
    error: "Vui long chon gia tri tu danh sach",
  });

  // ── Sheet 2: Tham khảo ─────────────────────────────────────────────
  const wsRef = wb.addWorksheet("Tham khảo");
  wsRef.columns = [{ header: "Giá trị hợp lệ cho cột \"Loại nhân viên\"", key: "v", width: 36 }];
  STAFF_TYPE_VALUES.forEach((v) => wsRef.addRow([v]));

  // ── Download ───────────────────────────────────────────────────────
  const buffer = await wb.xlsx.writeBuffer();
  const blob = new Blob([buffer], {
    type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
  });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "Mau_Them_Nhan_Vien_GoatWeddings.xlsx";
  a.click();
  URL.revokeObjectURL(url);
}

async function exportStaffList(users: import("@/types").UserResponse[]) {
  const XLSX = await import("xlsx");
  const wb = XLSX.utils.book_new();

  const rows = users.map((u, i) => [
    i + 1,
    u.fullName || u.username,
    u.email,
    u.username,
    "",           // password — never exported
    u.staffType ?? "",
    u.yearsOfExperience ?? "",
    u.rating ?? "",
  ]);

  const ws = XLSX.utils.aoa_to_sheet([XLSX_COL_HEADERS, ...rows]);
  ws["!cols"] = XLSX_COL_WIDTHS;
  XLSX.utils.book_append_sheet(wb, ws, "Nhân viên");

  const today = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  XLSX.writeFile(wb, `Danh_Sach_Nhan_Vien_GoatWeddings_${today}.xlsx`);
}

interface ImportRow {
  rowNum: number;
  fullName: string;
  email: string;
  username: string;
  password: string;
  staffType: string | null;
  yearsOfExperience: number | null;
  rating: number | null;
}

async function parseXlsxFile(file: File): Promise<ImportRow[]> {
  const XLSX = await import("xlsx");
  const buffer = await file.arrayBuffer();
  const wb = XLSX.read(buffer, { type: "array" });
  const ws = wb.Sheets[wb.SheetNames[0]];
  const allRows = XLSX.utils.sheet_to_json<unknown[]>(ws, { header: 1 }) as unknown[][];

  // Columns: A=0 STT | B=1 Họ & Tên | C=2 Email | D=3 Tên đăng nhập
  //          E=4 Mật khẩu | F=5 Loại nhân viên | G=6 Kinh nghiệm | H=7 Đánh giá
  return allRows
    .slice(1) // skip header
    .map((row, i) => {
      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      const r = row as any;
      const rawExp    = r[6];
      const rawRating = r[7];
      return {
        rowNum: i + 2,
        fullName:  String(r[1] ?? "").trim(),
        email:     String(r[2] ?? "").trim(),
        username:  String(r[3] ?? "").trim(),
        password:  String(r[4] ?? "").trim(),
        staffType: r[5] ? String(r[5]).trim() : null,
        yearsOfExperience: rawExp    != null && rawExp    !== "" ? Number(rawExp)    : null,
        rating:            rawRating != null && rawRating !== "" ? Number(rawRating) : null,
      };
    })
    // drop truly empty rows
    .filter((r) => r.fullName || r.email || r.username || r.password || r.staffType);
}

function validateImportRows(rows: ImportRow[]): { errors: string[]; invalidRowNums: Set<number> } {
  const errors: string[] = [];
  const invalidRowNums = new Set<number>();
  const emailsSeen    = new Map<string, number>(); // lowercase email    → first rowNum
  const usernameSeen  = new Map<string, number>(); // lowercase username → first rowNum

  for (const row of rows) {
    const rowErrs: string[] = [];

    // B — Họ & Tên
    if (!row.fullName) rowErrs.push("Họ & Tên để trống");

    // C — Email
    if (!row.email) {
      rowErrs.push("Email để trống");
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(row.email)) {
      rowErrs.push("Email sai định dạng");
    } else {
      const key = row.email.toLowerCase();
      if (emailsSeen.has(key)) {
        rowErrs.push(`Email trùng với dòng ${emailsSeen.get(key)} trong file`);
      } else {
        emailsSeen.set(key, row.rowNum);
      }
    }

    // D — Tên đăng nhập
    if (!row.username) {
      rowErrs.push("Tên đăng nhập để trống");
    } else {
      const key = row.username.toLowerCase();
      if (usernameSeen.has(key)) {
        rowErrs.push(`Tên đăng nhập trùng với dòng ${usernameSeen.get(key)} trong file`);
      } else {
        usernameSeen.set(key, row.rowNum);
      }
    }

    // E — Mật khẩu
    if (!row.password) {
      rowErrs.push("Mật khẩu để trống");
    } else if (row.password.length < 6) {
      rowErrs.push("Mật khẩu ít hơn 6 ký tự");
    }

    // F — Loại nhân viên
    if (row.staffType && row.staffType !== "NULL" && !STAFF_TYPE_VALUES.includes(row.staffType)) {
      rowErrs.push(`Loại nhân viên "${row.staffType}" không hợp lệ`);
    }

    // G — Kinh nghiệm
    if (row.yearsOfExperience !== null) {
      if (isNaN(row.yearsOfExperience)) {
        rowErrs.push("Kinh nghiệm không phải số");
      } else if (row.yearsOfExperience < 0) {
        rowErrs.push("Kinh nghiệm không được âm");
      }
    }

    // H — Đánh giá
    if (row.rating !== null) {
      if (isNaN(row.rating)) {
        rowErrs.push("Đánh giá không phải số");
      } else if (row.rating < 0 || row.rating > 5) {
        rowErrs.push("Đánh giá phải từ 0 đến 5");
      }
    }

    if (rowErrs.length > 0) {
      const label = row.fullName || "—";
      errors.push(`Dòng ${row.rowNum} (${label}): ${rowErrs.join("; ")}`);
      invalidRowNums.add(row.rowNum);
    }
  }

  return { errors, invalidRowNums };
}

// ── Import xlsx modal ──────────────────────────────────────────────────

function ImportXlsxModal({
  onClose,
  onImported,
}: {
  onClose: () => void;
  onImported: () => void;
}) {
  const [allRows, setAllRows] = useState<ImportRow[]>([]);
  const [rowErrors, setRowErrors] = useState<string[]>([]);
  const [invalidRowNums, setInvalidRowNums] = useState<Set<number>>(new Set());
  const [file, setFile] = useState<File | null>(null);
  const [parseError, setParseError] = useState("");
  const [isDragging, setIsDragging] = useState(false);
  const [status, setStatus] = useState<"idle" | "parsing" | "creating" | "done">("idle");
  const [progress, setProgress] = useState({ current: 0, total: 0 });
  const [results, setResults] = useState<{ success: number; errors: string[] }>({ success: 0, errors: [] });
  const fileInputRef = useRef<HTMLInputElement>(null);

  const validRows = allRows.filter((r) => !invalidRowNums.has(r.rowNum));

  async function handleFile(f: File) {
    // 1. Extension: only .xlsx
    if (!f.name.match(/\.xlsx$/i)) {
      const ext = f.name.includes(".") ? f.name.split(".").pop()?.toLowerCase() : "không rõ";
      setParseError(
        f.name.match(/\.xls$/i)
          ? "Không hỗ trợ định dạng .xls cũ. Vui lòng mở bằng Excel và lưu lại dưới dạng .xlsx."
          : `Định dạng không hợp lệ (.${ext}). Chỉ chấp nhận file .xlsx.`
      );
      return;
    }
    // 2. File size
    if (f.size === 0) {
      setParseError("File rỗng (0 byte). Vui lòng chọn file khác.");
      return;
    }

    setFile(f);
    setParseError("");
    setRowErrors([]);
    setAllRows([]);
    setInvalidRowNums(new Set());
    setStatus("parsing");

    try {
      const parsed = await parseXlsxFile(f);
      // 3. No data rows
      if (parsed.length === 0) {
        setParseError("File không có dòng dữ liệu nào (chỉ có header hoặc toàn bộ trống).");
        setStatus("idle");
        return;
      }

      // Local validation (format, required, in-file duplicates)
      const { errors, invalidRowNums: bad } = validateImportRows(parsed);

      // DB pre-check: batch-query only the locally-valid rows
      const validParsed = parsed.filter((r) => !bad.has(r.rowNum));
      if (validParsed.length > 0) {
        try {
          const { duplicateEmails, duplicateUsernames } = await checkDuplicates(
            validParsed.map((r) => r.email),
            validParsed.map((r) => r.username)
          );
          const dupEmailSet    = new Set(duplicateEmails.map((e) => e.toLowerCase()));
          const dupUsernameSet = new Set(duplicateUsernames.map((u) => u.toLowerCase()));

          for (const row of validParsed) {
            const dbErrs: string[] = [];
            if (dupEmailSet.has(row.email.toLowerCase()))
              dbErrs.push("Email đã tồn tại trong hệ thống");
            if (dupUsernameSet.has(row.username.toLowerCase()))
              dbErrs.push("Tên đăng nhập đã tồn tại trong hệ thống");
            if (dbErrs.length > 0) {
              errors.push(`Dòng ${row.rowNum} (${row.fullName || "—"}): ${dbErrs.join("; ")}`);
              bad.add(row.rowNum);
            }
          }
        } catch {
          // If DB check fails, continue — conflicts will surface during createUser calls
        }
      }

      setAllRows(parsed);
      setRowErrors(errors);
      setInvalidRowNums(bad);
    } catch {
      setParseError("Không thể đọc file. Vui lòng kiểm tra đúng định dạng mẫu.");
    }
    setStatus("idle");
  }

  async function handleImport() {
    if (!validRows.length) return;
    setStatus("creating");
    setProgress({ current: 0, total: validRows.length });
    const errors: string[] = [];
    let success = 0;

    for (let i = 0; i < validRows.length; i++) {
      const row = validRows[i];
      try {
        await createUser({
          username: row.username,
          email: row.email,
          fullName: row.fullName,
          password: row.password || undefined,
          role: "STAFF",
          isActive: true,
          staffType: row.staffType && row.staffType !== "NULL" ? row.staffType : null,
          yearsOfExperience: row.yearsOfExperience ?? null,
        });
        success++;
      } catch (e: unknown) {
        const msg = (e as { response?: { data?: { message?: string } }; message?: string })
          ?.response?.data?.message ?? (e as Error)?.message ?? "Lỗi không xác định";
        errors.push(`Dòng ${row.rowNum} (${row.fullName}): ${msg}`);
      }
      setProgress({ current: i + 1, total: validRows.length });
    }

    setResults({ success, errors });
    setStatus("done");
    if (success > 0) onImported();
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-black/50" onClick={status === "creating" ? undefined : onClose} />
      <div className="relative z-10 flex w-full max-w-lg flex-col rounded-xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b px-5 py-4">
          <div className="flex items-center gap-2">
            <FileSpreadsheet className="h-5 w-5 text-emerald-600" />
            <h3 className="font-semibold text-gray-900">Thêm nhân viên bằng .xlsx</h3>
          </div>
          {status !== "creating" && (
            <button onClick={onClose} className="rounded p-1 text-gray-400 hover:bg-gray-100">
              <X className="h-4 w-4" />
            </button>
          )}
        </div>

        <div className="p-5 space-y-4">
          {/* Done state */}
          {status === "done" ? (
            <div className="space-y-3">
              <div className="flex items-center gap-2 rounded-lg bg-emerald-50 border border-emerald-200 px-4 py-3">
                <CheckCircle2 className="h-5 w-5 text-emerald-600 shrink-0" />
                <p className="text-sm font-medium text-emerald-700">
                  Đã tạo thành công <span className="font-bold">{results.success}</span> nhân viên
                </p>
              </div>
              {results.errors.length > 0 && (
                <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 space-y-1">
                  <div className="flex items-center gap-2">
                    <AlertCircle className="h-4 w-4 text-red-600 shrink-0" />
                    <p className="text-sm font-medium text-red-700">
                      {results.errors.length} dòng lỗi:
                    </p>
                  </div>
                  <ul className="ml-6 space-y-0.5">
                    {results.errors.map((e, i) => (
                      <li key={i} className="text-xs text-red-600">{e}</li>
                    ))}
                  </ul>
                </div>
              )}
              <button
                onClick={onClose}
                className="w-full rounded-md bg-gray-900 py-2 text-sm font-medium text-white hover:bg-gray-800"
              >
                Đóng
              </button>
            </div>
          ) : status === "creating" ? (
            /* Creating state */
            <div className="space-y-3 py-2">
              <p className="text-sm text-gray-600 text-center">
                Đang tạo nhân viên... {progress.current}/{progress.total}
              </p>
              <div className="h-2 w-full rounded-full bg-gray-100">
                <div
                  className="h-full rounded-full bg-emerald-500 transition-all duration-300"
                  style={{ width: `${progress.total > 0 ? Math.round(progress.current / progress.total * 100) : 0}%` }}
                />
              </div>
            </div>
          ) : (
            /* Idle / file picked state */
            <>
              {/* Drop zone */}
              <div
                onDragOver={(e) => { e.preventDefault(); setIsDragging(true); }}
                onDragLeave={() => setIsDragging(false)}
                onDrop={(e) => {
                  e.preventDefault();
                  setIsDragging(false);
                  const f = e.dataTransfer.files[0];
                  if (f) handleFile(f);
                }}
                onClick={() => fileInputRef.current?.click()}
                className={cn(
                  "flex cursor-pointer flex-col items-center justify-center gap-2 rounded-xl border-2 border-dashed p-8 transition-colors",
                  isDragging ? "border-emerald-400 bg-emerald-50" : "border-gray-200 bg-gray-50 hover:border-emerald-300 hover:bg-emerald-50/50"
                )}
              >
                <Upload className={cn("h-8 w-8", isDragging ? "text-emerald-500" : "text-gray-300")} />
                {file ? (
                  <p className="text-sm font-medium text-emerald-700">{file.name}</p>
                ) : (
                  <p className="text-sm text-gray-500">
                    Kéo thả file <span className="font-medium text-gray-700">.xlsx</span> vào đây hoặc{" "}
                    <span className="text-emerald-600 underline">nhấn để chọn</span>
                  </p>
                )}
                <input
                  ref={fileInputRef}
                  type="file"
                  accept=".xlsx"
                  className="hidden"
                  onChange={(e) => { const f = e.target.files?.[0]; if (f) handleFile(f); }}
                />
              </div>

              {parseError && (
                <p className="text-sm text-red-600 flex items-center gap-1">
                  <AlertCircle className="h-4 w-4 shrink-0" /> {parseError}
                </p>
              )}

              {allRows.length > 0 && (
                <div className="space-y-2">
                  {/* Summary counts */}
                  <div className="flex gap-2">
                    {validRows.length > 0 && (
                      <div className="flex-1 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2">
                        <p className="text-sm text-emerald-700">
                          <span className="font-bold">{validRows.length}</span> dòng hợp lệ
                        </p>
                        <p className="text-xs text-emerald-600">Sẽ được nhập vào hệ thống</p>
                      </div>
                    )}
                    {invalidRowNums.size > 0 && (
                      <div className="flex-1 rounded-lg border border-red-200 bg-red-50 px-3 py-2">
                        <p className="text-sm text-red-700">
                          <span className="font-bold">{invalidRowNums.size}</span> dòng lỗi
                        </p>
                        <p className="text-xs text-red-600">Sẽ bị bỏ qua</p>
                      </div>
                    )}
                  </div>

                  {/* Per-row validation errors */}
                  {rowErrors.length > 0 && (
                    <div className="max-h-40 overflow-y-auto rounded-lg border border-red-200 bg-red-50 px-3 py-2">
                      <div className="flex items-center gap-1.5 mb-1">
                        <AlertCircle className="h-3.5 w-3.5 text-red-600 shrink-0" />
                        <p className="text-xs font-medium text-red-700">Chi tiết lỗi:</p>
                      </div>
                      <ul className="space-y-0.5">
                        {rowErrors.map((e, i) => (
                          <li key={i} className="text-xs text-red-600">{e}</li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>
              )}

              <div className="flex gap-2">
                <button
                  onClick={onClose}
                  className="flex-1 rounded-md border border-gray-300 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50"
                >
                  Hủy
                </button>
                <button
                  disabled={validRows.length === 0 || status === "parsing"}
                  onClick={handleImport}
                  className="flex-1 rounded-md bg-emerald-600 py-2 text-sm font-medium text-white hover:bg-emerald-700 disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  {status === "parsing"
                    ? "Đang đọc..."
                    : validRows.length > 0
                    ? `Nhập ${validRows.length} dòng hợp lệ`
                    : "Nhập dữ liệu"}
                </button>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}

// ── Main page ─────────────────────────────────────────────────────────

export default function StaffPage() {
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const [search, setSearch] = useState("");
  const [staffTypeFilter, setStaffTypeFilter] = useState("");
  const [showImportModal, setShowImportModal] = useState(false);
  const [aiScheduleOpen, setAiScheduleOpen] = useState(false);

  // ── Query ──────────────────────────────────────────────────────────

  const { data: allUsers = [], isLoading, isError } = useQuery({
    queryKey: ["staff-all-users"],
    queryFn: getAllUsers,
  });

  // Filter to STAFF role only, then apply search + staffType filter
  const staffUsers = allUsers.filter((u) => u.role === "STAFF");

  const filtered = staffUsers.filter((u) => {
    const q = search.toLowerCase();
    const matchesSearch =
      !search ||
      (u.fullName ?? "").toLowerCase().includes(q) ||
      u.email.toLowerCase().includes(q) ||
      u.username.toLowerCase().includes(q);
    const matchesType =
      !staffTypeFilter || u.staffType === staffTypeFilter;
    return matchesSearch && matchesType;
  });

  // ── Mutations ──────────────────────────────────────────────────────

  const toggleActiveMutation = useMutation({
    mutationFn: ({ id, isActive }: { id: string; isActive: boolean }) =>
      isActive ? deactivateUser(id) : activateUser(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["staff-all-users"] });
    },
  });

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Danh sách nhân viên
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Quản lý thông tin và lịch nghỉ của toàn bộ nhân viên.
          </p>
        </div>
        <div className="flex items-center gap-2">
          {hasRole(["ADMIN", "MANAGER"]) && (
            <Button
              onClick={() => setAiScheduleOpen(true)}
              className="gap-2 bg-violet-600 hover:bg-violet-700 text-white"
            >
              <Sparkles className="h-4 w-4" />
              AI Tối ưu Lịch
            </Button>
          )}
          <Button
            variant="outline"
            className="gap-2"
            onClick={() => exportStaffList(filtered)}
          >
            <Download className="h-4 w-4" />
            Xuất danh sách
          </Button>
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                <Plus className="h-4 w-4" />
                Thêm nhân viên
                <ChevronDown className="h-3.5 w-3.5" />
              </Button>
            </DropdownMenuTrigger>
            <DropdownMenuContent align="end" className="w-56">
              <DropdownMenuItem asChild>
                <Link href="/staff/new">
                  <Pencil className="mr-2 h-4 w-4" />
                  Thêm nhân viên thủ công
                </Link>
              </DropdownMenuItem>
              <DropdownMenuItem onClick={() => setShowImportModal(true)}>
                <Upload className="mr-2 h-4 w-4" />
                Thêm nhân viên bằng .xlsx
              </DropdownMenuItem>
              <DropdownMenuItem onClick={downloadTemplate}>
                <FileSpreadsheet className="mr-2 h-4 w-4" />
                Mẫu file .xlsx thêm nhân viên
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        </div>
      </div>

      {/* Filters */}
      <Card>
        <CardContent className="p-4">
          <div className="flex flex-col gap-3 sm:flex-row">
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
              <Input
                placeholder="Tìm kiếm theo tên, email, username..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="pl-9"
              />
            </div>
            <select
              value={staffTypeFilter}
              onChange={(e) => setStaffTypeFilter(e.target.value)}
              className="h-10 rounded-md border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent sm:w-52"
            >
              <option value="">Tất cả loại nhân viên</option>
              {STAFF_TYPE_OPTIONS.map((o) => (
                <option key={o.value} value={o.value}>
                  {o.label}
                </option>
              ))}
            </select>
          </div>
        </CardContent>
      </Card>

      {/* Error */}
      {isError && (
        <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          Không thể tải danh sách nhân viên. Vui lòng thử lại sau.
        </div>
      )}

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {isLoading ? (
            <TableSkeleton />
          ) : filtered.length > 0 ? (
            <div className="overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-10">#</TableHead>
                    <TableHead>Họ &amp; Tên</TableHead>
                    <TableHead>Email</TableHead>
                    <TableHead className="text-center">Trạng thái</TableHead>
                    <TableHead>Loại nhân viên</TableHead>
                    <TableHead className="text-center">Kinh nghiệm</TableHead>
                    <TableHead>Đánh giá</TableHead>
                    <TableHead className="text-center">Lịch nghỉ</TableHead>
                    <TableHead className="text-center">Lịch làm việc</TableHead>
                    <TableHead className="w-16 text-center">Thao tác</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {filtered.map((u, idx) => (
                    <TableRow key={u.id}>
                      <TableCell className="text-gray-500">{idx + 1}</TableCell>

                      {/* Họ & Tên */}
                      <TableCell>
                        <div className="flex items-center gap-2.5">
                          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-rose-100 text-sm font-semibold text-rose-600">
                            {(u.fullName || u.username).charAt(0).toUpperCase()}
                          </div>
                          <div className="min-w-0">
                            <p className="truncate font-medium text-gray-900">
                              {u.fullName || u.username}
                            </p>
                            <p className="text-xs text-gray-500">
                              @{u.username}
                            </p>
                          </div>
                        </div>
                      </TableCell>

                      {/* Email */}
                      <TableCell className="max-w-[180px] truncate text-sm text-gray-600">
                        {u.email}
                      </TableCell>

                      {/* Trạng thái */}
                      <TableCell className="text-center">
                        <Badge variant={u.isActive ? "success" : "secondary"}>
                          {u.isActive ? "Hoạt động" : "Ngừng"}
                        </Badge>
                      </TableCell>

                      {/* Loại nhân viên */}
                      <TableCell>
                        {u.staffType ? (
                          <Badge className="bg-indigo-100 text-indigo-700 font-normal">
                            {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                          </Badge>
                        ) : (
                          <span className="text-gray-400 text-xs">—</span>
                        )}
                      </TableCell>

                      {/* Năm kinh nghiệm */}
                      <TableCell className="text-center text-sm text-gray-700">
                        {u.yearsOfExperience != null ? (
                          <span>{u.yearsOfExperience} năm</span>
                        ) : (
                          <span className="text-gray-400">—</span>
                        )}
                      </TableCell>

                      {/* Đánh giá */}
                      <TableCell>
                        <StarRating value={u.rating} />
                      </TableCell>

                      {/* Lịch nghỉ */}
                      <TableCell className="text-center">
                        <OffScheduleSummary user={u} />
                      </TableCell>

                      {/* Lịch làm việc */}
                      <TableCell className="text-center">
                        <WorkScheduleCell user={u} />
                      </TableCell>

                      {/* Thao tác */}
                      <TableCell className="text-center">
                        <DropdownMenu>
                          <DropdownMenuTrigger asChild>
                            <Button variant="ghost" size="icon">
                              <MoreHorizontal className="h-4 w-4" />
                            </Button>
                          </DropdownMenuTrigger>
                          <DropdownMenuContent align="end">
                            <DropdownMenuItem asChild>
                              <Link href={`/staff/${u.id}`}>
                                <Pencil className="mr-2 h-4 w-4" />
                                Xem / Chỉnh sửa
                              </Link>
                            </DropdownMenuItem>
                            <DropdownMenuItem
                              onClick={() =>
                                toggleActiveMutation.mutate({
                                  id: u.id,
                                  isActive: u.isActive,
                                })
                              }
                            >
                              {u.isActive ? (
                                <>
                                  <PowerOff className="mr-2 h-4 w-4" />
                                  Vô hiệu hóa
                                </>
                              ) : (
                                <>
                                  <Power className="mr-2 h-4 w-4" />
                                  Kích hoạt
                                </>
                              )}
                            </DropdownMenuItem>
                          </DropdownMenuContent>
                        </DropdownMenu>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          ) : (
            <div className="flex flex-col items-center justify-center py-16">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-gray-100">
                <Users className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {search || staffTypeFilter
                  ? "Không tìm thấy nhân viên nào"
                  : "Chưa có nhân viên nào"}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {search || staffTypeFilter
                  ? "Thử thay đổi bộ lọc tìm kiếm."
                  : "Bắt đầu bằng cách thêm nhân viên mới."}
              </p>
              {!search && !staffTypeFilter && (
                <Link href="/staff/new" className="mt-4">
                  <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                    <Plus className="h-4 w-4" />
                    Thêm nhân viên
                  </Button>
                </Link>
              )}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Stats footer */}
      {!isLoading && (
        <div className="flex items-center gap-2 text-sm text-gray-500">
          <Briefcase className="h-4 w-4" />
          <span>
            Tổng:{" "}
            <span className="font-medium text-gray-900">{staffUsers.length}</span>{" "}
            nhân viên
            {(search || staffTypeFilter) && filtered.length !== staffUsers.length && (
              <> — hiển thị{" "}
                <span className="font-medium text-gray-900">{filtered.length}</span>
              </>
            )}
          </span>
        </div>
      )}

      {/* Import modal */}
      {showImportModal && (
        <ImportXlsxModal
          onClose={() => setShowImportModal(false)}
          onImported={() => {
            queryClient.invalidateQueries({ queryKey: ["staff-all-users"] });
            setShowImportModal(false);
          }}
        />
      )}

      {/* GoatAI Staff Schedule Panel */}
      <GoatAIStaffSchedulePanel
        isOpen={aiScheduleOpen}
        onClose={() => setAiScheduleOpen(false)}
      />
    </div>
  );
}

// ── Table skeleton ────────────────────────────────────────────────────

function TableSkeleton() {
  return (
    <div className="p-4 space-y-3">
      {Array.from({ length: 6 }).map((_, i) => (
        <div key={i} className="flex items-center gap-4">
          <div className="h-4 w-6 animate-pulse rounded bg-gray-200" />
          <div className="flex items-center gap-2">
            <div className="h-8 w-8 animate-pulse rounded-full bg-gray-200" />
            <div className="space-y-1">
              <div className="h-4 w-28 animate-pulse rounded bg-gray-200" />
              <div className="h-3 w-16 animate-pulse rounded bg-gray-100" />
            </div>
          </div>
          <div className="h-4 w-36 animate-pulse rounded bg-gray-100 flex-1" />
          <div className="h-5 w-16 animate-pulse rounded-full bg-gray-100" />
          <div className="h-5 w-24 animate-pulse rounded-full bg-gray-100" />
          <div className="h-4 w-12 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-20 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-12 animate-pulse rounded bg-gray-100" />
        </div>
      ))}
    </div>
  );
}
