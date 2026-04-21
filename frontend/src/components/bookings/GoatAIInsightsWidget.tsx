"use client";

import { useState, useRef, useCallback } from "react";
import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import {
  BellRing,
  X,
  ChevronRight,
  Users,
  Sparkles,
  Calendar,
  Star,
  RefreshCw,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { getDashboardInsights } from "@/lib/api/ai";
import type { HeatmapDay, InsightAlert, SuggestedStaff } from "@/types";

// ── Constants ───────────────────────────────────────────────────────

const DAY_VI: Record<string, string> = {
  MONDAY: "T2", TUESDAY: "T3", WEDNESDAY: "T4",
  THURSDAY: "T5", FRIDAY: "T6", SATURDAY: "T7", SUNDAY: "CN",
};

const LEVEL_BG: Record<string, string> = {
  GREEN: "bg-emerald-400",
  YELLOW: "bg-amber-400",
  RED: "bg-red-500",
};
const LEVEL_LIGHT: Record<string, string> = {
  GREEN: "bg-emerald-100",
  YELLOW: "bg-amber-50 border border-amber-200",
  RED: "bg-red-50 border border-red-200",
};
const SEV_BG: Record<string, string> = {
  HIGH: "bg-red-50 border-red-200",
  MEDIUM: "bg-amber-50 border-amber-200",
};
const SEV_BADGE: Record<string, string> = {
  HIGH: "bg-red-100 text-red-700",
  MEDIUM: "bg-amber-100 text-amber-700",
};

function formatViDate(iso: string) {
  const d = new Date(iso + "T00:00:00");
  return `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}`;
}

// ── Heatmap Calendar (PC — 30 days grid) ───────────────────────────

function HeatmapGrid({ days }: { days: HeatmapDay[] }) {
  const [tooltip, setTooltip] = useState<{ day: HeatmapDay; x: number; y: number } | null>(null);

  return (
    <div className="relative">
      <div className="grid grid-cols-10 gap-1">
        {days.map((day) => (
          <div
            key={day.date}
            className={cn(
              "relative flex flex-col items-center rounded-md py-1.5 px-0.5 cursor-default transition-transform hover:scale-110",
              day.holiday
                ? "ring-2 ring-violet-400 " + LEVEL_LIGHT[day.level]
                : day.weekend
                ? "ring-1 ring-blue-300 " + LEVEL_LIGHT[day.level]
                : LEVEL_LIGHT[day.level]
            )}
            onMouseEnter={(e) => {
              const rect = e.currentTarget.getBoundingClientRect();
              setTooltip({ day, x: rect.left, y: rect.bottom });
            }}
            onMouseLeave={() => setTooltip(null)}
          >
            <span className="text-[9px] text-gray-500 leading-none">
              {DAY_VI[day.dayOfWeek] ?? "?"}
            </span>
            <span className="text-[11px] font-semibold text-gray-800 leading-tight">
              {new Date(day.date + "T00:00:00").getDate()}
            </span>
            <span className={cn("mt-0.5 h-2 w-2 rounded-full", LEVEL_BG[day.level])} />
            {day.bookingCount > 0 && (
              <span className="text-[8px] text-gray-500 leading-none mt-0.5">
                {day.bookingCount}🎊
              </span>
            )}
          </div>
        ))}
      </div>

      {/* Tooltip */}
      {tooltip && (
        <div
          className="fixed z-50 pointer-events-none rounded-lg border border-gray-200 bg-white shadow-xl px-3 py-2 text-xs"
          style={{ top: tooltip.y + 6, left: Math.min(tooltip.x, window.innerWidth - 200) }}
        >
          <p className="font-semibold text-gray-900">{formatViDate(tooltip.day.date)}</p>
          {tooltip.day.holiday && (
            <p className="text-violet-600 font-medium">{tooltip.day.holidayName}</p>
          )}
          <p className="text-gray-600">
            {tooltip.day.bookingCount} tiệc · {tooltip.day.totalTables} bàn
          </p>
          <p className={cn(
            "font-semibold",
            tooltip.day.level === "RED" ? "text-red-600"
              : tooltip.day.level === "YELLOW" ? "text-amber-600"
              : "text-emerald-600"
          )}>
            {tooltip.day.loadPercent}% công suất
          </p>
        </div>
      )}

      {/* Legend */}
      <div className="mt-2 flex items-center gap-3 text-[10px] text-gray-500">
        <span className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-emerald-400" /> Trống
        </span>
        <span className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-amber-400" /> Bận
        </span>
        <span className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-red-500" /> Cao điểm
        </span>
        <span className="flex items-center gap-1">
          <span className="inline-block h-2 w-2 rounded-sm ring-2 ring-violet-400" /> Ngày lễ
        </span>
      </div>
    </div>
  );
}

// ── Mobile 7-day Timeline ───────────────────────────────────────────

function MobileTimeline({ days }: { days: HeatmapDay[] }) {
  const next7 = days.slice(0, 7);
  return (
    <div className="flex gap-2 overflow-x-auto pb-1 scrollbar-hide">
      {next7.map((day) => (
        <div
          key={day.date}
          className={cn(
            "shrink-0 flex flex-col items-center rounded-xl px-3 py-2 min-w-[56px]",
            day.level === "RED"
              ? "border-2 border-red-400 bg-red-50"
              : day.level === "YELLOW"
              ? "border border-amber-300 bg-amber-50"
              : "border border-gray-200 bg-gray-50"
          )}
        >
          <span className="text-[10px] text-gray-500">{DAY_VI[day.dayOfWeek]}</span>
          <span className="text-base font-bold text-gray-900">
            {new Date(day.date + "T00:00:00").getDate()}
          </span>
          <span className={cn("h-2 w-2 rounded-full mt-0.5", LEVEL_BG[day.level])} />
          {day.bookingCount > 0 && (
            <span className="text-[9px] text-gray-500 mt-0.5">{day.bookingCount}🎊</span>
          )}
        </div>
      ))}
    </div>
  );
}

// ── Alert Card (with swipe for mobile) ─────────────────────────────

function AlertCard({
  alert,
  onDismiss,
  onViewDetail,
}: {
  alert: InsightAlert;
  onDismiss: () => void;
  onViewDetail: () => void;
}) {
  const touchStart = useRef<number | null>(null);
  const [offset, setOffset] = useState(0);
  const [swiping, setSwiping] = useState(false);

  const onTouchStart = (e: React.TouchEvent) => {
    touchStart.current = e.touches[0].clientX;
    setSwiping(true);
  };
  const onTouchMove = (e: React.TouchEvent) => {
    if (touchStart.current === null) return;
    setOffset(e.touches[0].clientX - touchStart.current);
  };
  const onTouchEnd = () => {
    if (offset < -60) onDismiss();
    else if (offset > 60) onViewDetail();
    setOffset(0);
    setSwiping(false);
    touchStart.current = null;
  };

  return (
    <div
      className={cn(
        "relative overflow-hidden rounded-xl border transition-transform",
        SEV_BG[alert.severity]
      )}
      style={{ transform: swiping ? `translateX(${offset}px)` : undefined, transition: swiping ? "none" : "transform 0.2s" }}
      onTouchStart={onTouchStart}
      onTouchMove={onTouchMove}
      onTouchEnd={onTouchEnd}
    >
      {/* Swipe hint labels */}
      <div className="pointer-events-none absolute inset-0 flex items-center justify-between px-4 opacity-0 md:hidden"
        style={{ opacity: Math.min(Math.abs(offset) / 60, 1) }}>
        {offset < 0
          ? <span className="ml-auto text-xs font-bold text-gray-500">Bỏ qua →</span>
          : <span className="text-xs font-bold text-gray-500">← Chi tiết</span>}
      </div>

      <div className="p-3">
        {/* Header */}
        <div className="flex items-start justify-between gap-2">
          <div className="flex-1 min-w-0">
            <div className="flex items-center gap-1.5 flex-wrap">
              <span className={cn("rounded-full px-1.5 py-0.5 text-[10px] font-semibold", SEV_BADGE[alert.severity])}>
                {alert.severity === "HIGH" ? "Khẩn" : "Cần chú ý"}
              </span>
              <span className="text-[10px] text-gray-500">
                {formatViDate(alert.date)}
                {alert.shift && ` · ${alert.shift === "MORNING" ? "Ca sáng" : "Ca tối"}`}
              </span>
            </div>
            <p className="mt-1 text-sm font-semibold text-gray-900 leading-snug">
              {alert.title}
            </p>
            <p className="mt-0.5 text-xs text-gray-600 leading-snug">
              {alert.message}
            </p>
          </div>
          <button
            onClick={onDismiss}
            className="shrink-0 rounded p-0.5 text-gray-400 hover:text-gray-600 transition-colors"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </div>

        {/* Staffing suggestion preview */}
        {alert.type === "STAFFING" && alert.suggestedStaff && alert.suggestedStaff.length > 0 && (
          <div className="mt-2 flex items-center gap-1 flex-wrap">
            <Users className="h-3 w-3 text-gray-400 shrink-0" />
            <span className="text-[10px] text-gray-500">Gợi ý:</span>
            {alert.suggestedStaff.slice(0, 3).map((s) => (
              <span key={s.id} className="rounded-full bg-white border border-gray-200 px-1.5 py-0.5 text-[10px] text-gray-700">
                {s.name}
              </span>
            ))}
            {alert.suggestedStaff.length > 3 && (
              <span className="text-[10px] text-gray-400">+{alert.suggestedStaff.length - 3}</span>
            )}
          </div>
        )}

        {/* Action button — 48px height on mobile (block), auto on PC */}
        <button
          onClick={onViewDetail}
          className={cn(
            "mt-2.5 w-full rounded-lg border border-white/80 bg-white/70 text-xs font-semibold text-gray-800",
            "hover:bg-white transition-colors",
            "min-h-[48px] md:min-h-[32px]",
            "flex items-center justify-center gap-1"
          )}
        >
          {alert.type === "STAFFING" ? "Xem gợi ý điều động" : "Xem chi tiết"}
          <ChevronRight className="h-3 w-3" />
        </button>
      </div>
    </div>
  );
}

// ── Detail Side Panel ───────────────────────────────────────────────

function DetailPanel({
  alert,
  onClose,
}: {
  alert: InsightAlert;
  onClose: () => void;
}) {
  return (
    <>
      {/* Backdrop */}
      <div className="fixed inset-0 z-40 bg-black/30 backdrop-blur-sm" onClick={onClose} />

      {/* Panel */}
      <div className="fixed right-0 top-0 z-50 h-full w-full max-w-md bg-white shadow-2xl flex flex-col">
        {/* Header */}
        <div className="flex items-center justify-between gap-2 border-b bg-violet-600 px-4 py-3">
          <div className="flex items-center gap-2 min-w-0">
            <Sparkles className="h-4 w-4 text-white shrink-0" />
            <p className="text-sm font-bold text-white truncate">GoatAI · Phân tích chi tiết</p>
          </div>
          <button onClick={onClose} className="rounded p-1 text-violet-200 hover:bg-white/10">
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Content */}
        <div className="flex-1 overflow-y-auto p-4 space-y-4">
          {/* Alert info */}
          <div className={cn("rounded-xl border p-4", SEV_BG[alert.severity])}>
            <span className={cn("rounded-full px-2 py-0.5 text-[10px] font-semibold", SEV_BADGE[alert.severity])}>
              {alert.severity === "HIGH" ? "Mức độ cao" : "Cần chú ý"}
            </span>
            <p className="mt-2 text-sm font-bold text-gray-900">{alert.title}</p>
            <p className="mt-1 text-xs text-gray-700 leading-relaxed">{alert.message}</p>
          </div>

          {/* Staffing details */}
          {alert.type === "STAFFING" && (
            <>
              <div className="grid grid-cols-2 gap-3">
                <div className="rounded-xl bg-red-50 border border-red-100 p-3 text-center">
                  <p className="text-2xl font-bold text-red-600">{alert.requiredStaff}</p>
                  <p className="text-[11px] text-gray-500 mt-0.5">NV cần thiết</p>
                </div>
                <div className="rounded-xl bg-emerald-50 border border-emerald-100 p-3 text-center">
                  <p className="text-2xl font-bold text-emerald-600">{alert.availableStaff}</p>
                  <p className="text-[11px] text-gray-500 mt-0.5">NV khả dụng</p>
                </div>
              </div>

              {alert.suggestedStaff && alert.suggestedStaff.length > 0 && (
                <div>
                  <p className="text-xs font-semibold text-gray-700 mb-2 flex items-center gap-1">
                    <Users className="h-3.5 w-3.5" />
                    Nhân sự được AI gợi ý điều động
                  </p>
                  <div className="space-y-2">
                    {alert.suggestedStaff.map((staff) => (
                      <div
                        key={staff.id}
                        className="flex items-center justify-between rounded-xl border border-gray-200 bg-gray-50 px-3 py-2.5"
                      >
                        <div>
                          <p className="text-sm font-medium text-gray-900">{staff.name}</p>
                          {staff.staffType && (
                            <p className="text-[10px] text-gray-500">{staff.staffType}</p>
                          )}
                        </div>
                        {staff.rating != null && (
                          <div className="flex items-center gap-1">
                            <Star className="h-3 w-3 fill-amber-400 text-amber-400" />
                            <span className="text-xs text-gray-600">{staff.rating.toFixed(1)}</span>
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              <Link
                href="/staff/work-schedule"
                onClick={onClose}
                className="flex w-full items-center justify-center gap-2 rounded-xl bg-violet-600 py-3 text-sm font-semibold text-white hover:bg-violet-700 transition-colors"
              >
                <Calendar className="h-4 w-4" />
                Mở trang phân công nhân sự
              </Link>
            </>
          )}

          {/* Capacity details */}
          {alert.type === "CAPACITY" && (
            <Link
              href="/bookings"
              onClick={onClose}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-violet-600 py-3 text-sm font-semibold text-white hover:bg-violet-700 transition-colors"
            >
              <Calendar className="h-4 w-4" />
              Xem danh sách đặt tiệc
            </Link>
          )}
        </div>
      </div>
    </>
  );
}

// ── Mobile Bottom Sheet ─────────────────────────────────────────────

function MobileBottomSheet({
  alerts,
  heatmap,
  highCount,
  onClose,
}: {
  alerts: InsightAlert[];
  heatmap: HeatmapDay[];
  highCount: number;
  onClose: () => void;
}) {
  const [dismissed, setDismissed] = useState<Set<string>>(new Set());
  const [selected, setSelected] = useState<InsightAlert | null>(null);
  const visible = alerts.filter((a) => !dismissed.has(a.id));

  return (
    <>
      <div className="fixed inset-0 z-40 bg-black/40" onClick={onClose} />
      <div className="fixed bottom-0 left-0 right-0 z-50 rounded-t-2xl bg-white shadow-2xl max-h-[85vh] flex flex-col">
        {/* Handle */}
        <div className="flex justify-center pt-2 pb-1">
          <div className="h-1 w-10 rounded-full bg-gray-300" />
        </div>

        {/* Header */}
        <div className="flex items-center justify-between px-4 pb-3 border-b">
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-violet-600" />
            <p className="font-bold text-gray-900">GoatAI Insights</p>
            {highCount > 0 && (
              <span className="flex h-5 min-w-5 items-center justify-center rounded-full bg-red-500 px-1 text-[10px] font-bold text-white animate-pulse">
                {highCount}
              </span>
            )}
          </div>
          <button onClick={onClose} className="rounded p-1 text-gray-400 hover:text-gray-700">
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-4 space-y-4">
          {/* 7-day timeline */}
          <div>
            <p className="text-xs font-semibold text-gray-600 mb-2">7 ngày tới</p>
            <MobileTimeline days={heatmap} />
          </div>

          {/* Alert cards */}
          {visible.length === 0 ? (
            <div className="flex flex-col items-center py-6 text-center">
              <span className="text-3xl">✅</span>
              <p className="mt-2 text-sm font-medium text-gray-600">Không có cảnh báo nào</p>
              <p className="text-xs text-gray-400">30 ngày tới đều ổn!</p>
            </div>
          ) : (
            <div>
              <p className="text-xs font-semibold text-gray-600 mb-2">
                Cảnh báo · vuốt trái để ẩn
              </p>
              <div className="space-y-2">
                {visible.map((a) => (
                  <AlertCard
                    key={a.id}
                    alert={a}
                    onDismiss={() => setDismissed((s) => new Set([...s, a.id]))}
                    onViewDetail={() => setSelected(a)}
                  />
                ))}
              </div>
            </div>
          )}
        </div>
      </div>

      {selected && (
        <DetailPanel alert={selected} onClose={() => setSelected(null)} />
      )}
    </>
  );
}

// ── Main Widget ─────────────────────────────────────────────────────

export default function GoatAIInsightsWidget() {
  const [dismissed, setDismissed] = useState<Set<string>>(new Set());
  const [selectedAlert, setSelectedAlert] = useState<InsightAlert | null>(null);
  const [mobileOpen, setMobileOpen] = useState(false);

  const { data, isLoading, refetch } = useQuery({
    queryKey: ["goatai-insights"],
    queryFn: getDashboardInsights,
    staleTime: 5 * 60 * 1000, // 5 min
  });

  const visibleAlerts = (data?.alerts ?? []).filter((a) => !dismissed.has(a.id));
  const highCount = visibleAlerts.filter((a) => a.severity === "HIGH").length;
  const hasHighRisk = highCount > 0;

  if (isLoading) {
    return (
      <div className="rounded-2xl border border-violet-100 bg-violet-50/40 p-4 space-y-3">
        <div className="flex items-center gap-2">
          <div className="h-5 w-5 animate-pulse rounded-full bg-violet-200" />
          <div className="h-4 w-36 animate-pulse rounded bg-violet-200" />
        </div>
        <div className="grid grid-cols-10 gap-1">
          {Array.from({ length: 30 }).map((_, i) => (
            <div key={i} className="h-10 animate-pulse rounded-md bg-violet-100" />
          ))}
        </div>
      </div>
    );
  }

  if (!data) return null;

  return (
    <>
      {/* ── PC Widget ───────────────────────────────────────────────── */}
      <div className="hidden md:block rounded-2xl border border-violet-100 bg-white shadow-sm">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-violet-50 px-4 py-3">
          <div className="flex items-center gap-2">
            <div className="flex h-7 w-7 items-center justify-center rounded-full bg-violet-600">
              <Sparkles className="h-3.5 w-3.5 text-white" />
            </div>
            <p className="text-sm font-bold text-gray-900">AI Insights & Alerts</p>
            {/* Badge */}
            <div className="relative">
              <BellRing className="h-4 w-4 text-gray-500" />
              {visibleAlerts.length > 0 && (
                <span className={cn(
                  "absolute -top-1.5 -right-1.5 flex h-4 min-w-4 items-center justify-center rounded-full px-1 text-[10px] font-bold text-white",
                  hasHighRisk ? "bg-red-500 animate-pulse" : "bg-amber-500"
                )}>
                  {visibleAlerts.length}
                </span>
              )}
            </div>
          </div>
          <button
            onClick={() => refetch()}
            className="rounded p-1 text-gray-400 hover:text-gray-600 transition-colors"
            title="Làm mới"
          >
            <RefreshCw className="h-3.5 w-3.5" />
          </button>
        </div>

        {/* Body: heatmap left + alerts right */}
        <div className="grid gap-4 p-4 lg:grid-cols-[1fr_320px]">
          {/* Heatmap */}
          <div>
            <p className="mb-2 text-xs font-semibold text-gray-500 uppercase tracking-wide">
              Lịch công suất 30 ngày tới
            </p>
            <HeatmapGrid days={data.heatmap} />
          </div>

          {/* Alert cards */}
          <div>
            <p className="mb-2 text-xs font-semibold text-gray-500 uppercase tracking-wide">
              Cảnh báo cần xử lý
              {visibleAlerts.length > 0 && (
                <span className="ml-1.5 text-gray-400 normal-case font-normal">
                  ({visibleAlerts.length})
                </span>
              )}
            </p>

            {visibleAlerts.length === 0 ? (
              <div className="flex flex-col items-center rounded-xl border border-dashed border-gray-200 py-8 text-center">
                <span className="text-3xl">✅</span>
                <p className="mt-2 text-sm font-medium text-gray-600">Không có cảnh báo</p>
                <p className="text-xs text-gray-400">30 ngày tới đều ổn!</p>
              </div>
            ) : (
              <div className="max-h-[280px] space-y-2 overflow-y-auto pr-0.5">
                {visibleAlerts.map((alert) => (
                  <AlertCard
                    key={alert.id}
                    alert={alert}
                    onDismiss={() => setDismissed((s) => new Set([...s, alert.id]))}
                    onViewDetail={() => setSelectedAlert(alert)}
                  />
                ))}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* ── Mobile: Badge in sticky area + FAB + Bottom Sheet ───────── */}
      <div className="md:hidden">
        {/* Compact mobile trigger card */}
        <button
          onClick={() => setMobileOpen(true)}
          className="flex w-full items-center justify-between rounded-2xl border border-violet-100 bg-white px-4 py-3 shadow-sm"
        >
          <div className="flex items-center gap-2">
            <div className="flex h-7 w-7 items-center justify-center rounded-full bg-violet-600">
              <Sparkles className="h-3.5 w-3.5 text-white" />
            </div>
            <div className="text-left">
              <p className="text-sm font-bold text-gray-900">GoatAI Insights</p>
              <p className="text-xs text-gray-500">
                {visibleAlerts.length > 0
                  ? `${visibleAlerts.length} cảnh báo cần xử lý`
                  : "Không có cảnh báo · 30 ngày tới ổn"}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            {hasHighRisk && (
              <span className="flex h-6 min-w-6 items-center justify-center rounded-full bg-red-500 px-1.5 text-[11px] font-bold text-white animate-pulse">
                {highCount}
              </span>
            )}
            <ChevronRight className="h-4 w-4 text-gray-400" />
          </div>
        </button>
      </div>

      {/* FAB (PC) */}
      {visibleAlerts.length > 0 && (
        <button
          onClick={() => setSelectedAlert(visibleAlerts[0])}
          className="hidden md:flex fixed bottom-6 right-6 z-30 h-14 w-14 items-center justify-center rounded-full bg-violet-600 shadow-lg hover:bg-violet-700 transition-colors"
          title="Xem cảnh báo GoatAI"
        >
          <BellRing className="h-6 w-6 text-white" />
          {visibleAlerts.length > 0 && (
            <span className={cn(
              "absolute -top-1 -right-1 flex h-5 min-w-5 items-center justify-center rounded-full px-1 text-[10px] font-bold text-white",
              hasHighRisk ? "bg-red-500 animate-pulse" : "bg-amber-500"
            )}>
              {visibleAlerts.length}
            </span>
          )}
        </button>
      )}

      {/* Mobile bottom sheet */}
      {mobileOpen && (
        <MobileBottomSheet
          alerts={data.alerts}
          heatmap={data.heatmap}
          highCount={highCount}
          onClose={() => setMobileOpen(false)}
        />
      )}

      {/* Detail panel (PC) */}
      {selectedAlert && (
        <DetailPanel alert={selectedAlert} onClose={() => setSelectedAlert(null)} />
      )}
    </>
  );
}
