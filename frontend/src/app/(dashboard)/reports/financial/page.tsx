"use client";

import { useState, useRef, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { Wallet, AlertCircle, TrendingUp, TrendingDown } from "lucide-react";
import { cn } from "@/lib/utils";
import { formatCurrency } from "@/lib/formatters";
import { Card, CardContent } from "@/components/ui/card";
import { getFinancialReport } from "@/lib/api/reports";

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

const STATUS_COLORS: Record<string, string> = {
  PAID:    "#10b981",
  PARTIAL: "#f59e0b",
  UNPAID:  "#ef4444",
};

const METHOD_COLORS: Record<string, string> = {
  CASH:     "#3b82f6",
  TRANSFER: "#8b5cf6",
  VNPAY:    "#ec4899",
};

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
                ? "bg-purple-600 text-white font-semibold"
                : "bg-gray-100 text-gray-600 hover:bg-purple-50",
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

// ── Stacked Bar (collection rate) ─────────────────────────────────

function CollectionBar({ collected, remaining }: { collected: number; remaining: number }) {
  const total = collected + remaining;
  if (total === 0) return null;
  const collectedPct = (collected / total) * 100;
  const remainingPct = (remaining / total) * 100;
  return (
    <div className="space-y-1">
      <div className="flex h-5 overflow-hidden rounded-full">
        <div className="flex items-center justify-center bg-emerald-500 text-[10px] font-medium text-white transition-all"
          style={{ width: `${collectedPct}%` }}>
          {collectedPct > 15 && `${collectedPct.toFixed(0)}%`}
        </div>
        <div className="flex items-center justify-center bg-red-200 text-[10px] font-medium text-red-700 transition-all"
          style={{ width: `${remainingPct}%` }}>
          {remainingPct > 15 && `${remainingPct.toFixed(0)}%`}
        </div>
      </div>
      <div className="flex justify-between text-xs text-gray-500">
        <span className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-emerald-500" /> Đã thu
        </span>
        <span className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-red-300" /> Còn lại
        </span>
      </div>
    </div>
  );
}

// ── Page ───────────────────────────────────────────────────────────

export default function FinancialReportPage() {
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear]   = useState(now.getFullYear());

  const { data, isLoading, isError } = useQuery({
    queryKey: ["reports", "financial", month, year],
    queryFn: () => getFinancialReport(month, year),
  });

  const isEmpty = !data || data.totalInvoiceCount === 0;

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">Theo dõi tài chính</h1>
        <p className="mt-1 text-sm text-gray-500">
          Tổng hợp hóa đơn, tình trạng thanh toán và phương thức thanh toán trong tháng.
        </p>
      </div>

      {/* Month picker */}
      <MonthPicker month={month} year={year} onChange={(m, y) => { setMonth(m); setYear(y); }} />

      {/* Loading */}
      {isLoading && (
        <div className="flex h-40 items-center justify-center">
          <div className="h-8 w-8 animate-spin rounded-full border-4 border-purple-200 border-t-purple-600" />
        </div>
      )}

      {/* Error */}
      {isError && !isLoading && (
        <div className="flex items-center gap-3 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-5 w-5 shrink-0" />
          Không thể tải dữ liệu. Vui lòng thử lại.
        </div>
      )}

      {/* Empty */}
      {!isLoading && !isError && isEmpty && (
        <div className="flex flex-col items-center justify-center rounded-xl border-2 border-dashed border-gray-200 bg-gray-50 py-16">
          <Wallet className="mb-4 h-12 w-12 text-gray-300" />
          <p className="text-base font-medium text-gray-500">Chưa có dữ liệu</p>
          <p className="mt-1 text-sm text-gray-400">
            Không có hóa đơn nào trong {data?.reportMonthDisplay ?? `Tháng ${month}/${year}`}.
          </p>
        </div>
      )}

      {/* Data */}
      {!isLoading && !isError && !isEmpty && data && (
        <>
          {/* Key metrics */}
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <Card className="border-purple-100 bg-purple-50">
              <CardContent className="p-4">
                <p className="text-xs text-purple-600">Tổng hóa đơn</p>
                <p className="mt-1 text-lg font-bold text-purple-700">{formatCurrency(data.totalInvoiced)}</p>
                <p className="text-xs text-purple-500">{data.totalInvoiceCount} hóa đơn</p>
              </CardContent>
            </Card>
            <Card className="border-emerald-100 bg-emerald-50">
              <CardContent className="p-4">
                <p className="text-xs text-emerald-600">Đã thu</p>
                <p className="mt-1 text-lg font-bold text-emerald-700">{formatCurrency(data.totalCollected)}</p>
                <p className="flex items-center gap-1 text-xs text-emerald-500">
                  <TrendingUp className="h-3 w-3" />
                  {Number(data.collectionRate).toFixed(1)}% tỷ lệ thu
                </p>
              </CardContent>
            </Card>
            <Card className="border-red-100 bg-red-50">
              <CardContent className="p-4">
                <p className="text-xs text-red-600">Còn lại</p>
                <p className="mt-1 text-lg font-bold text-red-700">{formatCurrency(data.totalRemaining)}</p>
                <p className="text-xs text-red-400">{data.unpaidCount + data.partialCount} chưa đủ</p>
              </CardContent>
            </Card>
            <Card className="border-orange-100 bg-orange-50">
              <CardContent className="p-4">
                <p className="text-xs text-orange-600">Tiền phạt</p>
                <p className="mt-1 text-lg font-bold text-orange-700">{formatCurrency(data.totalPenalty)}</p>
                <p className="flex items-center gap-1 text-xs text-orange-400">
                  <TrendingDown className="h-3 w-3" />
                  Phạt trễ hạn
                </p>
              </CardContent>
            </Card>
          </div>

          {/* Collection progress */}
          <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
            <h2 className="mb-3 font-semibold text-gray-800">Tiến độ thu tiền</h2>
            <CollectionBar collected={data.totalCollected} remaining={data.totalRemaining} />
          </div>

          {/* Invoice status + payment methods */}
          <div className="grid gap-4 sm:grid-cols-2">
            {/* Invoice status table */}
            <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
              <h2 className="mb-4 font-semibold text-gray-800">Trạng thái hóa đơn</h2>
              <div className="space-y-3">
                {data.invoiceStatusRows.map((row) => (
                  <div key={row.status}>
                    <div className="flex items-center justify-between text-sm">
                      <div className="flex items-center gap-2">
                        <span
                          className="h-2.5 w-2.5 rounded-full"
                          style={{ backgroundColor: STATUS_COLORS[row.status] ?? "#9ca3af" }}
                        />
                        <span className="text-gray-700">{row.statusDisplay}</span>
                      </div>
                      <div className="flex items-center gap-3">
                        <span className="text-xs text-gray-500">{row.count} HĐ</span>
                        <span className="font-semibold text-gray-800">{formatCurrency(row.totalAmount)}</span>
                      </div>
                    </div>
                    <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-gray-100">
                      <div
                        className="h-full rounded-full"
                        style={{
                          width: `${Math.min(Number(row.countPercent), 100)}%`,
                          backgroundColor: STATUS_COLORS[row.status] ?? "#9ca3af",
                        }}
                      />
                    </div>
                    <div className="mt-0.5 flex justify-between text-xs text-gray-400">
                      <span>Đã thu: {formatCurrency(row.totalCollected)}</span>
                      <span>Còn: {formatCurrency(row.totalRemaining)}</span>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* Payment methods */}
            <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
              <h2 className="mb-4 font-semibold text-gray-800">Phương thức thanh toán</h2>
              {data.paymentMethodRows.length === 0 ? (
                <p className="text-sm text-gray-400">Chưa có giao dịch nào.</p>
              ) : (
                <div className="space-y-3">
                  {data.paymentMethodRows.map((row) => (
                    <div key={row.method}>
                      <div className="flex items-center justify-between text-sm">
                        <div className="flex items-center gap-2">
                          <span
                            className="h-2.5 w-2.5 rounded-full"
                            style={{ backgroundColor: METHOD_COLORS[row.method] ?? "#9ca3af" }}
                          />
                          <span className="text-gray-700">{row.methodDisplay}</span>
                        </div>
                        <div className="flex items-center gap-3">
                          <span className="text-xs text-gray-500">{row.paymentCount} lần</span>
                          <span className="font-semibold text-gray-800">{formatCurrency(row.totalAmount)}</span>
                        </div>
                      </div>
                      <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-gray-100">
                        <div
                          className="h-full rounded-full"
                          style={{
                            width: `${Math.min(Number(row.amountPercent), 100)}%`,
                            backgroundColor: METHOD_COLORS[row.method] ?? "#9ca3af",
                          }}
                        />
                      </div>
                      <p className="mt-0.5 text-right text-xs text-gray-400">
                        {Number(row.amountPercent).toFixed(1)}%
                      </p>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Full invoice status table */}
          <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
            <h2 className="mb-4 font-semibold text-gray-800">Bảng tổng hợp hóa đơn</h2>
            <div className="overflow-x-auto rounded-lg border border-gray-200">
              <table className="w-full text-sm">
                <thead className="bg-gray-50 text-xs uppercase text-gray-500">
                  <tr>
                    <th className="px-4 py-3 text-left">Trạng thái</th>
                    <th className="px-4 py-3 text-right">Số HĐ</th>
                    <th className="px-4 py-3 text-right">Tổng HĐ</th>
                    <th className="px-4 py-3 text-right">Đã thu</th>
                    <th className="px-4 py-3 text-right">Còn lại</th>
                    <th className="px-4 py-3 text-right">Tỷ lệ</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {data.invoiceStatusRows.map((row) => (
                    <tr key={row.status} className="hover:bg-gray-50">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-2">
                          <span
                            className="h-2.5 w-2.5 rounded-full"
                            style={{ backgroundColor: STATUS_COLORS[row.status] ?? "#9ca3af" }}
                          />
                          {row.statusDisplay}
                        </div>
                      </td>
                      <td className="px-4 py-3 text-right font-semibold">{row.count}</td>
                      <td className="px-4 py-3 text-right">{formatCurrency(row.totalAmount)}</td>
                      <td className="px-4 py-3 text-right text-emerald-700">{formatCurrency(row.totalCollected)}</td>
                      <td className="px-4 py-3 text-right text-red-600">{formatCurrency(row.totalRemaining)}</td>
                      <td className="px-4 py-3 text-right text-gray-500">{Number(row.countPercent).toFixed(1)}%</td>
                    </tr>
                  ))}
                  <tr className="bg-gray-50 font-semibold">
                    <td className="px-4 py-3">Tổng cộng</td>
                    <td className="px-4 py-3 text-right">{data.totalInvoiceCount}</td>
                    <td className="px-4 py-3 text-right">{formatCurrency(data.totalInvoiced)}</td>
                    <td className="px-4 py-3 text-right text-emerald-700">{formatCurrency(data.totalCollected)}</td>
                    <td className="px-4 py-3 text-right text-red-600">{formatCurrency(data.totalRemaining)}</td>
                    <td className="px-4 py-3 text-right">100%</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
