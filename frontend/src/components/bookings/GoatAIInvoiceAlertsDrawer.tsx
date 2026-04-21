"use client";

import { useState, useRef } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  X,
  Sparkles,
  AlertTriangle,
  AlertCircle,
  CheckCircle2,
  RefreshCw,
  Loader2,
  ChevronDown,
  ChevronRight,
  Download,
  ShieldAlert,
  Receipt,
} from "lucide-react";
import { getInvoiceAnomalyReport, syncInvoice } from "@/lib/api/ai";
import type {
  InvoiceAnomalyReport,
  InvoiceAnomaly,
  InvoiceAnomalyField,
  InvoiceAnomalyType,
} from "@/types";
import { formatCurrency } from "@/lib/formatters";
import { cn } from "@/lib/utils";
import Link from "next/link";

// ── Anomaly type labels ─────────────────────────────────────────────────────

const ANOMALY_LABELS: Record<InvoiceAnomalyType, string> = {
  TOTAL_SUM_MISMATCH: "Tổng tiền sai",
  FOOD_AMOUNT_MISMATCH: "Tiền món ăn sai",
  SERVICE_AMOUNT_MISMATCH: "Tiền dịch vụ sai",
  DEPOSIT_MISMATCH: "Tiền cọc sai",
  OVERPAYMENT: "Thu lố tiền",
  PENALTY_ERROR: "Tiền phạt sai",
};

const ANOMALY_COLORS: Record<InvoiceAnomalyType, string> = {
  TOTAL_SUM_MISMATCH: "bg-red-100 text-red-700",
  FOOD_AMOUNT_MISMATCH: "bg-orange-100 text-orange-700",
  SERVICE_AMOUNT_MISMATCH: "bg-amber-100 text-amber-700",
  DEPOSIT_MISMATCH: "bg-yellow-100 text-yellow-700",
  OVERPAYMENT: "bg-rose-100 text-rose-700",
  PENALTY_ERROR: "bg-pink-100 text-pink-700",
};

// ── Anomaly card ────────────────────────────────────────────────────────────

function AnomalyCard({
  anomaly,
  onSync,
  isSyncing,
}: {
  anomaly: InvoiceAnomaly;
  onSync: (id: string) => void;
  isSyncing: boolean;
}) {
  const [expanded, setExpanded] = useState(false);

  const isHigh = anomaly.severity === "HIGH";

  return (
    <div
      className={cn(
        "rounded-lg border overflow-hidden",
        isHigh ? "border-red-200 bg-red-50" : "border-amber-200 bg-amber-50"
      )}
    >
      {/* Card header */}
      <button
        className="w-full text-left p-3 flex items-start gap-3 hover:bg-black/5 transition-colors"
        onClick={() => setExpanded((v) => !v)}
      >
        <div
          className={cn(
            "mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-full",
            isHigh ? "bg-red-500 text-white" : "bg-amber-500 text-white"
          )}
        >
          {isHigh ? (
            <AlertTriangle className="h-3.5 w-3.5" />
          ) : (
            <AlertCircle className="h-3.5 w-3.5" />
          )}
        </div>

        <div className="flex-1 min-w-0">
          <div className="flex items-center justify-between gap-2">
            <span className="text-sm font-semibold text-gray-900 truncate">
              {anomaly.invoiceCode}
            </span>
            <span
              className={cn(
                "shrink-0 rounded px-1.5 py-0.5 text-xs font-medium",
                isHigh ? "bg-red-100 text-red-700" : "bg-amber-100 text-amber-700"
              )}
            >
              {isHigh ? "CAO" : "TRUNG BÌNH"}
            </span>
          </div>
          <p className="text-xs text-gray-600 truncate">
            {anomaly.groomName} &amp; {anomaly.brideName}
          </p>
          <div className="mt-1 flex items-center gap-3 text-xs text-gray-500">
            <span>{anomaly.weddingDate}</span>
            {anomaly.hallName && <span>· {anomaly.hallName}</span>}
          </div>
          <div className="mt-1.5 flex flex-wrap gap-1">
            {anomaly.fields.map((f) => (
              <span
                key={f.fieldName}
                className={cn(
                  "rounded-full px-2 py-0.5 text-[11px] font-medium",
                  ANOMALY_COLORS[f.anomalyType]
                )}
              >
                {ANOMALY_LABELS[f.anomalyType]}
              </span>
            ))}
          </div>
        </div>

        <div className="shrink-0 mt-1">
          {expanded ? (
            <ChevronDown className="h-4 w-4 text-gray-400" />
          ) : (
            <ChevronRight className="h-4 w-4 text-gray-400" />
          )}
        </div>
      </button>

      {/* Expanded field details */}
      {expanded && (
        <div className="border-t border-black/10 bg-white px-3 pb-3 pt-2 space-y-2">
          {anomaly.fields.map((field) => (
            <FieldDetail key={field.fieldName} field={field} />
          ))}

          <div className="mt-3 flex items-center justify-between pt-2 border-t border-gray-100">
            <div className="text-xs text-gray-500">
              Tổng lệch:{" "}
              <span className="font-semibold text-red-600">
                {formatCurrency(Math.abs(anomaly.totalDeviation))}
              </span>
            </div>
            <div className="flex gap-2">
              <Link
                href={`/invoices/${anomaly.invoiceId}`}
                target="_blank"
                className="rounded px-2 py-1 text-xs font-medium text-gray-600 hover:bg-gray-100 transition-colors border border-gray-200"
              >
                Xem hóa đơn
              </Link>
              {anomaly.canAutoSync && (
                <button
                  className={cn(
                    "flex items-center gap-1 rounded px-2 py-1 text-xs font-medium transition-colors",
                    "bg-red-600 text-white hover:bg-red-700 disabled:opacity-50"
                  )}
                  onClick={() => onSync(anomaly.invoiceId)}
                  disabled={isSyncing}
                >
                  {isSyncing ? (
                    <Loader2 className="h-3 w-3 animate-spin" />
                  ) : (
                    <RefreshCw className="h-3 w-3" />
                  )}
                  Đồng bộ
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function FieldDetail({ field }: { field: InvoiceAnomalyField }) {
  const isPositive = field.deviation > 0; // expected > stored → shortage stored
  const sign = field.deviation > 0 ? "+" : "";

  return (
    <div className="rounded-md bg-gray-50 p-2.5 text-xs">
      <div className="flex items-center justify-between mb-1">
        <span className="font-semibold text-gray-800">{field.fieldLabel}</span>
        <span
          className={cn(
            "rounded-full px-2 py-0.5 font-medium",
            ANOMALY_COLORS[field.anomalyType]
          )}
        >
          {ANOMALY_LABELS[field.anomalyType]}
        </span>
      </div>
      <p className="text-gray-600 mb-1.5">{field.description}</p>
      <div className="grid grid-cols-3 gap-1 text-center">
        <div className="rounded bg-white p-1 border border-gray-200">
          <p className="text-gray-400">Đang lưu</p>
          <p className="font-medium text-gray-700">
            {formatCurrency(field.storedValue)}
          </p>
        </div>
        <div className="rounded bg-white p-1 border border-gray-200">
          <p className="text-gray-400">Chuẩn</p>
          <p className="font-medium text-green-700">
            {formatCurrency(field.expectedValue)}
          </p>
        </div>
        <div className="rounded bg-white p-1 border border-gray-200">
          <p className="text-gray-400">Lệch</p>
          <p
            className={cn(
              "font-semibold",
              Math.abs(field.deviation) > 0 ? "text-red-600" : "text-green-600"
            )}
          >
            {sign}
            {formatCurrency(Math.abs(field.deviation))}
          </p>
        </div>
      </div>
    </div>
  );
}

// ── Summary stats bar ───────────────────────────────────────────────────────

function StatBar({ report }: { report: InvoiceAnomalyReport }) {
  const cleanCount = report.totalScanned - report.anomalyCount;
  return (
    <div className="grid grid-cols-3 gap-2 text-center">
      <div className="rounded-lg bg-red-50 border border-red-100 p-2">
        <p className="text-lg font-bold text-red-700">{report.highCount}</p>
        <p className="text-[11px] text-red-500">Mức cao</p>
      </div>
      <div className="rounded-lg bg-amber-50 border border-amber-100 p-2">
        <p className="text-lg font-bold text-amber-700">{report.mediumCount}</p>
        <p className="text-[11px] text-amber-500">Trung bình</p>
      </div>
      <div className="rounded-lg bg-green-50 border border-green-100 p-2">
        <p className="text-lg font-bold text-green-700">{cleanCount}</p>
        <p className="text-[11px] text-green-500">Chính xác</p>
      </div>
    </div>
  );
}

// ── Export CSV ──────────────────────────────────────────────────────────────

function exportCsv(report: InvoiceAnomalyReport) {
  const rows: string[][] = [
    ["Mã hóa đơn", "Cô dâu & Chú rể", "Ngày tiệc", "Sảnh", "Loại bất thường", "Trường", "Đang lưu", "Chuẩn", "Lệch", "Mức độ"],
  ];
  report.anomalies.forEach((a) => {
    a.fields.forEach((f) => {
      rows.push([
        a.invoiceCode,
        `${a.groomName} & ${a.brideName}`,
        a.weddingDate,
        a.hallName ?? "",
        ANOMALY_LABELS[f.anomalyType],
        f.fieldLabel,
        String(f.storedValue),
        String(f.expectedValue),
        String(f.deviation),
        a.severity === "HIGH" ? "Cao" : "Trung bình",
      ]);
    });
  });
  const csv = "\uFEFF" + rows.map((r) => r.join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `goatai-invoice-anomalies-${new Date().toISOString().slice(0, 10)}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}

// ── Main Drawer ─────────────────────────────────────────────────────────────

interface Props {
  isOpen: boolean;
  onClose: () => void;
}

export default function GoatAIInvoiceAlertsDrawer({ isOpen, onClose }: Props) {
  const queryClient = useQueryClient();
  const [syncingId, setSyncingId] = useState<string | null>(null);

  // Touch swipe to close on mobile
  const touchStartY = useRef(0);

  const reportQuery = useQuery({
    queryKey: ["goatai-invoice-anomalies"],
    queryFn: getInvoiceAnomalyReport,
    enabled: isOpen,
    staleTime: 5 * 60 * 1000,
  });

  const syncMutation = useMutation({
    mutationFn: syncInvoice,
    onMutate: ({ invoiceId }) => setSyncingId(invoiceId),
    onSettled: () => {
      setSyncingId(null);
      queryClient.invalidateQueries({ queryKey: ["goatai-invoice-anomalies"] });
      queryClient.invalidateQueries({ queryKey: ["invoices"] });
    },
  });

  const report = reportQuery.data;

  // ── Sync all with anomalies ──────────────────────────────────────────────
  async function syncAll() {
    if (!report) return;
    for (const a of report.anomalies) {
      if (a.canAutoSync) {
        await syncMutation.mutateAsync({ invoiceId: a.invoiceId });
      }
    }
  }

  if (!isOpen) return null;

  return (
    <>
      {/* Backdrop */}
      <div
        className="fixed inset-0 z-40 bg-black/30 backdrop-blur-sm max-sm:hidden"
        onClick={onClose}
      />

      {/* Panel */}
      <div
        className={cn(
          // PC: right side panel at 40%
          "fixed right-0 top-0 z-50 flex h-full flex-col bg-white shadow-2xl",
          "sm:w-[40%] sm:min-w-[440px]",
          // Mobile: bottom sheet at 80%
          "max-sm:bottom-0 max-sm:left-0 max-sm:right-0 max-sm:top-auto max-sm:h-[80dvh] max-sm:rounded-t-2xl max-sm:w-full"
        )}
        onTouchStart={(e) => { touchStartY.current = e.touches[0].clientY; }}
        onTouchEnd={(e) => {
          const dy = e.changedTouches[0].clientY - touchStartY.current;
          if (dy > 80) onClose();
        }}
      >
        {/* Mobile drag handle */}
        <div className="flex justify-center pt-3 sm:hidden">
          <div className="h-1 w-12 rounded-full bg-gray-300" />
        </div>

        {/* Header */}
        <div className="flex items-center gap-3 bg-gradient-to-r from-red-600 to-rose-500 px-4 py-3 text-white shrink-0">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-white/20">
            <ShieldAlert className="h-4 w-4" />
          </div>
          <div className="flex-1 min-w-0">
            <h2 className="text-base font-bold leading-tight">GoatAI · Kiểm toán hóa đơn</h2>
            <p className="text-[11px] text-red-100 truncate">
              Phát hiện bất thường trong số liệu hóa đơn
            </p>
          </div>
          <button
            onClick={onClose}
            className="flex h-8 w-8 items-center justify-center rounded-full bg-white/20 hover:bg-white/30 transition-colors"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto p-4 space-y-4">
          {reportQuery.isLoading && (
            <div className="flex flex-col items-center justify-center py-16 gap-3">
              <Loader2 className="h-8 w-8 animate-spin text-red-500" />
              <p className="text-sm text-gray-500">GoatAI đang quét hóa đơn…</p>
            </div>
          )}

          {reportQuery.isError && (
            <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-center">
              <AlertTriangle className="mx-auto h-8 w-8 text-red-400" />
              <p className="mt-2 text-sm text-red-700">Không thể tải dữ liệu. Vui lòng thử lại.</p>
              <button
                onClick={() => reportQuery.refetch()}
                className="mt-3 rounded px-3 py-1.5 text-sm font-medium bg-red-600 text-white hover:bg-red-700"
              >
                Thử lại
              </button>
            </div>
          )}

          {report && (
            <>
              {/* Summary */}
              <div className="space-y-3">
                <StatBar report={report} />
                <div className="rounded-lg bg-gray-50 border border-gray-200 p-3 text-xs text-gray-600">
                  <div className="flex items-center justify-between">
                    <span>
                      Quét{" "}
                      <span className="font-semibold text-gray-800">
                        {report.totalScanned}
                      </span>{" "}
                      hóa đơn · Phát hiện{" "}
                      <span className="font-semibold text-red-600">
                        {report.anomalyCount}
                      </span>{" "}
                      bất thường
                    </span>
                    <span className="text-gray-400">{report.analysisDate}</span>
                  </div>
                </div>
              </div>

              {/* Action bar */}
              {report.anomalyCount > 0 && (
                <div className="flex items-center gap-2">
                  <button
                    className="flex items-center gap-1.5 rounded-md px-3 py-2 text-xs font-medium bg-red-600 text-white hover:bg-red-700 disabled:opacity-50 transition-colors"
                    onClick={syncAll}
                    disabled={syncMutation.isPending}
                  >
                    {syncMutation.isPending ? (
                      <Loader2 className="h-3.5 w-3.5 animate-spin" />
                    ) : (
                      <RefreshCw className="h-3.5 w-3.5" />
                    )}
                    Đồng bộ tất cả ({report.anomalyCount})
                  </button>
                  <button
                    className="flex items-center gap-1.5 rounded-md border border-gray-200 px-3 py-2 text-xs font-medium text-gray-600 hover:bg-gray-50 transition-colors"
                    onClick={() => exportCsv(report)}
                  >
                    <Download className="h-3.5 w-3.5" />
                    Xuất CSV
                  </button>
                  <button
                    className="ml-auto flex items-center gap-1.5 rounded-md border border-gray-200 px-3 py-2 text-xs font-medium text-gray-600 hover:bg-gray-50 transition-colors"
                    onClick={() => reportQuery.refetch()}
                    disabled={reportQuery.isFetching}
                  >
                    <RefreshCw
                      className={cn(
                        "h-3.5 w-3.5",
                        reportQuery.isFetching && "animate-spin"
                      )}
                    />
                    Làm mới
                  </button>
                </div>
              )}

              {/* No anomalies */}
              {report.anomalyCount === 0 && (
                <div className="flex flex-col items-center justify-center py-12 text-center">
                  <div className="flex h-16 w-16 items-center justify-center rounded-full bg-green-100">
                    <CheckCircle2 className="h-8 w-8 text-green-600" />
                  </div>
                  <h3 className="mt-4 text-base font-semibold text-gray-900">
                    Tất cả hóa đơn chính xác!
                  </h3>
                  <p className="mt-1 text-sm text-gray-500">
                    GoatAI không phát hiện bất thường nào trong{" "}
                    {report.totalScanned} hóa đơn.
                  </p>
                </div>
              )}

              {/* Anomaly list */}
              {report.anomalyCount > 0 && (
                <div className="space-y-2">
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-gray-500">
                    Danh sách bất thường
                  </h3>
                  {report.anomalies.map((a) => (
                    <AnomalyCard
                      key={a.invoiceId}
                      anomaly={a}
                      onSync={(id) => syncMutation.mutate({ invoiceId: id })}
                      isSyncing={syncingId === a.invoiceId && syncMutation.isPending}
                    />
                  ))}
                </div>
              )}
            </>
          )}
        </div>

        {/* Mobile sticky footer — sync all */}
        {report && report.anomalyCount > 0 && (
          <div
            className="shrink-0 border-t border-gray-200 bg-white p-3 sm:hidden"
            style={{ paddingBottom: "max(12px, env(safe-area-inset-bottom))" }}
          >
            <button
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-red-600 py-3 text-sm font-semibold text-white disabled:opacity-50 min-h-[48px]"
              onClick={syncAll}
              disabled={syncMutation.isPending}
            >
              {syncMutation.isPending ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <RefreshCw className="h-4 w-4" />
              )}
              Đồng bộ số liệu chuẩn ({report.anomalyCount} hóa đơn)
            </button>
          </div>
        )}
      </div>
    </>
  );
}
