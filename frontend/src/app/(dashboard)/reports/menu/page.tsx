"use client";

import { useState, useRef, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { UtensilsCrossed, Wrench, AlertCircle } from "lucide-react";
import { cn } from "@/lib/utils";
import { formatCurrency } from "@/lib/formatters";
import { Card, CardContent } from "@/components/ui/card";
import { getMenuServiceReport } from "@/lib/api/reports";
import type { FoodRow, ServiceRow } from "@/types";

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

const ITEM_COLORS = [
  "#10b981","#3b82f6","#f59e0b","#ec4899","#8b5cf6",
  "#14b8a6","#f97316","#6366f1","#ef4444","#84cc16",
];

// ── Horizontal Bar Chart ───────────────────────────────────────────

function HBarChart({ rows, colorOffset = 0 }: {
  rows: { name: string; revenue: number; percent: number }[];
  colorOffset?: number;
}) {
  if (rows.length === 0) return null;
  const top = rows.slice(0, 8);
  return (
    <div className="space-y-2">
      {top.map((row, i) => (
        <div key={i} className="flex items-center gap-3">
          <div className="w-32 shrink-0 truncate text-right text-xs text-gray-600" title={row.name}>
            {row.name}
          </div>
          <div className="relative h-6 flex-1 overflow-hidden rounded bg-gray-100">
            <div
              className="absolute inset-y-0 left-0 rounded"
              style={{
                width: `${Math.max(row.percent, 1)}%`,
                backgroundColor: ITEM_COLORS[(i + colorOffset) % ITEM_COLORS.length] + "cc",
              }}
            />
            <span className="absolute inset-y-0 right-2 flex items-center text-xs font-medium text-gray-700">
              {formatCurrency(row.revenue)}
            </span>
          </div>
          <div className="w-10 shrink-0 text-right text-xs text-gray-500">
            {Number(row.percent).toFixed(1)}%
          </div>
        </div>
      ))}
    </div>
  );
}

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
                ? "bg-emerald-600 text-white font-semibold"
                : "bg-gray-100 text-gray-600 hover:bg-emerald-50",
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

// ── Food Table ─────────────────────────────────────────────────────

function FoodTable({ foods }: { foods: FoodRow[] }) {
  return (
    <div className="overflow-x-auto rounded-lg border border-gray-200">
      <table className="w-full min-w-[700px] text-sm">
        <thead className="bg-emerald-50 text-xs uppercase text-emerald-700">
          <tr>
            <th className="px-3 py-3 text-left">STT</th>
            <th className="px-3 py-3 text-left">Tên món ăn</th>
            <th className="px-3 py-3 text-left">Phân loại</th>
            <th className="px-3 py-3 text-right">Đơn giá</th>
            <th className="px-3 py-3 text-right">Số tiệc</th>
            <th className="px-3 py-3 text-right">Tổng SL</th>
            <th className="px-3 py-3 text-right">Doanh thu</th>
            <th className="px-3 py-3 text-right">Tỷ lệ</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100">
          {foods.map((row) => (
            <tr key={row.stt} className="hover:bg-gray-50">
              <td className="px-3 py-2.5 text-gray-400">{row.stt}</td>
              <td className="px-3 py-2.5 font-medium">{row.foodName}</td>
              <td className="px-3 py-2.5 text-gray-500">{row.category || "—"}</td>
              <td className="px-3 py-2.5 text-right">{formatCurrency(row.unitPrice)}</td>
              <td className="px-3 py-2.5 text-right">{row.orderCount}</td>
              <td className="px-3 py-2.5 text-right">{row.totalQuantity}</td>
              <td className="px-3 py-2.5 text-right font-semibold text-emerald-700">
                {formatCurrency(row.totalRevenue)}
              </td>
              <td className="px-3 py-2.5 text-right">
                <div className="flex items-center justify-end gap-1.5">
                  <div className="h-1.5 w-16 overflow-hidden rounded-full bg-gray-200">
                    <div
                      className="h-full rounded-full bg-emerald-500"
                      style={{ width: `${Math.min(Number(row.revenuePercent), 100)}%` }}
                    />
                  </div>
                  <span className="text-xs text-gray-500">{Number(row.revenuePercent).toFixed(1)}%</span>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

// ── Service Table ──────────────────────────────────────────────────

function ServiceTable({ services }: { services: ServiceRow[] }) {
  return (
    <div className="overflow-x-auto rounded-lg border border-gray-200">
      <table className="w-full min-w-[700px] text-sm">
        <thead className="bg-blue-50 text-xs uppercase text-blue-700">
          <tr>
            <th className="px-3 py-3 text-left">STT</th>
            <th className="px-3 py-3 text-left">Tên dịch vụ</th>
            <th className="px-3 py-3 text-left">Đơn vị</th>
            <th className="px-3 py-3 text-right">Đơn giá</th>
            <th className="px-3 py-3 text-right">Số tiệc</th>
            <th className="px-3 py-3 text-right">Tổng SL</th>
            <th className="px-3 py-3 text-right">Doanh thu</th>
            <th className="px-3 py-3 text-right">Tỷ lệ</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100">
          {services.map((row) => (
            <tr key={row.stt} className="hover:bg-gray-50">
              <td className="px-3 py-2.5 text-gray-400">{row.stt}</td>
              <td className="px-3 py-2.5 font-medium">{row.serviceName}</td>
              <td className="px-3 py-2.5 text-gray-500">{row.unit || "—"}</td>
              <td className="px-3 py-2.5 text-right">{formatCurrency(row.unitPrice)}</td>
              <td className="px-3 py-2.5 text-right">{row.orderCount}</td>
              <td className="px-3 py-2.5 text-right">{row.totalQuantity}</td>
              <td className="px-3 py-2.5 text-right font-semibold text-blue-700">
                {formatCurrency(row.totalRevenue)}
              </td>
              <td className="px-3 py-2.5 text-right">
                <div className="flex items-center justify-end gap-1.5">
                  <div className="h-1.5 w-16 overflow-hidden rounded-full bg-gray-200">
                    <div
                      className="h-full rounded-full bg-blue-500"
                      style={{ width: `${Math.min(Number(row.revenuePercent), 100)}%` }}
                    />
                  </div>
                  <span className="text-xs text-gray-500">{Number(row.revenuePercent).toFixed(1)}%</span>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

// ── Page ───────────────────────────────────────────────────────────

export default function MenuReportPage() {
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear]   = useState(now.getFullYear());

  const { data, isLoading, isError } = useQuery({
    queryKey: ["reports", "menu", month, year],
    queryFn: () => getMenuServiceReport(month, year),
  });

  const hasFood    = (data?.foods?.length ?? 0) > 0;
  const hasService = (data?.services?.length ?? 0) > 0;
  const isEmpty    = !hasFood && !hasService;

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">Thực đơn &amp; Dịch vụ</h1>
        <p className="mt-1 text-sm text-gray-500">
          Thống kê món ăn và dịch vụ đã sử dụng trong các tiệc cưới đã xác nhận / hoàn thành.
        </p>
      </div>

      {/* Month picker */}
      <MonthPicker month={month} year={year} onChange={(m, y) => { setMonth(m); setYear(y); }} />

      {/* Loading */}
      {isLoading && (
        <div className="flex h-40 items-center justify-center">
          <div className="h-8 w-8 animate-spin rounded-full border-4 border-emerald-200 border-t-emerald-600" />
        </div>
      )}

      {/* Error */}
      {isError && !isLoading && (
        <div className="flex items-center gap-3 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-5 w-5 shrink-0" />
          Không thể tải dữ liệu. Vui lòng thử lại.
        </div>
      )}

      {/* Empty state */}
      {!isLoading && !isError && isEmpty && (
        <div className="flex flex-col items-center justify-center rounded-xl border-2 border-dashed border-gray-200 bg-gray-50 py-16">
          <UtensilsCrossed className="mb-4 h-12 w-12 text-gray-300" />
          <p className="text-base font-medium text-gray-500">Chưa có dữ liệu</p>
          <p className="mt-1 text-sm text-gray-400">
            Không có tiệc cưới nào trong {data?.reportMonthDisplay ?? `Tháng ${month}/${year}`}.
          </p>
        </div>
      )}

      {/* Data */}
      {!isLoading && !isError && !isEmpty && data && (
        <>
          {/* Stat cards */}
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <Card className="border-emerald-100 bg-emerald-50">
              <CardContent className="p-4">
                <p className="text-xs text-emerald-600">DT món ăn</p>
                <p className="mt-1 text-lg font-bold text-emerald-700">{formatCurrency(data.totalFoodRevenue)}</p>
              </CardContent>
            </Card>
            <Card className="border-blue-100 bg-blue-50">
              <CardContent className="p-4">
                <p className="text-xs text-blue-600">DT dịch vụ</p>
                <p className="mt-1 text-lg font-bold text-blue-700">{formatCurrency(data.totalServiceRevenue)}</p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-4">
                <p className="text-xs text-gray-500">Món ăn sử dụng</p>
                <p className="mt-1 text-lg font-bold text-gray-800">{data.foods.length} món</p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-4">
                <p className="text-xs text-gray-500">Dịch vụ sử dụng</p>
                <p className="mt-1 text-lg font-bold text-gray-800">{data.services.length} dịch vụ</p>
              </CardContent>
            </Card>
          </div>

          {/* Food section */}
          {hasFood && (
            <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
              <div className="mb-4 flex items-center gap-2">
                <UtensilsCrossed className="h-5 w-5 text-emerald-600" />
                <h2 className="font-semibold text-gray-800">Món ăn</h2>
                <span className="ml-auto text-xs text-gray-400">
                  {data.totalFoodOrderCount} lượt đặt · {data.foods.length} loại
                </span>
              </div>
              <div className="mb-5">
                <HBarChart
                  rows={data.foods.map((f) => ({ name: f.foodName, revenue: f.totalRevenue, percent: Number(f.revenuePercent) }))}
                  colorOffset={0}
                />
              </div>
              <FoodTable foods={data.foods} />
            </div>
          )}

          {/* Service section */}
          {hasService && (
            <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
              <div className="mb-4 flex items-center gap-2">
                <Wrench className="h-5 w-5 text-blue-600" />
                <h2 className="font-semibold text-gray-800">Dịch vụ</h2>
                <span className="ml-auto text-xs text-gray-400">
                  {data.totalServiceOrderCount} lượt đặt · {data.services.length} loại
                </span>
              </div>
              <div className="mb-5">
                <HBarChart
                  rows={data.services.map((s) => ({ name: s.serviceName, revenue: s.totalRevenue, percent: Number(s.revenuePercent) }))}
                  colorOffset={3}
                />
              </div>
              <ServiceTable services={data.services} />
            </div>
          )}
        </>
      )}
    </div>
  );
}
