"use client";

import { useState, useRef, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { CalendarDays, AlertCircle } from "lucide-react";
import { cn } from "@/lib/utils";
import { Card, CardContent } from "@/components/ui/card";
import { getBookingStatusReport } from "@/lib/api/reports";

// ── Constants ─────────────────────────────────────────────────────

const now = new Date();

const MONTH_NAMES_SHORT = [
  "Th.1","Th.2","Th.3","Th.4","Th.5","Th.6",
  "Th.7","Th.8","Th.9","Th.10","Th.11","Th.12",
];

const MONTH_RANGE = (() => {
  const result: { month: number; year: number }[] = [];
  for (let y = now.getFullYear() - 1; y <= now.getFullYear() + 1; y++)
    for (let m = 1; m <= 12; m++) result.push({ month: m, year: y });
  return result;
})();

const STATUS_COLORS: Record<string, string> = {
  PENDING:   "#f59e0b",
  CONFIRMED: "#3b82f6",
  COMPLETED: "#10b981",
  CANCELLED: "#ef4444",
};

const SHIFT_COLORS: Record<string, string> = {
  MORNING: "#fb923c",
  EVENING: "#818cf8",
};

// ── Month Picker ───────────────────────────────────────────────────

function MonthPicker({
  month, year, onChange,
}: { month: number; year: number; onChange: (m: number, y: number) => void }) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const activeIdx = MONTH_RANGE.findIndex((r) => r.month === month && r.year === year);

  useEffect(() => {
    const el = scrollRef.current?.children[activeIdx] as HTMLElement | undefined;
    el?.scrollIntoView({ inline: "center", block: "nearest" });
  }, [activeIdx]);

  return (
    <div className="overflow-x-auto pb-1">
      <div ref={scrollRef} className="flex gap-1" style={{ minWidth: "max-content" }}>
        {MONTH_RANGE.map((r, i) => (
          <button
            key={i}
            onClick={() => onChange(r.month, r.year)}
            className={cn(
              "flex flex-col items-center rounded-lg px-3 py-2 text-xs transition-colors",
              r.month === month && r.year === year
                ? "bg-blue-600 text-white font-semibold"
                : "bg-gray-100 text-gray-600 hover:bg-blue-50",
              r.year !== now.getFullYear() && "opacity-60"
            )}
          >
            <span>{MONTH_NAMES_SHORT[r.month - 1]}</span>
            <span className="text-[10px] opacity-75">{r.year}</span>
          </button>
        ))}
      </div>
    </div>
  );
}

// ── Donut Chart (SVG) ──────────────────────────────────────────────

function DonutChart({ segments }: { segments: { label: string; value: number; color: string }[] }) {
  const total = segments.reduce((s, x) => s + x.value, 0);
  if (total === 0) return null;

  const r = 40;
  const cx = 60;
  const cy = 60;
  let cumAngle = -Math.PI / 2;

  return (
    <svg viewBox="0 0 120 120" className="w-full max-w-[140px]">
      {segments.map((seg, i) => {
        const angle = (seg.value / total) * 2 * Math.PI;
        const x1 = cx + r * Math.cos(cumAngle);
        const y1 = cy + r * Math.sin(cumAngle);
        cumAngle += angle;
        const x2 = cx + r * Math.cos(cumAngle);
        const y2 = cy + r * Math.sin(cumAngle);
        const large = angle > Math.PI ? 1 : 0;
        return (
          <path
            key={i}
            d={`M ${cx} ${cy} L ${x1} ${y1} A ${r} ${r} 0 ${large} 1 ${x2} ${y2} Z`}
            fill={seg.color}
            stroke="white"
            strokeWidth="1.5"
          />
        );
      })}
      {/* Inner circle (donut hole) */}
      <circle cx={cx} cy={cy} r={24} fill="white" />
      <text x={cx} y={cy - 4} textAnchor="middle" className="text-xs font-bold" fontSize="14" fill="#1f2937">
        {total}
      </text>
      <text x={cx} y={cy + 10} textAnchor="middle" fontSize="7" fill="#6b7280">
        tiệc
      </text>
    </svg>
  );
}

// ── Page ───────────────────────────────────────────────────────────

export default function BookingsReportPage() {
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear]   = useState(now.getFullYear());

  const { data, isLoading, isError } = useQuery({
    queryKey: ["reports", "bookings", month, year],
    queryFn: () => getBookingStatusReport(month, year),
  });

  const isEmpty = !data || data.totalBookings === 0;

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">Đặt tiệc &amp; Trạng thái</h1>
        <p className="mt-1 text-sm text-gray-500">
          Phân bổ trạng thái đặt tiệc và phân ca trong tháng.
        </p>
      </div>

      {/* Month picker */}
      <MonthPicker month={month} year={year} onChange={(m, y) => { setMonth(m); setYear(y); }} />

      {/* Loading */}
      {isLoading && (
        <div className="flex h-40 items-center justify-center">
          <div className="h-8 w-8 animate-spin rounded-full border-4 border-blue-200 border-t-blue-600" />
        </div>
      )}

      {/* Error */}
      {isError && !isLoading && (
        <div className="flex items-center gap-3 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-5 w-5 shrink-0" />
          Không thể tải dữ liệu. Vui lòng thử lại.
        </div>
      )}

      {/* Empty */}
      {!isLoading && !isError && isEmpty && (
        <div className="flex flex-col items-center justify-center rounded-xl border-2 border-dashed border-gray-200 bg-gray-50 py-16">
          <CalendarDays className="mb-4 h-12 w-12 text-gray-300" />
          <p className="text-base font-medium text-gray-500">Chưa có dữ liệu</p>
          <p className="mt-1 text-sm text-gray-400">
            Không có đặt tiệc nào trong {data?.reportMonthDisplay ?? `Tháng ${month}/${year}`}.
          </p>
        </div>
      )}

      {/* Data */}
      {!isLoading && !isError && !isEmpty && data && (
        <>
          {/* Top stat cards */}
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            {[
              { label: "Chờ xác nhận", count: data.pendingCount,   color: "amber",  key: "PENDING"   },
              { label: "Đã xác nhận",  count: data.confirmedCount, color: "blue",   key: "CONFIRMED" },
              { label: "Hoàn thành",   count: data.completedCount, color: "green",  key: "COMPLETED" },
              { label: "Đã hủy",       count: data.cancelledCount, color: "red",    key: "CANCELLED" },
            ].map((item) => (
              <Card key={item.key} className="overflow-hidden">
                <div className="h-1" style={{ backgroundColor: STATUS_COLORS[item.key] }} />
                <CardContent className="p-4">
                  <p className="text-xs text-gray-500">{item.label}</p>
                  <p className="mt-1 text-2xl font-bold text-gray-800">{item.count}</p>
                  <p className="text-xs text-gray-400">tiệc</p>
                </CardContent>
              </Card>
            ))}
          </div>

          {/* Charts row */}
          <div className="grid gap-4 sm:grid-cols-2">
            {/* Status donut */}
            <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
              <h2 className="mb-4 font-semibold text-gray-800">Phân bổ trạng thái</h2>
              <div className="flex items-center gap-6">
                <DonutChart
                  segments={data.statusRows.map((r) => ({
                    label: r.statusDisplay,
                    value: r.count,
                    color: STATUS_COLORS[r.status] ?? "#9ca3af",
                  }))}
                />
                <div className="flex-1 space-y-2">
                  {data.statusRows.map((row) => (
                    <div key={row.status} className="flex items-center justify-between gap-2 text-sm">
                      <div className="flex items-center gap-2">
                        <span
                          className="h-3 w-3 rounded-full"
                          style={{ backgroundColor: STATUS_COLORS[row.status] ?? "#9ca3af" }}
                        />
                        <span className="text-gray-700">{row.statusDisplay}</span>
                      </div>
                      <span className="font-semibold text-gray-800">{row.count}</span>
                      <span className="text-xs text-gray-400 w-10 text-right">{Number(row.percent).toFixed(1)}%</span>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            {/* Shift donut */}
            <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
              <h2 className="mb-4 font-semibold text-gray-800">Phân ca tiệc</h2>
              <div className="flex items-center gap-6">
                <DonutChart
                  segments={data.shiftRows.map((r) => ({
                    label: r.shiftDisplay,
                    value: r.count,
                    color: SHIFT_COLORS[r.shift] ?? "#9ca3af",
                  }))}
                />
                <div className="flex-1 space-y-2">
                  {data.shiftRows.map((row) => (
                    <div key={row.shift} className="flex items-center justify-between gap-2 text-sm">
                      <div className="flex items-center gap-2">
                        <span
                          className="h-3 w-3 rounded-full"
                          style={{ backgroundColor: SHIFT_COLORS[row.shift] ?? "#9ca3af" }}
                        />
                        <span className="text-gray-700">{row.shiftDisplay}</span>
                      </div>
                      <span className="font-semibold text-gray-800">{row.count}</span>
                      <span className="text-xs text-gray-400 w-10 text-right">{Number(row.percent).toFixed(1)}%</span>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>

          {/* Status detail table */}
          <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
            <h2 className="mb-4 font-semibold text-gray-800">Chi tiết theo trạng thái</h2>
            <div className="overflow-x-auto rounded-lg border border-gray-200">
              <table className="w-full text-sm">
                <thead className="bg-gray-50 text-xs uppercase text-gray-500">
                  <tr>
                    <th className="px-4 py-3 text-left">Trạng thái</th>
                    <th className="px-4 py-3 text-right">Số tiệc</th>
                    <th className="px-4 py-3 text-right">Tỷ lệ</th>
                    <th className="px-4 py-3">Biểu đồ</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {data.statusRows.map((row) => (
                    <tr key={row.status} className="hover:bg-gray-50">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-2">
                          <span
                            className="h-2.5 w-2.5 rounded-full"
                            style={{ backgroundColor: STATUS_COLORS[row.status] ?? "#9ca3af" }}
                          />
                          <span>{row.statusDisplay}</span>
                        </div>
                      </td>
                      <td className="px-4 py-3 text-right font-semibold">{row.count}</td>
                      <td className="px-4 py-3 text-right text-gray-500">{Number(row.percent).toFixed(1)}%</td>
                      <td className="px-4 py-3">
                        <div className="h-2 overflow-hidden rounded-full bg-gray-100">
                          <div
                            className="h-full rounded-full"
                            style={{
                              width: `${Math.min(Number(row.percent), 100)}%`,
                              backgroundColor: STATUS_COLORS[row.status] ?? "#9ca3af",
                            }}
                          />
                        </div>
                      </td>
                    </tr>
                  ))}
                  <tr className="bg-gray-50 font-semibold">
                    <td className="px-4 py-3">Tổng cộng</td>
                    <td className="px-4 py-3 text-right">{data.totalBookings}</td>
                    <td className="px-4 py-3 text-right">100%</td>
                    <td className="px-4 py-3" />
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
