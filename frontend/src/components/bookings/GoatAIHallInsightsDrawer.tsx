"use client";

import { useState, useRef } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  X,
  Sparkles,
  Download,
  TrendingUp,
  TrendingDown,
  Minus,
  ChevronDown,
  ChevronUp,
  Star,
  Trophy,
  AlertTriangle,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { formatCurrency } from "@/lib/formatters";
import { getHallInsights } from "@/lib/api/ai";
import type { HallPerformance, MonthlyStat } from "@/types";

// ── Helpers ─────────────────────────────────────────────────────────

const MONTH_COLORS = ["bg-violet-300", "bg-violet-500", "bg-violet-700"];
const TREND_ICON = {
  UP: <TrendingUp className="h-3.5 w-3.5 text-emerald-500" />,
  DOWN: <TrendingDown className="h-3.5 w-3.5 text-red-500" />,
  STABLE: <Minus className="h-3.5 w-3.5 text-gray-400" />,
};
const PERF_BADGE: Record<string, string> = {
  GOOD: "bg-emerald-100 text-emerald-700",
  AVERAGE: "bg-amber-100 text-amber-700",
  POOR: "bg-red-100 text-red-700",
};
const PERF_LABEL: Record<string, string> = {
  GOOD: "Tốt",
  AVERAGE: "Trung bình",
  POOR: "Kém",
};

function viMonth(iso: string) {
  const [y, m] = iso.split("-");
  return `T${parseInt(m)}/${y.slice(2)}`;
}

function exportCSV(halls: HallPerformance[]) {
  const rows = [
    ["Sảnh", "Loại", "Bàn tối đa", "Đánh giá", "Doanh thu (3 tháng)", "Lấp đầy TB%", "Xu hướng"],
    ...halls.map((h) => [
      h.name, h.hallTypeName, h.maxTables,
      h.rating ?? "N/A",
      h.totalRevenue,
      h.avgOccupancyRate + "%",
      h.trend,
    ]),
  ];
  const csv = rows.map((r) => r.join(",")).join("\n");
  const blob = new Blob(["\uFEFF" + csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `goatai_hall_insights_${new Date().toISOString().slice(0, 10)}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}

// ── Bar Chart (PC) ───────────────────────────────────────────────────

function BarChart({ halls }: { halls: HallPerformance[] }) {
  const [mode, setMode] = useState<"bookings" | "revenue">("bookings");
  const maxVal = Math.max(
    1,
    ...halls.flatMap((h) =>
      h.monthlyStats.map((m) => (mode === "bookings" ? m.bookingCount : m.revenue))
    )
  );

  return (
    <div>
      <div className="mb-3 flex items-center gap-2">
        <button
          onClick={() => setMode("bookings")}
          className={cn("rounded-full px-3 py-1 text-xs font-medium transition-colors",
            mode === "bookings" ? "bg-violet-600 text-white" : "bg-gray-100 text-gray-600 hover:bg-gray-200")}
        >
          Số tiệc
        </button>
        <button
          onClick={() => setMode("revenue")}
          className={cn("rounded-full px-3 py-1 text-xs font-medium transition-colors",
            mode === "revenue" ? "bg-violet-600 text-white" : "bg-gray-100 text-gray-600 hover:bg-gray-200")}
        >
          Doanh thu
        </button>
        <div className="ml-auto flex items-center gap-2 text-[10px] text-gray-400">
          {halls[0]?.monthlyStats.map((m, i) => (
            <span key={m.month} className="flex items-center gap-1">
              <span className={cn("inline-block h-2 w-2 rounded-sm", MONTH_COLORS[i])} />
              {viMonth(m.month)}
            </span>
          ))}
        </div>
      </div>

      <div className="overflow-x-auto">
        <div className="flex items-end gap-3 pb-2" style={{ minWidth: Math.max(400, halls.length * 80) }}>
          {halls.map((hall) => (
            <div key={hall.id} className="flex flex-1 flex-col items-center gap-1 min-w-[60px]">
              {/* Bars */}
              <div className="flex items-end gap-0.5 h-32 w-full justify-center">
                {hall.monthlyStats.map((stat, i) => {
                  const val = mode === "bookings" ? stat.bookingCount : stat.revenue;
                  const pct = maxVal > 0 ? (val / maxVal) * 100 : 0;
                  return (
                    <div
                      key={stat.month}
                      className={cn("flex-1 rounded-t transition-all", MONTH_COLORS[i])}
                      style={{ height: `${Math.max(pct, 2)}%` }}
                      title={mode === "bookings"
                        ? `${viMonth(stat.month)}: ${stat.bookingCount} tiệc`
                        : `${viMonth(stat.month)}: ${formatCurrency(stat.revenue)}`}
                    />
                  );
                })}
              </div>
              {/* Hall name */}
              <p className="text-[10px] text-gray-500 text-center leading-tight truncate w-full px-0.5">
                {hall.name}
              </p>
              {/* Occupancy badge */}
              <span className={cn("rounded-full px-1.5 py-0.5 text-[9px] font-semibold", PERF_BADGE[hall.performanceLevel])}>
                {hall.avgOccupancyRate}%
              </span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

// ── Accordion insight item ───────────────────────────────────────────

function InsightAccordion({ hall, isBest, isWorst }: { hall: HallPerformance; isBest: boolean; isWorst: boolean }) {
  const [open, setOpen] = useState(false);
  return (
    <div className={cn("rounded-xl border", isWorst ? "border-red-200 bg-red-50/50" : isBest ? "border-emerald-200 bg-emerald-50/50" : "border-gray-200 bg-white")}>
      <button
        onClick={() => setOpen((o) => !o)}
        className="flex w-full items-center gap-3 px-4 py-3 text-left"
      >
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2 flex-wrap">
            <p className="text-sm font-semibold text-gray-900 truncate">{hall.name}</p>
            {isBest && <Trophy className="h-3.5 w-3.5 text-amber-500 shrink-0" />}
            {isWorst && <AlertTriangle className="h-3.5 w-3.5 text-red-500 shrink-0" />}
            <span className={cn("rounded-full px-1.5 py-0.5 text-[10px] font-semibold", PERF_BADGE[hall.performanceLevel])}>
              {PERF_LABEL[hall.performanceLevel]}
            </span>
            {TREND_ICON[hall.trend]}
          </div>
          <p className="text-[11px] text-gray-500 mt-0.5">
            {formatCurrency(hall.totalRevenue)} · {hall.avgOccupancyRate}% lấp đầy
            {hall.rating != null && ` · ★ ${hall.rating.toFixed(1)}`}
          </p>
        </div>
        {open ? <ChevronUp className="h-4 w-4 text-gray-400 shrink-0" /> : <ChevronDown className="h-4 w-4 text-gray-400 shrink-0" />}
      </button>

      {open && (
        <div className="border-t border-gray-100 px-4 py-3 space-y-3">
          {/* AI insights */}
          <div>
            <p className="text-[11px] font-semibold text-gray-500 uppercase tracking-wide mb-1.5">Phân tích AI</p>
            <ul className="space-y-1.5">
              {hall.insights.map((ins, i) => (
                <li key={i} className="flex gap-2 text-xs text-gray-700 leading-snug">
                  <span className="shrink-0 text-violet-500 mt-0.5">•</span>
                  {ins}
                </li>
              ))}
            </ul>
          </div>
          {/* Suggestions */}
          {hall.suggestions.length > 0 && (
            <div>
              <p className="text-[11px] font-semibold text-gray-500 uppercase tracking-wide mb-1.5">Đề xuất hành động</p>
              <ul className="space-y-1.5">
                {hall.suggestions.map((s, i) => (
                  <li key={i} className="flex gap-2 text-xs text-emerald-700 leading-snug">
                    <span className="shrink-0 text-emerald-500 mt-0.5">→</span>
                    {s}
                  </li>
                ))}
              </ul>
            </div>
          )}
          {/* Monthly detail */}
          <div className="grid grid-cols-3 gap-2">
            {hall.monthlyStats.map((m) => (
              <div key={m.month} className="rounded-lg bg-gray-50 p-2 text-center">
                <p className="text-[10px] text-gray-500">{viMonth(m.month)}</p>
                <p className="text-sm font-bold text-gray-900">{m.bookingCount} tiệc</p>
                <p className="text-[10px] text-gray-500">{m.occupancyRate}% lấp đầy</p>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

// ── Mobile Leaderboard ───────────────────────────────────────────────

function MobileLeaderboard({
  halls,
  bestId,
  worstId,
}: {
  halls: HallPerformance[];
  bestId: string | null;
  worstId: string | null;
}) {
  const [tab, setTab] = useState<"revenue" | "occupancy">("revenue");
  const touchStart = useRef<number | null>(null);

  const sorted = [...halls].sort((a, b) =>
    tab === "revenue"
      ? b.totalRevenue - a.totalRevenue
      : b.avgOccupancyRate - a.avgOccupancyRate
  );
  const maxVal = sorted[0]
    ? tab === "revenue"
      ? sorted[0].totalRevenue
      : sorted[0].avgOccupancyRate
    : 1;

  return (
    <div>
      {/* Tab bar — supports horizontal swipe */}
      <div
        className="mb-3 flex rounded-xl bg-gray-100 p-1"
        onTouchStart={(e) => { touchStart.current = e.touches[0].clientX; }}
        onTouchEnd={(e) => {
          if (touchStart.current === null) return;
          const dx = e.changedTouches[0].clientX - touchStart.current;
          if (dx < -40) setTab("occupancy");
          else if (dx > 40) setTab("revenue");
          touchStart.current = null;
        }}
      >
        {(["revenue", "occupancy"] as const).map((t) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={cn("flex-1 rounded-lg py-2 text-xs font-semibold transition-colors",
              tab === t ? "bg-white text-violet-700 shadow-sm" : "text-gray-500")}
          >
            {t === "revenue" ? "Doanh thu" : "Tỷ lệ lấp đầy"}
          </button>
        ))}
      </div>

      <div className="space-y-2">
        {sorted.map((hall, idx) => {
          const val = tab === "revenue" ? hall.totalRevenue : hall.avgOccupancyRate;
          const pct = maxVal > 0 ? (val / maxVal) * 100 : 0;
          return (
            <div key={hall.id} className={cn("rounded-xl border p-3",
              hall.id === bestId ? "border-amber-200 bg-amber-50/50"
              : hall.id === worstId ? "border-red-200 bg-red-50/50"
              : "border-gray-200 bg-white")}>
              <div className="flex items-center gap-3">
                <span className={cn(
                  "flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-xs font-bold",
                  idx === 0 ? "bg-amber-400 text-white" : idx === 1 ? "bg-gray-300 text-gray-700" : "bg-gray-100 text-gray-500"
                )}>
                  {idx + 1}
                </span>
                <div className="flex-1 min-w-0">
                  <div className="flex items-center gap-1.5">
                    <p className="text-sm font-semibold text-gray-900 truncate">{hall.name}</p>
                    {TREND_ICON[hall.trend]}
                  </div>
                  {/* Progress bar */}
                  <div className="mt-1.5 h-1.5 w-full rounded-full bg-gray-100">
                    <div
                      className="h-1.5 rounded-full bg-violet-500 transition-all"
                      style={{ width: `${pct}%` }}
                    />
                  </div>
                  <p className="mt-1 text-[11px] text-gray-500">
                    {tab === "revenue" ? formatCurrency(val) : `${val}% lấp đầy`}
                  </p>
                </div>
                {hall.rating != null && (
                  <div className="flex items-center gap-0.5 shrink-0">
                    <Star className="h-3 w-3 fill-amber-400 text-amber-400" />
                    <span className="text-xs text-gray-600">{hall.rating.toFixed(1)}</span>
                  </div>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}

// ── Main Drawer Component ────────────────────────────────────────────

interface GoatAIHallInsightsDrawerProps {
  isOpen: boolean;
  onClose: () => void;
}

export default function GoatAIHallInsightsDrawer({ isOpen, onClose }: GoatAIHallInsightsDrawerProps) {
  const { data, isLoading, refetch } = useQuery({
    queryKey: ["goatai-hall-insights"],
    queryFn: getHallInsights,
    enabled: isOpen,
    staleTime: 5 * 60 * 1000,
  });

  if (!isOpen) return null;

  const halls = data?.halls ?? [];
  const bestId = data?.bestHallId ?? null;
  const worstId = data?.worstHallId ?? null;
  const months = data?.analyzedMonths ?? 3;

  return (
    <>
      {/* Backdrop */}
      <div className="fixed inset-0 z-40 bg-black/40 backdrop-blur-sm" onClick={onClose} />

      {/* ── PC: Right Drawer (70% width) ────────────────────────────── */}
      <div className={cn(
        "fixed right-0 top-0 z-50 h-full bg-white shadow-2xl flex flex-col",
        "hidden md:flex",
        "w-[70vw] max-w-4xl"
      )}>
        {/* Header */}
        <div className="flex shrink-0 items-center justify-between gap-3 border-b bg-violet-600 px-5 py-3.5">
          <div className="flex items-center gap-2">
            <Sparkles className="h-5 w-5 text-white" />
            <p className="text-base font-bold text-white">GoatAI · Phân tích hiệu suất sảnh</p>
            {data && (
              <span className="rounded-full bg-white/20 px-2 py-0.5 text-xs text-white">
                {months} tháng gần nhất
              </span>
            )}
          </div>
          <div className="flex items-center gap-2">
            {data && (
              <button
                onClick={() => exportCSV(halls)}
                title="Xuất CSV"
                className="flex items-center gap-1.5 rounded-lg bg-white/10 px-3 py-1.5 text-xs font-medium text-white hover:bg-white/20 transition-colors"
              >
                <Download className="h-3.5 w-3.5" />
                Xuất báo cáo
              </button>
            )}
            <button onClick={onClose} className="rounded p-1.5 text-violet-200 hover:bg-white/10">
              <X className="h-5 w-5" />
            </button>
          </div>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto p-5 space-y-6">
          {isLoading ? (
            <div className="space-y-4">
              {Array.from({ length: 3 }).map((_, i) => (
                <div key={i} className="h-20 animate-pulse rounded-xl bg-gray-100" />
              ))}
            </div>
          ) : halls.length === 0 ? (
            <div className="flex flex-col items-center py-16 text-center">
              <span className="text-4xl">📊</span>
              <p className="mt-3 text-sm text-gray-500">Chưa có đủ dữ liệu để phân tích.</p>
            </div>
          ) : (
            <>
              {/* Summary cards */}
              <div className="grid gap-4 sm:grid-cols-3">
                <div className="rounded-xl border border-violet-100 bg-violet-50 p-4">
                  <p className="text-xs text-violet-600 font-medium">Lấp đầy trung bình</p>
                  <p className="text-2xl font-bold text-violet-700 mt-1">{data?.avgOccupancyRate ?? 0}%</p>
                  <p className="text-[11px] text-violet-400 mt-0.5">Tất cả sảnh</p>
                </div>
                <div className="rounded-xl border border-emerald-100 bg-emerald-50 p-4">
                  <p className="text-xs text-emerald-600 font-medium">Tổng doanh thu</p>
                  <p className="text-2xl font-bold text-emerald-700 mt-1">
                    {data ? formatCurrency(data.totalRevenue) : "--"}
                  </p>
                  <p className="text-[11px] text-emerald-400 mt-0.5">{months} tháng gần nhất</p>
                </div>
                <div className="rounded-xl border border-amber-100 bg-amber-50 p-4">
                  <p className="text-xs text-amber-600 font-medium">Đánh giá TB</p>
                  <p className="text-2xl font-bold text-amber-700 mt-1 flex items-center gap-1">
                    <Star className="h-5 w-5 fill-amber-400 text-amber-400" />
                    {halls.filter((h) => h.rating != null).length > 0
                      ? (halls.reduce((s, h) => s + (h.rating ?? 0), 0) /
                         halls.filter((h) => h.rating != null).length).toFixed(1)
                      : "N/A"}
                  </p>
                  <p className="text-[11px] text-amber-400 mt-0.5">Trung bình toàn sảnh</p>
                </div>
              </div>

              {/* Bar chart */}
              <div className="rounded-xl border border-gray-200 p-4">
                <p className="text-sm font-semibold text-gray-700 mb-3">Biểu đồ so sánh sảnh</p>
                <BarChart halls={halls} />
              </div>

              {/* Per-hall insights accordion */}
              <div>
                <p className="text-sm font-semibold text-gray-700 mb-3">Nhận xét AI từng sảnh</p>
                <div className="space-y-2">
                  {halls.map((hall) => (
                    <InsightAccordion
                      key={hall.id}
                      hall={hall}
                      isBest={hall.id === bestId}
                      isWorst={hall.id === worstId}
                    />
                  ))}
                </div>
              </div>
            </>
          )}
        </div>
      </div>

      {/* ── Mobile: Bottom Sheet (90% height) ───────────────────────── */}
      <div className={cn(
        "fixed bottom-0 left-0 right-0 z-50 flex flex-col rounded-t-2xl bg-white shadow-2xl",
        "md:hidden",
        "max-h-[90vh]"
      )}>
        {/* Handle */}
        <div className="flex justify-center pt-2 pb-1 shrink-0">
          <div className="h-1 w-10 rounded-full bg-gray-300" />
        </div>

        {/* Header */}
        <div className="flex items-center justify-between px-4 pb-3 border-b shrink-0">
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-violet-600" />
            <p className="font-bold text-gray-900 text-sm">GoatAI · Hiệu suất sảnh</p>
          </div>
          <div className="flex items-center gap-2">
            {data && (
              <button onClick={() => exportCSV(halls)} className="rounded p-1.5 text-gray-500 hover:text-gray-800">
                <Download className="h-4 w-4" />
              </button>
            )}
            <button onClick={onClose} className="rounded p-1.5 text-gray-400 hover:text-gray-700">
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Scrollable content */}
        <div className="flex-1 overflow-y-auto p-4 space-y-4">
          {isLoading ? (
            <div className="space-y-3">
              {Array.from({ length: 3 }).map((_, i) => (
                <div key={i} className="h-16 animate-pulse rounded-xl bg-gray-100" />
              ))}
            </div>
          ) : halls.length === 0 ? (
            <div className="flex flex-col items-center py-10 text-center">
              <span className="text-4xl">📊</span>
              <p className="mt-2 text-sm text-gray-500">Chưa có đủ dữ liệu.</p>
            </div>
          ) : (
            <>
              {/* Summary cards — 2-col grid on mobile */}
              <div className="grid grid-cols-2 gap-2">
                <div className="rounded-xl border border-violet-100 bg-violet-50 p-3">
                  <p className="text-[10px] text-violet-600 font-medium">Lấp đầy TB</p>
                  <p className="text-xl font-bold text-violet-700">{data?.avgOccupancyRate ?? 0}%</p>
                </div>
                <div className="rounded-xl border border-emerald-100 bg-emerald-50 p-3">
                  <p className="text-[10px] text-emerald-600 font-medium">Doanh thu</p>
                  <p className="text-sm font-bold text-emerald-700">
                    {data ? formatCurrency(data.totalRevenue) : "--"}
                  </p>
                </div>
                <div className="rounded-xl border border-amber-100 bg-amber-50 p-3">
                  <p className="text-[10px] text-amber-600 font-medium">Đánh giá TB</p>
                  <p className="text-xl font-bold text-amber-700 flex items-center gap-1">
                    <Star className="h-4 w-4 fill-amber-400 text-amber-400" />
                    {halls.filter((h) => h.rating != null).length > 0
                      ? (halls.reduce((s, h) => s + (h.rating ?? 0), 0) /
                         halls.filter((h) => h.rating != null).length).toFixed(1)
                      : "N/A"}
                  </p>
                </div>
                <div className="rounded-xl border border-gray-100 bg-gray-50 p-3">
                  <p className="text-[10px] text-gray-600 font-medium">Số sảnh kém</p>
                  <p className="text-xl font-bold text-red-600">
                    {halls.filter((h) => h.performanceLevel === "POOR").length}
                  </p>
                </div>
              </div>

              {/* Leaderboard (swipeable tabs) */}
              <div className="rounded-xl border border-gray-200 p-3">
                <p className="text-xs font-semibold text-gray-600 mb-2">Xếp hạng sảnh · vuốt ngang để đổi tab</p>
                <MobileLeaderboard halls={halls} bestId={bestId} worstId={worstId} />
              </div>

              {/* Accordion insights */}
              <div>
                <p className="text-xs font-semibold text-gray-600 mb-2">Phân tích chi tiết AI</p>
                <div className="space-y-2">
                  {halls.map((hall) => (
                    <InsightAccordion
                      key={hall.id}
                      hall={hall}
                      isBest={hall.id === bestId}
                      isWorst={hall.id === worstId}
                    />
                  ))}
                </div>
              </div>
            </>
          )}
        </div>
      </div>
    </>
  );
}
