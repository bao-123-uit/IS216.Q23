"use client";

import { useState, useRef, useEffect, useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { ChevronLeft, ChevronRight, CalendarDays, X } from "lucide-react";
import { cn } from "@/lib/utils";
import { searchBookings } from "@/lib/api/bookings";

const MONTH_NAMES_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];

const DAY_NAMES_VI = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];

function fmt(d: Date) {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function displayDate(iso: string) {
  if (!iso) return "";
  const [y, m, d] = iso.split("-");
  return `${d}/${m}/${y}`;
}

interface FilterCalendarPickerProps {
  value: string;           // YYYY-MM-DD
  onChange: (v: string) => void;
  placeholder?: string;
  minDate?: string;
  maxDate?: string;
  /** If provided, shows availability dots filtered to this hall */
  hallId?: string;
}

export function FilterCalendarPicker({
  value,
  onChange,
  placeholder = "Chọn ngày...",
  minDate,
  maxDate,
  hallId,
}: FilterCalendarPickerProps) {
  const today = new Date();
  const todayStr = fmt(today);

  const [open, setOpen] = useState(false);
  const [viewYear, setViewYear] = useState<number>(() => {
    if (value) { const d = new Date(value + "T00:00:00"); if (!isNaN(d.getTime())) return d.getFullYear(); }
    return today.getFullYear();
  });
  const [viewMonth, setViewMonth] = useState<number>(() => {
    if (value) { const d = new Date(value + "T00:00:00"); if (!isNaN(d.getTime())) return d.getMonth(); }
    return today.getMonth();
  });

  const containerRef = useRef<HTMLDivElement>(null);

  // ── Fetch bookings for availability dots ───────────────────────────
  const { data: bookingsData } = useQuery({
    queryKey: ["filter-cal-bookings", hallId ?? "all"],
    queryFn: () => searchBookings(hallId ? { hallId } : {}, 0, 1000),
    staleTime: 60_000,
  });

  // Build date → Set<shift> map (non-cancelled only)
  const takenMap = useMemo(() => {
    const map = new Map<string, Set<"MORNING" | "EVENING">>();
    for (const b of bookingsData?.content ?? []) {
      if (b.status === "CANCELLED") continue;
      const set = map.get(b.weddingDate) ?? new Set<"MORNING" | "EVENING">();
      set.add(b.shift);
      map.set(b.weddingDate, set);
    }
    return map;
  }, [bookingsData]);

  // Bookings in the viewed month (for counter)
  const thisMonthCount = useMemo(() =>
    (bookingsData?.content ?? []).filter((b) => {
      if (b.status === "CANCELLED") return false;
      const d = new Date(b.weddingDate);
      return d.getFullYear() === viewYear && d.getMonth() === viewMonth;
    }).length,
    [bookingsData, viewYear, viewMonth]
  );

  // ── Close on outside click ─────────────────────────────────────────
  useEffect(() => {
    function handler(e: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(e.target as Node))
        setOpen(false);
    }
    if (open) document.addEventListener("mousedown", handler);
    return () => document.removeEventListener("mousedown", handler);
  }, [open]);

  // Sync view when value changes externally
  useEffect(() => {
    if (value) {
      const d = new Date(value + "T00:00:00");
      if (!isNaN(d.getTime())) { setViewYear(d.getFullYear()); setViewMonth(d.getMonth()); }
    }
  }, [value]);

  function prevMonth() {
    if (viewMonth === 0) { setViewMonth(11); setViewYear((y) => y - 1); }
    else setViewMonth((m) => m - 1);
  }
  function nextMonth() {
    if (viewMonth === 11) { setViewMonth(0); setViewYear((y) => y + 1); }
    else setViewMonth((m) => m + 1);
  }

  // ── Calendar geometry ─────────────────────────────────────────────
  const firstDay = new Date(viewYear, viewMonth, 1);
  const startOffset = (firstDay.getDay() + 6) % 7; // Mon = 0
  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
  const totalCells = Math.ceil((startOffset + daysInMonth) / 7) * 7;

  return (
    <div ref={containerRef} className="relative">
      {/* Input trigger */}
      <div
        className={cn(
          "flex h-9 w-full items-center gap-2 rounded-md border bg-white px-3 text-sm cursor-pointer transition-colors",
          open
            ? "border-blue-500 ring-2 ring-blue-500/20"
            : "border-gray-300 hover:border-gray-400"
        )}
        onClick={() => setOpen((o) => !o)}
      >
        <CalendarDays className="h-3.5 w-3.5 text-gray-400 shrink-0" />
        <span className={cn("flex-1 truncate", value ? "text-gray-800" : "text-gray-400")}>
          {value ? displayDate(value) : placeholder}
        </span>
        {value && (
          <button
            type="button"
            onClick={(e) => { e.stopPropagation(); onChange(""); }}
            className="text-gray-400 hover:text-gray-600 transition-colors shrink-0"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        )}
      </div>

      {/* Dropdown calendar */}
      {open && (
        <div className="absolute z-50 top-full mt-1 left-0 w-72 rounded-lg border border-blue-200 bg-white shadow-xl p-3">
          {/* Header label */}
          <p className="text-[11px] font-semibold text-blue-700 mb-2 uppercase tracking-wide">
            {hallId ? "Tình trạng sảnh — ấn vào ngày để chọn" : "Ấn vào ngày để chọn"}
          </p>

          {/* Month nav */}
          <div className="flex items-center justify-between mb-1">
            <button type="button" onClick={prevMonth}
              className="rounded p-1 hover:bg-blue-100 text-gray-600 transition-colors">
              <ChevronLeft className="h-4 w-4" />
            </button>
            <div className="flex items-center gap-2">
              <span className="text-xs font-semibold text-gray-800">
                {MONTH_NAMES_VI[viewMonth]} {viewYear}
              </span>
              {(viewYear !== today.getFullYear() || viewMonth !== today.getMonth()) && (
                <button type="button"
                  onClick={() => { setViewYear(today.getFullYear()); setViewMonth(today.getMonth()); }}
                  className="text-[10px] text-blue-500 hover:underline">
                  Hôm nay
                </button>
              )}
            </div>
            <button type="button" onClick={nextMonth}
              className="rounded p-1 hover:bg-blue-100 text-gray-600 transition-colors">
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>

          {/* Booking count */}
          {thisMonthCount > 0 && (
            <p className="text-[11px] text-rose-600 mb-1.5">
              {thisMonthCount} tiệc đã đặt trong tháng này
            </p>
          )}

          {/* Day headers */}
          <div className="grid grid-cols-7 mb-0.5">
            {DAY_NAMES_VI.map((d) => (
              <div key={d} className="text-center text-[10px] font-medium text-gray-400 py-0.5">
                {d}
              </div>
            ))}
          </div>

          {/* Day cells */}
          <div className="grid grid-cols-7 gap-0.5">
            {Array.from({ length: totalCells }).map((_, i) => {
              const dayNum = i - startOffset + 1;
              if (dayNum < 1 || dayNum > daysInMonth) return <div key={i} className="h-10" />;

              const dateStr = `${viewYear}-${String(viewMonth + 1).padStart(2, "0")}-${String(dayNum).padStart(2, "0")}`;
              const isToday = dateStr === todayStr;
              const isSelected = dateStr === value;
              const isDisabled = !!(minDate && dateStr < minDate) || !!(maxDate && dateStr > maxDate);

              const taken = takenMap.get(dateStr);
              const hasMorning = taken?.has("MORNING") ?? false;
              const hasEvening = taken?.has("EVENING") ?? false;
              const fullBooked = hasMorning && hasEvening;

              return (
                <button
                  key={i}
                  type="button"
                  disabled={isDisabled}
                  title={
                    fullBooked ? "Đã đặt cả 2 ca"
                    : hasMorning ? "Ca sáng đã đặt"
                    : hasEvening ? "Ca tối đã đặt"
                    : "Còn trống"
                  }
                  onClick={() => { onChange(dateStr); setOpen(false); }}
                  className={cn(
                    "h-10 flex flex-col items-center justify-center rounded-md relative transition-all select-none",
                    isDisabled && "opacity-30 cursor-not-allowed",
                    fullBooked && !isDisabled && "bg-gray-200 opacity-50 cursor-not-allowed",
                    isSelected && "bg-rose-100 ring-2 ring-rose-400",
                    !isSelected && isToday && !isDisabled && "bg-pink-50 ring-1 ring-pink-200",
                    !isSelected && !isToday && !isDisabled && !fullBooked && "hover:bg-white hover:shadow-sm cursor-pointer"
                  )}
                >
                  <span className={cn(
                    "text-[11px] leading-none font-medium",
                    isSelected ? "text-rose-700"
                    : isToday ? "text-pink-700"
                    : fullBooked ? "text-gray-400"
                    : "text-gray-700"
                  )}>
                    {dayNum}
                  </span>

                  {/* Shift dots */}
                  <div className="flex gap-0.5 mt-0.5">
                    <span className={cn("h-1.5 w-1.5 rounded-full", hasMorning ? "bg-amber-400" : "bg-gray-200")} />
                    <span className={cn("h-1.5 w-1.5 rounded-full", hasEvening ? "bg-indigo-500" : "bg-gray-200")} />
                  </div>
                </button>
              );
            })}
          </div>

          {/* Legend */}
          <div className="mt-2 flex flex-wrap gap-x-3 gap-y-1 pt-2 border-t border-blue-100 text-[10px] text-gray-500">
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
              Hết 2 ca
            </div>
          </div>

          {/* Clear */}
          {value && (
            <div className="mt-1.5 text-right">
              <button type="button"
                onClick={() => { onChange(""); setOpen(false); }}
                className="text-[10px] text-rose-500 hover:underline">
                Xóa chọn
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
