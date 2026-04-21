"use client";

import { useState, useMemo } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import {
  ChevronLeft,
  ChevronRight,
  ArrowLeft,
  CalendarDays,
  AlertCircle,
} from "lucide-react";

import { searchBookings } from "@/lib/api/bookings";
import { getActiveHalls } from "@/lib/api/halls";
import { getAllUsers } from "@/lib/api/users";
import { formatCurrency } from "@/lib/formatters";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";

import type { BookingResponse, BookingStatus } from "@/types";
import type { UserResponse } from "@/types";

// ── Constants ──────────────────────────────────────────────────────────

const MONTH_NAMES_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];
const DAY_NAMES_VI = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];

const STATUS_CONFIG: Record<
  BookingStatus,
  { label: string; color: string; bg: string; ring: string }
> = {
  PENDING:   { label: "Chờ xác nhận", color: "text-amber-700", bg: "bg-amber-50",  ring: "ring-amber-300" },
  CONFIRMED: { label: "Đã xác nhận",  color: "text-blue-700",  bg: "bg-blue-50",   ring: "ring-blue-300"  },
  COMPLETED: { label: "Hoàn thành",   color: "text-green-700", bg: "bg-green-50",  ring: "ring-green-300" },
  CANCELLED: { label: "Đã hủy",       color: "text-gray-500",  bg: "bg-gray-50",   ring: "ring-gray-200"  },
};

const STATUS_SORT_ORDER: Record<BookingStatus, number> = {
  CONFIRMED: 0, PENDING: 1, COMPLETED: 2, CANCELLED: 3,
};

type SortMode = "" | "status" | "price-high" | "price-low" | "ratio-w" | "ratio-s" | "ratio-a";

// ── Ratio computation ──────────────────────────────────────────────────

interface BookingRatios {
  /** 4.1.1.2.1 — WAITSTAFF: 100% when tableCount ≤ 3 × waitstaffAssigned */
  waitstaff: number;
  /** 4.1.1.2.2 — RUNNER / RECEPTIONIST / PG_PB: 100% when each type has ≥ 2 */
  support: number;
  /** 4.1.1.2.3 — Food & Service assignment: 100% when every item has ≥ 1 staff */
  assignment: number;
}

function computeRatios(
  booking: BookingResponse,
  userMap: Map<string, UserResponse>
): BookingRatios {
  const foods = booking.foods ?? [];
  const services = booking.services ?? [];

  // Collect all unique assigned staff IDs across foods + services
  const allIds = new Set<string>();
  for (const f of foods) for (const id of f.assignedStaffIds ?? []) allIds.add(id);
  for (const s of services) for (const id of s.assignedStaffIds ?? []) allIds.add(id);

  let waitstaffCount = 0, runnerCount = 0, receptionistCount = 0, pgpbCount = 0;
  for (const id of allIds) {
    switch (userMap.get(id)?.staffType) {
      case "WAITSTAFF":    waitstaffCount++;    break;
      case "RUNNER":       runnerCount++;       break;
      case "RECEPTIONIST": receptionistCount++; break;
      case "PG_PB":        pgpbCount++;         break;
    }
  }

  // 4.1.1.2.1: 100% when n ≤ 3m  →  ratio = min(3m/n, 1)
  const n = booking.tableCount;
  const waitstaff = n > 0 ? Math.min((3 * waitstaffCount) / n, 1) : 0;

  // 4.1.1.2.2: 100% when each type has ≥ 2  →  average of 3 sub-ratios
  const support =
    (Math.min(runnerCount / 2, 1) +
      Math.min(receptionistCount / 2, 1) +
      Math.min(pgpbCount / 2, 1)) /
    3;

  // 4.1.1.2.3: 100% when every food/service item has ≥ 1 assigned staff
  const totalItems = foods.length + services.length;
  const assignedItems =
    foods.filter((f) => (f.assignedStaffIds?.length ?? 0) > 0).length +
    services.filter((s) => (s.assignedStaffIds?.length ?? 0) > 0).length;
  const assignment = totalItems > 0 ? assignedItems / totalItems : 0;

  return { waitstaff, support, assignment };
}

// ── Ratio visual helpers ───────────────────────────────────────────────

function ratioSquareColor(r: number) {
  if (r >= 1)   return "bg-green-500";
  if (r >= 0.5) return "bg-yellow-400";
  if (r > 0)    return "bg-orange-400";
  return "bg-red-400";
}

function ratioDotColor(r: number) {
  if (r >= 1)   return "text-green-600";
  if (r >= 0.5) return "text-yellow-600";
  return "text-red-500";
}

function pct(r: number) {
  return `${Math.round(r * 100)}%`;
}

// ── Inline ratio row (for detail panel) ────────────────────────────────

function RatioRow({
  label,
  value,
  tooltip,
}: {
  label: string;
  value: number;
  tooltip?: string;
}) {
  return (
    <div className="flex items-center gap-1.5" title={tooltip}>
      <span className={cn("h-1.5 w-1.5 rounded-full shrink-0", ratioSquareColor(value))} />
      <span className="text-[10px] text-gray-500 flex-1">{label}</span>
      <span className={cn("text-[10px] font-semibold tabular-nums", ratioDotColor(value))}>
        {pct(value)}
      </span>
    </div>
  );
}

// ── Booking bar (calendar cell) ────────────────────────────────────────

function BookingBar({
  booking,
  hallColor,
  ratios,
  onClick,
}: {
  booking: BookingResponse;
  hallColor: string;
  ratios: BookingRatios;
  onClick: () => void;
}) {
  const cfg = STATUS_CONFIG[booking.status];
  const shiftLabel = booking.shift === "MORNING" ? "S" : "T";

  return (
    <button
      type="button"
      onClick={(e) => {
        e.stopPropagation();
        onClick();
      }}
      title={[
        booking.coupleDisplayName,
        `Phục vụ: ${pct(ratios.waitstaff)}`,
        `Hỗ trợ: ${pct(ratios.support)}`,
        `Phân công: ${pct(ratios.assignment)}`,
      ].join(" | ")}
      className="w-full text-left rounded px-1.5 py-0.5 text-[10px] leading-tight hover:opacity-90 transition-opacity flex items-center gap-1 min-w-0"
      style={{
        backgroundColor: hallColor + "22",
        borderLeft: `2.5px solid ${hallColor}`,
      }}
    >
      {/* Shift letter */}
      <span className={cn("shrink-0 font-bold text-[9px]", cfg.color)}>
        {shiftLabel}
      </span>

      {/* Couple name */}
      <span className="truncate font-medium text-gray-800 flex-1">
        {booking.coupleDisplayName}
      </span>

      {/* 3 ratio squares: W · R/L/P · A */}
      <div className="flex items-center gap-0.5 shrink-0">
        <span className={cn("h-2 w-2 rounded-sm", ratioSquareColor(ratios.waitstaff))} />
        <span className={cn("h-2 w-2 rounded-sm", ratioSquareColor(ratios.support))} />
        <span className={cn("h-2 w-2 rounded-sm", ratioSquareColor(ratios.assignment))} />
      </div>
    </button>
  );
}

// ── Day detail panel ───────────────────────────────────────────────────

function DayDetailPanel({
  dateStr,
  bookings,
  hallColors,
  ratiosMap,
  onClose,
  onNavigate,
}: {
  dateStr: string;
  bookings: BookingResponse[];
  hallColors: Map<string, string>;
  ratiosMap: Map<string, BookingRatios>;
  onClose: () => void;
  onNavigate: (id: string) => void;
}) {
  const date = new Date(dateStr + "T00:00:00");
  const dateDisplay = date.toLocaleDateString("vi-VN", {
    weekday: "long",
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  });

  return (
    <Card>
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between">
          <div>
            <CardTitle className="text-sm font-semibold capitalize">
              {dateDisplay}
            </CardTitle>
            <p className="text-xs text-gray-500 mt-0.5">{bookings.length} tiệc</p>
          </div>
          <button
            onClick={onClose}
            className="rounded p-0.5 text-gray-400 hover:bg-gray-100 hover:text-gray-600 text-xs"
          >
            ✕
          </button>
        </div>
      </CardHeader>

      <CardContent className="space-y-2 pt-0 max-h-[70vh] overflow-y-auto">
        {bookings.length === 0 ? (
          <p className="text-sm text-gray-400 py-2">
            Không có tiệc nào trong ngày này.
          </p>
        ) : (
          bookings.map((b) => {
            const color = hallColors.get(b.hallId) ?? "#9ca3af";
            const cfg = STATUS_CONFIG[b.status];
            const ratios = ratiosMap.get(b.id) ?? {
              waitstaff: 0,
              support: 0,
              assignment: 0,
            };

            return (
              <div
                key={b.id}
                className="rounded-lg border border-gray-100 overflow-hidden"
                style={{ borderLeftColor: color, borderLeftWidth: 3 }}
              >
                <div className="p-2.5 space-y-1.5">
                  {/* Code + shift */}
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-mono text-gray-500">
                      {b.code}
                    </span>
                    <Badge
                      className={cn(
                        "text-[10px] px-1.5 py-0 h-4",
                        cfg.bg,
                        cfg.color
                      )}
                    >
                      {b.shift === "MORNING" ? "Ca sáng" : "Ca tối"}
                    </Badge>
                  </div>

                  {/* Couple */}
                  <p className="text-sm font-semibold text-gray-900 leading-none">
                    {b.coupleDisplayName}
                  </p>

                  {/* Hall */}
                  <p className="text-xs text-gray-500">{b.hallName}</p>

                  {/* 3 ratio rows */}
                  <div className="bg-gray-50 rounded-md px-2 py-1.5 space-y-1">
                    <RatioRow
                      label="Phục vụ bàn (WAITSTAFF)"
                      value={ratios.waitstaff}
                      tooltip={`100% khi số bàn ≤ 3 × số WAITSTAFF được gán. Hiện tại: ${b.tableCount} bàn`}
                    />
                    <RatioRow
                      label="Hỗ trợ (RUNNER / Lễ tân / PG_PB)"
                      value={ratios.support}
                      tooltip="100% khi mỗi loại (RUNNER, Lễ tân, PG/PB) có ≥ 2 người"
                    />
                    <RatioRow
                      label="Phân công món & dịch vụ"
                      value={ratios.assignment}
                      tooltip="100% khi mỗi món ăn và dịch vụ đều có người thực hiện"
                    />
                  </div>

                  {/* Items count */}
                  <div className="flex items-center gap-3 text-[11px] text-gray-500">
                    <span>
                      {(b.foods ?? []).length > 0
                        ? `${(b.foods ?? []).length} món`
                        : "Chưa có thực đơn"}
                    </span>
                    <span>
                      {(b.services ?? []).length > 0
                        ? `${(b.services ?? []).length} DV`
                        : "Chưa có DV"}
                    </span>
                    <span>{b.tableCount} bàn</span>
                  </div>

                  {/* Status + amount */}
                  <div className="flex items-center justify-between pt-1 border-t border-gray-50">
                    <Badge
                      className={cn(
                        "text-[10px] px-1.5 py-0 h-4",
                        cfg.bg,
                        cfg.color
                      )}
                    >
                      {cfg.label}
                    </Badge>
                    <span className="text-xs font-medium text-gray-700">
                      {formatCurrency(b.totalAmount)}
                    </span>
                  </div>

                  {/* Navigate */}
                  <button
                    onClick={() => onNavigate(b.id)}
                    className="w-full text-center text-[11px] text-rose-600 hover:underline pt-0.5"
                  >
                    Xem chi tiết →
                  </button>
                </div>
              </div>
            );
          })
        )}
      </CardContent>
    </Card>
  );
}

// ── Stats panel ────────────────────────────────────────────────────────

function StatsPanel({
  bookings,
  viewYear,
  viewMonth,
  ratiosMap,
}: {
  bookings: BookingResponse[];
  viewYear: number;
  viewMonth: number;
  ratiosMap: Map<string, BookingRatios>;
}) {
  const stats = useMemo(() => {
    const counts: Partial<Record<BookingStatus, number>> = {};
    let totalRevenue = 0,
      confirmedRevenue = 0,
      sumW = 0,
      sumS = 0,
      sumA = 0;

    for (const b of bookings) {
      counts[b.status] = (counts[b.status] ?? 0) + 1;
      totalRevenue += b.totalAmount;
      if (b.status === "CONFIRMED" || b.status === "COMPLETED")
        confirmedRevenue += b.totalAmount;
      const r = ratiosMap.get(b.id);
      if (r) {
        sumW += r.waitstaff;
        sumS += r.support;
        sumA += r.assignment;
      }
    }

    const n = bookings.length;
    return {
      counts,
      totalRevenue,
      confirmedRevenue,
      total: n,
      avgW: n > 0 ? sumW / n : 0,
      avgS: n > 0 ? sumS / n : 0,
      avgA: n > 0 ? sumA / n : 0,
    };
  }, [bookings, ratiosMap]);

  return (
    <Card>
      <CardHeader className="pb-2">
        <CardTitle className="text-sm font-semibold">
          Tổng quan — {MONTH_NAMES_VI[viewMonth]} {viewYear}
        </CardTitle>
      </CardHeader>
      <CardContent className="space-y-3 pt-0">
        {/* Total */}
        <div className="flex items-center justify-between text-sm">
          <span className="text-gray-500">Tổng tiệc</span>
          <span className="font-bold text-gray-900 text-lg">{stats.total}</span>
        </div>

        {/* Status breakdown */}
        <div className="space-y-1.5">
          {(
            ["CONFIRMED", "PENDING", "COMPLETED", "CANCELLED"] as BookingStatus[]
          ).map((status) => {
            const count = stats.counts[status] ?? 0;
            const cfg = STATUS_CONFIG[status];
            return (
              <div
                key={status}
                className="flex items-center justify-between text-xs"
              >
                <div className="flex items-center gap-1.5">
                  <span
                    className={cn(
                      "h-2 w-2 rounded-full",
                      status === "CONFIRMED" && "bg-blue-500",
                      status === "PENDING" && "bg-amber-400",
                      status === "COMPLETED" && "bg-green-500",
                      status === "CANCELLED" && "bg-gray-300"
                    )}
                  />
                  <span className="text-gray-600">{cfg.label}</span>
                </div>
                <span className={cn("font-medium", cfg.color)}>{count}</span>
              </div>
            );
          })}
        </div>

        {/* Revenue */}
        <div className="border-t border-gray-100 pt-2 space-y-1.5">
          <div className="flex items-center justify-between text-xs">
            <span className="text-gray-500">Doanh thu dự kiến</span>
            <span className="font-medium text-gray-800 text-right">
              {formatCurrency(stats.totalRevenue)}
            </span>
          </div>
          <div className="flex items-center justify-between text-xs">
            <span className="text-gray-500">Đã xác nhận / HT</span>
            <span className="font-medium text-green-700 text-right">
              {formatCurrency(stats.confirmedRevenue)}
            </span>
          </div>
        </div>

        {/* Average ratios */}
        {stats.total > 0 && (
          <div className="border-t border-gray-100 pt-2 space-y-1.5">
            <p className="text-[10px] font-semibold text-gray-500 uppercase tracking-wide mb-1">
              Tỷ lệ TB cả tháng
            </p>
            <RatioRow label="Phục vụ bàn" value={stats.avgW} />
            <RatioRow label="Hỗ trợ" value={stats.avgS} />
            <RatioRow label="Phân công" value={stats.avgA} />
          </div>
        )}

        {/* Legend */}
        <div className="border-t border-gray-100 pt-2">
          <p className="text-[10px] font-semibold text-gray-500 mb-1.5 uppercase tracking-wide">
            Chú thích ô màu tỷ lệ
          </p>
          <div className="space-y-1 text-[11px] text-gray-500">
            <div className="flex items-center gap-1.5">
              <span className="h-2 w-2 rounded-sm bg-green-500" />
              100%
            </div>
            <div className="flex items-center gap-1.5">
              <span className="h-2 w-2 rounded-sm bg-yellow-400" />
              50 – 99%
            </div>
            <div className="flex items-center gap-1.5">
              <span className="h-2 w-2 rounded-sm bg-orange-400" />
              1 – 49%
            </div>
            <div className="flex items-center gap-1.5">
              <span className="h-2 w-2 rounded-sm bg-red-400" />
              0%
            </div>
          </div>
          <p className="mt-2 text-[10px] text-gray-400 leading-relaxed">
            3 ô = Phục vụ · Hỗ trợ · Phân công
          </p>
        </div>
      </CardContent>
    </Card>
  );
}

// ── Main page ──────────────────────────────────────────────────────────

export default function BookingCalendarPage() {
  const router = useRouter();
  const today = new Date();

  const [viewYear, setViewYear] = useState(today.getFullYear());
  const [viewMonth, setViewMonth] = useState(today.getMonth());
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<BookingStatus | "">("");
  const [hallFilter, setHallFilter] = useState("");
  const [sortMode, setSortMode] = useState<SortMode>("");

  // ── Queries ────────────────────────────────────────────────────────

  const bookingsQuery = useQuery({
    queryKey: ["bookings", "calendar-all"],
    queryFn: () => searchBookings(undefined, 0, 500),
  });

  const hallsQuery = useQuery({
    queryKey: ["halls", "active"],
    queryFn: getActiveHalls,
  });

  const usersQuery = useQuery({
    queryKey: ["staff-all-users"],
    queryFn: getAllUsers,
  });

  const halls = hallsQuery.data ?? [];
  const allBookings = bookingsQuery.data?.content ?? [];
  const allUsers = usersQuery.data ?? [];

  // ── Derived maps ────────────────────────────────────────────────────

  const [savedColors] = useState<Record<string, string>>(() => {
    if (typeof window === "undefined") return {};
    try {
      const stored = localStorage.getItem("hall-border-colors");
      return stored ? JSON.parse(stored) : {};
    } catch {
      return {};
    }
  });

  const hallColorMap = useMemo(() => {
    const map = new Map<string, string>();
    for (const h of halls)
      map.set(h.id, savedColors[h.id] ?? h.borderColor ?? "#9ca3af");
    return map;
  }, [halls, savedColors]);

  const userMap = useMemo(
    () => new Map(allUsers.map((u) => [u.id, u])),
    [allUsers]
  );

  const ratiosMap = useMemo(() => {
    const map = new Map<string, BookingRatios>();
    for (const b of allBookings) map.set(b.id, computeRatios(b, userMap));
    return map;
  }, [allBookings, userMap]);

  // ── Filtered + sorted month bookings ────────────────────────────────

  const monthBookings = useMemo(() => {
    let list = allBookings.filter((b) => {
      const d = new Date(b.weddingDate);
      const inMonth =
        d.getFullYear() === viewYear && d.getMonth() === viewMonth;
      const matchStatus = !statusFilter || b.status === statusFilter;
      const matchHall = !hallFilter || b.hallId === hallFilter;
      return inMonth && matchStatus && matchHall;
    });

    switch (sortMode) {
      case "status":
        list = [...list].sort(
          (a, b) => STATUS_SORT_ORDER[a.status] - STATUS_SORT_ORDER[b.status]
        );
        break;
      case "price-high":
        list = [...list].sort((a, b) => b.totalAmount - a.totalAmount);
        break;
      case "price-low":
        list = [...list].sort((a, b) => a.totalAmount - b.totalAmount);
        break;
      case "ratio-w":
        list = [...list].sort(
          (a, b) =>
            (ratiosMap.get(a.id)?.waitstaff ?? 0) -
            (ratiosMap.get(b.id)?.waitstaff ?? 0)
        );
        break;
      case "ratio-s":
        list = [...list].sort(
          (a, b) =>
            (ratiosMap.get(a.id)?.support ?? 0) -
            (ratiosMap.get(b.id)?.support ?? 0)
        );
        break;
      case "ratio-a":
        list = [...list].sort(
          (a, b) =>
            (ratiosMap.get(a.id)?.assignment ?? 0) -
            (ratiosMap.get(b.id)?.assignment ?? 0)
        );
        break;
    }

    return list;
  }, [allBookings, viewYear, viewMonth, statusFilter, hallFilter, sortMode, ratiosMap]);

  const bookingsByDate = useMemo(() => {
    const map = new Map<string, BookingResponse[]>();
    for (const b of monthBookings) {
      const arr = map.get(b.weddingDate) ?? [];
      arr.push(b);
      map.set(b.weddingDate, arr);
    }
    return map;
  }, [monthBookings]);

  // ── Calendar geometry ──────────────────────────────────────────────

  const firstDay = new Date(viewYear, viewMonth, 1);
  const startOffset = (firstDay.getDay() + 6) % 7; // Mon = 0
  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
  const totalCells = Math.ceil((startOffset + daysInMonth) / 7) * 7;
  const todayStr = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;

  // ── Handlers ──────────────────────────────────────────────────────

  function prevMonth() {
    if (viewMonth === 0) { setViewMonth(11); setViewYear((y) => y - 1); }
    else setViewMonth((m) => m - 1);
    setSelectedDate(null);
  }

  function nextMonth() {
    if (viewMonth === 11) { setViewMonth(0); setViewYear((y) => y + 1); }
    else setViewMonth((m) => m + 1);
    setSelectedDate(null);
  }

  function goToday() {
    setViewYear(today.getFullYear());
    setViewMonth(today.getMonth());
    setSelectedDate(null);
  }

  const selectedBookings = selectedDate
    ? (bookingsByDate.get(selectedDate) ?? [])
    : [];

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-4">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <Link href="/bookings">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <div>
            <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2">
              <CalendarDays className="h-6 w-6 text-rose-600" />
              Lịch đặt tiệc
            </h1>
            <p className="mt-0.5 text-sm text-gray-500">
              Xem toàn bộ lịch cưới theo tháng.
            </p>
          </div>
        </div>
        <Link href="/bookings/new">
          <Button className="bg-rose-600 hover:bg-rose-700 gap-2">
            + Đặt tiệc mới
          </Button>
        </Link>
      </div>

      {/* Error */}
      {bookingsQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải dữ liệu đặt tiệc. Vui lòng thử lại.
        </div>
      )}

      {/* ── Filter bar (4.1.1.4) ─────────────────────────────────────── */}
      <Card>
        <CardContent className="p-3">
          <div className="flex flex-wrap items-center gap-2">
            {/* Status filter chips */}
            <div className="flex items-center gap-1 flex-wrap">
              <button
                onClick={() => setStatusFilter("")}
                className={cn(
                  "rounded-full px-3 py-1 text-xs font-medium transition-colors",
                  !statusFilter
                    ? "bg-gray-900 text-white"
                    : "bg-gray-100 text-gray-600 hover:bg-gray-200"
                )}
              >
                Tất cả
              </button>
              {(
                ["CONFIRMED", "PENDING", "COMPLETED", "CANCELLED"] as BookingStatus[]
              ).map((s) => {
                const cfg = STATUS_CONFIG[s];
                return (
                  <button
                    key={s}
                    onClick={() =>
                      setStatusFilter((prev) => (prev === s ? "" : s))
                    }
                    className={cn(
                      "rounded-full px-3 py-1 text-xs font-medium transition-colors",
                      statusFilter === s
                        ? cn(cfg.bg, cfg.color, "ring-1", cfg.ring)
                        : "bg-gray-100 text-gray-600 hover:bg-gray-200"
                    )}
                  >
                    {cfg.label}
                  </button>
                );
              })}
            </div>

            <div className="h-4 w-px bg-gray-200 mx-1" />

            {/* Sort dropdown */}
            <select
              value={sortMode}
              onChange={(e) => setSortMode(e.target.value as SortMode)}
              className="h-7 rounded-md border border-gray-300 bg-white px-2 text-xs focus:outline-none focus:ring-1 focus:ring-blue-500"
            >
              <option value="">Sắp xếp: Mặc định</option>
              <option value="status">Ưu tiên: Đã xác nhận trước</option>
              <option value="price-high">Giá: Cao → Thấp</option>
              <option value="price-low">Giá: Thấp → Cao</option>
              <option value="ratio-w">Tỷ lệ Phục vụ: Thấp nhất trước</option>
              <option value="ratio-s">Tỷ lệ Hỗ trợ: Thấp nhất trước</option>
              <option value="ratio-a">Tỷ lệ Phân công: Thấp nhất trước</option>
            </select>

            {/* Hall filter */}
            <select
              value={hallFilter}
              onChange={(e) => setHallFilter(e.target.value)}
              className="h-7 rounded-md border border-gray-300 bg-white px-2 text-xs focus:outline-none focus:ring-1 focus:ring-blue-500"
            >
              <option value="">Tất cả sảnh</option>
              {halls.map((h) => (
                <option key={h.id} value={h.id}>
                  {h.name}
                </option>
              ))}
            </select>

            <div className="ml-auto">
              <button
                onClick={goToday}
                className="text-xs text-blue-600 hover:underline"
              >
                Hôm nay
              </button>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* Main layout */}
      <div className="flex gap-4 items-start">
        {/* Calendar grid */}
        <div className="flex-1 min-w-0">
          <Card>
            <CardContent className="p-3">
              {/* Month navigation */}
              <div className="flex items-center justify-between mb-3">
                <button
                  onClick={prevMonth}
                  className="rounded-md p-1.5 hover:bg-gray-100 text-gray-600 transition-colors"
                >
                  <ChevronLeft className="h-5 w-5" />
                </button>
                <h2 className="text-base font-semibold text-gray-900">
                  {MONTH_NAMES_VI[viewMonth]} {viewYear}
                </h2>
                <button
                  onClick={nextMonth}
                  className="rounded-md p-1.5 hover:bg-gray-100 text-gray-600 transition-colors"
                >
                  <ChevronRight className="h-5 w-5" />
                </button>
              </div>

              {/* Day headers */}
              <div className="grid grid-cols-7 gap-0.5 mb-1">
                {DAY_NAMES_VI.map((d) => (
                  <div
                    key={d}
                    className="text-center text-[11px] font-semibold text-gray-400 py-1"
                  >
                    {d}
                  </div>
                ))}
              </div>

              {/* Loading skeleton */}
              {bookingsQuery.isLoading ? (
                <div className="grid grid-cols-7 gap-0.5">
                  {Array.from({ length: 35 }).map((_, i) => (
                    <div
                      key={i}
                      className="h-24 animate-pulse rounded-md bg-gray-100"
                    />
                  ))}
                </div>
              ) : (
                /* Day cells */
                <div className="grid grid-cols-7 gap-0.5">
                  {Array.from({ length: totalCells }).map((_, i) => {
                    const dayNum = i - startOffset + 1;
                    if (dayNum < 1 || dayNum > daysInMonth) {
                      return (
                        <div
                          key={i}
                          className="h-24 rounded-md bg-gray-50/50"
                        />
                      );
                    }

                    const dateStr = `${viewYear}-${String(viewMonth + 1).padStart(2, "0")}-${String(dayNum).padStart(2, "0")}`;
                    const isToday = dateStr === todayStr;
                    const isSelected = dateStr === selectedDate;
                    const dayBookings = bookingsByDate.get(dateStr) ?? [];

                    return (
                      <div
                        key={i}
                        onClick={() =>
                          setSelectedDate(isSelected ? null : dateStr)
                        }
                        className={cn(
                          "min-h-24 rounded-md border p-1 cursor-pointer transition-all flex flex-col gap-0.5",
                          // 4.1.1.3 — today highlight (pink)
                          isToday && "bg-pink-50 border-pink-200",
                          isSelected &&
                            "border-rose-400 ring-1 ring-rose-300 bg-rose-50",
                          !isToday &&
                            !isSelected &&
                            "border-gray-100 hover:border-gray-300 hover:bg-gray-50"
                        )}
                      >
                        {/* Day number */}
                        <div
                          className={cn(
                            "text-xs font-medium leading-none mb-0.5",
                            isToday
                              ? "text-pink-700 font-bold"
                              : "text-gray-600"
                          )}
                        >
                          {dayNum}
                          {isToday && (
                            <span className="ml-1 text-[9px] text-pink-500">
                              Hôm nay
                            </span>
                          )}
                        </div>

                        {/* 4.1.1.2 — Booking bars with hall border color + 3 ratio squares */}
                        <div className="space-y-0.5">
                          {dayBookings.slice(0, 3).map((b) => (
                            <BookingBar
                              key={b.id}
                              booking={b}
                              hallColor={
                                hallColorMap.get(b.hallId) ?? "#9ca3af"
                              }
                              ratios={
                                ratiosMap.get(b.id) ?? {
                                  waitstaff: 0,
                                  support: 0,
                                  assignment: 0,
                                }
                              }
                              onClick={() => setSelectedDate(dateStr)}
                            />
                          ))}
                          {dayBookings.length > 3 && (
                            <div className="text-[9px] text-gray-400 pl-1">
                              +{dayBookings.length - 3} thêm
                            </div>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </CardContent>
          </Card>
        </div>

        {/* Right panel */}
        <div className="w-64 shrink-0 space-y-3 sticky top-4">
          {selectedDate ? (
            <DayDetailPanel
              dateStr={selectedDate}
              bookings={selectedBookings}
              hallColors={hallColorMap}
              ratiosMap={ratiosMap}
              onClose={() => setSelectedDate(null)}
              onNavigate={(id) => router.push(`/bookings/${id}`)}
            />
          ) : (
            <StatsPanel
              bookings={monthBookings}
              viewYear={viewYear}
              viewMonth={viewMonth}
              ratiosMap={ratiosMap}
            />
          )}
        </div>
      </div>
    </div>
  );
}
