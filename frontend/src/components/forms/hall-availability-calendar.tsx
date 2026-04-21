"use client";

import { useState, useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { cn } from "@/lib/utils";
import { searchBookings } from "@/lib/api/bookings";

// ── Constants ────────────────────────────────────────────────────────

const MONTH_NAMES_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];

const DAY_NAMES_VI = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];

// ── Component ────────────────────────────────────────────────────────

/**
 * Displays an availability calendar for a specific hall.
 * - Amber dot = MORNING shift already booked
 * - Indigo dot = EVENING shift already booked
 * - Both shifts booked → cell is disabled (grey, no pointer)
 * - One shift free → clicking auto-selects the free shift via `onSelectDate`
 * - Both shifts free → clicking calls `onSelectDate` with no autoShift
 *
 * @param currentBookingId  Pass the current booking's ID in edit mode so it
 *                          is excluded from the "taken" map (its own slot stays free).
 */
export function HallAvailabilityCalendar({
  hallId,
  selectedDate,
  currentBookingId,
  onSelectDate,
}: {
  hallId: string;
  selectedDate: string;
  currentBookingId?: string;
  onSelectDate: (date: string, autoShift?: "MORNING" | "EVENING") => void;
}) {
  const today = new Date();

  // Initialise view to the month of the currently selected date (edit mode)
  // or today's month (new mode).
  const [viewYear, setViewYear] = useState<number>(() => {
    if (selectedDate) {
      const d = new Date(selectedDate + "T00:00:00");
      if (!isNaN(d.getTime())) return d.getFullYear();
    }
    return today.getFullYear();
  });
  const [viewMonth, setViewMonth] = useState<number>(() => {
    if (selectedDate) {
      const d = new Date(selectedDate + "T00:00:00");
      if (!isNaN(d.getTime())) return d.getMonth();
    }
    return today.getMonth();
  });

  // ── Fetch all bookings for this hall ──────────────────────────────

  const { data: hallBookings, isLoading } = useQuery({
    queryKey: ["hall-bookings", hallId],
    queryFn: () => searchBookings({ hallId }, 0, 500),
    enabled: !!hallId,
    staleTime: 30_000,
  });

  // ── Build date → Set<shift> for non-cancelled bookings ───────────

  const takenMap = useMemo(() => {
    const map = new Map<string, Set<"MORNING" | "EVENING">>();
    for (const b of hallBookings?.content ?? []) {
      if (b.status === "CANCELLED") continue;
      if (currentBookingId && b.id === currentBookingId) continue;
      const set = map.get(b.weddingDate) ?? new Set<"MORNING" | "EVENING">();
      set.add(b.shift);
      map.set(b.weddingDate, set);
    }
    return map;
  }, [hallBookings, currentBookingId]);

  // ── Calendar geometry ─────────────────────────────────────────────

  const firstDay = new Date(viewYear, viewMonth, 1);
  const startOffset = (firstDay.getDay() + 6) % 7; // Monday = 0
  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
  const totalCells = Math.ceil((startOffset + daysInMonth) / 7) * 7;
  const todayStr = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;

  // Bookings in the currently viewed month (for counter)
  const thisMonthCount = (hallBookings?.content ?? []).filter((b) => {
    if (b.status === "CANCELLED") return false;
    if (currentBookingId && b.id === currentBookingId) return false;
    const d = new Date(b.weddingDate);
    return d.getFullYear() === viewYear && d.getMonth() === viewMonth;
  }).length;

  // ── Month navigation ──────────────────────────────────────────────

  function prevMonth() {
    if (viewMonth === 0) { setViewMonth(11); setViewYear((y) => y - 1); }
    else setViewMonth((m) => m - 1);
  }
  function nextMonth() {
    if (viewMonth === 11) { setViewMonth(0); setViewYear((y) => y + 1); }
    else setViewMonth((m) => m + 1);
  }

  // ── Render ────────────────────────────────────────────────────────

  return (
    <div className="rounded-lg border border-blue-100 bg-blue-50/40 p-3 mt-1">
      {/* Header */}
      <p className="text-[11px] font-semibold text-blue-700 mb-2 uppercase tracking-wide">
        Tình trạng sảnh — ấn vào ngày để chọn
      </p>

      {/* Month navigation */}
      <div className="flex items-center justify-between mb-2">
        <button
          type="button"
          onClick={prevMonth}
          className="rounded p-1 hover:bg-blue-100 text-gray-600 transition-colors"
        >
          <ChevronLeft className="h-4 w-4" />
        </button>
        <div className="flex items-center gap-2">
          <span className="text-xs font-semibold text-gray-800">
            {MONTH_NAMES_VI[viewMonth]} {viewYear}
          </span>
          {(viewYear !== today.getFullYear() || viewMonth !== today.getMonth()) && (
            <button
              type="button"
              onClick={() => { setViewYear(today.getFullYear()); setViewMonth(today.getMonth()); }}
              className="text-[10px] text-blue-500 hover:underline"
            >
              Hôm nay
            </button>
          )}
        </div>
        <button
          type="button"
          onClick={nextMonth}
          className="rounded p-1 hover:bg-blue-100 text-gray-600 transition-colors"
        >
          <ChevronRight className="h-4 w-4" />
        </button>
      </div>

      {/* Booking count for this month */}
      {thisMonthCount > 0 && (
        <p className="text-[11px] text-rose-600 mb-2">
          {thisMonthCount} tiệc đã đặt trong tháng này
        </p>
      )}

      {/* Day-of-week headers */}
      <div className="grid grid-cols-7 mb-0.5">
        {DAY_NAMES_VI.map((d) => (
          <div
            key={d}
            className="text-center text-[10px] font-medium text-gray-400 py-0.5"
          >
            {d}
          </div>
        ))}
      </div>

      {/* Day cells */}
      {isLoading ? (
        <div className="text-xs text-gray-400 text-center py-4">Đang tải lịch...</div>
      ) : (
        <div className="grid grid-cols-7 gap-0.5">
          {Array.from({ length: totalCells }).map((_, i) => {
            const dayNum = i - startOffset + 1;
            if (dayNum < 1 || dayNum > daysInMonth) {
              return <div key={i} className="h-10" />;
            }

            const dateStr = `${viewYear}-${String(viewMonth + 1).padStart(2, "0")}-${String(dayNum).padStart(2, "0")}`;
            const isToday = dateStr === todayStr;
            const isSelected = dateStr === selectedDate;
            const taken = takenMap.get(dateStr);
            const hasMorning = taken?.has("MORNING") ?? false;
            const hasEvening = taken?.has("EVENING") ?? false;
            const fullBooked = hasMorning && hasEvening;

            return (
              <button
                key={i}
                type="button"
                disabled={fullBooked}
                title={
                  fullBooked
                    ? "Đã đặt cả 2 ca"
                    : hasMorning
                    ? "Ca sáng đã đặt — ấn để chọn ca tối"
                    : hasEvening
                    ? "Ca tối đã đặt — ấn để chọn ca sáng"
                    : "Còn trống cả 2 ca"
                }
                onClick={() => {
                  if (fullBooked) return;
                  const autoShift = hasMorning
                    ? "EVENING"
                    : hasEvening
                    ? "MORNING"
                    : undefined;
                  onSelectDate(dateStr, autoShift);
                }}
                className={cn(
                  "h-10 flex flex-col items-center justify-center rounded-md relative transition-all select-none",
                  fullBooked && "opacity-40 cursor-not-allowed bg-gray-200",
                  !fullBooked && isSelected && "bg-rose-100 ring-2 ring-rose-400",
                  !fullBooked && isToday && !isSelected && "bg-pink-50 ring-1 ring-pink-200",
                  !fullBooked && !isToday && !isSelected && "hover:bg-white hover:shadow-sm cursor-pointer"
                )}
              >
                <span
                  className={cn(
                    "text-[11px] leading-none font-medium",
                    isSelected
                      ? "text-rose-700"
                      : isToday
                      ? "text-pink-700"
                      : fullBooked
                      ? "text-gray-400"
                      : "text-gray-700"
                  )}
                >
                  {dayNum}
                </span>

                {/* Shift availability dots */}
                <div className="flex gap-0.5 mt-0.5">
                  <span
                    className={cn(
                      "h-1.5 w-1.5 rounded-full",
                      hasMorning ? "bg-amber-400" : "bg-gray-200"
                    )}
                    title={hasMorning ? "Ca sáng đã đặt" : "Ca sáng còn trống"}
                  />
                  <span
                    className={cn(
                      "h-1.5 w-1.5 rounded-full",
                      hasEvening ? "bg-indigo-500" : "bg-gray-200"
                    )}
                    title={hasEvening ? "Ca tối đã đặt" : "Ca tối còn trống"}
                  />
                </div>
              </button>
            );
          })}
        </div>
      )}

      {/* Legend */}
      <div className="mt-2 flex flex-wrap gap-x-4 gap-y-1 pt-2 border-t border-blue-100 text-[10px] text-gray-500">
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-amber-400" />
          Ca sáng đã đặt
        </div>
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-indigo-500" />
          Ca tối đã đặt
        </div>
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-gray-200" />
          Còn trống
        </div>
        <div className="flex items-center gap-1">
          <span className="inline-block h-3 w-4 rounded bg-gray-300 opacity-50" />
          Hết 2 ca (không thể chọn)
        </div>
      </div>
    </div>
  );
}
