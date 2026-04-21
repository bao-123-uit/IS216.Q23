"use client";

import { useState, useRef, useEffect, useCallback } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  X,
  Bot,
  TrendingUp,
  TrendingDown,
  Minus,
  Download,
  ChevronLeft,
  ChevronRight,
  Loader2,
  AlertTriangle,
  BarChart3,
  Megaphone,
  FileText,
  RefreshCw,
} from "lucide-react";
import { getReportInsights } from "@/lib/api/ai";
import type {
  ReportInsightResponse,
  RevenueDataPoint,
  MarketingStrategy,
} from "@/types";
import { cn } from "@/lib/utils";

// ── Helpers ─────────────────────────────────────────────────────────────────

function fmtVND(n: number) {
  if (n >= 1_000_000_000) return `${(n / 1_000_000_000).toFixed(2)} tỷ`;
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(0)} triệu`;
  return n.toLocaleString("vi-VN");
}

function badgeColor(color: string) {
  switch (color) {
    case "green": return "bg-green-100 text-green-700";
    case "red":   return "bg-red-100 text-red-700";
    case "amber": return "bg-amber-100 text-amber-700";
    default:      return "bg-blue-100 text-blue-700";
  }
}

// ── Mixed SVG Chart (bars + dashed forecast line) ────────────────────────────

function RevenueChart({ data }: { data: RevenueDataPoint[] }) {
  const containerRef = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(700);

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setWidth(el.clientWidth));
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  if (!data.length) return null;

  const PADDING = { top: 20, bottom: 48, left: 56, right: 16 };
  const HEIGHT = 220;
  const chartW = Math.max(width - PADDING.left - PADDING.right, 100);
  const chartH = HEIGHT - PADDING.top - PADDING.bottom;

  const maxRev = Math.max(...data.map((d) => d.revenue), 1);
  const barW = Math.max(8, (chartW / data.length) * 0.5);
  const gap = chartW / data.length;

  // Y-axis ticks (5 levels)
  const ticks = [0, 0.25, 0.5, 0.75, 1].map((r) => ({
    val: maxRev * r,
    y: PADDING.top + chartH * (1 - r),
  }));

  // Forecast line points (only forecast items)
  const forecastPoints = data
    .map((d, i) => ({
      x: PADDING.left + gap * i + gap / 2,
      y: PADDING.top + chartH * (1 - d.revenue / maxRev),
      isForecast: d.isForecast,
    }))
    .filter((_, i) => data[i].isForecast || (i > 0 && data[i - 1] && !data[i - 1].isForecast && data[i].isForecast));

  // Full line (historical + forecast) for the dashed overlay
  const linePoints = data.map((d, i) => ({
    x: PADDING.left + gap * i + gap / 2,
    y: PADDING.top + chartH * (1 - d.revenue / maxRev),
    isForecast: d.isForecast,
  }));

  // Find where forecast starts
  const forecastStart = data.findIndex((d) => d.isForecast);

  return (
    <div ref={containerRef} className="w-full overflow-x-auto">
      <div style={{ minWidth: Math.max(data.length * 48, 300) }}>
        <svg
          width={Math.max(data.length * 48, width)}
          height={HEIGHT}
          className="block"
        >
          {/* Y-axis grid lines & labels */}
          {ticks.map((t) => (
            <g key={t.val}>
              <line
                x1={PADDING.left}
                y1={t.y}
                x2={PADDING.left + chartW}
                y2={t.y}
                stroke="#e5e7eb"
                strokeWidth={1}
              />
              <text
                x={PADDING.left - 6}
                y={t.y + 4}
                textAnchor="end"
                className="fill-gray-400 text-[10px]"
                fontSize={10}
              >
                {t.val >= 1_000_000
                  ? `${(t.val / 1_000_000).toFixed(0)}M`
                  : t.val > 0
                  ? `${(t.val / 1000).toFixed(0)}K`
                  : "0"}
              </text>
            </g>
          ))}

          {/* Forecast background shading */}
          {forecastStart >= 0 && (
            <rect
              x={PADDING.left + gap * forecastStart}
              y={PADDING.top}
              width={chartW - gap * forecastStart}
              height={chartH}
              fill="#f3f4f6"
              opacity={0.7}
            />
          )}

          {/* Bars (historical) */}
          {data.map((d, i) => {
            if (d.isForecast) return null;
            const barH = (d.revenue / maxRev) * chartH;
            const x = PADDING.left + gap * i + (gap - barW) / 2;
            const y = PADDING.top + chartH - barH;
            return (
              <g key={i}>
                <rect
                  x={x}
                  y={y}
                  width={barW}
                  height={barH}
                  rx={3}
                  fill={d.growthRate !== null && d.growthRate < -15
                    ? "#fca5a5"
                    : d.growthRate !== null && d.growthRate > 15
                    ? "#6ee7b7"
                    : "#818cf8"}
                />
              </g>
            );
          })}

          {/* Dashed forecast bars outline */}
          {data.map((d, i) => {
            if (!d.isForecast) return null;
            const barH = Math.max(2, (d.revenue / maxRev) * chartH);
            const x = PADDING.left + gap * i + (gap - barW) / 2;
            const y = PADDING.top + chartH - barH;
            return (
              <rect
                key={`f-${i}`}
                x={x}
                y={y}
                width={barW}
                height={barH}
                rx={3}
                fill="#c7d2fe"
                opacity={0.5}
                stroke="#818cf8"
                strokeWidth={1}
                strokeDasharray="3 2"
              />
            );
          })}

          {/* Dashed forecast line overlay */}
          {forecastStart > 0 && (() => {
            // Draw line from last historical point through forecast points
            const pts = linePoints.slice(forecastStart - 1);
            if (pts.length < 2) return null;
            const d = pts.map((p, i) => `${i === 0 ? "M" : "L"}${p.x},${p.y}`).join(" ");
            return (
              <path
                d={d}
                fill="none"
                stroke="#6366f1"
                strokeWidth={2}
                strokeDasharray="5 3"
              />
            );
          })()}

          {/* Historical solid line */}
          {forecastStart > 0 && (() => {
            const pts = linePoints.slice(0, forecastStart);
            if (pts.length < 2) return null;
            const d = pts.map((p, i) => `${i === 0 ? "M" : "L"}${p.x},${p.y}`).join(" ");
            return <path d={d} fill="none" stroke="#6366f1" strokeWidth={1.5} />;
          })()}

          {/* X-axis labels */}
          {data.map((d, i) => (
            <text
              key={`l-${i}`}
              x={PADDING.left + gap * i + gap / 2}
              y={HEIGHT - 8}
              textAnchor="middle"
              fontSize={9}
              className={cn(
                "fill-gray-500",
                d.isForecast && "fill-indigo-400"
              )}
            >
              {d.label.replace("Tháng ", "T")}
            </text>
          ))}
        </svg>
      </div>

      {/* Legend */}
      <div className="mt-2 flex items-center gap-4 text-xs text-gray-500 px-1">
        <div className="flex items-center gap-1.5">
          <div className="h-3 w-3 rounded bg-indigo-400" />
          Thực tế
        </div>
        <div className="flex items-center gap-1.5">
          <div className="h-3 w-3 rounded border border-indigo-400 bg-indigo-100 opacity-70" />
          Dự báo
        </div>
        <div className="flex items-center gap-1.5">
          <div className="h-0 w-6 border-t-2 border-dashed border-indigo-500" />
          Xu hướng
        </div>
      </div>
    </div>
  );
}

// ── Text summary ─────────────────────────────────────────────────────────────

function NarrativeSummary({ report }: { report: ReportInsightResponse }) {
  // Highlight numbers in the narrative
  function highlight(text: string) {
    // Replace patterns like "X triệu VND", "X tỷ VND", "X%" with colored spans
    const parts = text.split(/(\d[\d,.]*(?: triệu| tỷ| nghìn)? VND|\d+[,.]?\d*%|\d+ tiệc|\d+ sảnh|\d+ phần)/g);
    return parts.map((p, i) =>
      /\d/.test(p) ? (
        <span
          key={i}
          className={cn(
            "font-bold",
            report.hasSignificantChange && i < 4
              ? report.revenueGrowthRate !== null && report.revenueGrowthRate > 0
                ? "text-emerald-600"
                : "text-red-600"
              : "text-indigo-700"
          )}
        >
          {p}
        </span>
      ) : (
        p
      )
    );
  }

  return (
    <>
      {/* Desktop: full narrative */}
      <div className="hidden sm:block rounded-xl bg-gray-50 border border-gray-200 p-5">
        <p className="text-sm leading-relaxed text-gray-700 whitespace-pre-wrap">
          {highlight(report.narrativeSummary)}
        </p>
      </div>

      {/* Mobile: bullet points */}
      <div className="sm:hidden space-y-2">
        {report.summaryBullets.map((bullet, i) => (
          <div
            key={i}
            className="flex gap-2 rounded-lg bg-gray-50 border border-gray-200 p-3 text-sm text-gray-700"
          >
            <span>{bullet}</span>
          </div>
        ))}
      </div>
    </>
  );
}

// ── Marketing strategy cards ─────────────────────────────────────────────────

function StrategyCards({ strategies }: { strategies: MarketingStrategy[] }) {
  const [active, setActive] = useState(0);
  const touchStartX = useRef(0);
  const [expanded, setExpanded] = useState<number | null>(null);

  // Mobile carousel
  function handleTouchStart(e: React.TouchEvent) {
    touchStartX.current = e.touches[0].clientX;
  }
  function handleTouchEnd(e: React.TouchEvent) {
    const dx = e.changedTouches[0].clientX - touchStartX.current;
    if (dx < -40 && active < strategies.length - 1) setActive((v) => v + 1);
    if (dx > 40 && active > 0) setActive((v) => v - 1);
  }

  return (
    <>
      {/* Desktop: 4-column grid */}
      <div className="hidden sm:grid sm:grid-cols-2 lg:grid-cols-4 gap-3">
        {strategies.map((s) => (
          <StrategyCard
            key={s.targetMonth}
            s={s}
            expanded={expanded === s.targetMonth}
            onToggle={() =>
              setExpanded(expanded === s.targetMonth ? null : s.targetMonth)
            }
          />
        ))}
      </div>

      {/* Mobile: carousel */}
      <div
        className="sm:hidden"
        onTouchStart={handleTouchStart}
        onTouchEnd={handleTouchEnd}
      >
        <div className="overflow-hidden">
          <div
            className="flex transition-transform duration-300"
            style={{ transform: `translateX(-${active * 100}%)` }}
          >
            {strategies.map((s) => (
              <div key={s.targetMonth} className="w-full shrink-0 px-1">
                <StrategyCard
                  s={s}
                  expanded={expanded === s.targetMonth}
                  onToggle={() =>
                    setExpanded(
                      expanded === s.targetMonth ? null : s.targetMonth
                    )
                  }
                />
              </div>
            ))}
          </div>
        </div>

        {/* Pagination dots */}
        <div className="mt-3 flex justify-center gap-1.5">
          {strategies.map((_, i) => (
            <button
              key={i}
              className={cn(
                "h-2 rounded-full transition-all",
                i === active
                  ? "w-4 bg-indigo-600"
                  : "w-2 bg-gray-300 hover:bg-gray-400"
              )}
              onClick={() => setActive(i)}
            />
          ))}
        </div>
      </div>
    </>
  );
}

function StrategyCard({
  s,
  expanded,
  onToggle,
}: {
  s: MarketingStrategy;
  expanded: boolean;
  onToggle: () => void;
}) {
  return (
    <div className="rounded-xl border border-gray-200 bg-white p-4 flex flex-col gap-2 shadow-sm hover:shadow-md transition-shadow">
      <div className="flex items-center justify-between">
        <span className="text-xs font-semibold text-gray-500">{s.monthName}</span>
        <span
          className={cn(
            "rounded-full px-2 py-0.5 text-[11px] font-semibold",
            badgeColor(s.badgeColor)
          )}
        >
          {s.badge}
        </span>
      </div>

      <h4 className="text-sm font-semibold text-gray-900 leading-tight">
        {s.campaignTitle}
      </h4>

      <div className="text-xs text-gray-500">
        TB: {s.avgBookingCount.toFixed(1)} tiệc ·{" "}
        <span
          className={cn(
            "font-medium",
            s.deviation >= 0 ? "text-green-600" : "text-red-600"
          )}
        >
          {s.deviation >= 0 ? "+" : ""}
          {s.deviation.toFixed(0)}% vs TB
        </span>
      </div>

      {expanded && (
        <p className="mt-1 text-xs text-gray-600 leading-relaxed border-t border-gray-100 pt-2">
          {s.suggestion}
        </p>
      )}

      <button
        className="mt-auto flex items-center gap-1 text-xs font-medium text-indigo-600 hover:text-indigo-800 transition-colors"
        onClick={onToggle}
      >
        {expanded ? "Thu gọn" : "Xem chi tiết"}
        <ChevronRight
          className={cn("h-3 w-3 transition-transform", expanded && "rotate-90")}
        />
      </button>
    </div>
  );
}

// ── Period selector ──────────────────────────────────────────────────────────

function PeriodSelector({
  month,
  year,
  onSelect,
}: {
  month: number;
  year: number;
  onSelect: (m: number, y: number) => void;
}) {
  const MONTHS = [
    "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
    "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
    "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
  ];
  const currentYear = new Date().getFullYear();
  const years = Array.from({ length: 5 }, (_, i) => currentYear - 3 + i);

  return (
    <div className="flex items-center gap-2">
      <select
        value={month}
        onChange={(e) => onSelect(Number(e.target.value), year)}
        className="h-8 rounded-md border border-white/30 bg-white/20 px-2 text-xs text-white placeholder-white/60 focus:outline-none focus:ring-2 focus:ring-white/50 [&>option]:bg-indigo-800 [&>option]:text-white"
      >
        {MONTHS.map((n, i) => (
          <option key={i + 1} value={i + 1}>{n}</option>
        ))}
      </select>
      <select
        value={year}
        onChange={(e) => onSelect(month, Number(e.target.value))}
        className="h-8 rounded-md border border-white/30 bg-white/20 px-2 text-xs text-white placeholder-white/60 focus:outline-none focus:ring-2 focus:ring-white/50 [&>option]:bg-indigo-800 [&>option]:text-white"
      >
        {years.map((y) => (
          <option key={y} value={y}>{y}</option>
        ))}
      </select>
    </div>
  );
}

// ── Export PDF ───────────────────────────────────────────────────────────────
// Opens a new clean window with formatted HTML then calls print() on it.
// This avoids the blank-page problem caused by printing a fixed/overflow-hidden modal.

function exportPDF(report: ReportInsightResponse) {
  const win = window.open("", "_blank", "width=900,height=700");
  if (!win) {
    alert("Vui lòng cho phép trình duyệt mở cửa sổ mới để xuất PDF.");
    return;
  }

  const metricsHtml = [
    ["Doanh thu tháng", `${fmtVND(report.totalRevenue)} VND`],
    ["Số tiệc cưới", `${report.totalBookings} tiệc`],
    ["Tỷ lệ lấp đầy", `${report.hallOccupancyRate.toFixed(1)}%`],
    ["Tháng trước", `${fmtVND(report.previousMonthRevenue)} VND`],
  ]
    .map(
      ([l, v]) =>
        `<div class="metric"><div class="mlabel">${l}</div><div class="mval">${v}</div></div>`
    )
    .join("");

  const topFoodsHtml = report.topFoods.length
    ? `<ul>${report.topFoods
        .map(
          (f, i) =>
            `<li><strong>${i + 1}. ${f.foodName}</strong> — ${f.totalQuantity} phần (${f.orderCount} tiệc)</li>`
        )
        .join("")}</ul>`
    : "<p>Chưa có dữ liệu.</p>";

  const chartRows = report.revenueChart
    .map(
      (d) =>
        `<tr>
          <td>${d.label}</td>
          <td style="text-align:right">${d.revenue.toLocaleString("vi-VN")}</td>
          <td style="color:${d.isForecast ? "#6366f1" : "#374151"}">${d.isForecast ? "Dự báo" : "Thực tế"}</td>
          <td style="color:${d.growthRate !== null && d.growthRate > 0 ? "#16a34a" : "#dc2626"}">${
            d.growthRate !== null
              ? `${d.growthRate > 0 ? "+" : ""}${d.growthRate.toFixed(1)}%`
              : "—"
          }</td>
        </tr>`
    )
    .join("");

  const strategiesHtml = report.marketingStrategies
    .map(
      (s) =>
        `<div class="scard">
          <div class="srow">
            <strong>${s.monthName} — ${s.campaignTitle}</strong>
            <span class="sbadge ${s.badgeColor}">${s.badge} (${s.deviation >= 0 ? "+" : ""}${s.deviation.toFixed(0)}%)</span>
          </div>
          <p>${s.suggestion}</p>
        </div>`
    )
    .join("");

  win.document.write(`<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <title>GoatAI Báo Cáo — ${report.reportLabel}</title>
  <style>
    *{box-sizing:border-box;margin:0;padding:0}
    body{font-family:'Segoe UI',system-ui,sans-serif;max-width:820px;margin:0 auto;padding:32px 24px;color:#111827;font-size:14px}
    h1{color:#4338ca;font-size:20px;margin-bottom:4px}
    .sub{color:#6366f1;font-size:12px;margin-bottom:24px}
    h2{font-size:13px;font-weight:700;color:#374151;border-bottom:2px solid #e5e7eb;padding-bottom:6px;margin:24px 0 12px;text-transform:uppercase;letter-spacing:.05em}
    .metrics{display:grid;grid-template-columns:repeat(4,1fr);gap:10px;margin-bottom:20px}
    .metric{background:#f5f3ff;border:1px solid #ddd6fe;border-radius:8px;padding:12px}
    .mlabel{font-size:11px;color:#6b7280}
    .mval{font-size:17px;font-weight:700;color:#4338ca;margin-top:2px}
    .summary{background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;padding:16px;line-height:1.75;white-space:pre-wrap;color:#374151}
    table{width:100%;border-collapse:collapse;font-size:13px}
    th{background:#f3f4f6;padding:8px 10px;text-align:left;font-weight:600}
    td{padding:7px 10px;border-bottom:1px solid #f3f4f6}
    ul{padding-left:20px;line-height:1.9}
    .scard{border:1px solid #e5e7eb;border-radius:8px;padding:12px;margin-bottom:8px}
    .srow{display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;gap:8px}
    .sbadge{font-size:11px;font-weight:600;padding:2px 8px;border-radius:999px;white-space:nowrap}
    .sbadge.green{background:#dcfce7;color:#166534}
    .sbadge.red{background:#fee2e2;color:#991b1b}
    .sbadge.amber{background:#fef9c3;color:#854d0e}
    .scard p{font-size:13px;color:#4b5563;line-height:1.65}
    .footer{margin-top:32px;font-size:11px;color:#9ca3af;text-align:center;border-top:1px solid #e5e7eb;padding-top:12px}
    @media print{body{padding:16px}.no-print{display:none}}
  </style>
</head>
<body>
  <h1>🤖 GoatAI Báo Cáo Thông Minh</h1>
  <div class="sub">Kỳ báo cáo: <strong>${report.reportLabel}</strong> · Xuất lúc ${new Date().toLocaleString("vi-VN")}</div>

  <div class="metrics">${metricsHtml}</div>

  <h2>📋 Báo cáo tóm tắt</h2>
  <div class="summary">${report.narrativeSummary}</div>

  <h2>🍽️ Món ăn bán chạy</h2>
  ${topFoodsHtml}

  <h2>📈 Dữ liệu doanh thu & dự báo</h2>
  <table>
    <thead><tr><th>Tháng</th><th>Doanh thu (VND)</th><th>Loại</th><th>Tăng trưởng</th></tr></thead>
    <tbody>${chartRows}</tbody>
  </table>

  <h2>📣 Chiến lược marketing theo mùa</h2>
  ${strategiesHtml}

  <div class="footer">GoatAI · GoatWeddings · Được tạo tự động bởi hệ thống AI phân tích dữ liệu · ${new Date().toLocaleDateString("vi-VN")}</div>
</body>
</html>`);

  win.document.close();
  win.focus();
  // Small delay to let the browser render the HTML before opening print dialog
  setTimeout(() => win.print(), 600);
}

// ── Main modal ───────────────────────────────────────────────────────────────

interface Props {
  isOpen: boolean;
  onClose: () => void;
}

export default function GoatAIReportModal({ isOpen, onClose }: Props) {
  const now = new Date();
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear] = useState(now.getFullYear());

  // Hide on scroll (mobile floating button)
  const scrollRef = useRef<HTMLDivElement>(null);
  const [fabVisible, setFabVisible] = useState(true);
  const lastScrollY = useRef(0);

  function handleScroll(e: React.UIEvent<HTMLDivElement>) {
    const sy = (e.target as HTMLDivElement).scrollTop;
    setFabVisible(sy <= lastScrollY.current || sy < 80);
    lastScrollY.current = sy;
  }

  const reportQuery = useQuery({
    queryKey: ["goatai-report", month, year],
    queryFn: () => getReportInsights(month, year),
    enabled: isOpen,
    staleTime: 5 * 60 * 1000,
  });

  const report = reportQuery.data;

  // Close on Escape
  useEffect(() => {
    if (!isOpen) return;
    function handler(e: KeyboardEvent) {
      if (e.key === "Escape") onClose();
    }
    window.addEventListener("keydown", handler);
    return () => window.removeEventListener("keydown", handler);
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const growthPositive =
    report?.revenueGrowthRate !== null && (report?.revenueGrowthRate ?? 0) > 0;
  const growthNeutral = report?.revenueGrowthRate === null;

  return (
    <>
      {/* ── Print styles injected inline ── */}
      <style>{`
        @media print {
          body, html { overflow: visible !important; height: auto !important; }
          body > *:not(#goatai-report-print) { display: none !important; }
          #goatai-report-print {
            position: static !important;
            inset: unset !important;
            height: auto !important;
            max-height: none !important;
            overflow: visible !important;
            display: block !important;
            z-index: auto !important;
          }
          #goatai-report-content {
            overflow: visible !important;
            height: auto !important;
            max-height: none !important;
            flex: none !important;
          }
          .no-print { display: none !important; }
        }
      `}</style>

      {/* Full-screen overlay */}
      <div
        id="goatai-report-print"
        className="fixed inset-0 z-50 flex flex-col bg-white overflow-hidden"
        style={{ paddingTop: "env(safe-area-inset-top)", paddingBottom: "env(safe-area-inset-bottom)" }}
      >
        {/* ── Header ── */}
        <div className="no-print flex items-center gap-3 border-b border-gray-200 bg-gradient-to-r from-indigo-700 to-violet-600 px-4 py-3 shrink-0 text-white">
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-white/20">
            <Bot className="h-5 w-5" />
          </div>
          <div className="flex-1 min-w-0">
            <h2 className="text-base font-bold leading-tight">GoatAI Báo Cáo Thông Minh</h2>
            <p className="text-[11px] text-indigo-200 truncate">
              Dự báo doanh thu · Tóm tắt tự động · Chiến lược marketing
            </p>
          </div>

          <div className="flex items-center gap-2 ml-auto">
            {/* Period selector */}
            <div className="hidden sm:block">
              <PeriodSelector month={month} year={year} onSelect={(m, y) => { setMonth(m); setYear(y); }} />
            </div>

            {/* Refresh */}
            <button
              onClick={() => reportQuery.refetch()}
              disabled={reportQuery.isFetching}
              className="flex h-8 w-8 items-center justify-center rounded-full bg-white/20 hover:bg-white/30 transition-colors"
              title="Làm mới"
            >
              <RefreshCw className={cn("h-4 w-4", reportQuery.isFetching && "animate-spin")} />
            </button>

            {/* Export PDF — desktop */}
            <button
              onClick={() => report && exportPDF(report)}
              className="hidden sm:flex items-center gap-1.5 rounded-lg bg-white/20 hover:bg-white/30 px-3 py-1.5 text-xs font-medium transition-colors"
            >
              <Download className="h-3.5 w-3.5" />
              Tải PDF
            </button>

            {/* Close */}
            <button
              onClick={onClose}
              className="flex h-8 w-8 items-center justify-center rounded-full bg-white/20 hover:bg-white/30 transition-colors"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Mobile period selector */}
        <div className="no-print sm:hidden border-b border-gray-100 bg-indigo-50 px-4 py-2 shrink-0">
          <PeriodSelector month={month} year={year} onSelect={(m, y) => { setMonth(m); setYear(y); }} />
        </div>

        {/* ── Scrollable content ── */}
        <div
          ref={scrollRef}
          id="goatai-report-content"
          className="flex-1 overflow-y-auto"
          onScroll={handleScroll}
        >
          {/* Loading */}
          {reportQuery.isLoading && (
            <div className="flex flex-col items-center justify-center py-24 gap-3">
              <Loader2 className="h-10 w-10 animate-spin text-indigo-500" />
              <p className="text-sm text-gray-500">GoatAI đang phân tích dữ liệu…</p>
            </div>
          )}

          {/* Error */}
          {reportQuery.isError && (
            <div className="flex flex-col items-center justify-center py-24 gap-3">
              <AlertTriangle className="h-10 w-10 text-red-400" />
              <p className="text-sm text-gray-500">Không thể tải dữ liệu. Vui lòng thử lại.</p>
              <button
                onClick={() => reportQuery.refetch()}
                className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
              >
                Thử lại
              </button>
            </div>
          )}

          {/* Content */}
          {report && (
            <div className="mx-auto max-w-6xl space-y-8 px-4 py-6 sm:px-6">

              {/* ── Key metrics row ── */}
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                <MetricCard
                  label="Doanh thu tháng"
                  value={fmtVND(report.totalRevenue)}
                  unit="VND"
                  growth={report.revenueGrowthRate}
                  highlight={report.hasSignificantChange}
                />
                <MetricCard
                  label="Số tiệc cưới"
                  value={String(report.totalBookings)}
                  unit="tiệc"
                />
                <MetricCard
                  label="Tỷ lệ lấp đầy"
                  value={report.hallOccupancyRate.toFixed(1)}
                  unit="%"
                  grow={report.hallOccupancyRate >= 70}
                />
                <MetricCard
                  label="Tháng trước"
                  value={fmtVND(report.previousMonthRevenue)}
                  unit="VND"
                />
              </div>

              {/* ── Section 1: Text summary ── */}
              <section>
                <SectionHeader icon={<FileText className="h-4 w-4" />} title="Báo cáo tóm tắt" />
                <NarrativeSummary report={report} />
              </section>

              {/* ── Section 2: Revenue forecast chart ── */}
              <section>
                <SectionHeader
                  icon={<BarChart3 className="h-4 w-4" />}
                  title="Dự báo doanh thu"
                  subtitle={`${HISTORY_MONTHS_LABEL} lịch sử + 3 tháng dự báo (Linear Regression)`}
                />
                <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm overflow-x-auto">
                  <RevenueChart data={report.revenueChart} />
                </div>
                {/* Top foods below chart */}
                {report.topFoods.length > 0 && (
                  <div className="mt-3 flex flex-wrap gap-2">
                    <span className="text-xs text-gray-500 pt-1">Món bán chạy:</span>
                    {report.topFoods.map((f, i) => (
                      <span
                        key={i}
                        className="rounded-full bg-emerald-50 border border-emerald-200 px-3 py-1 text-xs text-emerald-700 font-medium"
                      >
                        {i + 1}. {f.foodName} · {f.totalQuantity} phần
                      </span>
                    ))}
                  </div>
                )}
              </section>

              {/* ── Section 3: Marketing strategies ── */}
              <section>
                <SectionHeader
                  icon={<Megaphone className="h-4 w-4" />}
                  title="Đề xuất chiến lược marketing"
                  subtitle="Phân tích mùa vụ — bấm 'Xem chi tiết' trên từng tháng"
                />
                <StrategyCards strategies={report.marketingStrategies} />
              </section>

              {/* Spacer for mobile FAB */}
              <div className="h-20 sm:h-4" />
            </div>
          )}
        </div>

        {/* Mobile floating export button — hides on scroll down */}
        {report && (
          <div
            className={cn(
              "no-print fixed bottom-6 right-6 sm:hidden transition-all duration-300 z-60",
              fabVisible ? "translate-y-0 opacity-100" : "translate-y-16 opacity-0 pointer-events-none"
            )}
            style={{ paddingBottom: "env(safe-area-inset-bottom)" }}
          >
            <button
              onClick={() => report && exportPDF(report)}
              className="flex h-14 w-14 items-center justify-center rounded-full bg-indigo-600 text-white shadow-lg hover:bg-indigo-700 active:scale-95 transition-all"
              title="Tải PDF"
            >
              <Download className="h-6 w-6" />
            </button>
          </div>
        )}
      </div>
    </>
  );
}

const HISTORY_MONTHS_LABEL = "12 tháng";

// ── Sub-components ───────────────────────────────────────────────────────────

function MetricCard({
  label,
  value,
  unit,
  growth,
  highlight,
  grow,
}: {
  label: string;
  value: string;
  unit: string;
  growth?: number | null;
  highlight?: boolean;
  grow?: boolean;
}) {
  const GrowIcon =
    growth !== undefined && growth !== null
      ? growth > 0
        ? TrendingUp
        : growth < 0
        ? TrendingDown
        : Minus
      : null;

  return (
    <div
      className={cn(
        "rounded-xl border p-4 bg-white shadow-sm",
        highlight
          ? (growth ?? 0) > 0
            ? "border-emerald-200 bg-emerald-50"
            : "border-red-200 bg-red-50"
          : "border-gray-200"
      )}
    >
      <p className="text-xs text-gray-500">{label}</p>
      <p
        className={cn(
          "mt-1 text-xl font-bold",
          highlight
            ? (growth ?? 0) > 0
              ? "text-emerald-700"
              : "text-red-700"
            : grow
            ? "text-green-700"
            : "text-gray-900"
        )}
      >
        {value}
        <span className="ml-1 text-xs font-normal text-gray-400">{unit}</span>
      </p>
      {GrowIcon && growth !== null && growth !== undefined && (
        <div className="mt-1 flex items-center gap-1">
          <GrowIcon
            className={cn(
              "h-3 w-3",
              growth > 0 ? "text-emerald-600" : growth < 0 ? "text-red-500" : "text-gray-400"
            )}
          />
          <span
            className={cn(
              "text-xs font-medium",
              growth > 0 ? "text-emerald-600" : growth < 0 ? "text-red-500" : "text-gray-500"
            )}
          >
            {growth > 0 ? "+" : ""}
            {growth.toFixed(1)}%
          </span>
        </div>
      )}
    </div>
  );
}

function SectionHeader({
  icon,
  title,
  subtitle,
}: {
  icon: React.ReactNode;
  title: string;
  subtitle?: string;
}) {
  return (
    <div className="mb-4 flex items-start gap-2">
      <div className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-indigo-100 text-indigo-700">
        {icon}
      </div>
      <div>
        <h3 className="text-sm font-semibold text-gray-900">{title}</h3>
        {subtitle && <p className="text-xs text-gray-500">{subtitle}</p>}
      </div>
    </div>
  );
}
