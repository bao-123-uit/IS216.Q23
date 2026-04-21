"use client";

import { useState, useEffect, useRef, useCallback } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  X,
  Bot,
  Download,
  RefreshCw,
  ChevronLeft,
  ChevronRight,
  Calendar,
  Users,
  ChefHat,
  CheckCircle2,
  AlertTriangle,
  TrendingUp,
  Star,
  User,
  ClipboardCheck,
  Loader2,
} from "lucide-react";
import { cn } from "@/lib/utils";
import {
  getStaffSchedule,
  getGuestPrediction,
  applyStaffSchedule,
} from "@/lib/api/ai";
import type {
  ShiftSlot,
  StaffAssignment,
  GuestPrediction,
  HistoricalAbsenteePoint,
  StaffScheduleOptimization,
} from "@/types";

// ── Helpers ──────────────────────────────────────────────────────────────────

function formatDate(iso: string): string {
  const d = new Date(iso + "T00:00:00");
  return d.toLocaleDateString("vi-VN", {
    weekday: "short",
    day: "2-digit",
    month: "2-digit",
  });
}

function fmtMoney(n: number): string {
  if (n >= 1_000_000_000) return (n / 1_000_000_000).toFixed(1) + " tỷ";
  if (n >= 1_000_000) return (n / 1_000_000).toFixed(0) + " triệu";
  return n.toLocaleString("vi-VN") + " đ";
}

function isoWeekStart(date: Date): Date {
  const d = new Date(date);
  const day = d.getDay() || 7;
  d.setDate(d.getDate() - day + 1);
  return d;
}

function addDays(date: Date, n: number): Date {
  const d = new Date(date);
  d.setDate(d.getDate() + n);
  return d;
}

function toIso(date: Date): string {
  return date.toISOString().slice(0, 10);
}

// ── Sub-components ────────────────────────────────────────────────────────────

function StatusBadge({ status }: { status: ShiftSlot["slotStatus"] }) {
  const cfg = {
    UNDERSTAFFED: "bg-red-100 text-red-700 border-red-200",
    OPTIMAL: "bg-emerald-100 text-emerald-700 border-emerald-200",
    OVERSTAFFED: "bg-amber-100 text-amber-700 border-amber-200",
  }[status];
  const label = {
    UNDERSTAFFED: "Thiếu nhân viên",
    OPTIMAL: "Đủ nhân sự",
    OVERSTAFFED: "Dư nhân sự",
  }[status];
  return (
    <span className={cn("inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[10px] font-semibold", cfg)}>
      {status === "UNDERSTAFFED" && <AlertTriangle className="h-3 w-3" />}
      {status === "OPTIMAL" && <CheckCircle2 className="h-3 w-3" />}
      {label}
    </span>
  );
}

function ConfidenceBadge({ level }: { level: GuestPrediction["confidenceLevel"] }) {
  const cfg = {
    HIGH: "bg-emerald-100 text-emerald-700",
    MEDIUM: "bg-amber-100 text-amber-700",
    LOW: "bg-gray-100 text-gray-600",
  }[level];
  const label = { HIGH: "Cao", MEDIUM: "Trung bình", LOW: "Thấp" }[level];
  return (
    <span className={cn("rounded-full px-2 py-0.5 text-[10px] font-semibold", cfg)}>
      Độ tin cậy: {label}
    </span>
  );
}

function StaffAvatar({
  staff,
  isSuggested,
}: {
  staff: StaffAssignment;
  isSuggested?: boolean;
}) {
  const initials = (staff.fullName || "?").split(" ").slice(-2).map((w) => w[0]).join("").toUpperCase();
  return (
    <div className="relative flex-shrink-0">
      <div
        className={cn(
          "flex h-8 w-8 items-center justify-center rounded-full text-[10px] font-bold",
          isSuggested
            ? "border-2 border-blue-400 bg-blue-100 text-blue-700"
            : "border-2 border-gray-200 bg-gray-100 text-gray-600"
        )}
        title={staff.fullName}
      >
        {initials}
      </div>
      {/* Status badge on avatar */}
      {staff.assignmentCountInRange === 0 && (
        <span className="absolute -bottom-0.5 -right-0.5 h-3 w-3 rounded-full bg-emerald-400 border-2 border-white" title="Chưa có ca" />
      )}
      {staff.assignmentCountInRange >= 3 && (
        <span className="absolute -bottom-0.5 -right-0.5 h-3 w-3 rounded-full bg-amber-400 border-2 border-white" title="Sắp quá tải" />
      )}
    </div>
  );
}

function StaffChip({ staff, isSuggested }: { staff: StaffAssignment; isSuggested?: boolean }) {
  return (
    <div
      className={cn(
        "flex items-center gap-1.5 rounded-full px-2 py-1 text-xs",
        isSuggested
          ? "border border-blue-200 bg-blue-50 text-blue-800"
          : "border border-gray-200 bg-gray-50 text-gray-700"
      )}
      title={staff.suggestionReason ?? undefined}
    >
      <StaffAvatar staff={staff} isSuggested={isSuggested} />
      <span className="max-w-[80px] truncate font-medium">{staff.fullName}</span>
      {staff.rating > 0 && (
        <span className="flex items-center gap-0.5 text-[9px] text-yellow-600">
          <Star className="h-2.5 w-2.5 fill-yellow-400 text-yellow-400" />
          {staff.rating.toFixed(1)}
        </span>
      )}
      {isSuggested && (
        <span className="rounded bg-blue-200 px-1 text-[9px] font-semibold text-blue-700">AI</span>
      )}
    </div>
  );
}

// ── Historical bar chart (SVG, no external lib) ─────────────────────────────

function HistoricalChart({ data }: { data: HistoricalAbsenteePoint[] }) {
  const maxRate = Math.max(...data.map((d) => d.usageRate), 0.1);
  const chartH = 80;
  const barW = 28;
  const gap = 8;
  const totalW = data.length * (barW + gap) - gap;

  return (
    <div className="overflow-x-auto">
      <svg
        width={totalW + 8}
        height={chartH + 28}
        className="block mx-auto"
        aria-label="Lịch sử tỷ lệ sử dụng bàn dự phòng"
      >
        {data.map((pt, i) => {
          const barH = Math.max(4, (pt.usageRate / maxRate) * chartH);
          const x = i * (barW + gap);
          const y = chartH - barH;
          return (
            <g key={pt.label}>
              <rect
                x={x}
                y={y}
                width={barW}
                height={barH}
                rx={3}
                className={cn(
                  pt.sampleSize > 0 ? "fill-indigo-400" : "fill-gray-200"
                )}
                opacity={0.85}
              />
              <text
                x={x + barW / 2}
                y={chartH + 12}
                textAnchor="middle"
                className="text-[8px] fill-gray-500"
                fontSize={8}
              >
                {pt.label}
              </text>
              <text
                x={x + barW / 2}
                y={y - 3}
                textAnchor="middle"
                className="text-[9px] fill-indigo-700 font-semibold"
                fontSize={9}
              >
                {Math.round(pt.usageRate * 100)}%
              </text>
            </g>
          );
        })}
      </svg>
    </div>
  );
}

// ── Slot card (mobile card-list view) ────────────────────────────────────────

function SlotCard({
  slot,
  pendingHall,
  onAssignHall,
  allStaffMap,
}: {
  slot: ShiftSlot;
  pendingHall: string[];
  onAssignHall: (staffId: string) => void;
  allStaffMap: Map<string, StaffAssignment>;
}) {
  const [expanded, setExpanded] = useState(false);
  const [showDropdown, setShowDropdown] = useState(false);
  const dropRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    function handler(e: MouseEvent) {
      if (dropRef.current && !dropRef.current.contains(e.target as Node)) {
        setShowDropdown(false);
      }
    }
    document.addEventListener("mousedown", handler);
    return () => document.removeEventListener("mousedown", handler);
  }, []);

  const effectiveHallCount = slot.currentHallStaff.length + slot.aiSuggestedHallStaff.length;
  const borderColor = slot.slotStatus === "UNDERSTAFFED"
    ? "border-red-300 bg-red-50/50"
    : slot.slotStatus === "OVERSTAFFED"
    ? "border-amber-300 bg-amber-50/50"
    : "border-emerald-200 bg-white";

  return (
    <div className={cn("rounded-xl border-2 p-3 transition-all", borderColor)}>
      {/* Header row */}
      <button
        className="flex w-full items-start justify-between gap-2 text-left"
        onClick={() => setExpanded((p) => !p)}
      >
        <div className="flex-1 min-w-0">
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-xs font-bold text-gray-800">{slot.bookingCode}</span>
            <span className={cn(
              "rounded px-1.5 py-0.5 text-[9px] font-semibold",
              slot.shift === "MORNING" ? "bg-amber-100 text-amber-700" : "bg-indigo-100 text-indigo-700"
            )}>
              {slot.shiftDisplayName}
            </span>
            <StatusBadge status={slot.slotStatus} />
          </div>
          <p className="mt-0.5 truncate text-xs text-gray-600">{slot.coupleDisplayName}</p>
          <p className="text-[10px] text-gray-400">{slot.hallName} · {slot.tableCount} bàn</p>
        </div>
        <div className="text-right flex-shrink-0">
          <p className="text-[10px] text-gray-500">Nhân sự sảnh</p>
          <p className={cn(
            "text-sm font-bold",
            effectiveHallCount < slot.requiredHallStaff ? "text-red-600" : "text-emerald-600"
          )}>
            {effectiveHallCount}/{slot.requiredHallStaff}
          </p>
        </div>
      </button>

      {/* Expanded detail */}
      {expanded && (
        <div className="mt-3 space-y-3 border-t border-gray-100 pt-3">
          {/* Hall staff */}
          <div>
            <p className="mb-1.5 flex items-center gap-1 text-[11px] font-semibold text-gray-600">
              <Users className="h-3 w-3" /> Nhân viên sảnh ({effectiveHallCount}/{slot.requiredHallStaff})
            </p>
            <div className="flex flex-wrap gap-1.5">
              {slot.currentHallStaff.map((s) => (
                <StaffChip key={s.staffId} staff={s} />
              ))}
              {slot.aiSuggestedHallStaff.map((s) => (
                <StaffChip key={s.staffId} staff={s} isSuggested />
              ))}
            </div>
            {/* Tap to add dropdown */}
            {effectiveHallCount < slot.requiredHallStaff && (
              <div className="relative mt-2" ref={dropRef}>
                <button
                  className="text-[11px] font-medium text-blue-600 underline"
                  onClick={() => setShowDropdown((p) => !p)}
                >
                  + Thêm nhân viên thủ công
                </button>
                {showDropdown && (
                  <div className="absolute left-0 top-5 z-50 max-h-40 w-56 overflow-y-auto rounded-lg border border-gray-200 bg-white shadow-xl">
                    {slot.availableHallStaffIds.length === 0 && (
                      <p className="p-2 text-xs text-gray-400">Không có nhân viên khả dụng</p>
                    )}
                    {slot.availableHallStaffIds.map((sid) => {
                      const staff = allStaffMap.get(sid);
                      if (!staff) return null;
                      const alreadyPicked = pendingHall.includes(sid);
                      return (
                        <button
                          key={sid}
                          disabled={alreadyPicked}
                          onClick={() => { onAssignHall(sid); setShowDropdown(false); }}
                          className={cn(
                            "flex w-full items-center gap-2 px-3 py-2 text-left text-xs hover:bg-blue-50",
                            alreadyPicked && "opacity-40"
                          )}
                        >
                          <StaffAvatar staff={staff} />
                          <div>
                            <p className="font-medium">{staff.fullName}</p>
                            <p className="text-gray-400">{staff.staffTypeDisplayName ?? staff.staffType}</p>
                          </div>
                        </button>
                      );
                    })}
                  </div>
                )}
              </div>
            )}
          </div>

          {/* Kitchen staff */}
          {slot.requiredKitchenStaff > 0 && (
            <div>
              <p className="mb-1.5 flex items-center gap-1 text-[11px] font-semibold text-gray-600">
                <ChefHat className="h-3 w-3" /> Nhân viên bếp ({slot.currentKitchenStaff.length + slot.aiSuggestedKitchenStaff.length}/{slot.requiredKitchenStaff})
              </p>
              <div className="flex flex-wrap gap-1.5">
                {slot.currentKitchenStaff.map((s) => (
                  <StaffChip key={s.staffId} staff={s} />
                ))}
                {slot.aiSuggestedKitchenStaff.map((s) => (
                  <StaffChip key={s.staffId} staff={s} isSuggested />
                ))}
              </div>
            </div>
          )}

          {/* Contract value */}
          {slot.contractValue > 0 && (
            <p className="text-[10px] text-gray-400">
              Giá trị hợp đồng: <span className="font-semibold text-gray-600">{fmtMoney(slot.contractValue)}</span>
            </p>
          )}
        </div>
      )}
    </div>
  );
}

// ── PC calendar grid row ──────────────────────────────────────────────────────

function SlotRow({
  slot,
  allStaffMap,
}: {
  slot: ShiftSlot;
  allStaffMap: Map<string, StaffAssignment>;
}) {
  const [expanded, setExpanded] = useState(false);
  const effectiveHall = slot.currentHallStaff.length + slot.aiSuggestedHallStaff.length;
  const rowBg = slot.slotStatus === "UNDERSTAFFED"
    ? "bg-red-50 hover:bg-red-100"
    : slot.slotStatus === "OVERSTAFFED"
    ? "bg-amber-50 hover:bg-amber-100"
    : "bg-white hover:bg-gray-50";

  return (
    <>
      <tr
        className={cn("cursor-pointer border-b border-gray-100 transition-colors", rowBg)}
        onClick={() => setExpanded((p) => !p)}
      >
        <td className="px-3 py-2.5 text-xs text-gray-500 whitespace-nowrap">
          {formatDate(slot.date)}
        </td>
        <td className="px-3 py-2.5">
          <span className={cn(
            "rounded px-1.5 py-0.5 text-[10px] font-semibold",
            slot.shift === "MORNING" ? "bg-amber-100 text-amber-700" : "bg-indigo-100 text-indigo-700"
          )}>
            {slot.shiftDisplayName}
          </span>
        </td>
        <td className="px-3 py-2.5">
          <p className="text-xs font-semibold text-gray-800">{slot.bookingCode}</p>
          <p className="text-[10px] text-gray-500 truncate max-w-[130px]">{slot.coupleDisplayName}</p>
        </td>
        <td className="px-3 py-2.5 text-xs text-gray-600 truncate max-w-[100px]">{slot.hallName}</td>
        <td className="px-3 py-2.5 text-center text-xs text-gray-600">{slot.tableCount}</td>
        <td className="px-3 py-2.5">
          <div className="flex flex-wrap gap-1">
            {slot.currentHallStaff.slice(0, 3).map((s) => (
              <StaffAvatar key={s.staffId} staff={s} />
            ))}
            {slot.aiSuggestedHallStaff.slice(0, 2).map((s) => (
              <StaffAvatar key={s.staffId} staff={s} isSuggested />
            ))}
            {effectiveHall > 5 && (
              <span className="flex h-8 w-8 items-center justify-center rounded-full bg-gray-100 text-[10px] text-gray-500">
                +{effectiveHall - 5}
              </span>
            )}
          </div>
        </td>
        <td className="px-3 py-2.5">
          <span className={cn(
            "text-sm font-bold",
            effectiveHall < slot.requiredHallStaff ? "text-red-600" : "text-emerald-600"
          )}>
            {effectiveHall}/{slot.requiredHallStaff}
          </span>
        </td>
        <td className="px-3 py-2.5"><StatusBadge status={slot.slotStatus} /></td>
      </tr>
      {expanded && (
        <tr className={cn("border-b border-gray-100", rowBg)}>
          <td colSpan={8} className="px-4 pb-3">
            <div className="grid grid-cols-2 gap-4 pt-2">
              <div>
                <p className="mb-1.5 flex items-center gap-1 text-[11px] font-semibold text-gray-500">
                  <Users className="h-3 w-3" /> Sảnh ({effectiveHall}/{slot.requiredHallStaff} nhân viên)
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {slot.currentHallStaff.map((s) => <StaffChip key={s.staffId} staff={s} />)}
                  {slot.aiSuggestedHallStaff.map((s) => <StaffChip key={s.staffId} staff={s} isSuggested />)}
                </div>
              </div>
              <div>
                <p className="mb-1.5 flex items-center gap-1 text-[11px] font-semibold text-gray-500">
                  <ChefHat className="h-3 w-3" /> Bếp ({slot.currentKitchenStaff.length + slot.aiSuggestedKitchenStaff.length}/{slot.requiredKitchenStaff} nhân viên)
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {slot.currentKitchenStaff.map((s) => <StaffChip key={s.staffId} staff={s} />)}
                  {slot.aiSuggestedKitchenStaff.map((s) => <StaffChip key={s.staffId} staff={s} isSuggested />)}
                </div>
              </div>
            </div>
            {slot.aiSuggestedHallStaff.length > 0 && (
              <p className="mt-2 text-[10px] text-blue-600">
                💡 {slot.aiSuggestedHallStaff[0].suggestionReason}
              </p>
            )}
          </td>
        </tr>
      )}
    </>
  );
}

// ── Guest prediction card ────────────────────────────────────────────────────

function PredictionCard({ prediction }: { prediction: GuestPrediction }) {
  const [showChart, setShowChart] = useState(false);
  return (
    <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
      <div className="flex items-start justify-between gap-2">
        <div>
          <p className="text-xs font-bold text-gray-800">{prediction.bookingCode}</p>
          <p className="text-xs text-gray-600">{prediction.coupleDisplayName}</p>
          <p className="text-[10px] text-gray-400">
            {formatDate(prediction.weddingDate)} · {prediction.shiftDisplayName} · {prediction.hallName}
          </p>
        </div>
        <ConfidenceBadge level={prediction.confidenceLevel} />
      </div>

      {/* Metric cards */}
      <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
        {[
          { label: "Bàn đăng ký", value: prediction.registeredTables, unit: "bàn", color: "text-gray-700" },
          { label: "Dự báo thực tế", value: prediction.predictedActualTables, unit: "bàn", color: "text-indigo-600 font-bold" },
          { label: "Khách dự kiến", value: prediction.predictedGuests, unit: "người", color: "text-purple-600 font-bold" },
          { label: "Khẩu phần đề xuất", value: prediction.recommendedFoodPortions, unit: "suất", color: "text-emerald-600 font-bold" },
        ].map((m) => (
          <div key={m.label} className="rounded-lg bg-gray-50 p-2 text-center">
            <p className={cn("text-lg leading-none", m.color)}>{m.value}</p>
            <p className="text-[9px] text-gray-400">{m.unit}</p>
            <p className="text-[10px] text-gray-500">{m.label}</p>
          </div>
        ))}
      </div>

      {/* Staff recommendations */}
      <div className="mt-2 flex gap-2 text-[11px] text-gray-600">
        <span className="flex items-center gap-1 rounded bg-blue-50 px-2 py-1 text-blue-700">
          <Users className="h-3 w-3" /> {prediction.recommendedServingStaff} phục vụ
        </span>
        <span className="flex items-center gap-1 rounded bg-orange-50 px-2 py-1 text-orange-700">
          <ChefHat className="h-3 w-3" /> {prediction.recommendedKitchenStaff} bếp
        </span>
        <span className="text-[10px] text-gray-400">
          ({prediction.minGuests}–{prediction.maxGuests} khách)
        </span>
      </div>

      {/* Explanation */}
      <p className="mt-2 text-[10px] leading-relaxed text-gray-500">{prediction.explanation}</p>

      {/* Historical chart toggle */}
      {prediction.historicalData.length > 0 && (
        <button
          className="mt-2 text-[11px] text-indigo-600 underline"
          onClick={() => setShowChart((p) => !p)}
        >
          {showChart ? "Ẩn biểu đồ" : "Xem biểu đồ lịch sử"}
        </button>
      )}
      {showChart && prediction.historicalData.length > 0 && (
        <div className="mt-2">
          <p className="mb-1 text-[10px] text-gray-400">Tỷ lệ sử dụng bàn dự phòng theo tháng</p>
          <HistoricalChart data={prediction.historicalData} />
        </div>
      )}
    </div>
  );
}

// ── Excel export ─────────────────────────────────────────────────────────────

function exportExcel(schedule: StaffScheduleOptimization) {
  const win = window.open("", "_blank", "width=800,height=600");
  if (!win) { alert("Vui lòng cho phép trình duyệt mở cửa sổ mới."); return; }
  const rows = schedule.slots.map((s) => {
    const allHall = [...s.currentHallStaff, ...s.aiSuggestedHallStaff];
    return `<tr>
      <td>${s.date}</td>
      <td>${s.shiftDisplayName}</td>
      <td>${s.bookingCode}</td>
      <td>${s.coupleDisplayName}</td>
      <td>${s.hallName}</td>
      <td>${s.tableCount}</td>
      <td>${allHall.map(x => x.fullName + (x.aiSuggested ? " (AI)" : "")).join(", ")}</td>
      <td>${s.requiredHallStaff}</td>
      <td>${s.slotStatus}</td>
    </tr>`;
  }).join("");
  win.document.write(`<!DOCTYPE html><html><head><meta charset="utf-8">
    <title>Lịch phân công - GoatAI</title>
    <style>body{font-family:Arial;font-size:12px}table{border-collapse:collapse;width:100%}th,td{border:1px solid #ccc;padding:6px 8px}th{background:#4f46e5;color:#fff}</style>
  </head><body>
    <h2>Lịch phân công nhân viên (${schedule.startDate} → ${schedule.endDate})</h2>
    <p>GoatAI · Được tạo tự động · ${new Date().toLocaleDateString("vi-VN")}</p>
    <table><thead><tr><th>Ngày</th><th>Ca</th><th>Mã tiệc</th><th>Cặp đôi</th><th>Sảnh</th><th>Bàn</th><th>Nhân viên sảnh</th><th>Yêu cầu</th><th>Trạng thái</th></tr></thead>
    <tbody>${rows}</tbody></table>
  </body></html>`);
  win.document.close();
  win.focus();
  setTimeout(() => win.print(), 500);
}

// ── Main panel ────────────────────────────────────────────────────────────────

interface Props {
  isOpen: boolean;
  onClose: () => void;
}

export default function GoatAIStaffSchedulePanel({ isOpen, onClose }: Props) {
  const queryClient = useQueryClient();

  // Date range — default: this week
  const [weekStart, setWeekStart] = useState<Date>(() => isoWeekStart(new Date()));
  const startDate = toIso(weekStart);
  const endDate = toIso(addDays(weekStart, 6));

  const [activeTab, setActiveTab] = useState<"schedule" | "prediction">("schedule");

  // Pending manual assignments (mobile tap-to-select)
  // bookingId → added hall staff IDs
  const [pendingHall, setPendingHall] = useState<Record<string, string[]>>({});

  // Scroll for FAB visibility (mobile)
  const scrollRef = useRef<HTMLDivElement>(null);
  const [fabVisible, setFabVisible] = useState(true);
  const lastScrollY = useRef(0);

  useEffect(() => {
    const el = scrollRef.current;
    if (!el) return;
    const handler = () => {
      const y = el.scrollTop;
      setFabVisible(y <= lastScrollY.current || y < 60);
      lastScrollY.current = y;
    };
    el.addEventListener("scroll", handler, { passive: true });
    return () => el.removeEventListener("scroll", handler);
  }, []);

  // ── Queries ────────────────────────────────────────────────────────────────

  const scheduleQuery = useQuery({
    queryKey: ["ai-staff-schedule", startDate, endDate],
    queryFn: () => getStaffSchedule(startDate, endDate),
    enabled: isOpen && activeTab === "schedule",
    staleTime: 2 * 60 * 1000,
  });

  const predictionQuery = useQuery({
    queryKey: ["ai-guest-prediction", startDate, endDate],
    queryFn: () => getGuestPrediction(startDate, endDate),
    enabled: isOpen && activeTab === "prediction",
    staleTime: 2 * 60 * 1000,
  });

  // ── Build a flat staffId → StaffAssignment map from schedule data ──────────
  const allStaffMap = useCallback((): Map<string, StaffAssignment> => {
    const map = new Map<string, StaffAssignment>();
    if (!scheduleQuery.data) return map;
    for (const slot of scheduleQuery.data.slots) {
      for (const s of [...slot.currentHallStaff, ...slot.aiSuggestedHallStaff,
                        ...slot.currentKitchenStaff, ...slot.aiSuggestedKitchenStaff]) {
        map.set(s.staffId, s);
      }
    }
    return map;
  }, [scheduleQuery.data])();

  // ── Apply mutation ─────────────────────────────────────────────────────────

  const applyMutation = useMutation({
    mutationFn: applyStaffSchedule,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["ai-staff-schedule"] });
      queryClient.invalidateQueries({ queryKey: ["bookings"] });
      setPendingHall({});
      alert("Đã lưu lịch phân công thành công!");
    },
    onError: () => alert("Lưu thất bại. Vui lòng thử lại."),
  });

  function handleApply() {
    const schedule = scheduleQuery.data;
    if (!schedule) return;

    // Merge AI suggestions + manual additions
    const hallAssignments: Record<string, string[]> = {};
    for (const slot of schedule.slots) {
      const existing = slot.currentHallStaff.map((s) => s.staffId);
      const aiAdded = slot.aiSuggestedHallStaff.map((s) => s.staffId);
      const manual = pendingHall[slot.bookingId] ?? [];
      const merged = [...new Set([...existing, ...aiAdded, ...manual])];
      hallAssignments[slot.bookingId] = merged;
    }
    applyMutation.mutate({ startDate, endDate, hallStaffAssignments: hallAssignments });
  }

  // ── Render ─────────────────────────────────────────────────────────────────

  if (!isOpen) return null;

  const schedule = scheduleQuery.data;
  const predictions = predictionQuery.data ?? [];

  const slideClass = isOpen ? "translate-x-0" : "translate-x-full";

  return (
    <>
      {/* Backdrop */}
      <div
        className="fixed inset-0 z-40 bg-black/30 backdrop-blur-sm transition-opacity"
        onClick={onClose}
        aria-hidden
      />

      {/* Panel: side-panel on PC, bottom-sheet on mobile */}
      <aside
        className={cn(
          "fixed z-50 flex flex-col overflow-hidden bg-white shadow-2xl transition-transform duration-300",
          // PC: right panel 45%
          "sm:inset-y-0 sm:right-0 sm:w-[45%] sm:min-w-[520px] sm:translate-y-0",
          slideClass,
          // Mobile: bottom sheet 90dvh
          "max-sm:bottom-0 max-sm:left-0 max-sm:right-0 max-sm:h-[90dvh] max-sm:rounded-t-2xl",
          "max-sm:translate-x-0",
          isOpen ? "max-sm:translate-y-0" : "max-sm:translate-y-full"
        )}
      >
        {/* ── Header ────────────────────────────────────────────────────────── */}
        <div className="flex-shrink-0 bg-gradient-to-r from-violet-600 to-indigo-600 px-4 py-3 text-white">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2.5">
              <div className="flex h-8 w-8 items-center justify-center rounded-full bg-white/20">
                <Bot className="h-4 w-4" />
              </div>
              <div>
                <p className="text-sm font-bold leading-none">GoatAI Phân công thông minh</p>
                <p className="mt-0.5 text-[10px] text-violet-200">Tối ưu lịch · Dự đoán khách</p>
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              {schedule && (
                <button
                  onClick={() => exportExcel(schedule)}
                  className="flex items-center gap-1 rounded-lg bg-white/15 px-2 py-1.5 text-xs font-medium hover:bg-white/25 transition-colors"
                  title="Xuất Excel"
                >
                  <Download className="h-3.5 w-3.5" />
                  <span className="hidden sm:inline">Excel</span>
                </button>
              )}
              <button
                onClick={() => {
                  if (activeTab === "schedule") scheduleQuery.refetch();
                  else predictionQuery.refetch();
                }}
                className="rounded-lg bg-white/15 p-1.5 hover:bg-white/25 transition-colors"
                title="Tải lại"
              >
                <RefreshCw className={cn("h-3.5 w-3.5", (scheduleQuery.isFetching || predictionQuery.isFetching) && "animate-spin")} />
              </button>
              <button
                onClick={onClose}
                className="rounded-lg bg-white/15 p-1.5 hover:bg-white/25 transition-colors"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>

          {/* Date range navigator */}
          <div className="mt-3 flex items-center justify-between gap-2">
            <button
              className="rounded-full bg-white/15 p-1 hover:bg-white/25"
              onClick={() => setWeekStart((d) => addDays(d, -7))}
            >
              <ChevronLeft className="h-4 w-4" />
            </button>
            <div className="flex items-center gap-1.5 text-xs font-medium">
              <Calendar className="h-3.5 w-3.5 text-violet-200" />
              {startDate} → {endDate}
            </div>
            <button
              className="rounded-full bg-white/15 p-1 hover:bg-white/25"
              onClick={() => setWeekStart((d) => addDays(d, 7))}
            >
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>

          {/* Tabs */}
          <div className="mt-3 flex rounded-lg bg-white/10 p-0.5">
            {(["schedule", "prediction"] as const).map((tab) => (
              <button
                key={tab}
                onClick={() => setActiveTab(tab)}
                className={cn(
                  "flex-1 rounded-md py-1.5 text-xs font-semibold transition-all",
                  activeTab === tab
                    ? "bg-white text-indigo-700 shadow"
                    : "text-white/70 hover:text-white"
                )}
              >
                {tab === "schedule" ? (
                  <span className="flex items-center justify-center gap-1">
                    <Users className="h-3 w-3" /> Tối ưu phân công
                  </span>
                ) : (
                  <span className="flex items-center justify-center gap-1">
                    <TrendingUp className="h-3 w-3" /> Dự đoán khách
                  </span>
                )}
              </button>
            ))}
          </div>
        </div>

        {/* ── Content ───────────────────────────────────────────────────────── */}
        <div ref={scrollRef} className="flex-1 overflow-y-auto">
          {/* ── Schedule tab ──────────────────────────────────────────────── */}
          {activeTab === "schedule" && (
            <>
              {scheduleQuery.isLoading && (
                <div className="flex h-48 items-center justify-center gap-2 text-gray-500">
                  <Loader2 className="h-5 w-5 animate-spin" />
                  <span className="text-sm">Đang phân tích lịch phân công...</span>
                </div>
              )}
              {scheduleQuery.isError && (
                <div className="m-4 rounded-lg bg-red-50 p-4 text-sm text-red-600">
                  Lỗi tải dữ liệu. Vui lòng thử lại.
                </div>
              )}

              {schedule && (
                <>
                  {/* Summary stats */}
                  <div className="grid grid-cols-4 gap-2 border-b border-gray-100 px-4 py-3">
                    {[
                      { label: "Tổng tiệc", value: schedule.totalBookings, color: "text-gray-700" },
                      { label: "Thiếu nhân sự", value: schedule.understaffedSlots, color: "text-red-600" },
                      { label: "Đủ nhân sự", value: schedule.optimalSlots, color: "text-emerald-600" },
                      { label: "Dư nhân sự", value: schedule.overstaffedSlots, color: "text-amber-600" },
                    ].map((s) => (
                      <div key={s.label} className="text-center">
                        <p className={cn("text-xl font-bold leading-none", s.color)}>{s.value}</p>
                        <p className="mt-0.5 text-[10px] text-gray-400">{s.label}</p>
                      </div>
                    ))}
                  </div>

                  {/* Warnings */}
                  {schedule.warnings.length > 0 && (
                    <div className="mx-4 mt-3 space-y-1">
                      {schedule.warnings.slice(0, 3).map((w, i) => (
                        <div key={i} className="flex items-start gap-2 rounded-lg bg-amber-50 px-3 py-2 text-xs text-amber-700">
                          <AlertTriangle className="h-3.5 w-3.5 flex-shrink-0 mt-0.5" />
                          {w}
                        </div>
                      ))}
                    </div>
                  )}

                  {/* Legend */}
                  <div className="flex items-center gap-3 px-4 py-2 text-[10px] text-gray-500">
                    <span className="flex items-center gap-1">
                      <span className="h-3 w-3 rounded-full bg-gray-300 border-2 border-gray-300" /> Đã phân công
                    </span>
                    <span className="flex items-center gap-1">
                      <span className="h-3 w-3 rounded-full bg-blue-200 border-2 border-blue-400" />
                      <span className="rounded bg-blue-100 px-1 text-blue-700 font-semibold">AI</span> Đề xuất AI
                    </span>
                  </div>

                  {/* PC: table */}
                  {schedule.slots.length === 0 ? (
                    <div className="flex flex-col items-center justify-center gap-2 py-16 text-gray-400">
                      <Calendar className="h-10 w-10 opacity-30" />
                      <p className="text-sm">Không có tiệc nào trong tuần này</p>
                    </div>
                  ) : (
                    <>
                      <div className="hidden sm:block overflow-x-auto">
                        <table className="w-full text-xs">
                          <thead>
                            <tr className="border-b border-gray-100 bg-gray-50 text-[10px] font-semibold uppercase tracking-wide text-gray-400">
                              <th className="px-3 py-2 text-left">Ngày</th>
                              <th className="px-3 py-2 text-left">Ca</th>
                              <th className="px-3 py-2 text-left">Tiệc</th>
                              <th className="px-3 py-2 text-left">Sảnh</th>
                              <th className="px-3 py-2 text-center">Bàn</th>
                              <th className="px-3 py-2 text-left">Nhân viên</th>
                              <th className="px-3 py-2 text-center">Đủ/Cần</th>
                              <th className="px-3 py-2 text-left">Trạng thái</th>
                            </tr>
                          </thead>
                          <tbody>
                            {schedule.slots.map((slot) => (
                              <SlotRow
                                key={slot.bookingId}
                                slot={slot}
                                allStaffMap={allStaffMap}
                              />
                            ))}
                          </tbody>
                        </table>
                      </div>

                      {/* Mobile: card list */}
                      <div className="block space-y-2 px-4 py-3 sm:hidden">
                        {schedule.slots.map((slot) => (
                          <SlotCard
                            key={slot.bookingId}
                            slot={slot}
                            pendingHall={pendingHall[slot.bookingId] ?? []}
                            onAssignHall={(sid) =>
                              setPendingHall((p) => ({
                                ...p,
                                [slot.bookingId]: [...(p[slot.bookingId] ?? []), sid],
                              }))
                            }
                            allStaffMap={allStaffMap}
                          />
                        ))}
                      </div>
                    </>
                  )}
                </>
              )}
            </>
          )}

          {/* ── Prediction tab ─────────────────────────────────────────────── */}
          {activeTab === "prediction" && (
            <>
              {predictionQuery.isLoading && (
                <div className="flex h-48 items-center justify-center gap-2 text-gray-500">
                  <Loader2 className="h-5 w-5 animate-spin" />
                  <span className="text-sm">Đang phân tích dữ liệu khách...</span>
                </div>
              )}
              {predictionQuery.isError && (
                <div className="m-4 rounded-lg bg-red-50 p-4 text-sm text-red-600">
                  Lỗi tải dữ liệu. Vui lòng thử lại.
                </div>
              )}

              {predictionQuery.isSuccess && (
                <>
                  {predictions.length === 0 ? (
                    <div className="flex flex-col items-center justify-center gap-2 py-16 text-gray-400">
                      <User className="h-10 w-10 opacity-30" />
                      <p className="text-sm">Không có tiệc nào trong tuần này</p>
                    </div>
                  ) : (
                    <div className="space-y-3 px-4 py-3">
                      <p className="text-[11px] text-gray-400">
                        Dự đoán dựa trên tỷ lệ sử dụng bàn dự phòng lịch sử của {predictions[0]?.historicalData.reduce((s, p) => s + p.sampleSize, 0) ?? 0} tiệc đã hoàn thành.
                      </p>
                      {predictions.map((p) => (
                        <PredictionCard key={p.bookingId} prediction={p} />
                      ))}
                    </div>
                  )}
                </>
              )}
            </>
          )}
        </div>

        {/* ── Sticky bottom CTA (mobile + PC) ──────────────────────────────── */}
        {activeTab === "schedule" && schedule && schedule.slots.length > 0 && (
          <div
            className={cn(
              "flex-shrink-0 border-t border-gray-100 bg-white px-4 py-3 transition-all duration-300",
              "sm:block", // always visible on PC
              fabVisible ? "max-sm:block" : "max-sm:hidden" // hide on scroll down mobile
            )}
            style={{ paddingBottom: "max(12px, env(safe-area-inset-bottom))" }}
          >
            <button
              onClick={handleApply}
              disabled={applyMutation.isPending}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 py-3 text-sm font-bold text-white shadow-lg hover:bg-indigo-700 active:scale-[0.98] disabled:opacity-60 transition-all"
            >
              {applyMutation.isPending ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <ClipboardCheck className="h-4 w-4" />
              )}
              Duyệt lịch phân công
            </button>
          </div>
        )}
      </aside>
    </>
  );
}
