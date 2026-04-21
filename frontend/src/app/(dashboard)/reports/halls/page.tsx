"use client";

import { useState, useRef, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { Building2, TrendingUp, Users, AlertCircle } from "lucide-react";
import { cn } from "@/lib/utils";
import { formatCurrency, formatPercent } from "@/lib/formatters";
import { Card, CardContent } from "@/components/ui/card";
import { getHallRevenue } from "@/lib/api/reports";
import type { HallRevenueRow } from "@/types";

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

const HALL_COLORS = [
  "#f43f5e", "#fb923c", "#e879f9", "#818cf8",
  "#34d399", "#60a5fa", "#fbbf24", "#a78bfa",
];

// ── SVG Bar Chart ─────────────────────────────────────────────────

function HallBarChart({ halls }: { halls: HallRevenueRow[] }) {
  if (halls.length === 0) return null;

  const barW   = 56;
  const gap    = 18;
  const chartH = 140;
  const padL   = 36;
  const totalW = padL + halls.length * (barW + gap) - gap + 10;
  const maxRev = Math.max(...halls.map((h) => h.totalRevenue), 1);

  return (
    <div className="overflow-x-auto">
      <svg viewBox={`0 0 ${totalW} ${chartH + 52}`} className="w-full" style={{ minWidth: 300 }}>
        {[0, 25, 50, 75, 100].map((pct) => {
          const y = chartH - (pct / 100) * chartH;
          return (
            <g key={pct}>
              <line x1={padL} x2={totalW} y1={y} y2={y} stroke="#f1f5f9" strokeWidth={1} />
              <text x={padL - 4} y={y + 4} textAnchor="end" fontSize={9} fill="#94a3b8">{pct}%</text>
            </g>
          );
        })}

        {halls.map((hall, i) => {
          const x   = padL + i * (barW + gap);
          const pct = hall.totalRevenue / maxRev;
          const bH  = Math.max(pct * chartH, 2);
          const y   = chartH - bH;
          const col = HALL_COLORS[i % HALL_COLORS.length];

          return (
            <g key={hall.hallId}>
              <rect x={x} y={0} width={barW} height={chartH} rx={4} fill="#f8fafc" />
              <rect x={x} y={y} width={barW} height={bH} rx={4} fill={col} opacity={0.85} />
              {bH > 20 && (
                <text x={x + barW / 2} y={y + 14} textAnchor="middle" fontSize={9} fontWeight={700} fill="#fff">
                  {Math.round(pct * 100)}%
                </text>
              )}
              <text x={x + barW / 2} y={chartH + 14} textAnchor="middle" fontSize={9} fill="#64748b">
                {hall.hallName.replace("Sảnh ", "").replace("sanh ", "")}
              </text>
              <text x={x + barW / 2} y={chartH + 26} textAnchor="middle" fontSize={8} fill="#94a3b8">
                {hall.totalWeddings} tiệc
              </text>
              <text x={x + barW / 2} y={chartH + 38} textAnchor="middle" fontSize={8} fill="#94a3b8">
                {(hall.totalRevenue / 1_000_000).toFixed(0)}M
              </text>
            </g>
          );
        })}
      </svg>
    </div>
  );
}

// ── Page ──────────────────────────────────────────────────────────

export default function HallsReportPage() {
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear]   = useState(now.getFullYear());
  const selectedBtnRef    = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    selectedBtnRef.current?.scrollIntoView({
      behavior: "smooth", inline: "center", block: "nearest",
    });
  }, [month, year]);

  const { data: report, isLoading, isError } = useQuery({
    queryKey: ["reports", "halls", month, year],
    queryFn:  () => getHallRevenue(month, year),
  });

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">Phân tích sảnh tiệc</h1>
        <p className="mt-1 text-sm text-gray-500">
          Tỷ lệ doanh thu, số tiệc cưới và hiệu suất theo từng sảnh tiệc.
        </p>
      </div>

      {/* Month picker */}
      <div className="rounded-xl border border-gray-200 bg-white px-4 pb-3 pt-4 shadow-sm">
        <p className="mb-3 text-[11px] font-semibold uppercase tracking-widest text-gray-400">
          Chọn tháng báo cáo
        </p>
        <div className="flex gap-2 overflow-x-auto pb-1" style={{ scrollbarWidth: "thin" }}>
          {MONTH_RANGE.map((item) => {
            const isSelected = item.month === month && item.year === year;
            const isToday    = item.month === now.getMonth() + 1 && item.year === now.getFullYear();
            return (
              <button
                key={`${item.year}-${item.month}`}
                ref={isSelected ? selectedBtnRef : undefined}
                onClick={() => { setMonth(item.month); setYear(item.year); }}
                className={cn(
                  "relative shrink-0 rounded-lg px-3 py-2 text-center transition-all duration-200",
                  "focus:outline-none focus:ring-2 focus:ring-orange-400 focus:ring-offset-1",
                  isSelected
                    ? "scale-105 bg-orange-500 text-white shadow-md shadow-orange-200"
                    : "border border-gray-200 bg-gray-50 text-gray-600 hover:border-orange-300 hover:bg-orange-50 hover:text-orange-600"
                )}
              >
                {isToday && (
                  <span className={cn(
                    "absolute -right-1 -top-1 h-2.5 w-2.5 rounded-full border-2",
                    isSelected ? "border-orange-500 bg-yellow-300" : "border-white bg-orange-400"
                  )} />
                )}
                <div className="text-xs font-bold">{MONTH_NAMES_SHORT[item.month - 1]}</div>
                <div className={cn("text-[10px]", isSelected ? "text-orange-200" : "text-gray-400")}>
                  {item.year}
                </div>
              </button>
            );
          })}
        </div>
      </div>

      {isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải báo cáo. Vui lòng thử lại sau.
        </div>
      )}

      {isLoading && <Skeleton />}

      {report && (
        <>
          {/* Stat cards */}
          <div className="grid gap-4 sm:grid-cols-3">
            <Card>
              <CardContent className="p-5">
                <div className="flex items-start justify-between">
                  <div>
                    <p className="text-sm text-gray-500">Tổng doanh thu</p>
                    <p className="mt-1 text-2xl font-bold text-gray-900">{formatCurrency(report.monthlyTotal)}</p>
                    <p className="mt-1 text-xs text-gray-400">{report.reportMonthDisplay}</p>
                  </div>
                  <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-orange-50">
                    <TrendingUp className="h-5 w-5 text-orange-600" />
                  </div>
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-5">
                <div className="flex items-start justify-between">
                  <div>
                    <p className="text-sm text-gray-500">Tổng tiệc cưới</p>
                    <p className="mt-1 text-2xl font-bold text-gray-900">{report.totalWeddingCount}</p>
                    <p className="mt-1 text-xs text-gray-400">tất cả sảnh</p>
                  </div>
                  <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-rose-50">
                    <Users className="h-5 w-5 text-rose-600" />
                  </div>
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-5">
                <div className="flex items-start justify-between">
                  <div>
                    <p className="text-sm text-gray-500">Số sảnh có tiệc</p>
                    <p className="mt-1 text-2xl font-bold text-gray-900">
                      {report.halls.filter((h) => h.totalWeddings > 0).length}
                      <span className="ml-1 text-sm font-normal text-gray-400">/ {report.halls.length}</span>
                    </p>
                    <p className="mt-1 text-xs text-gray-400">sảnh hoạt động</p>
                  </div>
                  <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-blue-50">
                    <Building2 className="h-5 w-5 text-blue-600" />
                  </div>
                </div>
              </CardContent>
            </Card>
          </div>

          {report.halls.length === 0 || report.totalWeddingCount === 0 ? (
            <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-gray-300 bg-white py-24 text-center">
              <Building2 className="mb-4 h-12 w-12 text-gray-300" />
              <p className="text-sm font-medium text-gray-500">Không có tiệc cưới nào trong tháng này</p>
              <p className="mt-1 text-xs text-gray-400">{report.reportMonthDisplay}</p>
            </div>
          ) : (
            <>
              {/* Bar chart */}
              <div className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
                <h2 className="mb-4 text-sm font-semibold text-gray-800">
                  Biểu đồ doanh thu theo sảnh — {report.reportMonthDisplay}
                </h2>
                <HallBarChart halls={report.halls} />
              </div>

              {/* Detail table */}
              <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white shadow-sm">
                <table className="w-full border-collapse text-sm">
                  <colgroup>
                    <col className="w-10" /><col /><col className="w-28" />
                    <col className="w-28" /><col className="w-36" /><col className="w-36" /><col className="w-44" />
                  </colgroup>
                  <thead>
                    <tr className="bg-gray-50">
                      <th className="border-b border-r border-gray-200 px-3 py-2.5 text-center text-xs font-semibold text-gray-600">STT</th>
                      <th className="border-b border-r border-gray-200 px-3 py-2.5 text-left text-xs font-semibold text-gray-600">Tên sảnh</th>
                      <th className="border-b border-r border-gray-200 px-3 py-2.5 text-center text-xs font-semibold text-gray-600">Số tiệc cưới</th>
                      <th className="border-b border-r border-gray-200 px-3 py-2.5 text-center text-xs font-semibold text-gray-600">TB số bàn</th>
                      <th className="border-b border-r border-gray-200 px-3 py-2.5 text-right text-xs font-semibold text-gray-600">Tổng doanh thu</th>
                      <th className="border-b border-r border-gray-200 px-3 py-2.5 text-right text-xs font-semibold text-gray-600">DT TB / tiệc</th>
                      <th className="border-b border-gray-200 px-3 py-2.5 text-center text-xs font-semibold text-gray-600">Tỷ lệ</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.halls.map((hall, i) => (
                      <tr key={hall.hallId} className="transition-colors hover:bg-gray-50/60">
                        <td className="border-b border-r border-gray-200 px-3 py-3 text-center text-xs text-gray-500">{hall.stt}</td>
                        <td className="border-b border-r border-gray-200 px-3 py-3">
                          <div className="flex items-center gap-2.5">
                            <span
                              className="h-3 w-3 shrink-0 rounded-full"
                              style={{ backgroundColor: HALL_COLORS[i % HALL_COLORS.length] }}
                            />
                            <span className="font-medium text-gray-900">{hall.hallName}</span>
                          </div>
                          <div className="ml-5.5 mt-0.5 text-xs text-gray-400">tối đa {hall.maxTables} bàn</div>
                        </td>
                        <td className="border-b border-r border-gray-200 px-3 py-3 text-center">
                          <span className="font-medium text-gray-800">{hall.totalWeddings}</span>
                          <span className="ml-1 text-xs text-gray-400">tiệc</span>
                        </td>
                        <td className="border-b border-r border-gray-200 px-3 py-3 text-center text-gray-700">
                          {hall.avgTableCount > 0 ? hall.avgTableCount : "—"}
                        </td>
                        <td className="border-b border-r border-gray-200 px-3 py-3 text-right font-medium text-gray-900">
                          {hall.totalRevenue > 0 ? formatCurrency(hall.totalRevenue) : <span className="text-gray-300">—</span>}
                        </td>
                        <td className="border-b border-r border-gray-200 px-3 py-3 text-right text-gray-700">
                          {hall.avgRevenuePerWedding > 0 ? formatCurrency(hall.avgRevenuePerWedding) : <span className="text-gray-300">—</span>}
                        </td>
                        <td className="border-b border-gray-200 px-3 py-3">
                          <div className="flex items-center gap-2">
                            <div className="h-2 flex-1 overflow-hidden rounded-full bg-gray-100">
                              <div
                                className="h-full rounded-full"
                                style={{
                                  width: `${Math.min(hall.revenuePercent, 100)}%`,
                                  backgroundColor: HALL_COLORS[i % HALL_COLORS.length],
                                }}
                              />
                            </div>
                            <span className="w-10 shrink-0 text-right text-xs font-medium tabular-nums text-gray-700">
                              {formatPercent(hall.revenuePercent)}
                            </span>
                          </div>
                        </td>
                      </tr>
                    ))}
                    {/* Total row */}
                    <tr className="bg-gray-100 font-semibold text-gray-900">
                      <td colSpan={2} className="border-t-2 border-gray-300 px-3 py-3 text-right text-sm">Tổng cộng</td>
                      <td className="border-l border-r border-t-2 border-gray-300 px-3 py-3 text-center">{report.totalWeddingCount}</td>
                      <td className="border-r border-t-2 border-gray-300 px-3 py-3" />
                      <td className="border-r border-t-2 border-gray-300 px-3 py-3 text-right text-rose-600">{formatCurrency(report.monthlyTotal)}</td>
                      <td className="border-r border-t-2 border-gray-300 px-3 py-3" />
                      <td className="border-t-2 border-gray-300 px-3 py-3 text-center">100%</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </>
          )}
        </>
      )}
    </div>
  );
}

function Skeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-3">
        {[0, 1, 2].map((i) => (
          <Card key={i}>
            <CardContent className="space-y-3 p-5">
              <div className="h-4 w-24 animate-pulse rounded bg-gray-200" />
              <div className="h-7 w-32 animate-pulse rounded bg-gray-200" />
            </CardContent>
          </Card>
        ))}
      </div>
      <div className="h-64 animate-pulse rounded-xl border border-gray-200 bg-gray-100" />
      <div className="h-48 animate-pulse rounded-xl border border-gray-200 bg-gray-100" />
    </div>
  );
}
