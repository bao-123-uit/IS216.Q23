"use client";

import { useState, useRef, useEffect, useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  BarChart3,
  CalendarHeart,
  TrendingUp,
  AlertCircle,
  X,
} from "lucide-react";

import { getMonthlyRevenue } from "@/lib/api/reports";
import { formatCurrency, formatNumber, formatPercent } from "@/lib/formatters";

import { cn } from "@/lib/utils";

import { Card, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";

import type { MonthlyRevenueReport } from "@/types";

// ── Types ──────────────────────────────────────────────────────────

type Segment = { name: string; ratio: number; color: string };
type Ring1Seg = Segment & { startAngle: number; endAngle: number };
type Ring2Seg = Segment & {
  hallName: string;
  startAngle: number;
  endAngle: number;
};
type DrillDownState =
  | null
  | { type: "center" }
  | { type: "hall"; hallName: string; color: string }
  | { type: "category"; categoryName: string; hallName: string; color: string };

// ── Constants ──────────────────────────────────────────────────────

const now = new Date();

const MONTH_NAMES_SHORT = [
  "Th.1", "Th.2", "Th.3", "Th.4", "Th.5", "Th.6",
  "Th.7", "Th.8", "Th.9", "Th.10", "Th.11", "Th.12",
];

const MONTH_RANGE = (() => {
  const result: { month: number; year: number }[] = [];
  for (let y = now.getFullYear() - 2; y <= now.getFullYear() + 1; y++)
    for (let m = 1; m <= 12; m++) result.push({ month: m, year: y });
  return result;
})();

const HALL_SEGMENTS: Segment[] = [
  { name: "Sảnh Hoa Hồng", ratio: 0.35, color: "#f43f5e" },
  { name: "Sảnh Vàng",     ratio: 0.28, color: "#fb923c" },
  { name: "Sảnh Ngọc",     ratio: 0.22, color: "#e879f9" },
  { name: "Sảnh Bạch Kim", ratio: 0.15, color: "#818cf8" },
];

const CATEGORY_SEGMENTS: Segment[] = [
  { name: "Thực đơn",            ratio: 0.55, color: "#34d399" },
  { name: "Dịch vụ trang trí",   ratio: 0.30, color: "#60a5fa" },
  { name: "Âm thanh & Ánh sáng", ratio: 0.15, color: "#fbbf24" },
];

// ── Demo data for drill-down (API does not yet support hall/category breakdown) ──

type DemoInvoice = {
  invoiceCode: string; bookingCode: string;
  customerName: string; weddingDate: string; amount: number;
};

const DEMO_HALL_INVOICES: Record<string, DemoInvoice[]> = {
  "Sảnh Hoa Hồng": [
    { invoiceCode: "HD-001", bookingCode: "TW-001", customerName: "Nguyễn Minh Tuấn & Trần Thị Lan", weddingDate: "03/03", amount: 87_000_000 },
    { invoiceCode: "HD-005", bookingCode: "TW-005", customerName: "Phạm Văn Hùng & Lê Thị Mai",     weddingDate: "11/03", amount: 74_000_000 },
    { invoiceCode: "HD-010", bookingCode: "TW-010", customerName: "Lê Quốc Bảo & Nguyễn Thu Hoa",  weddingDate: "23/03", amount: 91_500_000 },
  ],
  "Sảnh Vàng": [
    { invoiceCode: "HD-002", bookingCode: "TW-002", customerName: "Trần Việt Anh & Đỗ Thị Bích",   weddingDate: "07/03", amount: 65_000_000 },
    { invoiceCode: "HD-008", bookingCode: "TW-008", customerName: "Hoàng Đức Minh & Vũ Thị Thanh", weddingDate: "16/03", amount: 58_000_000 },
    { invoiceCode: "HD-013", bookingCode: "TW-013", customerName: "Đặng Văn Long & Bùi Thị Ngọc",  weddingDate: "28/03", amount: 62_000_000 },
  ],
  "Sảnh Ngọc": [
    { invoiceCode: "HD-003", bookingCode: "TW-003", customerName: "Võ Thành Nam & Nguyễn Thị Hương", weddingDate: "09/03", amount: 52_000_000 },
    { invoiceCode: "HD-011", bookingCode: "TW-011", customerName: "Phan Quang Huy & Trần Thị Linh",  weddingDate: "21/03", amount: 48_000_000 },
  ],
  "Sảnh Bạch Kim": [
    { invoiceCode: "HD-004", bookingCode: "TW-004", customerName: "Lý Minh Khoa & Chu Thị Nga",     weddingDate: "14/03", amount: 41_000_000 },
    { invoiceCode: "HD-012", bookingCode: "TW-012", customerName: "Bùi Văn Tâm & Ngô Thị Phương",  weddingDate: "25/03", amount: 38_000_000 },
  ],
};

type DemoItem = { name: string; quantity: number; unitPrice: number };

const DEMO_CATEGORY_ITEMS: Record<string, DemoItem[]> = {
  "Thực đơn": [
    { name: "Set thực đơn cao cấp 10 món", quantity: 45, unitPrice: 1_500_000 },
    { name: "Set thực đơn tiêu chuẩn 8 món", quantity: 32, unitPrice: 850_000 },
    { name: "Bánh cưới 5 tầng",              quantity: 3,  unitPrice: 3_500_000 },
    { name: "Trái cây & tráng miệng",        quantity: 77, unitPrice: 150_000 },
  ],
  "Dịch vụ trang trí": [
    { name: "Hoa cưới tươi cổng sảnh",  quantity: 12,  unitPrice: 2_000_000 },
    { name: "Backdrop hoa nghệ thuật",  quantity: 12,  unitPrice: 1_800_000 },
    { name: "Nến cưới bàn tiệc",        quantity: 480, unitPrice: 25_000 },
    { name: "Bóng bay trang trí",       quantity: 12,  unitPrice: 800_000 },
  ],
  "Âm thanh & Ánh sáng": [
    { name: "Hệ thống âm thanh chuyên nghiệp", quantity: 12, unitPrice: 3_000_000 },
    { name: "Màn chiếu LED Full HD",           quantity: 12, unitPrice: 2_500_000 },
    { name: "Đèn spotlight sân khấu",          quantity: 24, unitPrice: 500_000 },
    { name: "Đội nhạc sống 5 người",           quantity: 12, unitPrice: 4_000_000 },
  ],
};

type DemoCatInvoice = {
  invoiceCode: string; bookingCode: string;
  weddingDate: string; contribution: number;
};

const DEMO_CATEGORY_INVOICES: Record<string, DemoCatInvoice[]> = {
  "Thực đơn": [
    { invoiceCode: "HD-001", bookingCode: "TW-001", weddingDate: "03/03", contribution: 48_500_000 },
    { invoiceCode: "HD-002", bookingCode: "TW-002", weddingDate: "07/03", contribution: 36_000_000 },
    { invoiceCode: "HD-005", bookingCode: "TW-005", weddingDate: "11/03", contribution: 41_000_000 },
    { invoiceCode: "HD-008", bookingCode: "TW-008", weddingDate: "16/03", contribution: 32_000_000 },
  ],
  "Dịch vụ trang trí": [
    { invoiceCode: "HD-001", bookingCode: "TW-001", weddingDate: "03/03", contribution: 26_000_000 },
    { invoiceCode: "HD-003", bookingCode: "TW-003", weddingDate: "09/03", contribution: 21_600_000 },
    { invoiceCode: "HD-010", bookingCode: "TW-010", weddingDate: "23/03", contribution: 27_500_000 },
  ],
  "Âm thanh & Ánh sáng": [
    { invoiceCode: "HD-001", bookingCode: "TW-001", weddingDate: "03/03", contribution: 12_500_000 },
    { invoiceCode: "HD-004", bookingCode: "TW-004", weddingDate: "14/03", contribution: 8_200_000 },
    { invoiceCode: "HD-007", bookingCode: "TW-007", weddingDate: "17/03", contribution: 9_800_000 },
  ],
};

// ── SVG helpers ────────────────────────────────────────────────────

const RING1_GAP = 2.5;
const RING2_CAT_GAP = 1.0;
const RING2_HALL_GAP = 2.5;

function buildRing1(segs: Segment[]): Ring1Seg[] {
  let angle = 0;
  return segs.map((seg) => {
    const start = angle;
    const span = seg.ratio * 360 - RING1_GAP;
    angle += seg.ratio * 360;
    return { ...seg, startAngle: start, endAngle: start + span };
  });
}

// Hierarchical ring2: categories subdivided WITHIN each hall's angular span
function buildRing2(ring1: Ring1Seg[], categories: Segment[]): Ring2Seg[] {
  const result: Ring2Seg[] = [];
  let globalAngle = 0;
  for (const hall of ring1) {
    const hallAllocated = hall.ratio * 360;
    let catAngle = globalAngle;
    for (let i = 0; i < categories.length; i++) {
      const cat = categories[i];
      const catAllocated = cat.ratio * hallAllocated;
      const gap = i === categories.length - 1 ? RING2_HALL_GAP : RING2_CAT_GAP;
      const span = catAllocated - gap;
      if (span > 0)
        result.push({ ...cat, hallName: hall.name, startAngle: catAngle, endAngle: catAngle + span });
      catAngle += catAllocated;
    }
    globalAngle += hallAllocated;
  }
  return result;
}

function polarToCartesian(cx: number, cy: number, r: number, angleDeg: number) {
  const rad = ((angleDeg - 90) * Math.PI) / 180;
  return { x: cx + r * Math.cos(rad), y: cy + r * Math.sin(rad) };
}

function annularSector(
  cx: number, cy: number, innerR: number, outerR: number,
  startAngle: number, endAngle: number
): string {
  const p1 = polarToCartesian(cx, cy, outerR, startAngle);
  const p2 = polarToCartesian(cx, cy, outerR, endAngle);
  const p3 = polarToCartesian(cx, cy, innerR, endAngle);
  const p4 = polarToCartesian(cx, cy, innerR, startAngle);
  const la = endAngle - startAngle > 180 ? 1 : 0;
  const f = (n: number) => n.toFixed(2);
  return [
    `M ${f(p1.x)},${f(p1.y)}`,
    `A ${outerR},${outerR} 0 ${la},1 ${f(p2.x)},${f(p2.y)}`,
    `L ${f(p3.x)},${f(p3.y)}`,
    `A ${innerR},${innerR} 0 ${la},0 ${f(p4.x)},${f(p4.y)}`,
    "Z",
  ].join(" ");
}

// ── Main Page ──────────────────────────────────────────────────────

export default function MonthlyReportPage() {
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear]   = useState(now.getFullYear());
  const selectedBtnRef    = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    selectedBtnRef.current?.scrollIntoView({
      behavior: "smooth", inline: "center", block: "nearest",
    });
  }, [month, year]);

  const reportQuery = useQuery({
    queryKey: ["reports", "monthly", month, year],
    queryFn:  () => getMonthlyRevenue(month, year),
  });

  const report = reportQuery.data;

  return (
    <div className="space-y-6">
      <style>{`
        @keyframes shimmer-bar {
          0%   { background-position: -200% center; }
          100% { background-position:  200% center; }
        }
        @keyframes glow-pulse {
          0%, 100% { box-shadow: 0 0 4px 1px rgba(244,63,94,.35); }
          50%       { box-shadow: 0 0 10px 3px rgba(244,63,94,.65); }
        }
        .animated-bar {
          background: linear-gradient(90deg,#f43f5e,#fb923c,#facc15,#fb923c,#f43f5e);
          background-size: 200% 100%;
          animation: shimmer-bar 2s linear infinite, glow-pulse 1.8s ease-in-out infinite;
        }
      `}</style>

      {/* Title */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">
          Lập báo cáo doanh thu theo tháng
        </h1>
        <p className="mt-1 text-sm text-gray-500">
          Báo cáo doanh thu theo từng ngày trong tháng (BM5).
        </p>
      </div>

      {/* ══ PHẦN 1 — Horizontal Timeline ══════════════════════════════ */}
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
                  "focus:outline-none focus:ring-2 focus:ring-rose-400 focus:ring-offset-1",
                  isSelected
                    ? "scale-105 bg-rose-600 text-white shadow-md shadow-rose-200"
                    : "border border-gray-200 bg-gray-50 text-gray-600 hover:border-rose-300 hover:bg-rose-50 hover:text-rose-600"
                )}
              >
                {isToday && (
                  <span className={cn(
                    "absolute -right-1 -top-1 h-2.5 w-2.5 rounded-full border-2",
                    isSelected ? "border-rose-500 bg-yellow-300" : "border-white bg-rose-400"
                  )} />
                )}
                <div className="text-xs font-bold">{MONTH_NAMES_SHORT[item.month - 1]}</div>
                <div className={cn("text-[10px]", isSelected ? "text-rose-200" : "text-gray-400")}>
                  {item.year}
                </div>
              </button>
            );
          })}
        </div>
      </div>

      {reportQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải báo cáo. Vui lòng thử lại sau.
        </div>
      )}

      {reportQuery.isLoading && <ReportSkeleton />}

      {report && (
        <>
          {/* Stat cards */}
          <div className="grid gap-4 sm:grid-cols-3">
            <StatCard
              title="Tổng doanh thu"
              value={formatCurrency(report.monthlyTotal)}
              subtitle={report.reportMonthDisplay}
              icon={<TrendingUp className="h-5 w-5 text-emerald-600" />}
              iconBg="bg-emerald-50"
            />
            <StatCard
              title="Số tiệc cưới"
              value={formatNumber(report.totalWeddingCount)}
              subtitle="tiệc trong tháng"
              icon={<CalendarHeart className="h-5 w-5 text-rose-600" />}
              iconBg="bg-rose-50"
            />
            <StatCard
              title="Doanh thu trung bình"
              value={report.totalWeddingCount > 0 ? formatCurrency(report.averageRevenuePerWedding) : "—"}
              subtitle="mỗi tiệc cưới"
              icon={<BarChart3 className="h-5 w-5 text-blue-600" />}
              iconBg="bg-blue-50"
            />
          </div>

          {/* ══ PHẦN 2 — BM5 Table ════════════════════════════════════ */}
          <div className="overflow-x-auto rounded-xl border border-gray-300 bg-white shadow-sm">
            <table className="w-full border-collapse text-sm">
              <colgroup>
                <col className="w-12" /><col /><col className="w-36" />
                <col className="w-40" /><col className="w-52" />
              </colgroup>
              <tbody>
                <tr>
                  <td colSpan={5} className="border-b-2 border-gray-300 p-0">
                    <div className="grid grid-cols-2 divide-x divide-gray-200">
                      <div className="p-4">
                        <span className="text-xs text-gray-500">Tháng:</span>
                        <div className="mt-0.5 text-lg font-bold text-gray-900">{report.reportMonthDisplay}</div>
                      </div>
                      <div className="p-4">
                        <span className="text-xs text-gray-500">Tổng doanh thu:</span>
                        <div className="mt-0.5 text-lg font-bold text-rose-600">{formatCurrency(report.monthlyTotal)}</div>
                      </div>
                    </div>
                  </td>
                </tr>
                <tr className="bg-gray-100 text-gray-700">
                  <th className="border-b border-r border-gray-300 px-3 py-2.5 text-center font-semibold">STT</th>
                  <th className="border-b border-r border-gray-300 px-3 py-2.5 text-left font-semibold">Ngày</th>
                  <th className="border-b border-r border-gray-300 px-3 py-2.5 text-center font-semibold">Số Lượng Tiệc Cưới</th>
                  <th className="border-b border-r border-gray-300 px-3 py-2.5 text-right font-semibold">Doanh Thu</th>
                  <th className="border-b border-gray-300 px-3 py-2.5 text-center font-semibold">Tỉ Lệ</th>
                </tr>
                {report.dailyReports.length > 0 ? (
                  <>
                    {report.dailyReports.map((row) => (
                      <tr key={row.paymentDate ?? row.stt}
                        className={cn("transition-colors hover:bg-rose-50/40", row.dailyRevenue === 0 && "opacity-50")}
                      >
                        <td className="border-b border-r border-gray-200 px-3 py-2 text-center text-gray-500">{row.stt}</td>
                        <td className="border-b border-r border-gray-200 px-3 py-2 font-medium text-gray-900">{row.paymentDateDisplay}</td>
                        <td className="border-b border-r border-gray-200 px-3 py-2 text-center">
                          {row.weddingCount > 0
                            ? <Badge variant="outline" className="border-rose-200 bg-rose-50 text-rose-600">{row.weddingCount}</Badge>
                            : <span className="text-gray-300">0</span>}
                        </td>
                        <td className={cn("border-b border-r border-gray-200 px-3 py-2 text-right font-medium", row.dailyRevenue > 0 ? "text-gray-900" : "text-gray-300")}>
                          {row.dailyRevenue > 0 ? formatCurrency(row.dailyRevenue) : "—"}
                        </td>
                        <td className="border-b border-gray-200 px-3 py-2">
                          {row.revenuePercent > 0 ? <PercentBar percent={row.revenuePercent} /> : <span className="text-xs text-gray-300">—</span>}
                        </td>
                      </tr>
                    ))}
                    <tr className="bg-gray-100 font-bold text-gray-900">
                      <td colSpan={2} className="border-t-2 border-gray-300 px-3 py-3 text-right text-base">Tổng cộng</td>
                      <td className="border-l border-r border-t-2 border-gray-300 px-3 py-3 text-center">
                        <Badge className="bg-rose-100 text-rose-700">{report.totalWeddingCount}</Badge>
                      </td>
                      <td className="border-r border-t-2 border-gray-300 px-3 py-3 text-right text-base text-rose-600">{formatCurrency(report.monthlyTotal)}</td>
                      <td className="border-t-2 border-gray-300 px-3 py-3 text-center text-gray-700">100%</td>
                    </tr>
                  </>
                ) : (
                  <tr>
                    <td colSpan={5} className="px-3 py-16 text-center text-gray-400">
                      <BarChart3 className="mx-auto mb-3 h-10 w-10 text-gray-300" />
                      <p className="text-sm font-medium text-gray-500">Không có dữ liệu</p>
                      <p className="mt-1 text-xs">Chưa có doanh thu nào trong {report.reportMonthDisplay}.</p>
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>

          {/* ══ PHẦN 3 — Sunburst Chart ══════════════════════════════ */}
          <SunburstSection report={report} />
        </>
      )}
    </div>
  );
}

// ── Percent Bar ────────────────────────────────────────────────────

function PercentBar({ percent }: { percent: number }) {
  return (
    <div className="flex items-center gap-2">
      <div className="h-4 flex-1 overflow-hidden rounded-full bg-gray-100">
        <div className="animated-bar h-full rounded-full" style={{ width: `${Math.min(percent, 100)}%` }} />
      </div>
      <span className="w-12 shrink-0 text-right text-xs font-medium tabular-nums text-gray-700">
        {formatPercent(percent)}
      </span>
    </div>
  );
}

// ── Sunburst Section (owns drill-down state) ───────────────────────

function SunburstSection({ report }: { report: MonthlyRevenueReport }) {
  const [drillDown, setDrillDown] = useState<DrillDownState>(null);

  function handleSelect(next: DrillDownState) {
    setDrillDown((prev) => {
      if (!prev || !next) return next;
      if (prev.type === "center" && next.type === "center") return null;
      if (prev.type === "hall" && next.type === "hall" && prev.hallName === next.hallName) return null;
      if (
        prev.type === "category" && next.type === "category" &&
        prev.categoryName === next.categoryName && prev.hallName === next.hallName
      ) return null;
      return next;
    });
  }

  return (
    <div className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
      <h2 className="text-base font-semibold text-gray-800">Biểu đồ Phân Cấp Sunburst</h2>
      <p className="mb-5 mt-0.5 text-xs text-gray-400">
        {drillDown
          ? "Nhấp lại vào cùng vùng để bỏ chọn."
          : "Nhấp vào lõi, vòng 1 (sảnh) hoặc vòng 2 (hạng mục) để xem chi tiết."}{" "}
        &mdash; {report.reportMonthDisplay}
      </p>

      <div className="flex flex-col items-center gap-8 lg:flex-row lg:items-start lg:justify-center">
        <SunburstChart
          totalRevenue={report.monthlyTotal}
          drillDown={drillDown}
          onSelect={handleSelect}
        />
        <div className="flex flex-col gap-6 text-sm">
          <LegendGroup title="Vòng 1 — Theo sảnh tiệc" segments={HALL_SEGMENTS} total={report.monthlyTotal} />
          <LegendGroup title="Vòng 2 — Theo hạng mục" segments={CATEGORY_SEGMENTS} total={report.monthlyTotal} />
        </div>
      </div>

      {drillDown && (
        <DrillDownPanel
          state={drillDown}
          report={report}
          onClose={() => setDrillDown(null)}
        />
      )}
    </div>
  );
}

// ── Sunburst SVG Chart ─────────────────────────────────────────────

function SunburstChart({
  totalRevenue,
  drillDown,
  onSelect,
}: {
  totalRevenue: number;
  drillDown: DrillDownState;
  onSelect: (s: DrillDownState) => void;
}) {
  const [hovered, setHovered] = useState<string | null>(null);
  const cx = 160, cy = 160;

  const ring1 = useMemo(() => buildRing1(HALL_SEGMENTS), []);
  const ring2 = useMemo(() => buildRing2(ring1, CATEGORY_SEGMENTS), [ring1]);

  const isCenterSelected = drillDown?.type === "center";

  function opacityRing1(seg: Ring1Seg) {
    const key = seg.name;
    if (hovered) return hovered === key ? 1 : 0.4;
    if (drillDown?.type === "hall") return drillDown.hallName === seg.name ? 1 : 0.4;
    if (drillDown?.type === "category") return drillDown.hallName === seg.name ? 0.85 : 0.35;
    return 1;
  }

  function opacityRing2(seg: Ring2Seg) {
    const key = `${seg.hallName}:${seg.name}`;
    if (hovered) return hovered === key ? 1 : 0.4;
    if (drillDown?.type === "category")
      return drillDown.categoryName === seg.name && drillDown.hallName === seg.hallName ? 1 : 0.35;
    if (drillDown?.type === "hall") return drillDown.hallName === seg.hallName ? 0.9 : 0.35;
    return 1;
  }

  function isRing1Sel(seg: Ring1Seg) {
    return drillDown?.type === "hall" && drillDown.hallName === seg.name;
  }
  function isRing2Sel(seg: Ring2Seg) {
    return drillDown?.type === "category" &&
      drillDown.categoryName === seg.name &&
      drillDown.hallName === seg.hallName;
  }

  const tooltipLabel = hovered
    ? hovered.includes(":")
      ? hovered.split(":").reverse().join(" — ")
      : hovered
    : null;

  return (
    <div className="relative shrink-0">
      <svg
        viewBox="0 0 320 320"
        className="h-72 w-72 drop-shadow-sm"
        aria-label="Sunburst revenue chart"
      >
        <defs>
          <radialGradient id="sb-center" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stopColor="#fff1f2" />
            <stop offset="100%" stopColor="#ffe4e6" />
          </radialGradient>
          <filter id="sb-shadow">
            <feDropShadow dx="0" dy="1" stdDeviation="2" floodOpacity="0.18" />
          </filter>
        </defs>

        {/* Ring 1 — Halls */}
        {ring1.map((seg) => (
          <path
            key={seg.name}
            d={annularSector(cx, cy, 65, 115, seg.startAngle, seg.endAngle)}
            fill={seg.color}
            opacity={opacityRing1(seg)}
            stroke={isRing1Sel(seg) ? "#fff" : "none"}
            strokeWidth={isRing1Sel(seg) ? 2.5 : 0}
            style={{ transition: "opacity 0.2s" }}
            filter="url(#sb-shadow)"
            onMouseEnter={() => setHovered(seg.name)}
            onMouseLeave={() => setHovered(null)}
            onClick={() => onSelect({ type: "hall", hallName: seg.name, color: seg.color })}
            className="cursor-pointer"
          />
        ))}

        {/* Ring 2 — Categories (hierarchical, subdivided within each hall) */}
        {ring2.map((seg) => {
          const key = `${seg.hallName}:${seg.name}`;
          return (
            <path
              key={key}
              d={annularSector(cx, cy, 123, 155, seg.startAngle, seg.endAngle)}
              fill={seg.color}
              opacity={opacityRing2(seg)}
              stroke={isRing2Sel(seg) ? "#fff" : "none"}
              strokeWidth={isRing2Sel(seg) ? 2 : 0}
              style={{ transition: "opacity 0.2s" }}
              onMouseEnter={() => setHovered(key)}
              onMouseLeave={() => setHovered(null)}
              onClick={() => onSelect({ type: "category", categoryName: seg.name, hallName: seg.hallName, color: seg.color })}
              className="cursor-pointer"
            />
          );
        })}

        {/* Center circle — clickable */}
        <circle
          cx={cx} cy={cy} r={57}
          fill="url(#sb-center)"
          stroke={isCenterSelected ? "#f43f5e" : "#fda4af"}
          strokeWidth={isCenterSelected ? 3 : 1.5}
          style={{ transition: "stroke-width 0.2s, stroke 0.2s" }}
          onClick={() => onSelect({ type: "center" })}
          className="cursor-pointer"
        />
        <text x={cx} y={cy - 10} textAnchor="middle"
          style={{ fontSize: "10px", fill: "#9ca3af", fontFamily: "inherit", pointerEvents: "none" }}>
          Tổng DT
        </text>
        <text x={cx} y={cy + 10} textAnchor="middle"
          style={{ fontSize: "11px", fontWeight: 700, fill: "#be123c", fontFamily: "inherit", pointerEvents: "none" }}>
          {formatCurrency(totalRevenue)}
        </text>
      </svg>

      {tooltipLabel && (
        <div className="pointer-events-none absolute -bottom-8 left-1/2 -translate-x-1/2 whitespace-nowrap rounded-full bg-gray-900 px-3 py-1 text-xs text-white shadow-lg">
          {tooltipLabel}
        </div>
      )}
    </div>
  );
}

// ── Drill-down Panel ───────────────────────────────────────────────

function DrillDownPanel({
  state,
  report,
  onClose,
}: {
  state: NonNullable<DrillDownState>;
  report: MonthlyRevenueReport;
  onClose: () => void;
}) {
  const hallSeg =
    state.type !== "center"
      ? HALL_SEGMENTS.find((s) => s.name === state.hallName)
      : null;
  const hallRevenue = hallSeg ? hallSeg.ratio * report.monthlyTotal : 0;

  const titleMap: Record<string, string> = {
    center:   "Tổng hợp doanh thu tháng",
    hall:     state.type === "hall" ? `Chi tiết sảnh: ${state.hallName}` : "",
    category: state.type === "category"
      ? `Chi tiết: ${state.categoryName} tại ${state.hallName}`
      : "",
  };

  const accentColor =
    state.type === "center" ? "#f43f5e" : (state as { color: string }).color;

  return (
    <div className="mt-8 border-t-2 border-gray-100 pt-6">
      {/* Panel header */}
      <div className="mb-5 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <span className="h-5 w-1.5 rounded-full" style={{ backgroundColor: accentColor }} />
          <h3 className="text-sm font-semibold text-gray-800">{titleMap[state.type]}</h3>
        </div>
        <button
          onClick={onClose}
          className="rounded-full p-1.5 text-gray-400 transition-colors hover:bg-gray-100 hover:text-gray-700"
          title="Đóng"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      <div className="grid gap-5 lg:grid-cols-2">
        {state.type === "center" && (
          <>
            <HallBreakdownTable
              totalRevenue={report.monthlyTotal}
              totalWeddingCount={report.totalWeddingCount}
            />
            <DailyRevenueTable report={report} />
          </>
        )}
        {state.type === "hall" && (
          <>
            <HallCategoryTable
              hallName={state.hallName}
              hallRevenue={hallRevenue}
            />
            <HallInvoiceTable hallName={state.hallName} />
          </>
        )}
        {state.type === "category" && (
          <>
            <CategoryItemsTable categoryName={state.categoryName} />
            <CategoryInvoiceTable categoryName={state.categoryName} />
          </>
        )}
      </div>
    </div>
  );
}

// ── Drill-down sub-tables ──────────────────────────────────────────

function DrillTable({
  title,
  children,
}: {
  title: string;
  children: React.ReactNode;
}) {
  return (
    <div className="overflow-hidden rounded-lg border border-gray-200">
      <div className="border-b border-gray-200 bg-gray-50 px-4 py-2.5">
        <p className="text-xs font-semibold text-gray-700">{title}</p>
      </div>
      <div className="overflow-x-auto">{children}</div>
    </div>
  );
}

const TH = "border-b border-r border-gray-200 px-3 py-2 text-left text-xs font-semibold text-gray-600 last:border-r-0";
const TD = "border-b border-r border-gray-200 px-3 py-2 text-xs last:border-r-0";

// 1.3.3.1 — Table 1: Hall breakdown (center click)
function HallBreakdownTable({
  totalRevenue,
  totalWeddingCount,
}: {
  totalRevenue: number;
  totalWeddingCount: number;
}) {
  return (
    <DrillTable title="Bảng 1 — Phân bổ doanh thu theo sảnh tiệc">
      <table className="w-full border-collapse text-xs">
        <thead>
          <tr className="bg-gray-50">
            <th className={cn(TH, "w-10 text-center")}>STT</th>
            <th className={TH}>Tên sảnh</th>
            <th className={cn(TH, "text-center")}>Số lượng tiệc</th>
            <th className={cn(TH, "text-right")}>Tổng doanh thu</th>
            <th className={cn(TH, "text-center")}>Tỷ lệ</th>
          </tr>
        </thead>
        <tbody>
          {HALL_SEGMENTS.map((hall, i) => (
            <tr key={hall.name} className="hover:bg-gray-50">
              <td className={cn(TD, "text-center text-gray-500")}>{i + 1}</td>
              <td className={TD}>
                <div className="flex items-center gap-2">
                  <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: hall.color }} />
                  {hall.name}
                </div>
              </td>
              <td className={cn(TD, "text-center")}>
                {Math.round(hall.ratio * totalWeddingCount)}
              </td>
              <td className={cn(TD, "text-right font-medium")}>
                {formatCurrency(hall.ratio * totalRevenue)}
              </td>
              <td className={cn(TD, "text-center")}>{Math.round(hall.ratio * 100)}%</td>
            </tr>
          ))}
          <tr className="bg-gray-100 font-semibold">
            <td colSpan={2} className={cn(TD, "text-right")}>Tổng cộng</td>
            <td className={cn(TD, "text-center")}>{totalWeddingCount}</td>
            <td className={cn(TD, "text-right text-rose-600")}>{formatCurrency(totalRevenue)}</td>
            <td className={cn(TD, "text-center")}>100%</td>
          </tr>
        </tbody>
      </table>
    </DrillTable>
  );
}

// 1.3.3.1 — Table 2: Daily revenue (center click)
function DailyRevenueTable({ report }: { report: MonthlyRevenueReport }) {
  return (
    <DrillTable title="Bảng 2 — Chi tiết doanh thu theo ngày">
      <div className="max-h-64 overflow-y-auto">
        <table className="w-full border-collapse text-xs">
          <thead className="sticky top-0 z-10 bg-gray-50">
            <tr>
              <th className={cn(TH, "w-10 text-center")}>STT</th>
              <th className={TH}>Ngày</th>
              <th className={cn(TH, "text-center")}>Số lượng tiệc</th>
              <th className={cn(TH, "text-right")}>Doanh thu</th>
              <th className={cn(TH, "text-center")}>Tỷ lệ</th>
            </tr>
          </thead>
          <tbody>
            {report.dailyReports.map((row) => (
              <tr key={row.stt} className={cn("hover:bg-gray-50", row.dailyRevenue === 0 && "opacity-40")}>
                <td className={cn(TD, "text-center text-gray-500")}>{row.stt}</td>
                <td className={TD}>{row.paymentDateDisplay}</td>
                <td className={cn(TD, "text-center")}>
                  {row.weddingCount > 0 ? row.weddingCount : <span className="text-gray-300">0</span>}
                </td>
                <td className={cn(TD, "text-right font-medium", row.dailyRevenue > 0 ? "text-gray-900" : "text-gray-300")}>
                  {row.dailyRevenue > 0 ? formatCurrency(row.dailyRevenue) : "—"}
                </td>
                <td className={cn(TD, "text-center tabular-nums")}>
                  {row.revenuePercent > 0 ? formatPercent(row.revenuePercent) : "—"}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </DrillTable>
  );
}

// 1.3.3.2 — Table 1: Category breakdown for a hall
function HallCategoryTable({
  hallName,
  hallRevenue,
}: {
  hallName: string;
  hallRevenue: number;
}) {
  return (
    <DrillTable title={`Bảng 1 — Phân bổ doanh thu theo hạng mục (${hallName})`}>
      <table className="w-full border-collapse text-xs">
        <thead>
          <tr className="bg-gray-50">
            <th className={cn(TH, "w-10 text-center")}>STT</th>
            <th className={TH}>Tên hạng mục</th>
            <th className={cn(TH, "text-right")}>Doanh thu</th>
            <th className={cn(TH, "text-center")}>Tỷ lệ</th>
          </tr>
        </thead>
        <tbody>
          {CATEGORY_SEGMENTS.map((cat, i) => (
            <tr key={cat.name} className="hover:bg-gray-50">
              <td className={cn(TD, "text-center text-gray-500")}>{i + 1}</td>
              <td className={TD}>
                <div className="flex items-center gap-2">
                  <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: cat.color }} />
                  {cat.name}
                </div>
              </td>
              <td className={cn(TD, "text-right font-medium")}>
                {formatCurrency(cat.ratio * hallRevenue)}
              </td>
              <td className={cn(TD, "text-center")}>{Math.round(cat.ratio * 100)}%</td>
            </tr>
          ))}
          <tr className="bg-gray-100 font-semibold">
            <td colSpan={2} className={cn(TD, "text-right")}>Tổng cộng</td>
            <td className={cn(TD, "text-right text-rose-600")}>{formatCurrency(hallRevenue)}</td>
            <td className={cn(TD, "text-center")}>100%</td>
          </tr>
        </tbody>
      </table>
    </DrillTable>
  );
}

// 1.3.3.2 — Table 2: Invoice list for a hall
function HallInvoiceTable({ hallName }: { hallName: string }) {
  const rows = DEMO_HALL_INVOICES[hallName] ?? [];
  return (
    <DrillTable title={`Bảng 2 — Danh sách hóa đơn tại ${hallName}`}>
      <table className="w-full border-collapse text-xs">
        <thead>
          <tr className="bg-gray-50">
            <th className={cn(TH, "w-10 text-center")}>STT</th>
            <th className={TH}>Mã HĐ / Mã tiệc</th>
            <th className={TH}>Tên khách hàng</th>
            <th className={cn(TH, "text-center")}>Ngày tổ chức</th>
            <th className={cn(TH, "text-right")}>Tổng giá trị</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((inv, i) => (
            <tr key={inv.invoiceCode} className="hover:bg-gray-50">
              <td className={cn(TD, "text-center text-gray-500")}>{i + 1}</td>
              <td className={TD}>
                <div className="font-mono">{inv.invoiceCode}</div>
                <div className="text-gray-400">{inv.bookingCode}</div>
              </td>
              <td className={TD}>{inv.customerName}</td>
              <td className={cn(TD, "text-center")}>{inv.weddingDate}</td>
              <td className={cn(TD, "text-right font-medium text-gray-800")}>{formatCurrency(inv.amount)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </DrillTable>
  );
}

// 1.3.3.3 — Table 1: Item detail for a category
function CategoryItemsTable({ categoryName }: { categoryName: string }) {
  const rows = DEMO_CATEGORY_ITEMS[categoryName] ?? [];
  return (
    <DrillTable title={`Bảng 1 — Chi tiết hàng hóa/dịch vụ: ${categoryName}`}>
      <table className="w-full border-collapse text-xs">
        <thead>
          <tr className="bg-gray-50">
            <th className={cn(TH, "w-10 text-center")}>STT</th>
            <th className={TH}>Tên món / Gói dịch vụ</th>
            <th className={cn(TH, "text-center")}>Số lượng</th>
            <th className={cn(TH, "text-right")}>Đơn giá</th>
            <th className={cn(TH, "text-right")}>Thành tiền</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((item, i) => (
            <tr key={item.name} className="hover:bg-gray-50">
              <td className={cn(TD, "text-center text-gray-500")}>{i + 1}</td>
              <td className={TD}>{item.name}</td>
              <td className={cn(TD, "text-center")}>{item.quantity.toLocaleString("vi-VN")}</td>
              <td className={cn(TD, "text-right")}>{formatCurrency(item.unitPrice)}</td>
              <td className={cn(TD, "text-right font-medium")}>{formatCurrency(item.quantity * item.unitPrice)}</td>
            </tr>
          ))}
          <tr className="bg-gray-100 font-semibold">
            <td colSpan={4} className={cn(TD, "text-right")}>Tổng thành tiền</td>
            <td className={cn(TD, "text-right text-rose-600")}>
              {formatCurrency(rows.reduce((s, r) => s + r.quantity * r.unitPrice, 0))}
            </td>
          </tr>
        </tbody>
      </table>
    </DrillTable>
  );
}

// 1.3.3.3 — Table 2: Invoice list for a category
function CategoryInvoiceTable({ categoryName }: { categoryName: string }) {
  const rows = DEMO_CATEGORY_INVOICES[categoryName] ?? [];
  return (
    <DrillTable title={`Bảng 2 — Danh sách hóa đơn sử dụng: ${categoryName}`}>
      <table className="w-full border-collapse text-xs">
        <thead>
          <tr className="bg-gray-50">
            <th className={cn(TH, "w-10 text-center")}>STT</th>
            <th className={TH}>Mã HĐ / Mã tiệc</th>
            <th className={cn(TH, "text-center")}>Ngày tổ chức</th>
            <th className={cn(TH, "text-right")}>Giá trị đóng góp</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((inv, i) => (
            <tr key={inv.invoiceCode} className="hover:bg-gray-50">
              <td className={cn(TD, "text-center text-gray-500")}>{i + 1}</td>
              <td className={TD}>
                <div className="font-mono">{inv.invoiceCode}</div>
                <div className="text-gray-400">{inv.bookingCode}</div>
              </td>
              <td className={cn(TD, "text-center")}>{inv.weddingDate}</td>
              <td className={cn(TD, "text-right font-medium text-emerald-600")}>{formatCurrency(inv.contribution)}</td>
            </tr>
          ))}
          <tr className="bg-gray-100 font-semibold">
            <td colSpan={3} className={cn(TD, "text-right")}>Tổng đóng góp</td>
            <td className={cn(TD, "text-right text-emerald-700")}>
              {formatCurrency(rows.reduce((s, r) => s + r.contribution, 0))}
            </td>
          </tr>
        </tbody>
      </table>
    </DrillTable>
  );
}

// ── Legend group ───────────────────────────────────────────────────

function LegendGroup({
  title,
  segments,
  total,
}: {
  title: string;
  segments: Segment[];
  total: number;
}) {
  return (
    <div>
      <p className="mb-2.5 text-[11px] font-semibold uppercase tracking-wider text-gray-500">{title}</p>
      <div className="space-y-2">
        {segments.map((seg) => (
          <div key={seg.name} className="flex items-center gap-3 text-sm">
            <span className="h-3 w-3 shrink-0 rounded-full" style={{ backgroundColor: seg.color }} />
            <span className="flex-1 text-gray-700">{seg.name}</span>
            <span className="text-xs text-gray-400">{Math.round(seg.ratio * 100)}%</span>
            <span className="w-28 text-right text-xs text-gray-500">{formatCurrency(total * seg.ratio)}</span>
          </div>
        ))}
      </div>
    </div>
  );
}

// ── Stat card & skeleton ───────────────────────────────────────────

function StatCard({
  title, value, subtitle, icon, iconBg,
}: {
  title: string; value: string; subtitle?: string;
  icon: React.ReactNode; iconBg: string;
}) {
  return (
    <Card>
      <CardContent className="p-5">
        <div className="flex items-start justify-between">
          <div className="min-w-0 flex-1">
            <p className="text-sm text-gray-500">{title}</p>
            <p className="mt-1 text-2xl font-bold text-gray-900">{value}</p>
            {subtitle && <p className="mt-1 text-xs text-gray-400">{subtitle}</p>}
          </div>
          <div className={cn("flex h-10 w-10 shrink-0 items-center justify-center rounded-lg", iconBg)}>
            {icon}
          </div>
        </div>
      </CardContent>
    </Card>
  );
}

function ReportSkeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-3">
        {Array.from({ length: 3 }).map((_, i) => (
          <Card key={i}>
            <CardContent className="space-y-3 p-5">
              <div className="h-4 w-24 animate-pulse rounded bg-gray-200" />
              <div className="h-7 w-40 animate-pulse rounded bg-gray-200" />
              <div className="h-3 w-20 animate-pulse rounded bg-gray-100" />
            </CardContent>
          </Card>
        ))}
      </div>
      <div className="h-96 animate-pulse rounded-xl border border-gray-200 bg-gray-100" />
      <div className="h-72 animate-pulse rounded-xl border border-gray-200 bg-gray-100" />
    </div>
  );
}
