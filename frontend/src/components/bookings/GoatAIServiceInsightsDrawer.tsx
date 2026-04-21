"use client";

import { useState, useRef } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  X,
  Sparkles,
  TrendingUp,
  TrendingDown,
  Minus,
  Star,
  Download,
  ThumbsUp,
  ThumbsDown,
  Tag,
  Check,
  Loader2,
} from "lucide-react";
import { getServiceInsights, applyServicePrice } from "@/lib/api/ai";
import type {
  ServiceInsightsResponse,
  ServicePriceSuggestion,
  ReviewHighlight,
} from "@/types";
import { formatCurrency } from "@/lib/formatters";
import { cn } from "@/lib/utils";

// ── Sub-components ─────────────────────────────────────────────────────

/** CSS conic-gradient donut chart — no external lib */
function DonutChart({
  pos,
  neu,
  neg,
}: {
  pos: number;
  neu: number;
  neg: number;
}) {
  const total = pos + neu + neg;
  if (total === 0)
    return (
      <div className="flex h-36 w-36 items-center justify-center rounded-full bg-gray-100 text-xs text-gray-400">
        Chưa có đánh giá
      </div>
    );

  const posP = (pos / total) * 100;
  const neuP = (neu / total) * 100;

  return (
    <div className="relative shrink-0">
      <div
        className="h-36 w-36 rounded-full"
        style={{
          background: `conic-gradient(
            #22c55e 0% ${posP}%,
            #f59e0b ${posP}% ${posP + neuP}%,
            #ef4444 ${posP + neuP}% 100%
          )`,
        }}
      />
      <div className="absolute inset-[22%] flex flex-col items-center justify-center rounded-full bg-white shadow-inner">
        <span className="text-lg font-bold text-gray-800">{total}</span>
        <span className="text-[10px] text-gray-500">đánh giá</span>
      </div>
    </div>
  );
}

/** SVG polyline price-history mini-chart */
function MiniLineChart({ points }: { points: { date: string; price: number }[] }) {
  if (points.length < 2) return null;
  const prices = points.map((p) => p.price);
  const maxP = Math.max(...prices);
  const minP = Math.min(...prices);
  const range = maxP - minP || 1;
  const W = 280, H = 60, PAD = 8;

  const coords = points.map((p, i) => ({
    x: PAD + (i / (points.length - 1)) * (W - PAD * 2),
    y: PAD + (1 - (p.price - minP) / range) * (H - PAD * 2),
    ...p,
  }));

  return (
    <svg viewBox={`0 0 ${W} ${H}`} className="w-full">
      <polyline
        points={coords.map((c) => `${c.x},${c.y}`).join(" ")}
        fill="none"
        stroke="#0ea5e9"
        strokeWidth="1.5"
        strokeLinejoin="round"
      />
      {coords.map((c, i) => (
        <circle key={i} cx={c.x} cy={c.y} r="3" fill="#0ea5e9" />
      ))}
      <text x={coords[0].x} y={H - 1} fontSize="8" fill="#6b7280" textAnchor="middle">
        {coords[0].date.slice(5)}
      </text>
      <text
        x={coords[coords.length - 1].x}
        y={H - 1}
        fontSize="8"
        fill="#6b7280"
        textAnchor="middle"
      >
        {coords[coords.length - 1].date.slice(5)}
      </text>
    </svg>
  );
}

function Stars({ value }: { value: number }) {
  if (!value) return <span className="text-xs text-gray-400">—</span>;
  return (
    <span className="flex items-center gap-0.5">
      {[1, 2, 3, 4, 5].map((s) => (
        <Star
          key={s}
          className={cn(
            "h-3 w-3",
            s <= Math.round(value) ? "fill-amber-400 text-amber-400" : "text-gray-200"
          )}
        />
      ))}
      <span className="ml-1 text-xs text-gray-500">{value.toFixed(1)}</span>
    </span>
  );
}

function DirectionBadge({ direction, pct }: { direction: "UP" | "DOWN" | "STABLE"; pct: number }) {
  if (direction === "STABLE")
    return (
      <span className="inline-flex items-center gap-0.5 rounded-full bg-gray-100 px-1.5 py-0.5 text-[10px] text-gray-500">
        <Minus className="h-2.5 w-2.5" /> 0%
      </span>
    );
  if (direction === "UP")
    return (
      <span className="inline-flex items-center gap-0.5 rounded-full bg-green-100 px-1.5 py-0.5 text-[10px] font-medium text-green-700">
        <TrendingUp className="h-2.5 w-2.5" /> +{pct}%
      </span>
    );
  return (
    <span className="inline-flex items-center gap-0.5 rounded-full bg-red-100 px-1.5 py-0.5 text-[10px] font-medium text-red-700">
      <TrendingDown className="h-2.5 w-2.5" /> {pct}%
    </span>
  );
}

// ── Tab: Sentiment ─────────────────────────────────────────────────────

function SentimentTab({ data }: { data: ServiceInsightsResponse }) {
  const [dismissedIdx, setDismissedIdx] = useState<Set<number>>(new Set());
  const touchX = useRef(0);

  const reviews: ReviewHighlight[] = [
    ...data.positiveHighlights,
    ...data.negativeHighlights,
  ];

  const total = data.positiveCount + data.neutralCount + data.negativeCount;

  const onTouchStart = (e: React.TouchEvent) => { touchX.current = e.touches[0].clientX; };
  const onTouchEnd = (e: React.TouchEvent, idx: number) => {
    if (e.changedTouches[0].clientX - touchX.current < -60)
      setDismissedIdx((p) => new Set([...p, idx]));
  };

  return (
    <div className="space-y-6">
      {/* Donut + legend */}
      <div className="flex flex-col items-center gap-4 sm:flex-row sm:items-start">
        <DonutChart pos={data.positiveCount} neu={data.neutralCount} neg={data.negativeCount} />
        <div className="flex-1 space-y-3">
          <p className="text-sm text-gray-500">
            Phân tích từ{" "}
            <span className="font-semibold text-gray-800">{data.analyzedReviews}</span>{" "}
            đánh giá trong {data.analyzedMonths} tháng qua
          </p>
          {[
            { label: "Tích cực", count: data.positiveCount, pct: data.positivePercent, color: "bg-green-500", text: "text-green-700" },
            { label: "Trung lập", count: data.neutralCount, pct: data.neutralPercent, color: "bg-amber-400", text: "text-amber-700" },
            { label: "Tiêu cực", count: data.negativeCount, pct: data.negativePercent, color: "bg-red-500", text: "text-red-700" },
          ].map((row) => (
            <div key={row.label} className="space-y-1">
              <div className="flex justify-between text-xs">
                <span className={cn("font-medium", row.text)}>{row.label}</span>
                <span className="text-gray-500">{row.count} ({row.pct}%)</span>
              </div>
              <div className="h-2 w-full overflow-hidden rounded-full bg-gray-100">
                <div
                  className={cn("h-2 rounded-full transition-all", row.color)}
                  style={{ width: `${total > 0 ? row.pct : 0}%` }}
                />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Review cards */}
      {reviews.length > 0 && (
        <div>
          <h3 className="mb-3 text-sm font-semibold text-gray-700">Nhận xét nổi bật</h3>
          <p className="mb-3 text-xs text-gray-400 sm:hidden">Vuốt ← để ẩn nhận xét</p>
          <div className="space-y-3">
            {reviews.map((r, idx) => {
              if (dismissedIdx.has(idx)) return null;
              return (
                <div
                  key={idx}
                  onTouchStart={onTouchStart}
                  onTouchEnd={(e) => onTouchEnd(e, idx)}
                  className={cn(
                    "rounded-xl border p-3 select-none",
                    r.sentiment === "POSITIVE" ? "border-green-100 bg-green-50"
                      : r.sentiment === "NEGATIVE" ? "border-red-100 bg-red-50"
                      : "border-amber-100 bg-amber-50"
                  )}
                >
                  <div className="flex items-start gap-2">
                    <div className={cn(
                      "mt-0.5 rounded-full p-1",
                      r.sentiment === "POSITIVE" ? "bg-green-200 text-green-700"
                        : r.sentiment === "NEGATIVE" ? "bg-red-200 text-red-700"
                        : "bg-amber-200 text-amber-700"
                    )}>
                      {r.sentiment === "POSITIVE" ? <ThumbsUp className="h-3 w-3" />
                        : r.sentiment === "NEGATIVE" ? <ThumbsDown className="h-3 w-3" />
                        : <Minus className="h-3 w-3" />}
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                        <span className="text-xs font-semibold text-gray-800">{r.foodName}</span>
                        {r.category && (
                          <span className="text-[10px] text-gray-400">{r.category}</span>
                        )}
                        {r.rating != null && <Stars value={r.rating} />}
                      </div>
                      <p className="mt-1 text-xs text-gray-600 leading-relaxed">
                        &ldquo;{r.comment}&rdquo;
                      </p>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {data.analyzedReviews === 0 && (
        <div className="rounded-xl border border-dashed border-gray-200 py-10 text-center text-sm text-gray-400">
          Chưa có dữ liệu đánh giá dịch vụ trong {data.analyzedMonths} tháng qua
        </div>
      )}
    </div>
  );
}

// ── Tab: Price Suggestions ─────────────────────────────────────────────

function PriceTab({
  data,
  onApplied,
}: {
  data: ServiceInsightsResponse;
  onApplied: () => void;
}) {
  const [selected, setSelected] = useState<string | null>(null);
  const [appliedIds, setAppliedIds] = useState<Set<string>>(new Set());
  const queryClient = useQueryClient();

  const applyMutation = useMutation({
    mutationFn: applyServicePrice,
    onSuccess: (_d, variables) => {
      setAppliedIds((p) => new Set([...p, variables.serviceId]));
      queryClient.invalidateQueries({ queryKey: ["services"] });
      onApplied();
    },
  });

  const suggestions = data.priceSuggestions;
  const selectedItem = suggestions.find((s) => s.serviceId === selected);

  if (suggestions.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-gray-200 py-10 text-center text-sm text-gray-400">
        Không có đề xuất giá trong {data.analyzedMonths} tháng qua
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <p className="text-xs text-gray-500">
        Phân tích dựa trên {data.analyzedServices} dịch vụ trong{" "}
        {data.analyzedMonths} tháng gần đây.{" "}
        <span className="font-medium text-sky-700">
          Nhấn &quot;Áp dụng&quot; để cập nhật giá ngay.
        </span>
      </p>

      {/* Mobile CTA reminder */}
      <div className="rounded-lg bg-sky-50 px-3 py-2 text-xs text-sky-700 sm:hidden">
        Nhấn &quot;Áp dụng&quot; để cập nhật giá và ghi vào lịch sử giá.
      </div>

      {/* Price comparison table */}
      <div className="overflow-x-auto rounded-xl border border-gray-100">
        <table className="w-full min-w-[520px] text-xs">
          <thead>
            <tr className="bg-gray-50 text-left text-[11px] text-gray-500">
              <th className="px-3 py-2 font-medium">Dịch vụ</th>
              <th className="px-3 py-2 font-medium text-right">Giá hiện tại</th>
              <th className="px-3 py-2 font-medium text-right">Giá đề xuất</th>
              <th className="px-3 py-2 font-medium text-right">Thay đổi</th>
              <th className="px-3 py-2 font-medium text-center">Hành động</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-50">
            {suggestions.map((s) => {
              const isApplied = appliedIds.has(s.serviceId);
              const isLoading =
                applyMutation.isPending &&
                applyMutation.variables?.serviceId === s.serviceId;
              const isActive = selected === s.serviceId;

              return (
                <>
                  <tr
                    key={s.serviceId}
                    onClick={() => setSelected(isActive ? null : s.serviceId)}
                    className={cn(
                      "cursor-pointer transition-colors",
                      isActive ? "bg-sky-50" : "hover:bg-gray-50"
                    )}
                  >
                    <td className="px-3 py-2.5">
                      <div className="font-medium text-gray-800">{s.serviceName}</div>
                      {s.unit && (
                        <div className="text-gray-400 text-[10px]">Đơn vị: {s.unit}</div>
                      )}
                    </td>
                    <td className="px-3 py-2.5 text-right text-gray-600">
                      {formatCurrency(s.currentPrice)}
                    </td>
                    <td className="px-3 py-2.5 text-right font-semibold">
                      <span className={cn(
                        s.direction === "UP" ? "text-green-600"
                          : s.direction === "DOWN" ? "text-red-600"
                          : "text-gray-600"
                      )}>
                        {formatCurrency(s.suggestedPrice)}
                      </span>
                    </td>
                    <td className="px-3 py-2.5 text-right">
                      <DirectionBadge direction={s.direction} pct={s.changePercent} />
                    </td>
                    <td className="px-3 py-2.5 text-center">
                      {isApplied ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-green-100 px-2 py-0.5 text-[10px] font-medium text-green-700">
                          <Check className="h-3 w-3" /> Đã áp dụng
                        </span>
                      ) : s.direction === "STABLE" ? (
                        <span className="text-[10px] text-gray-400">Ổn định</span>
                      ) : (
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            applyMutation.mutate({
                              serviceId: s.serviceId,
                              newPrice: s.suggestedPrice,
                            });
                          }}
                          disabled={isLoading}
                          className="inline-flex min-h-[32px] items-center gap-1 rounded-lg bg-sky-600 px-3 py-1 text-[11px] font-medium text-white hover:bg-sky-700 disabled:opacity-60 active:scale-95 transition-all"
                        >
                          {isLoading && <Loader2 className="h-3 w-3 animate-spin" />}
                          Áp dụng
                        </button>
                      )}
                    </td>
                  </tr>
                  {/* Expanded detail row */}
                  {isActive && (
                    <tr key={`${s.serviceId}-detail`} className="bg-sky-50/60">
                      <td colSpan={5} className="px-4 py-3">
                        <p className="mb-3 text-xs text-gray-600 italic">💡 {s.reason}</p>
                        <div className="flex flex-wrap items-center gap-4 text-xs text-gray-500">
                          <span>
                            Số lần đặt:{" "}
                            <strong className="text-gray-700">×{s.bookingCount}</strong>
                          </span>
                          {s.avgRating > 0 && (
                            <span className="flex items-center gap-1">
                              Đánh giá TB: <Stars value={s.avgRating} />
                            </span>
                          )}
                        </div>
                        {s.priceHistory.length >= 2 && (
                          <div className="mt-3">
                            <p className="mb-1 text-[10px] text-gray-400">Lịch sử giá</p>
                            <MiniLineChart points={s.priceHistory} />
                          </div>
                        )}
                      </td>
                    </tr>
                  )}
                </>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* Mobile sticky apply button */}
      {selectedItem && selectedItem.direction !== "STABLE" && (
        <div className="sm:hidden">
          <button
            onClick={() =>
              applyMutation.mutate({
                serviceId: selectedItem.serviceId,
                newPrice: selectedItem.suggestedPrice,
              })
            }
            disabled={applyMutation.isPending || appliedIds.has(selectedItem.serviceId)}
            className="block w-full min-h-[56px] rounded-xl bg-sky-600 py-3 text-sm font-semibold text-white shadow-lg hover:bg-sky-700 disabled:opacity-60 active:scale-95 transition-all"
          >
            {appliedIds.has(selectedItem.serviceId)
              ? "✓ Đã áp dụng"
              : `Áp dụng giá mới cho "${selectedItem.serviceName}"`}
          </button>
        </div>
      )}
    </div>
  );
}

// ── CSV Export ─────────────────────────────────────────────────────────

function exportCSV(data: ServiceInsightsResponse) {
  const bom = "\uFEFF";
  const rows: (string | number)[][] = [
    ["=== PHÂN TÍCH CẢM XÚC DỊCH VỤ ==="],
    ["Loại", "Số lượng", "Phần trăm"],
    ["Tích cực", data.positiveCount, `${data.positivePercent}%`],
    ["Trung lập", data.neutralCount, `${data.neutralPercent}%`],
    ["Tiêu cực", data.negativeCount, `${data.negativePercent}%`],
    [],
    ["=== GỢI Ý GIÁ ĐỘNG ==="],
    ["Dịch vụ", "Đơn vị", "Giá hiện tại", "Giá đề xuất", "Thay đổi", "Lý do"],
    ...data.priceSuggestions.map((s) => [
      s.serviceName,
      s.unit ?? "",
      s.currentPrice,
      s.suggestedPrice,
      `${s.changePercent > 0 ? "+" : ""}${s.changePercent}%`,
      s.reason,
    ]),
  ];
  const csv =
    bom +
    rows
      .map((r) =>
        r.map((c) => (typeof c === "string" && c.includes(",") ? `"${c}"` : c)).join(",")
      )
      .join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `goatai_service_insights_${data.analysisDate}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}

// ── Skeleton ───────────────────────────────────────────────────────────

function DrawerSkeleton() {
  return (
    <div className="space-y-4 p-6">
      <div className="h-5 w-48 animate-pulse rounded bg-gray-200" />
      <div className="flex gap-2">
        {[1, 2].map((i) => (
          <div key={i} className="h-9 w-32 animate-pulse rounded-lg bg-gray-100" />
        ))}
      </div>
      <div className="h-36 animate-pulse rounded-xl bg-gray-100" />
      <div className="h-48 animate-pulse rounded-xl bg-gray-100" />
    </div>
  );
}

// ── Main Drawer ────────────────────────────────────────────────────────

type Tab = "sentiment" | "price";

interface Props {
  isOpen: boolean;
  onClose: () => void;
}

export default function GoatAIServiceInsightsDrawer({ isOpen, onClose }: Props) {
  const [tab, setTab] = useState<Tab>("sentiment");
  const [appliedCount, setAppliedCount] = useState(0);
  // Touch swipe between tabs on mobile
  const swipeX = useRef(0);

  const query = useQuery({
    queryKey: ["ai", "service-insights"],
    queryFn: getServiceInsights,
    enabled: isOpen,
    staleTime: 5 * 60 * 1000,
  });

  const tabs: { id: Tab; label: string; icon: React.ReactNode }[] = [
    { id: "sentiment", label: "Cảm xúc khách hàng", icon: <ThumbsUp className="h-3.5 w-3.5" /> },
    { id: "price",     label: "Gợi ý giá dịch vụ",  icon: <Tag className="h-3.5 w-3.5" /> },
  ];

  const tabIds: Tab[] = ["sentiment", "price"];
  const onSwipeStart = (e: React.TouchEvent) => { swipeX.current = e.touches[0].clientX; };
  const onSwipeEnd = (e: React.TouchEvent) => {
    const diff = e.changedTouches[0].clientX - swipeX.current;
    const idx = tabIds.indexOf(tab);
    if (diff < -60 && idx < tabIds.length - 1) setTab(tabIds[idx + 1]);
    if (diff > 60 && idx > 0) setTab(tabIds[idx - 1]);
  };

  const content = (
    <div className="flex h-full flex-col">
      {/* Header */}
      <div className="flex shrink-0 items-center justify-between border-b border-gray-100 bg-gradient-to-r from-sky-600 to-cyan-500 px-5 py-4">
        <div className="flex items-center gap-3">
          <div className="flex h-9 w-9 items-center justify-center rounded-full bg-white/20 shadow-inner">
            <Sparkles className="h-5 w-5 text-white" />
          </div>
          <div>
            <h2 className="text-sm font-bold text-white">GoatAI Phân tích Dịch vụ</h2>
            {query.data && (
              <p className="text-[11px] text-white/70">
                {query.data.analyzedServices} dịch vụ · {query.data.analyzedMonths} tháng gần đây
                {appliedCount > 0 && ` · ${appliedCount} giá đã cập nhật`}
              </p>
            )}
          </div>
        </div>
        <div className="flex items-center gap-2">
          {query.data && (
            <button
              onClick={() => exportCSV(query.data!)}
              title="Tải báo cáo CSV"
              className="flex h-8 w-8 items-center justify-center rounded-lg bg-white/20 text-white hover:bg-white/30 transition-colors"
            >
              <Download className="h-4 w-4" />
            </button>
          )}
          <button
            onClick={onClose}
            className="flex h-8 w-8 items-center justify-center rounded-lg bg-white/20 text-white hover:bg-white/30 transition-colors"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      </div>

      {/* Tabs — horizontal scrollable + swipeable on mobile */}
      <div className="shrink-0 overflow-x-auto border-b border-gray-100 bg-white">
        <div className="flex min-w-max gap-1 px-4 py-2">
          {tabs.map((t) => (
            <button
              key={t.id}
              onClick={() => setTab(t.id)}
              className={cn(
                "flex items-center gap-1.5 rounded-lg px-4 py-2 text-xs font-medium whitespace-nowrap transition-all",
                tab === t.id
                  ? "bg-sky-600 text-white shadow-sm"
                  : "text-gray-500 hover:bg-gray-100 hover:text-gray-800"
              )}
            >
              {t.icon}
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {/* Body — swipeable on mobile */}
      <div
        className="min-h-0 flex-1 overflow-y-auto p-5"
        onTouchStart={onSwipeStart}
        onTouchEnd={onSwipeEnd}
        style={{ paddingBottom: "calc(env(safe-area-inset-bottom) + 1.25rem)" }}
      >
        {query.isLoading && <DrawerSkeleton />}
        {query.isError && (
          <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            Không thể tải dữ liệu phân tích dịch vụ. Vui lòng thử lại sau.
          </div>
        )}
        {query.data && (
          <>
            {tab === "sentiment" && <SentimentTab data={query.data} />}
            {tab === "price" && (
              <PriceTab data={query.data} onApplied={() => setAppliedCount((c) => c + 1)} />
            )}
          </>
        )}
      </div>
    </div>
  );

  return (
    <>
      {/* Overlay */}
      {isOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/20 backdrop-blur-sm"
          onClick={onClose}
        />
      )}

      {/* Panel — PC: 40% right drawer; Mobile: 85% bottom sheet */}
      <div
        className={cn(
          "fixed z-50 bg-white shadow-2xl transition-transform duration-300 ease-in-out",
          // PC
          "sm:inset-y-0 sm:right-0 sm:w-[40%] sm:min-w-[420px] sm:max-w-[680px] sm:rounded-l-2xl",
          isOpen ? "sm:translate-x-0" : "sm:translate-x-full",
          // Mobile bottom sheet (85% height)
          "bottom-0 left-0 right-0 sm:left-auto",
          "max-sm:rounded-t-2xl max-sm:max-h-[85dvh]",
          isOpen ? "max-sm:translate-y-0" : "max-sm:translate-y-full"
        )}
        style={{ paddingBottom: "env(safe-area-inset-bottom)" }}
      >
        {/* Mobile drag handle */}
        <div className="flex justify-center pt-3 sm:hidden">
          <div className="h-1 w-10 rounded-full bg-gray-300" />
        </div>
        {content}
      </div>
    </>
  );
}
