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
  ChevronDown,
  ChevronUp,
  Download,
  ThumbsUp,
  ThumbsDown,
  BarChart2,
  Tag,
  Trophy,
  Check,
  Loader2,
} from "lucide-react";
import { getFoodInsights, applyFoodPrice } from "@/lib/api/ai";
import type {
  FoodInsightsResponse,
  FoodPriceSuggestion,
  FoodTrendItem,
  ReviewHighlight,
} from "@/types";
import { formatCurrency } from "@/lib/formatters";
import { cn } from "@/lib/utils";

// ── Constants ──────────────────────────────────────────────────────────

const CATEGORY_LABELS: Record<string, string> = {
  APPETIZER: "Khai vị",
  MAIN_COURSE: "Món chính",
  DESSERT: "Tráng miệng",
  BEVERAGE: "Đồ uống",
  OTHER: "Khác",
};

type Tab = "sentiment" | "price" | "trends";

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
      {/* centre hole */}
      <div className="absolute inset-[22%] flex flex-col items-center justify-center rounded-full bg-white shadow-inner">
        <span className="text-lg font-bold text-gray-800">{total}</span>
        <span className="text-[10px] text-gray-500">đánh giá</span>
      </div>
    </div>
  );
}

/** SVG polyline price-history mini-chart */
function MiniLineChart({
  points,
}: {
  points: { date: string; price: number }[];
}) {
  if (points.length < 2) return null;
  const prices = points.map((p) => p.price);
  const maxP = Math.max(...prices);
  const minP = Math.min(...prices);
  const range = maxP - minP || 1;
  const W = 280;
  const H = 60;
  const PAD = 8;

  const coords = points.map((p, i) => {
    const x = PAD + (i / (points.length - 1)) * (W - PAD * 2);
    const y = PAD + (1 - (p.price - minP) / range) * (H - PAD * 2);
    return { x, y, ...p };
  });

  const polyline = coords.map((c) => `${c.x},${c.y}`).join(" ");

  return (
    <svg viewBox={`0 0 ${W} ${H}`} className="w-full">
      <polyline
        points={polyline}
        fill="none"
        stroke="#7c3aed"
        strokeWidth="1.5"
        strokeLinejoin="round"
      />
      {coords.map((c, i) => (
        <circle key={i} cx={c.x} cy={c.y} r="3" fill="#7c3aed" />
      ))}
      {/* First and last price label */}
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

/** Star row */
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

// ── Sentiment Tab ──────────────────────────────────────────────────────

function SentimentTab({ data }: { data: FoodInsightsResponse }) {
  const [dismissedIdx, setDismissedIdx] = useState<Set<number>>(new Set());
  const [savedIdx, setSavedIdx] = useState<Set<number>>(new Set());
  const touchX = useRef(0);

  const reviews: ReviewHighlight[] = [
    ...data.positiveHighlights,
    ...data.negativeHighlights,
  ];

  const handleTouchStart = (e: React.TouchEvent) => {
    touchX.current = e.touches[0].clientX;
  };
  const handleTouchEnd = (e: React.TouchEvent, idx: number) => {
    const diff = e.changedTouches[0].clientX - touchX.current;
    if (diff < -60) setDismissedIdx((p) => new Set([...p, idx]));
    if (diff > 60) setSavedIdx((p) => new Set([...p, idx]));
  };

  const total = data.positiveCount + data.neutralCount + data.negativeCount;

  return (
    <div className="space-y-6">
      {/* Donut + legend */}
      <div className="flex flex-col items-center gap-4 sm:flex-row sm:items-start">
        <DonutChart
          pos={data.positiveCount}
          neu={data.neutralCount}
          neg={data.negativeCount}
        />
        <div className="flex-1 space-y-3">
          <p className="text-sm text-gray-500">
            Phân tích từ{" "}
            <span className="font-semibold text-gray-800">
              {data.analyzedReviews}
            </span>{" "}
            đánh giá trong {data.analyzedMonths} tháng qua
          </p>

          {[
            {
              label: "Tích cực",
              count: data.positiveCount,
              pct: data.positivePercent,
              color: "bg-green-500",
              text: "text-green-700",
            },
            {
              label: "Trung lập",
              count: data.neutralCount,
              pct: data.neutralPercent,
              color: "bg-amber-400",
              text: "text-amber-700",
            },
            {
              label: "Tiêu cực",
              count: data.negativeCount,
              pct: data.negativePercent,
              color: "bg-red-500",
              text: "text-red-700",
            },
          ].map((row) => (
            <div key={row.label} className="space-y-1">
              <div className="flex justify-between text-xs">
                <span className={cn("font-medium", row.text)}>{row.label}</span>
                <span className="text-gray-500">
                  {row.count} ({row.pct}%)
                </span>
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
          <h3 className="mb-3 text-sm font-semibold text-gray-700">
            Nhận xét nổi bật
          </h3>
          <p className="mb-3 text-xs text-gray-400 sm:hidden">
            Vuốt ← để bỏ qua · Vuốt → để lưu ý
          </p>
          <div className="space-y-3">
            {reviews.map((r, idx) => {
              if (dismissedIdx.has(idx)) return null;
              const isSaved = savedIdx.has(idx);
              return (
                <div
                  key={idx}
                  onTouchStart={handleTouchStart}
                  onTouchEnd={(e) => handleTouchEnd(e, idx)}
                  className={cn(
                    "relative rounded-xl border p-3 transition-all select-none",
                    r.sentiment === "POSITIVE"
                      ? "border-green-100 bg-green-50"
                      : r.sentiment === "NEGATIVE"
                      ? "border-red-100 bg-red-50"
                      : "border-amber-100 bg-amber-50",
                    isSaved && "ring-2 ring-violet-400"
                  )}
                >
                  {isSaved && (
                    <span className="absolute right-2 top-2 rounded-full bg-violet-100 px-2 py-0.5 text-[10px] font-medium text-violet-700">
                      Đã lưu ý
                    </span>
                  )}
                  <div className="flex items-start gap-2">
                    <div
                      className={cn(
                        "mt-0.5 rounded-full p-1",
                        r.sentiment === "POSITIVE"
                          ? "bg-green-200 text-green-700"
                          : r.sentiment === "NEGATIVE"
                          ? "bg-red-200 text-red-700"
                          : "bg-amber-200 text-amber-700"
                      )}
                    >
                      {r.sentiment === "POSITIVE" ? (
                        <ThumbsUp className="h-3 w-3" />
                      ) : r.sentiment === "NEGATIVE" ? (
                        <ThumbsDown className="h-3 w-3" />
                      ) : (
                        <Minus className="h-3 w-3" />
                      )}
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                        <span className="text-xs font-semibold text-gray-800">
                          {r.foodName}
                        </span>
                        {r.category && (
                          <span className="text-[10px] text-gray-400">
                            {CATEGORY_LABELS[r.category] ?? r.category}
                          </span>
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
          Chưa có dữ liệu đánh giá trong {data.analyzedMonths} tháng qua
        </div>
      )}
    </div>
  );
}

// ── Price Suggestions Tab ──────────────────────────────────────────────

function PriceTab({
  data,
  onApplied,
}: {
  data: FoodInsightsResponse;
  onApplied: () => void;
}) {
  const [selected, setSelected] = useState<string | null>(null);
  const [appliedIds, setAppliedIds] = useState<Set<string>>(new Set());
  const queryClient = useQueryClient();

  const applyMutation = useMutation({
    mutationFn: applyFoodPrice,
    onSuccess: (_d, variables) => {
      setAppliedIds((p) => new Set([...p, variables.foodId]));
      queryClient.invalidateQueries({ queryKey: ["foods"] });
      onApplied();
    },
  });

  const suggestions = data.priceSuggestions;

  if (suggestions.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-gray-200 py-10 text-center text-sm text-gray-400">
        Không có đề xuất giá trong {data.analyzedMonths} tháng qua
      </div>
    );
  }

  const selectedItem = suggestions.find((s) => s.foodId === selected);

  return (
    <div className="space-y-4">
      <p className="text-xs text-gray-500">
        Phân tích dựa trên {data.analyzedFoods} món ăn đang hoạt động trong{" "}
        {data.analyzedMonths} tháng gần đây.{" "}
        <span className="font-medium text-violet-700">
          Nhấn &quot;Áp dụng&quot; để cập nhật giá ngay.
        </span>
      </p>

      {/* Mobile: block CTA reminder */}
      <div className="rounded-lg bg-violet-50 px-3 py-2 text-xs text-violet-700 sm:hidden">
        Nhấn &quot;Áp dụng&quot; để cập nhật giá và lưu vào lịch sử.
      </div>

      {/* Price table */}
      <div className="overflow-x-auto rounded-xl border border-gray-100">
        <table className="w-full min-w-[520px] text-xs">
          <thead>
            <tr className="bg-gray-50 text-left text-[11px] text-gray-500">
              <th className="px-3 py-2 font-medium">Món ăn</th>
              <th className="px-3 py-2 font-medium text-right">Giá hiện tại</th>
              <th className="px-3 py-2 font-medium text-right">Giá đề xuất</th>
              <th className="px-3 py-2 font-medium text-right">Thay đổi</th>
              <th className="px-3 py-2 font-medium text-center">Hành động</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-50">
            {suggestions.map((s) => {
              const isApplied = appliedIds.has(s.foodId);
              const isLoading =
                applyMutation.isPending &&
                applyMutation.variables?.foodId === s.foodId;
              const isActive = selected === s.foodId;

              return (
                <>
                  <tr
                    key={s.foodId}
                    onClick={() => setSelected(isActive ? null : s.foodId)}
                    className={cn(
                      "cursor-pointer transition-colors",
                      isActive ? "bg-violet-50" : "hover:bg-gray-50"
                    )}
                  >
                    <td className="px-3 py-2.5">
                      <div className="font-medium text-gray-800">{s.foodName}</div>
                      {s.category && (
                        <div className="text-gray-400 text-[10px]">
                          {CATEGORY_LABELS[s.category] ?? s.category}
                        </div>
                      )}
                    </td>
                    <td className="px-3 py-2.5 text-right text-gray-600">
                      {formatCurrency(s.currentPrice)}
                    </td>
                    <td className="px-3 py-2.5 text-right font-semibold">
                      <span
                        className={cn(
                          s.direction === "UP"
                            ? "text-green-600"
                            : s.direction === "DOWN"
                            ? "text-red-600"
                            : "text-gray-600"
                        )}
                      >
                        {formatCurrency(s.suggestedPrice)}
                      </span>
                    </td>
                    <td className="px-3 py-2.5 text-right">
                      <DirectionBadge
                        direction={s.direction}
                        pct={s.changePercent}
                      />
                    </td>
                    <td className="px-3 py-2.5 text-center">
                      {isApplied ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-green-100 px-2 py-0.5 text-[10px] font-medium text-green-700">
                          <Check className="h-3 w-3" />
                          Đã áp dụng
                        </span>
                      ) : s.direction === "STABLE" ? (
                        <span className="text-[10px] text-gray-400">
                          Ổn định
                        </span>
                      ) : (
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            applyMutation.mutate({
                              foodId: s.foodId,
                              newPrice: s.suggestedPrice,
                            });
                          }}
                          disabled={isLoading}
                          className="inline-flex min-h-[32px] items-center gap-1 rounded-lg bg-violet-600 px-3 py-1 text-[11px] font-medium text-white hover:bg-violet-700 disabled:opacity-60 active:scale-95 transition-all"
                        >
                          {isLoading ? (
                            <Loader2 className="h-3 w-3 animate-spin" />
                          ) : null}
                          Áp dụng
                        </button>
                      )}
                    </td>
                  </tr>
                  {/* Expanded row: reason + line chart */}
                  {isActive && (
                    <tr key={`${s.foodId}-detail`} className="bg-violet-50/60">
                      <td colSpan={5} className="px-4 py-3">
                        <p className="mb-3 text-xs text-gray-600 italic">
                          💡 {s.reason}
                        </p>
                        <div className="flex flex-wrap items-center gap-4 text-xs text-gray-500">
                          <span>
                            Số lần đặt:{" "}
                            <strong className="text-gray-700">
                              ×{s.bookingCount}
                            </strong>
                          </span>
                          {s.avgRating > 0 && (
                            <span className="flex items-center gap-1">
                              Đánh giá TB: <Stars value={s.avgRating} />
                            </span>
                          )}
                        </div>
                        {s.priceHistory.length >= 2 && (
                          <div className="mt-3">
                            <p className="mb-1 text-[10px] text-gray-400">
                              Lịch sử giá
                            </p>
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

      {/* Mobile sticky apply button for selected item */}
      {selectedItem && selectedItem.direction !== "STABLE" && (
        <div className="sm:hidden">
          <button
            onClick={() =>
              applyMutation.mutate({
                foodId: selectedItem.foodId,
                newPrice: selectedItem.suggestedPrice,
              })
            }
            disabled={
              applyMutation.isPending ||
              appliedIds.has(selectedItem.foodId)
            }
            className="block w-full min-h-[48px] rounded-xl bg-violet-600 py-3 text-sm font-semibold text-white shadow-lg hover:bg-violet-700 disabled:opacity-60 active:scale-95 transition-all"
          >
            {appliedIds.has(selectedItem.foodId)
              ? "✓ Đã áp dụng"
              : `Áp dụng giá mới cho "${selectedItem.foodName}"`}
          </button>
        </div>
      )}
    </div>
  );
}

function DirectionBadge({
  direction,
  pct,
}: {
  direction: "UP" | "DOWN" | "STABLE";
  pct: number;
}) {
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

// ── Trends Tab ─────────────────────────────────────────────────────────

function TrendsTab({ data }: { data: FoodInsightsResponse }) {
  if (data.topFoods.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-gray-200 py-10 text-center text-sm text-gray-400">
        Chưa có dữ liệu xu hướng trong {data.analyzedMonths} tháng qua
      </div>
    );
  }

  const rankColor = (rank: number) => {
    if (rank === 1) return "bg-amber-400 text-white";
    if (rank === 2) return "bg-gray-300 text-gray-700";
    if (rank === 3) return "bg-orange-300 text-white";
    return "bg-gray-100 text-gray-500";
  };

  return (
    <div className="space-y-6">
      {/* Peak season */}
      {data.peakSeason && (
        <div className="flex items-center gap-2 rounded-xl border border-violet-100 bg-violet-50 px-4 py-3">
          <BarChart2 className="h-4 w-4 shrink-0 text-violet-600" />
          <div>
            <p className="text-xs font-semibold text-violet-800">
              Mùa vụ cao điểm
            </p>
            <p className="text-xs text-violet-600">{data.peakSeason}</p>
          </div>
        </div>
      )}

      {/* Top 10 grid */}
      <div>
        <h3 className="mb-3 flex items-center gap-1.5 text-sm font-semibold text-gray-800">
          <Trophy className="h-4 w-4 text-amber-500" />
          Top 10 món ăn thịnh hành
        </h3>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
          {data.topFoods.map((item) => (
            <TrendCard key={item.foodId} item={item} rankColor={rankColor} />
          ))}
        </div>
      </div>

      {/* By category */}
      {Object.keys(data.byCategory).length > 0 && (
        <div>
          <h3 className="mb-3 text-sm font-semibold text-gray-800">
            Top 3 theo danh mục
          </h3>
          <div className="space-y-4">
            {Object.entries(data.byCategory).map(([cat, items]) => (
              <div key={cat}>
                <div className="mb-2 flex items-center gap-1.5">
                  <Tag className="h-3.5 w-3.5 text-violet-500" />
                  <span className="text-xs font-semibold text-gray-700">
                    {CATEGORY_LABELS[cat] ?? cat}
                  </span>
                </div>
                <div className="space-y-2">
                  {items.map((item, i) => (
                    <div
                      key={item.foodId}
                      className="flex items-center gap-3 rounded-lg border border-gray-100 bg-white p-2.5"
                    >
                      <span
                        className={cn(
                          "flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[10px] font-bold",
                          rankColor(i + 1)
                        )}
                      >
                        {i + 1}
                      </span>
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-xs font-medium text-gray-800">
                          {item.foodName}
                        </p>
                        <p className="text-[10px] text-gray-400">
                          ×{item.totalQuantity} suất · {item.orderCount} tiệc
                        </p>
                      </div>
                      {item.avgRating > 0 && <Stars value={item.avgRating} />}
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

function TrendCard({
  item,
  rankColor,
}: {
  item: FoodTrendItem;
  rankColor: (r: number) => string;
}) {
  return (
    <div className="relative flex flex-col overflow-hidden rounded-xl border border-gray-100 bg-white shadow-sm">
      {/* Badge */}
      <span
        className={cn(
          "absolute right-2 top-2 z-10 flex h-6 w-6 items-center justify-center rounded-full text-[11px] font-bold shadow",
          rankColor(item.rank)
        )}
      >
        {item.rank}
      </span>

      {/* Image or placeholder */}
      <div className="h-24 w-full overflow-hidden bg-gradient-to-br from-violet-50 to-amber-50">
        {item.imagePath ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img
            src={item.imagePath}
            alt={item.foodName}
            className="h-full w-full object-cover"
          />
        ) : (
          <div className="flex h-full w-full items-center justify-center text-2xl">
            🍽️
          </div>
        )}
      </div>

      <div className="p-2.5">
        <p className="truncate text-xs font-semibold text-gray-800">
          {item.foodName}
        </p>
        {item.category && (
          <p className="text-[10px] text-gray-400">
            {CATEGORY_LABELS[item.category] ?? item.category}
          </p>
        )}
        <div className="mt-1.5 flex items-center justify-between">
          <span className="text-[10px] text-gray-500">
            ×{item.totalQuantity} suất
          </span>
          {item.avgRating > 0 && <Stars value={item.avgRating} />}
        </div>
      </div>
    </div>
  );
}

// ── CSV Export ─────────────────────────────────────────────────────────

function exportCSV(data: FoodInsightsResponse) {
  const bom = "\uFEFF";
  const rows: (string | number)[][] = [
    ["=== PHÂN TÍCH CẢM XÚC ==="],
    ["Loại", "Số lượng", "Phần trăm"],
    ["Tích cực", data.positiveCount, `${data.positivePercent}%`],
    ["Trung lập", data.neutralCount, `${data.neutralPercent}%`],
    ["Tiêu cực", data.negativeCount, `${data.negativePercent}%`],
    [],
    ["=== GỢI Ý GIÁ ĐỘNG ==="],
    ["Món ăn", "Danh mục", "Giá hiện tại", "Giá đề xuất", "Thay đổi", "Lý do"],
    ...data.priceSuggestions.map((s) => [
      s.foodName,
      CATEGORY_LABELS[s.category ?? ""] ?? (s.category ?? ""),
      s.currentPrice,
      s.suggestedPrice,
      `${s.changePercent > 0 ? "+" : ""}${s.changePercent}%`,
      s.reason,
    ]),
    [],
    ["=== XU HƯỚNG THỊ TRƯỜNG ==="],
    ["Xếp hạng", "Món ăn", "Danh mục", "Tổng suất", "Số tiệc", "Đánh giá TB"],
    ...data.topFoods.map((f) => [
      f.rank,
      f.foodName,
      CATEGORY_LABELS[f.category ?? ""] ?? (f.category ?? ""),
      f.totalQuantity,
      f.orderCount,
      f.avgRating,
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
  a.download = `goatai_food_insights_${data.analysisDate}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}

// ── Loading skeleton ───────────────────────────────────────────────────

function DrawerSkeleton() {
  return (
    <div className="space-y-4 p-6">
      <div className="h-5 w-48 animate-pulse rounded bg-gray-200" />
      <div className="flex gap-2">
        {[1, 2, 3].map((i) => (
          <div key={i} className="h-9 w-28 animate-pulse rounded-lg bg-gray-100" />
        ))}
      </div>
      <div className="h-36 animate-pulse rounded-xl bg-gray-100" />
      <div className="h-48 animate-pulse rounded-xl bg-gray-100" />
    </div>
  );
}

// ── Main Drawer ────────────────────────────────────────────────────────

interface Props {
  isOpen: boolean;
  onClose: () => void;
}

export default function GoatAIFoodInsightsDrawer({ isOpen, onClose }: Props) {
  const [tab, setTab] = useState<Tab>("sentiment");
  const [appliedCount, setAppliedCount] = useState(0);

  const query = useQuery({
    queryKey: ["ai", "food-insights"],
    queryFn: getFoodInsights,
    enabled: isOpen,
    staleTime: 5 * 60 * 1000,
  });

  const tabs: { id: Tab; label: string; icon: React.ReactNode }[] = [
    {
      id: "sentiment",
      label: "Cảm xúc",
      icon: <ThumbsUp className="h-3.5 w-3.5" />,
    },
    {
      id: "price",
      label: "Gợi ý giá",
      icon: <Tag className="h-3.5 w-3.5" />,
    },
    {
      id: "trends",
      label: "Xu hướng",
      icon: <TrendingUp className="h-3.5 w-3.5" />,
    },
  ];

  const content = (
    <div className="flex h-full flex-col">
      {/* Header */}
      <div className="flex shrink-0 items-center justify-between border-b border-gray-100 bg-gradient-to-r from-violet-600 to-fuchsia-600 px-5 py-4">
        <div className="flex items-center gap-3">
          {/* AI Avatar */}
          <div className="flex h-9 w-9 items-center justify-center rounded-full bg-white/20 shadow-inner">
            <Sparkles className="h-5 w-5 text-white" />
          </div>
          <div>
            <h2 className="text-sm font-bold text-white">
              GoatAI Phân tích Thực đơn
            </h2>
            {query.data && (
              <p className="text-[11px] text-white/70">
                {query.data.analyzedFoods} món · {query.data.analyzedMonths} tháng
                gần đây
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

      {/* Tabs — horizontal scrollable on mobile */}
      <div className="shrink-0 overflow-x-auto border-b border-gray-100 bg-white">
        <div className="flex min-w-max gap-1 px-4 py-2">
          {tabs.map((t) => (
            <button
              key={t.id}
              onClick={() => setTab(t.id)}
              className={cn(
                "flex items-center gap-1.5 rounded-lg px-4 py-2 text-xs font-medium whitespace-nowrap transition-all",
                tab === t.id
                  ? "bg-violet-600 text-white shadow-sm"
                  : "text-gray-500 hover:bg-gray-100 hover:text-gray-800"
              )}
            >
              {t.icon}
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {/* Body */}
      <div className="min-h-0 flex-1 overflow-y-auto p-5">
        {query.isLoading && <DrawerSkeleton />}
        {query.isError && (
          <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            Không thể tải dữ liệu phân tích. Vui lòng thử lại sau.
          </div>
        )}
        {query.data && (
          <>
            {tab === "sentiment" && <SentimentTab data={query.data} />}
            {tab === "price" && (
              <PriceTab
                data={query.data}
                onApplied={() => setAppliedCount((c) => c + 1)}
              />
            )}
            {tab === "trends" && <TrendsTab data={query.data} />}
          </>
        )}
      </div>
    </div>
  );

  // ── PC: 40% right side-panel ──────────────────────────────────────
  return (
    <>
      {/* Backdrop */}
      {isOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/20 backdrop-blur-sm"
          onClick={onClose}
        />
      )}

      {/* Panel — PC: right drawer; Mobile: bottom sheet */}
      <div
        className={cn(
          "fixed z-50 bg-white shadow-2xl transition-transform duration-300 ease-in-out",
          // PC: right side panel, 40% width
          "sm:inset-y-0 sm:right-0 sm:w-[40%] sm:min-w-[420px] sm:max-w-[680px] sm:rounded-l-2xl",
          isOpen ? "sm:translate-x-0" : "sm:translate-x-full",
          // Mobile: bottom sheet, 92% height
          "bottom-0 left-0 right-0 sm:left-auto",
          "max-sm:rounded-t-2xl max-sm:max-h-[92dvh]",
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
