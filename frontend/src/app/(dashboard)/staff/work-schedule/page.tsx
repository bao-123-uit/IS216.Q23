"use client";

import { useState, useMemo, useRef, useEffect, useCallback } from "react";
import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import {
  ChevronLeft,
  ChevronRight,
  CalendarDays,
  Sun,
  Moon,
  Users,
  X,
  UserCheck,
  Building2,
} from "lucide-react";

import { getAllUsers } from "@/lib/api/users";
import { getBookingsByMonth } from "@/lib/api/bookings";
import { cn } from "@/lib/utils";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { formatDate } from "@/lib/formatters";
import type { UserResponse, ShiftType } from "@/types";
import type { BookingResponse } from "@/types";

// ── Constants ─────────────────────────────────────────────────────────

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

const WEEKDAYS = ["CN", "T2", "T3", "T4", "T5", "T6", "T7"];

const MONTHS_SHORT = [
  "Th.1", "Th.2", "Th.3", "Th.4", "Th.5", "Th.6",
  "Th.7", "Th.8", "Th.9", "Th.10", "Th.11", "Th.12",
];

const MONTHS_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];

// Deterministic hall dot colors derived from hallTypeCode
const HALL_TYPE_DOT_COLORS: Record<string, string> = {
  A: "border-rose-500",
  B: "border-blue-500",
  C: "border-emerald-500",
  D: "border-purple-500",
  E: "border-orange-400",
};

function hallDotColor(hallTypeCode: string): string {
  return HALL_TYPE_DOT_COLORS[hallTypeCode?.toUpperCase()] ?? "border-gray-400";
}

const STATUS_STYLES: Record<string, string> = {
  PENDING: "bg-yellow-100 text-yellow-700",
  CONFIRMED: "bg-blue-100 text-blue-700",
  COMPLETED: "bg-green-100 text-green-700",
  CANCELLED: "bg-gray-100 text-gray-500",
};

// ── Helpers ───────────────────────────────────────────────────────────

function toDateStr(year: number, month: number, day: number): string {
  return `${year}-${String(month + 1).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
}

function getDaysInMonth(year: number, month: number): number {
  return new Date(year, month + 1, 0).getDate();
}

function getFirstDayOfMonth(year: number, month: number): number {
  return new Date(year, month, 1).getDay();
}

/** Returns true if the user has an off-schedule entry for date+shift */
function isOff(user: UserResponse, date: string, shift: ShiftType): boolean {
  return user.offSchedules?.some((e) => e.date === date && e.shift === shift) ?? false;
}

/** Collect all unique assigned staff IDs from a booking */
function collectAssignedStaffIds(booking: BookingResponse): Set<string> {
  return new Set<string>([
    ...(booking.hallAssignedStaffIds ?? []),
    ...booking.foods.flatMap((f) => f.assignedStaffIds ?? []),
    ...booking.services.flatMap((s) => s.assignedStaffIds ?? []),
  ]);
}

/** Returns the staff members assigned to a booking who are NOT on leave that day/shift */
function getWorkingStaffForBooking(
  booking: BookingResponse,
  staffMap: Map<string, UserResponse>,
  date: string,
  shift: ShiftType
): UserResponse[] {
  const assignedIds = collectAssignedStaffIds(booking);
  return Array.from(assignedIds)
    .map((id) => staffMap.get(id))
    .filter((u): u is UserResponse => !!u && !isOff(u, date, shift));
}

// ── Fixed popover ─────────────────────────────────────────────────────

const POPOVER_WIDTH = 340;
const POPOVER_ESTIMATED_HEIGHT = 440;

interface PopoverAnchor {
  date: string;
  top: number;
  left: number;
  openUpward: boolean;
}

interface DayPopoverProps {
  anchor: PopoverAnchor;
  bookings: BookingResponse[];
  staffMap: Map<string, UserResponse>;
  onClose: () => void;
}

function DayPopover({ anchor, bookings, staffMap, onClose }: DayPopoverProps) {
  const [activeShift, setActiveShift] = useState<ShiftType | null>(null);

  const morningBookings = bookings.filter((b) => b.shift === "MORNING");
  const eveningBookings = bookings.filter((b) => b.shift === "EVENING");

  const style: React.CSSProperties = {
    position: "fixed",
    width: POPOVER_WIDTH,
    left: anchor.left,
    zIndex: 9999,
    ...(anchor.openUpward
      ? { bottom: `calc(100vh - ${anchor.top}px + 4px)` }
      : { top: anchor.top + 4 }),
  };

  const dateLabel = new Date(anchor.date + "T00:00:00").toLocaleDateString(
    "vi-VN",
    { weekday: "long", year: "numeric", month: "long", day: "numeric" }
  );

  return (
    <>
      <div className="fixed inset-0 z-[9998]" onClick={onClose} />
      <div
        style={style}
        className="rounded-xl border border-gray-200 bg-white shadow-2xl overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between border-b border-gray-100 bg-gray-50 px-3 py-2.5">
          <p className="text-xs font-semibold text-gray-700 capitalize">
            {dateLabel}
          </p>
          <button
            onClick={onClose}
            className="rounded p-0.5 text-gray-400 hover:bg-gray-200 hover:text-gray-600"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </div>

        {/* Shift tabs */}
        <div className="flex border-b border-gray-100">
          {(["MORNING", "EVENING"] as ShiftType[]).map((shift) => {
            const bks = shift === "MORNING" ? morningBookings : eveningBookings;
            const isActive = activeShift === shift;
            return (
              <button
                key={shift}
                onClick={() => setActiveShift(isActive ? null : shift)}
                className={cn(
                  "flex flex-1 items-center justify-center gap-1.5 px-3 py-2 text-xs font-medium transition-colors",
                  isActive
                    ? shift === "MORNING"
                      ? "bg-amber-50 text-amber-700 border-b-2 border-amber-500"
                      : "bg-indigo-50 text-indigo-700 border-b-2 border-indigo-500"
                    : "text-gray-500 hover:bg-gray-50"
                )}
              >
                {shift === "MORNING" ? (
                  <Sun className="h-3 w-3" />
                ) : (
                  <Moon className="h-3 w-3" />
                )}
                {shift === "MORNING" ? "Ca sáng" : "Ca tối"}
                <span
                  className={cn(
                    "ml-0.5 rounded-full px-1.5 py-0.5 text-[10px] font-bold",
                    bks.length > 0
                      ? shift === "MORNING"
                        ? "bg-amber-100 text-amber-700"
                        : "bg-indigo-100 text-indigo-700"
                      : "bg-gray-100 text-gray-500"
                  )}
                >
                  {bks.length}
                </span>
              </button>
            );
          })}
        </div>

        {/* Content */}
        <div className="max-h-72 overflow-y-auto">
          {activeShift === null ? (
            /* Default: summary of both shifts */
            <div className="divide-y divide-gray-100">
              <ShiftSummaryRow
                shift="MORNING"
                bookings={morningBookings}
                staffMap={staffMap}
                date={anchor.date}
              />
              <ShiftSummaryRow
                shift="EVENING"
                bookings={eveningBookings}
                staffMap={staffMap}
                date={anchor.date}
              />
            </div>
          ) : (
            /* Expanded shift: list bookings + staff */
            <BookingList
              bookings={
                activeShift === "MORNING" ? morningBookings : eveningBookings
              }
              staffMap={staffMap}
              date={anchor.date}
              shift={activeShift}
            />
          )}
        </div>

        <div className="border-t border-gray-100 px-3 py-1.5 text-[10px] text-gray-400">
          Nhấn vào ca để xem chi tiết nhân viên
        </div>
      </div>
    </>
  );
}

// ── Shift summary row (inside popover default view) ───────────────────

function ShiftSummaryRow({
  shift,
  bookings,
  staffMap,
  date,
}: {
  shift: ShiftType;
  bookings: BookingResponse[];
  staffMap: Map<string, UserResponse>;
  date: string;
}) {
  const totalWorking = useMemo(() => {
    const ids = new Set<string>();
    for (const b of bookings) {
      for (const u of getWorkingStaffForBooking(b, staffMap, date, shift)) {
        ids.add(u.id);
      }
    }
    return ids.size;
  }, [bookings, staffMap, date, shift]);

  return (
    <div className="flex items-center gap-3 px-3 py-2.5">
      <div
        className={cn(
          "flex h-7 w-7 shrink-0 items-center justify-center rounded-full",
          shift === "MORNING" ? "bg-amber-100" : "bg-indigo-100"
        )}
      >
        {shift === "MORNING" ? (
          <Sun className="h-3.5 w-3.5 text-amber-600" />
        ) : (
          <Moon className="h-3.5 w-3.5 text-indigo-600" />
        )}
      </div>
      <div className="flex-1">
        <p className="text-xs font-semibold text-gray-800">
          {shift === "MORNING" ? "Ca sáng" : "Ca tối"} — {bookings.length} tiệc
        </p>
        <p className="text-[10px] text-gray-400">
          {totalWorking} nhân viên đang làm việc
        </p>
      </div>
      {bookings.length > 0 && (
        <div className="flex -space-x-0.5">
          {bookings.slice(0, 4).map((b) => (
            <span
              key={b.id}
              title={b.hallName}
              className={cn(
                "inline-block h-2.5 w-2.5 rounded-full border-2",
                shift === "MORNING" ? "bg-amber-300" : "bg-indigo-300",
                hallDotColor(b.hallTypeCode)
              )}
            />
          ))}
        </div>
      )}
    </div>
  );
}

// ── Booking list (expanded shift view) ────────────────────────────────

function BookingList({
  bookings,
  staffMap,
  date,
  shift,
}: {
  bookings: BookingResponse[];
  staffMap: Map<string, UserResponse>;
  date: string;
  shift: ShiftType;
}) {
  if (bookings.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center py-8 text-xs text-gray-400">
        <CalendarDays className="mb-2 h-6 w-6 opacity-30" />
        Không có tiệc nào ca {shift === "MORNING" ? "sáng" : "tối"} hôm nay.
      </div>
    );
  }

  return (
    <div className="divide-y divide-gray-100">
      {bookings.map((b) => {
        const workingStaff = getWorkingStaffForBooking(b, staffMap, date, shift);
        return (
          <div key={b.id} className="p-3">
            {/* Booking header */}
            <div className="flex items-start gap-2 mb-2">
              <span
                className={cn(
                  "mt-0.5 h-3 w-3 shrink-0 rounded-full border-2",
                  shift === "MORNING" ? "bg-amber-300" : "bg-indigo-300",
                  hallDotColor(b.hallTypeCode)
                )}
              />
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-1.5 flex-wrap">
                  <span className="text-xs font-bold text-gray-900">
                    {b.groomName} &amp; {b.brideName}
                  </span>
                  <Badge
                    className={cn(
                      "text-[9px] px-1 py-0",
                      STATUS_STYLES[b.status] ?? "bg-gray-100"
                    )}
                  >
                    {b.statusDisplayName}
                  </Badge>
                </div>
                <p className="text-[10px] text-gray-500 mt-0.5">
                  <Building2 className="inline h-2.5 w-2.5 mr-0.5" />
                  {b.hallName} &middot; {b.code}
                </p>
              </div>
            </div>

            {/* Staff list */}
            {workingStaff.length > 0 ? (
              <div className="ml-5 space-y-1">
                {workingStaff.map((u) => (
                  <Link
                    key={u.id}
                    href={`/staff/${u.id}`}
                    className="flex items-center gap-1.5 rounded-md px-1.5 py-1 hover:bg-gray-50 group"
                  >
                    <div className="flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-emerald-100 text-[9px] font-bold text-emerald-700 group-hover:bg-emerald-200">
                      {(u.fullName || u.username).charAt(0).toUpperCase()}
                    </div>
                    <span className="text-[11px] text-gray-700 group-hover:text-emerald-700 group-hover:underline truncate">
                      {u.fullName || u.username}
                    </span>
                    {u.staffType && (
                      <span className="ml-auto text-[9px] text-gray-400 shrink-0">
                        {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                      </span>
                    )}
                  </Link>
                ))}
              </div>
            ) : (
              <p className="ml-5 text-[10px] text-gray-400 italic">
                Chưa có nhân viên được gán.
              </p>
            )}
          </div>
        );
      })}
    </div>
  );
}

// ── Right panel: day detail ────────────────────────────────────────────

function DayDetailPanel({
  date,
  bookings,
  staffMap,
}: {
  date: string;
  bookings: BookingResponse[];
  staffMap: Map<string, UserResponse>;
}) {
  const [activeShift, setActiveShift] = useState<ShiftType | null>(null);
  const morningBookings = bookings.filter((b) => b.shift === "MORNING");
  const eveningBookings = bookings.filter((b) => b.shift === "EVENING");

  const dateLabel = new Date(date + "T00:00:00").toLocaleDateString("vi-VN", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
  });

  return (
    <Card>
      <CardHeader className="pb-2">
        <CardTitle className="text-sm capitalize">{dateLabel}</CardTitle>
      </CardHeader>
      <CardContent className="p-0">
        {/* Shift tabs */}
        <div className="flex border-b border-gray-100">
          {(["MORNING", "EVENING"] as ShiftType[]).map((shift) => {
            const bks = shift === "MORNING" ? morningBookings : eveningBookings;
            const isActive = activeShift === shift;
            return (
              <button
                key={shift}
                onClick={() => setActiveShift(isActive ? null : shift)}
                className={cn(
                  "flex flex-1 items-center justify-center gap-1.5 px-2 py-2 text-xs font-medium transition-colors",
                  isActive
                    ? shift === "MORNING"
                      ? "bg-amber-50 text-amber-700 border-b-2 border-amber-500"
                      : "bg-indigo-50 text-indigo-700 border-b-2 border-indigo-500"
                    : "text-gray-500 hover:bg-gray-50"
                )}
              >
                {shift === "MORNING" ? (
                  <Sun className="h-3 w-3" />
                ) : (
                  <Moon className="h-3 w-3" />
                )}
                {shift === "MORNING" ? "Sáng" : "Tối"}
                <span
                  className={cn(
                    "rounded-full px-1 text-[10px] font-bold",
                    bks.length > 0
                      ? shift === "MORNING"
                        ? "bg-amber-100 text-amber-700"
                        : "bg-indigo-100 text-indigo-700"
                      : "bg-gray-100 text-gray-500"
                  )}
                >
                  {bks.length}
                </span>
              </button>
            );
          })}
        </div>

        {/* Panel content */}
        <div className="max-h-80 overflow-y-auto">
          {activeShift === null ? (
            <div className="divide-y divide-gray-100">
              <ShiftSummaryRow
                shift="MORNING"
                bookings={morningBookings}
                staffMap={staffMap}
                date={date}
              />
              <ShiftSummaryRow
                shift="EVENING"
                bookings={eveningBookings}
                staffMap={staffMap}
                date={date}
              />
            </div>
          ) : (
            <BookingList
              bookings={
                activeShift === "MORNING" ? morningBookings : eveningBookings
              }
              staffMap={staffMap}
              date={date}
              shift={activeShift}
            />
          )}
        </div>
      </CardContent>
    </Card>
  );
}

// ── Horizontal month timeline ─────────────────────────────────────────

interface MonthTimelineProps {
  year: number;
  month: number;
  onMonthChange: (m: number) => void;
  onYearChange: (y: number) => void;
}

function MonthTimeline({ year, month, onMonthChange, onYearChange }: MonthTimelineProps) {
  const activeRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (activeRef.current) {
      activeRef.current.scrollIntoView({
        behavior: "smooth",
        inline: "center",
        block: "nearest",
      });
    }
  }, [month]);

  return (
    <div className="space-y-2">
      <div className="flex items-center justify-center gap-3">
        <button
          onClick={() => onYearChange(year - 1)}
          className="flex h-6 w-6 items-center justify-center rounded-full hover:bg-gray-100 text-gray-500"
        >
          <ChevronLeft className="h-3.5 w-3.5" />
        </button>
        <span className="w-12 text-center text-sm font-semibold text-gray-800">
          {year}
        </span>
        <button
          onClick={() => onYearChange(year + 1)}
          className="flex h-6 w-6 items-center justify-center rounded-full hover:bg-gray-100 text-gray-500"
        >
          <ChevronRight className="h-3.5 w-3.5" />
        </button>
      </div>
      <div
        className="flex gap-1 overflow-x-auto pb-1 scroll-smooth"
        style={{ scrollbarWidth: "none" }}
      >
        {MONTHS_SHORT.map((label, m) => (
          <button
            key={m}
            ref={m === month ? activeRef : undefined}
            onClick={() => onMonthChange(m)}
            className={cn(
              "shrink-0 whitespace-nowrap rounded-full px-3 py-1 text-xs font-medium transition-colors",
              m === month
                ? "bg-emerald-600 text-white shadow-sm"
                : "bg-gray-100 text-gray-600 hover:bg-emerald-100 hover:text-emerald-700"
            )}
          >
            {label}
          </button>
        ))}
      </div>
    </div>
  );
}

// ── Main page ─────────────────────────────────────────────────────────

export default function WorkSchedulePage() {
  const today = new Date();
  const [year, setYear] = useState(today.getFullYear());
  const [month, setMonth] = useState(today.getMonth());
  const [staffTypeFilter, setStaffTypeFilter] = useState("");
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  const [popoverAnchor, setPopoverAnchor] = useState<PopoverAnchor | null>(null);

  // ── Queries ────────────────────────────────────────────────────────

  const { data: allUsers = [], isLoading: usersLoading } = useQuery({
    queryKey: ["staff-all-users"],
    queryFn: getAllUsers,
  });

  // month is 0-based in JS, API expects 1-based
  const { data: monthBookings = [], isLoading: bookingsLoading } = useQuery({
    queryKey: ["bookings-by-month", year, month + 1],
    queryFn: () => getBookingsByMonth(year, month + 1),
  });

  const isLoading = usersLoading || bookingsLoading;

  // ── Derived data ───────────────────────────────────────────────────

  const activeStaff = useMemo(
    () =>
      allUsers
        .filter((u) => u.role === "STAFF" && u.isActive)
        .filter((u) => !staffTypeFilter || u.staffType === staffTypeFilter),
    [allUsers, staffTypeFilter]
  );

  /** Fast lookup: staffId → UserResponse */
  const staffMap = useMemo(
    () => new Map(allUsers.map((u) => [u.id, u])),
    [allUsers]
  );

  /** Bookings on a given date (all shifts) */
  function bookingsForDate(dateStr: string): BookingResponse[] {
    return monthBookings.filter((b) => b.weddingDate === dateStr);
  }

  /** Bookings on a given date and shift */
  function bookingsForShift(dateStr: string, shift: ShiftType): BookingResponse[] {
    return monthBookings.filter(
      (b) => b.weddingDate === dateStr && b.shift === shift
    );
  }

  /** Count of unique working staff for a shift on a day (across all bookings) */
  function workingStaffCount(dateStr: string, shift: ShiftType): number {
    const bks = bookingsForShift(dateStr, shift);
    const ids = new Set<string>();
    for (const b of bks) {
      for (const u of getWorkingStaffForBooking(b, staffMap, dateStr, shift)) {
        ids.add(u.id);
      }
    }
    return ids.size;
  }

  // ── Today summary ──────────────────────────────────────────────────

  const todayStr = toDateStr(
    today.getFullYear(),
    today.getMonth(),
    today.getDate()
  );
  const todayMorningCount = workingStaffCount(todayStr, "MORNING");
  const todayEveningCount = workingStaffCount(todayStr, "EVENING");
  const todayBookings = bookingsForDate(todayStr);

  // ── Top working staff this month ───────────────────────────────────

  const topStaff = useMemo(() => {
    const counts: Record<string, number> = {};
    for (const b of monthBookings) {
      const shift = b.shift;
      const date = b.weddingDate;
      for (const u of getWorkingStaffForBooking(b, staffMap, date, shift)) {
        counts[u.id] = (counts[u.id] ?? 0) + 1;
      }
    }
    return Object.entries(counts)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5)
      .map(([id, count]) => ({ user: staffMap.get(id)!, count }))
      .filter((x) => x.user);
  }, [monthBookings, staffMap]);

  // ── Day cell click ─────────────────────────────────────────────────

  const handleDayCellClick = useCallback(
    (e: React.MouseEvent<HTMLDivElement>, dateStr: string) => {
      e.stopPropagation();

      // Update right panel selection
      setSelectedDate((prev) => (prev === dateStr ? null : dateStr));

      // Update/toggle popover
      if (popoverAnchor?.date === dateStr) {
        setPopoverAnchor(null);
        return;
      }

      const rect = e.currentTarget.getBoundingClientRect();
      const spaceBelow = window.innerHeight - rect.bottom;
      const openUpward = spaceBelow < POPOVER_ESTIMATED_HEIGHT + 12;
      let left = rect.left + rect.width / 2 - POPOVER_WIDTH / 2;
      left = Math.max(8, Math.min(left, window.innerWidth - POPOVER_WIDTH - 8));

      setPopoverAnchor({
        date: dateStr,
        top: openUpward ? rect.top : rect.bottom,
        left,
        openUpward,
      });
    },
    [popoverAnchor]
  );

  function handleMonthChange(m: number) {
    setMonth(m);
    setPopoverAnchor(null);
    setSelectedDate(null);
  }

  function handleYearChange(y: number) {
    setYear(y);
    setPopoverAnchor(null);
    setSelectedDate(null);
  }

  // ── Calendar data ──────────────────────────────────────────────────

  const daysInMonth = getDaysInMonth(year, month);
  const firstDay = getFirstDayOfMonth(year, month);

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Lịch làm việc</h1>
          <p className="mt-1 text-sm text-gray-500">
            Xem lịch đi làm và phân công nhân viên theo từng tiệc trong tháng.
          </p>
        </div>
        <select
          value={staffTypeFilter}
          onChange={(e) => setStaffTypeFilter(e.target.value)}
          className="h-10 rounded-md border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500 sm:w-52"
        >
          <option value="">Tất cả loại nhân viên</option>
          {Object.entries(STAFF_TYPE_LABELS).map(([v, l]) => (
            <option key={v} value={v}>
              {l}
            </option>
          ))}
        </select>
      </div>

      <div className="grid gap-6 lg:grid-cols-[1fr_300px]">
        {/* ── Calendar card ──────────────────────────────────────────── */}
        <Card>
          <CardHeader className="pb-3">
            <div className="flex items-center gap-2 mb-1">
              <CalendarDays className="h-4 w-4 text-emerald-500 shrink-0" />
              <span className="text-sm font-semibold text-gray-700">
                {MONTHS_VI[month]} {year}
              </span>
            </div>
            <MonthTimeline
              year={year}
              month={month}
              onMonthChange={handleMonthChange}
              onYearChange={handleYearChange}
            />
          </CardHeader>

          <CardContent className="p-3 pt-0">
            {/* Legend */}
            <div className="mb-3 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-gray-500">
              <div className="flex items-center gap-1">
                <span className="inline-block h-2.5 w-2.5 rounded-full bg-amber-300" />
                Ca sáng — nhân viên đi làm
              </div>
              <div className="flex items-center gap-1">
                <span className="inline-block h-2.5 w-2.5 rounded-full bg-indigo-300" />
                Ca tối — nhân viên đi làm
              </div>
              <div className="flex items-center gap-1">
                <span className="inline-block h-2.5 w-2.5 rounded-full border-2 border-rose-500 bg-amber-200" />
                Chấm con = mỗi tiệc (màu viền theo loại sảnh A/B/C/D/E)
              </div>
            </div>

            {/* Weekday headers */}
            <div className="grid grid-cols-7 mb-1">
              {WEEKDAYS.map((d) => (
                <div
                  key={d}
                  className="py-1 text-center text-xs font-medium text-gray-500"
                >
                  {d}
                </div>
              ))}
            </div>

            {/* Calendar grid */}
            {isLoading ? (
              <div className="grid grid-cols-7 gap-px rounded-lg border border-gray-100 bg-gray-100">
                {Array.from({ length: 35 }).map((_, i) => (
                  <div
                    key={i}
                    className="h-16 animate-pulse rounded-sm bg-gray-200"
                  />
                ))}
              </div>
            ) : (
              <div className="grid grid-cols-7 gap-px rounded-lg border border-gray-100 bg-gray-100">
                {/* Empty prefix cells */}
                {Array.from({ length: firstDay }).map((_, i) => (
                  <div key={`e-${i}`} className="h-16 rounded-sm bg-white" />
                ))}

                {/* Day cells */}
                {Array.from({ length: daysInMonth }).map((_, i) => {
                  const day = i + 1;
                  const dateStr = toDateStr(year, month, day);
                  const isToday =
                    today.getFullYear() === year &&
                    today.getMonth() === month &&
                    today.getDate() === day;
                  const isSelected = selectedDate === dateStr;
                  const isOpen = popoverAnchor?.date === dateStr;

                  const morningBks = bookingsForShift(dateStr, "MORNING");
                  const eveningBks = bookingsForShift(dateStr, "EVENING");
                  const morningCount = workingStaffCount(dateStr, "MORNING");
                  const eveningCount = workingStaffCount(dateStr, "EVENING");

                  return (
                    <div
                      key={day}
                      className={cn(
                        "h-16 cursor-pointer rounded-sm bg-white p-1 transition-colors hover:bg-emerald-50",
                        isToday && "bg-emerald-50",
                        isSelected && "bg-emerald-100",
                        isOpen && "ring-2 ring-inset ring-emerald-500"
                      )}
                      onClick={(e) => handleDayCellClick(e, dateStr)}
                    >
                      {/* Day number */}
                      <span
                        className={cn(
                          "block text-xs font-medium",
                          isToday ? "text-emerald-700 font-bold" : "text-gray-700"
                        )}
                      >
                        {day}
                      </span>

                      {/* Morning row */}
                      {morningBks.length > 0 && (
                        <div className="flex items-center gap-0.5 mt-0.5">
                          <span className="inline-block h-1.5 w-1.5 shrink-0 rounded-full bg-amber-400" />
                          {/* Sub-dots: one per booking */}
                          {morningBks.slice(0, 3).map((b) => (
                            <span
                              key={b.id}
                              title={b.hallName}
                              className={cn(
                                "inline-block h-1.5 w-1.5 shrink-0 rounded-full border bg-amber-200",
                                hallDotColor(b.hallTypeCode)
                              )}
                            />
                          ))}
                          {morningCount > 0 && (
                            <span className="text-[8px] leading-none text-amber-700 ml-0.5">
                              {morningCount}
                            </span>
                          )}
                        </div>
                      )}

                      {/* Evening row */}
                      {eveningBks.length > 0 && (
                        <div className="flex items-center gap-0.5 mt-0.5">
                          <span className="inline-block h-1.5 w-1.5 shrink-0 rounded-full bg-indigo-400" />
                          {eveningBks.slice(0, 3).map((b) => (
                            <span
                              key={b.id}
                              title={b.hallName}
                              className={cn(
                                "inline-block h-1.5 w-1.5 shrink-0 rounded-full border bg-indigo-200",
                                hallDotColor(b.hallTypeCode)
                              )}
                            />
                          ))}
                          {eveningCount > 0 && (
                            <span className="text-[8px] leading-none text-indigo-700 ml-0.5">
                              {eveningCount}
                            </span>
                          )}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </CardContent>
        </Card>

        {/* ── Right panel ──────────────────────────────────────────── */}
        <div className="space-y-4">
          {/* Selected day detail */}
          {selectedDate ? (
            <DayDetailPanel
              date={selectedDate}
              bookings={bookingsForDate(selectedDate)}
              staffMap={staffMap}
            />
          ) : (
            <>
              {/* Summary cards */}
              <Card>
                <CardContent className="p-4">
                  <div className="flex items-center gap-3">
                    <div className="flex h-10 w-10 items-center justify-center rounded-full bg-emerald-100">
                      <Users className="h-5 w-5 text-emerald-600" />
                    </div>
                    <div>
                      <p className="text-sm font-semibold text-gray-900">
                        {activeStaff.length} nhân viên
                      </p>
                      <p className="text-xs text-gray-500">
                        đang hoạt động
                        {staffTypeFilter
                          ? ` (${STAFF_TYPE_LABELS[staffTypeFilter]})`
                          : ""}
                      </p>
                    </div>
                  </div>
                </CardContent>
              </Card>

              {/* Today */}
              <Card>
                <CardHeader className="pb-2">
                  <CardTitle className="text-sm">Hôm nay — {formatDate(todayStr)}</CardTitle>
                </CardHeader>
                <CardContent className="p-4 pt-0 space-y-2">
                  <div className="flex items-center justify-between text-sm">
                    <div className="flex items-center gap-1.5">
                      <Sun className="h-3.5 w-3.5 text-amber-500" />
                      <span className="text-gray-600">Ca sáng</span>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge className="bg-amber-100 text-amber-700 text-xs">
                        {bookingsForShift(todayStr, "MORNING").length} tiệc
                      </Badge>
                      <Badge className="bg-emerald-100 text-emerald-700 text-xs">
                        {todayMorningCount} NV
                      </Badge>
                    </div>
                  </div>
                  <div className="flex items-center justify-between text-sm">
                    <div className="flex items-center gap-1.5">
                      <Moon className="h-3.5 w-3.5 text-indigo-500" />
                      <span className="text-gray-600">Ca tối</span>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge className="bg-indigo-100 text-indigo-700 text-xs">
                        {bookingsForShift(todayStr, "EVENING").length} tiệc
                      </Badge>
                      <Badge className="bg-emerald-100 text-emerald-700 text-xs">
                        {todayEveningCount} NV
                      </Badge>
                    </div>
                  </div>
                </CardContent>
              </Card>

              {/* Top working staff */}
              <Card>
                <CardHeader className="pb-2">
                  <CardTitle className="text-sm flex items-center gap-1.5">
                    <UserCheck className="h-3.5 w-3.5 text-emerald-500" />
                    Nhiều ca nhất tháng {MONTHS_SHORT[month]}
                  </CardTitle>
                </CardHeader>
                <CardContent className="p-4 pt-0">
                  {topStaff.length === 0 ? (
                    <p className="py-2 text-xs text-gray-400">
                      Chưa có dữ liệu phân công.
                    </p>
                  ) : (
                    <div className="space-y-2">
                      {topStaff.map(({ user, count }) => (
                        <Link
                          key={user.id}
                          href={`/staff/${user.id}`}
                          className="flex items-center justify-between group"
                        >
                          <div className="flex min-w-0 items-center gap-2">
                            <div className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-emerald-100 text-[10px] font-bold text-emerald-700 group-hover:bg-emerald-200">
                              {(user.fullName || user.username)
                                .charAt(0)
                                .toUpperCase()}
                            </div>
                            <span className="truncate text-xs text-gray-700 group-hover:text-emerald-700 group-hover:underline">
                              {user.fullName || user.username}
                            </span>
                          </div>
                          <Badge className="shrink-0 bg-emerald-100 text-emerald-700 text-xs">
                            {count} ca
                          </Badge>
                        </Link>
                      ))}
                    </div>
                  )}
                </CardContent>
              </Card>
            </>
          )}

          {/* Guide */}
          <Card>
            <CardContent className="space-y-2 p-4 text-xs text-gray-500">
              <p className="font-medium text-gray-700">Hướng dẫn</p>
              <p>• Chọn tháng từ thanh ngang bên trên.</p>
              <p>• Nhấn vào ô ngày để xem tiệc và nhân viên theo ca.</p>
              <p>• Chấm lớn = ca sáng/tối; chấm nhỏ = mỗi tiệc (màu viền theo loại sảnh).</p>
              <p>• Số bên cạnh = nhân viên đang đi làm (trừ người nghỉ).</p>
              <p>• Nhấn vào tên nhân viên để xem trang chi tiết.</p>
              <p>
                • Chỉnh lịch nghỉ tại{" "}
                <a
                  href="/staff/schedule"
                  className="text-rose-600 underline hover:text-rose-800"
                >
                  Lịch nghỉ làm
                </a>
                .
              </p>
            </CardContent>
          </Card>
        </div>
      </div>

      {/* Fixed-position popover */}
      {popoverAnchor && (
        <DayPopover
          anchor={popoverAnchor}
          bookings={bookingsForDate(popoverAnchor.date)}
          staffMap={staffMap}
          onClose={() => setPopoverAnchor(null)}
        />
      )}
    </div>
  );
}
