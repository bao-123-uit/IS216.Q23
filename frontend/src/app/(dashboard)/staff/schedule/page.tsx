"use client";

import { useState, useMemo, useRef, useEffect, useCallback } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  ChevronLeft,
  ChevronRight,
  CalendarDays,
  Sun,
  Moon,
  Users,
  Search,
  X,
} from "lucide-react";

import { getAllUsers, updateOffSchedules } from "@/lib/api/users";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import type { UserResponse, OffScheduleEntry, ShiftType } from "@/types";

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

function isOff(user: UserResponse, date: string, shift: ShiftType): boolean {
  return (
    user.offSchedules?.some((e) => e.date === date && e.shift === shift) ?? false
  );
}

// ── Fixed-position popover ─────────────────────────────────────────────
// Rendered outside the grid so it is never clipped by overflow:hidden

const POPOVER_WIDTH = 288;
const POPOVER_ESTIMATED_HEIGHT = 340; // max expected height before scroll

interface PopoverAnchor {
  date: string;
  top: number;
  left: number;
  openUpward: boolean;
}

interface DayCellPopoverProps {
  anchor: PopoverAnchor;
  staffList: UserResponse[];
  onToggle: (user: UserResponse, date: string, shift: ShiftType) => void;
  onClose: () => void;
  pendingKey: string | null;
}

function DayCellPopover({
  anchor,
  staffList,
  onToggle,
  onClose,
  pendingKey,
}: DayCellPopoverProps) {
  const [search, setSearch] = useState("");
  const searchRef = useRef<HTMLInputElement>(null);

  // Focus search on mount
  useEffect(() => {
    setTimeout(() => searchRef.current?.focus(), 50);
  }, []);

  const filtered = useMemo(() => {
    if (!search.trim()) return staffList;
    const q = search.toLowerCase();
    return staffList.filter(
      (u) =>
        (u.fullName ?? "").toLowerCase().includes(q) ||
        u.username.toLowerCase().includes(q)
    );
  }, [staffList, search]);

  const style: React.CSSProperties = {
    position: "fixed",
    width: POPOVER_WIDTH,
    left: anchor.left,
    zIndex: 9999,
    ...(anchor.openUpward
      ? { bottom: `calc(100vh - ${anchor.top}px + 4px)` }
      : { top: anchor.top + 4 }),
  };

  return (
    <>
      {/* Backdrop — click outside to close */}
      <div
        className="fixed inset-0 z-[9998]"
        onClick={onClose}
      />

      {/* Popover panel */}
      <div
        style={style}
        className="rounded-lg border border-gray-200 bg-white shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between border-b border-gray-100 px-3 py-2">
          <p className="text-xs font-semibold text-gray-700">
            {new Date(anchor.date + "T00:00:00").toLocaleDateString("vi-VN", {
              weekday: "long",
              year: "numeric",
              month: "long",
              day: "numeric",
            })}
          </p>
          <button
            onClick={onClose}
            className="rounded p-0.5 text-gray-400 hover:bg-gray-100 hover:text-gray-600"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </div>

        {/* Search */}
        <div className="border-b border-gray-100 px-2 py-2">
          <div className="relative">
            <Search className="absolute left-2 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-gray-400" />
            <input
              ref={searchRef}
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm nhân viên..."
              className="h-7 w-full rounded border border-gray-200 bg-gray-50 pl-7 pr-2 text-xs placeholder:text-gray-400 focus:outline-none focus:ring-1 focus:ring-rose-400"
            />
            {search && (
              <button
                onClick={() => setSearch("")}
                className="absolute right-1.5 top-1/2 -translate-y-1/2 text-gray-400 hover:text-gray-600"
              >
                <X className="h-3 w-3" />
              </button>
            )}
          </div>
        </div>

        {/* Staff list */}
        <div className="max-h-56 overflow-y-auto p-2 space-y-0.5">
          {filtered.length === 0 ? (
            <p className="py-4 text-center text-xs text-gray-400">
              {search ? "Không tìm thấy nhân viên." : "Không có nhân viên nào."}
            </p>
          ) : (
            filtered.map((u) => {
              const morningOff = isOff(u, anchor.date, "MORNING");
              const eveningOff = isOff(u, anchor.date, "EVENING");
              const morningKey = `${u.id}-${anchor.date}-MORNING`;
              const eveningKey = `${u.id}-${anchor.date}-EVENING`;
              return (
                <div
                  key={u.id}
                  className="flex items-center justify-between rounded-md px-2 py-1.5 hover:bg-gray-50"
                >
                  <div className="flex items-center gap-1.5 min-w-0 mr-2">
                    <div className="flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-rose-100 text-[9px] font-semibold text-rose-600">
                      {(u.fullName || u.username).charAt(0).toUpperCase()}
                    </div>
                    <span className="text-xs text-gray-700 truncate max-w-[90px]">
                      {u.fullName || u.username}
                    </span>
                  </div>
                  <div className="flex items-center gap-1 shrink-0">
                    <button
                      onClick={() => onToggle(u, anchor.date, "MORNING")}
                      disabled={pendingKey === morningKey}
                      title="Ca sáng"
                      className={cn(
                        "flex h-6 w-[52px] items-center justify-center gap-0.5 rounded text-[11px] font-medium transition-colors",
                        morningOff
                          ? "bg-amber-500 text-white"
                          : "bg-amber-100 text-amber-700 hover:bg-amber-200",
                        pendingKey === morningKey && "opacity-50 cursor-not-allowed"
                      )}
                    >
                      <Sun className="h-2.5 w-2.5" />
                      {morningOff ? "Nghỉ" : "Làm"}
                    </button>
                    <button
                      onClick={() => onToggle(u, anchor.date, "EVENING")}
                      disabled={pendingKey === eveningKey}
                      title="Ca tối"
                      className={cn(
                        "flex h-6 w-[52px] items-center justify-center gap-0.5 rounded text-[11px] font-medium transition-colors",
                        eveningOff
                          ? "bg-indigo-500 text-white"
                          : "bg-indigo-100 text-indigo-700 hover:bg-indigo-200",
                        pendingKey === eveningKey && "opacity-50 cursor-not-allowed"
                      )}
                    >
                      <Moon className="h-2.5 w-2.5" />
                      {eveningOff ? "Nghỉ" : "Làm"}
                    </button>
                  </div>
                </div>
              );
            })
          )}
        </div>

        {/* Count */}
        <div className="border-t border-gray-100 px-3 py-1.5 text-[10px] text-gray-400">
          {filtered.length} nhân viên
          {search && ` (lọc từ ${staffList.length})`}
        </div>
      </div>
    </>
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
  const scrollRef = useRef<HTMLDivElement>(null);

  // Scroll active month into view on mount and when month changes
  useEffect(() => {
    if (activeRef.current && scrollRef.current) {
      activeRef.current.scrollIntoView({
        behavior: "smooth",
        inline: "center",
        block: "nearest",
      });
    }
  }, [month]);

  return (
    <div className="space-y-2">
      {/* Year row */}
      <div className="flex items-center justify-center gap-3">
        <button
          onClick={() => onYearChange(year - 1)}
          className="flex h-6 w-6 items-center justify-center rounded-full hover:bg-gray-100 text-gray-500"
        >
          <ChevronLeft className="h-3.5 w-3.5" />
        </button>
        <span className="text-sm font-semibold text-gray-800 w-12 text-center">
          {year}
        </span>
        <button
          onClick={() => onYearChange(year + 1)}
          className="flex h-6 w-6 items-center justify-center rounded-full hover:bg-gray-100 text-gray-500"
        >
          <ChevronRight className="h-3.5 w-3.5" />
        </button>
      </div>

      {/* Month tabs — scrollable horizontal row */}
      <div
        ref={scrollRef}
        className="flex gap-1 overflow-x-auto pb-1 scroll-smooth"
        style={{ scrollbarWidth: "none" }}
      >
        {MONTHS_SHORT.map((label, m) => (
          <button
            key={m}
            ref={m === month ? activeRef : undefined}
            onClick={() => onMonthChange(m)}
            className={cn(
              "shrink-0 rounded-full px-3 py-1 text-xs font-medium transition-colors whitespace-nowrap",
              m === month
                ? "bg-rose-600 text-white shadow-sm"
                : "bg-gray-100 text-gray-600 hover:bg-rose-100 hover:text-rose-700"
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

export default function StaffSchedulePage() {
  const queryClient = useQueryClient();

  const today = new Date();
  const [year, setYear] = useState(today.getFullYear());
  const [month, setMonth] = useState(today.getMonth());

  // Popover anchor: stores computed fixed position
  const [popoverAnchor, setPopoverAnchor] = useState<PopoverAnchor | null>(null);

  const [staffTypeFilter, setStaffTypeFilter] = useState("");
  const [pendingKey, setPendingKey] = useState<string | null>(null);

  // ── Query ──────────────────────────────────────────────────────────

  const { data: allUsers = [], isLoading } = useQuery({
    queryKey: ["staff-all-users"],
    queryFn: getAllUsers,
  });

  const staffList = useMemo(
    () =>
      allUsers
        .filter((u) => u.role === "STAFF" && u.isActive)
        .filter((u) => !staffTypeFilter || u.staffType === staffTypeFilter),
    [allUsers, staffTypeFilter]
  );

  // ── Mutation ───────────────────────────────────────────────────────

  const toggleMutation = useMutation({
    mutationFn: ({
      user,
      newSchedules,
    }: {
      user: UserResponse;
      newSchedules: OffScheduleEntry[];
    }) => updateOffSchedules(user, newSchedules),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["staff-all-users"] });
      setPendingKey(null);
    },
    onError: () => {
      setPendingKey(null);
    },
  });

  function handleToggle(user: UserResponse, date: string, shift: ShiftType) {
    const key = `${user.id}-${date}-${shift}`;
    setPendingKey(key);

    const existing = user.offSchedules ?? [];
    const alreadyOff = existing.some(
      (e) => e.date === date && e.shift === shift
    );

    const newSchedules: OffScheduleEntry[] = alreadyOff
      ? existing.filter((e) => !(e.date === date && e.shift === shift))
      : [...existing, { date, shift }];

    queryClient.setQueryData<UserResponse[]>(["staff-all-users"], (old) =>
      old?.map((u) =>
        u.id === user.id ? { ...u, offSchedules: newSchedules } : u
      )
    );

    toggleMutation.mutate({
      user: { ...user, offSchedules: existing },
      newSchedules,
    });
  }

  // ── Day cell click: compute fixed position ─────────────────────────

  const handleDayCellClick = useCallback(
    (e: React.MouseEvent<HTMLDivElement>, dateStr: string) => {
      e.stopPropagation();

      // Toggle off if same cell
      if (popoverAnchor?.date === dateStr) {
        setPopoverAnchor(null);
        return;
      }

      const rect = e.currentTarget.getBoundingClientRect();
      const spaceBelow = window.innerHeight - rect.bottom;
      const openUpward = spaceBelow < POPOVER_ESTIMATED_HEIGHT + 12;

      // Horizontally: center the popover on the cell, clamped to viewport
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

  // ── Calendar data ──────────────────────────────────────────────────

  const daysInMonth = getDaysInMonth(year, month);
  const firstDay = getFirstDayOfMonth(year, month);

  function getOffCountForDay(dateStr: string) {
    let morningCount = 0;
    let eveningCount = 0;
    for (const u of staffList) {
      if (isOff(u, dateStr, "MORNING")) morningCount++;
      if (isOff(u, dateStr, "EVENING")) eveningCount++;
    }
    return { morningCount, eveningCount };
  }

  function handleMonthChange(m: number) {
    setMonth(m);
    setPopoverAnchor(null);
  }

  function handleYearChange(y: number) {
    setYear(y);
    setPopoverAnchor(null);
  }

  // ── Summary ────────────────────────────────────────────────────────

  const monthlyOffSummary = useMemo(() => {
    const counts: Record<string, number> = {};
    for (const u of staffList) {
      const offThisMonth = (u.offSchedules ?? []).filter((e) => {
        const [eYear, eMonth] = e.date.split("-").map(Number);
        return eYear === year && eMonth === month + 1;
      });
      if (offThisMonth.length > 0) {
        counts[u.id] = offThisMonth.length;
      }
    }
    return counts;
  }, [staffList, year, month]);

  const topOffStaff = Object.entries(monthlyOffSummary)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 5)
    .map(([id, count]) => ({
      user: staffList.find((u) => u.id === id)!,
      count,
    }))
    .filter((x) => x.user);

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Lịch nghỉ làm</h1>
          <p className="mt-1 text-sm text-gray-500">
            Xem và đăng ký lịch nghỉ ca sáng / ca tối cho từng nhân viên.
          </p>
        </div>
        <select
          value={staffTypeFilter}
          onChange={(e) => {
            setStaffTypeFilter(e.target.value);
            setPopoverAnchor(null);
          }}
          className="h-10 rounded-md border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 sm:w-52"
        >
          <option value="">Tất cả loại nhân viên</option>
          {Object.entries(STAFF_TYPE_LABELS).map(([v, l]) => (
            <option key={v} value={v}>
              {l}
            </option>
          ))}
        </select>
      </div>

      <div className="grid gap-6 lg:grid-cols-[1fr_280px]">
        {/* Calendar card */}
        <Card>
          <CardHeader className="pb-3">
            <div className="flex items-center gap-2 mb-1">
              <CalendarDays className="h-4 w-4 text-rose-500 shrink-0" />
              <span className="text-sm font-semibold text-gray-700">
                {MONTHS_VI[month]} {year}
              </span>
            </div>

            {/* ── Horizontal Timeline Month Picker ── */}
            <MonthTimeline
              year={year}
              month={month}
              onMonthChange={handleMonthChange}
              onYearChange={handleYearChange}
            />
          </CardHeader>

          <CardContent className="p-3 pt-0">
            {/* Legend */}
            <div className="mb-3 flex items-center gap-4 text-xs text-gray-500">
              <div className="flex items-center gap-1">
                <span className="inline-block h-2.5 w-2.5 rounded-sm bg-amber-400" />
                Ca sáng nghỉ
              </div>
              <div className="flex items-center gap-1">
                <span className="inline-block h-2.5 w-2.5 rounded-sm bg-indigo-400" />
                Ca tối nghỉ
              </div>
            </div>

            {/* Weekday headers */}
            <div className="grid grid-cols-7 mb-1">
              {WEEKDAYS.map((d) => (
                <div
                  key={d}
                  className="text-center text-xs font-medium text-gray-500 py-1"
                >
                  {d}
                </div>
              ))}
            </div>

            {/* Calendar grid — NO overflow:hidden so popover isn't clipped */}
            <div className="grid grid-cols-7 gap-px bg-gray-100 rounded-lg border border-gray-100">
              {/* Empty cells */}
              {Array.from({ length: firstDay }).map((_, i) => (
                <div key={`empty-${i}`} className="bg-white h-14 rounded-sm" />
              ))}

              {/* Day cells */}
              {Array.from({ length: daysInMonth }).map((_, i) => {
                const day = i + 1;
                const dateStr = toDateStr(year, month, day);
                const { morningCount, eveningCount } = getOffCountForDay(dateStr);
                const isToday =
                  today.getFullYear() === year &&
                  today.getMonth() === month &&
                  today.getDate() === day;
                const isOpen = popoverAnchor?.date === dateStr;

                return (
                  <div
                    key={day}
                    className={cn(
                      "bg-white p-1 cursor-pointer hover:bg-rose-50 transition-colors h-14 rounded-sm",
                      isToday && "bg-rose-50",
                      isOpen && "ring-2 ring-inset ring-rose-500"
                    )}
                    onClick={(e) => handleDayCellClick(e, dateStr)}
                  >
                    <span
                      className={cn(
                        "block text-xs font-medium mb-1",
                        isToday ? "text-rose-600" : "text-gray-700"
                      )}
                    >
                      {day}
                    </span>
                    {(morningCount > 0 || eveningCount > 0) && (
                      <div className="flex flex-col gap-px">
                        {morningCount > 0 && (
                          <div className="flex items-center gap-0.5">
                            <span className="inline-block h-1.5 w-1.5 rounded-full bg-amber-400" />
                            <span className="text-[9px] text-amber-700 leading-none">
                              {morningCount}
                            </span>
                          </div>
                        )}
                        {eveningCount > 0 && (
                          <div className="flex items-center gap-0.5">
                            <span className="inline-block h-1.5 w-1.5 rounded-full bg-indigo-400" />
                            <span className="text-[9px] text-indigo-700 leading-none">
                              {eveningCount}
                            </span>
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </CardContent>
        </Card>

        {/* Right panel */}
        <div className="space-y-4">
          <Card>
            <CardContent className="p-4">
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-full bg-rose-100">
                  <Users className="h-5 w-5 text-rose-600" />
                </div>
                <div>
                  <p className="text-sm font-semibold text-gray-900">
                    {staffList.length} nhân viên
                  </p>
                  <p className="text-xs text-gray-500">đang được hiển thị</p>
                </div>
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="text-sm">Nghỉ nhiều nhất tháng này</CardTitle>
            </CardHeader>
            <CardContent className="p-4 pt-0">
              {topOffStaff.length === 0 ? (
                <p className="text-xs text-gray-400 py-2">
                  Không có ca nghỉ nào trong tháng.
                </p>
              ) : (
                <div className="space-y-2">
                  {topOffStaff.map(({ user, count }) => (
                    <div key={user.id} className="flex items-center justify-between">
                      <div className="flex items-center gap-2 min-w-0">
                        <div className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-rose-100 text-[10px] font-semibold text-rose-600">
                          {(user.fullName || user.username).charAt(0).toUpperCase()}
                        </div>
                        <span className="text-xs text-gray-700 truncate">
                          {user.fullName || user.username}
                        </span>
                      </div>
                      <Badge className="bg-orange-100 text-orange-700 text-xs shrink-0">
                        {count} ca
                      </Badge>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardContent className="p-4 space-y-2 text-xs text-gray-500">
              <p className="font-medium text-gray-700">Hướng dẫn</p>
              <p>• Chọn tháng từ thanh ngang bên trên.</p>
              <p>• Nhấn vào ô ngày để mở danh sách nhân viên.</p>
              <p>
                • Nhấn{" "}
                <span className="inline-flex items-center gap-0.5 rounded bg-amber-100 px-1 text-amber-700">
                  <Sun className="h-3 w-3" /> Sáng
                </span>{" "}
                /{" "}
                <span className="inline-flex items-center gap-0.5 rounded bg-indigo-100 px-1 text-indigo-700">
                  <Moon className="h-3 w-3" /> Tối
                </span>{" "}
                để đổi trạng thái nghỉ / làm.
              </p>
              <p>• Chấm màu = số nhân viên nghỉ trong ca đó.</p>
            </CardContent>
          </Card>
        </div>
      </div>

      {/* ── Fixed-position popover — rendered outside grid so never clipped ── */}
      {popoverAnchor && (
        <DayCellPopover
          anchor={popoverAnchor}
          staffList={staffList}
          onToggle={handleToggle}
          onClose={() => setPopoverAnchor(null)}
          pendingKey={pendingKey}
        />
      )}
    </div>
  );
}
