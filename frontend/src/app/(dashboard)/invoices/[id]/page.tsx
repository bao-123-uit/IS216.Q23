"use client";

import { useState, useRef, useEffect } from "react";
import { useParams } from "next/navigation";
import Link from "next/link";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  ArrowLeft,
  Receipt,
  CreditCard,
  Banknote,
  FileText,
  Printer,
  ChevronDown,
  QrCode,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { getInvoiceById } from "@/lib/api/invoices";
import { formatCurrency, formatDate, formatDateTime } from "@/lib/formatters";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import PayOSQRModal from "@/components/invoices/PayOSQRModal";
import CashPaymentModal from "@/components/invoices/CashPaymentModal";
import InvoicePrintTemplate from "@/components/invoices/InvoicePrintTemplate";

import type { InvoiceStatus } from "@/types";

const statusStyles: Record<InvoiceStatus, string> = {
  UNPAID: "bg-red-100 text-red-700",
  PARTIAL: "bg-yellow-100 text-yellow-700",
  PAID: "bg-green-100 text-green-700",
};

type ActiveModal = "payos" | "cash" | null;

export default function InvoiceDetailPage() {
  const { id } = useParams<{ id: string }>();
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const canManage = hasRole(["ADMIN", "MANAGER", "STAFF"]);
  const [activeModal, setActiveModal] = useState<ActiveModal>(null);
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  // Close dropdown when clicking outside
  useEffect(() => {
    function handleOutside(e: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target as Node)) {
        setDropdownOpen(false);
      }
    }
    document.addEventListener("mousedown", handleOutside);
    return () => document.removeEventListener("mousedown", handleOutside);
  }, []);

  // ── Query ──────────────────────────────────────────────────────────
  const invoiceQuery = useQuery({
    queryKey: ["invoices", id],
    queryFn: () => getInvoiceById(id),
  });
  const invoice = invoiceQuery.data;

  // ── Handlers ──────────────────────────────────────────────────────
  function handlePaymentSuccess() {
    queryClient.invalidateQueries({ queryKey: ["invoices", id] });
    queryClient.invalidateQueries({ queryKey: ["invoices"] });
    setActiveModal(null);
  }

  function handlePrint() {
    window.print();
  }

  // ── Loading ────────────────────────────────────────────────────────
  if (invoiceQuery.isLoading) {
    return (
      <div className="mx-auto max-w-5xl space-y-6">
        <div className="flex items-center gap-4">
          <div className="h-10 w-10 animate-pulse rounded-md bg-gray-200" />
          <div className="space-y-2">
            <div className="h-6 w-56 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-32 animate-pulse rounded bg-gray-100" />
          </div>
        </div>
        <div className="h-[600px] animate-pulse rounded-lg border border-gray-200 bg-gray-100" />
      </div>
    );
  }

  // ── Not found ──────────────────────────────────────────────────────
  if (invoiceQuery.isError || !invoice) {
    return (
      <div className="mx-auto max-w-5xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href="/invoices">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Chi tiết hóa đơn</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-gray-200 bg-white py-16">
          <Receipt className="h-12 w-12 text-gray-300" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">
            Không tìm thấy hóa đơn
          </h3>
          <p className="mt-1 text-sm text-gray-500">
            Hóa đơn không tồn tại hoặc đã bị xóa.
          </p>
          <Link href="/invoices" className="mt-4">
            <Button variant="outline">Quay lại danh sách</Button>
          </Link>
        </div>
      </div>
    );
  }

  const canAddPayment = canManage && invoice.status !== "PAID";
  const isPaid = invoice.status === "PAID";
  const totalServiceFoodAmount =
    invoice.totalServiceAmount + invoice.totalFoodAmount;

  // ── Render ─────────────────────────────────────────────────────────
  return (
    <>
      {/* ── Print template (hidden on screen, visible on print) ── */}
      <InvoicePrintTemplate invoice={invoice} />

      {/* ── Screen content (hidden during print) ──────────────── */}
      <div className="mx-auto max-w-5xl space-y-6 print:hidden">
        {/* Page header */}
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-4">
            <Link href="/invoices">
              <Button variant="ghost" size="icon">
                <ArrowLeft className="h-5 w-5" />
              </Button>
            </Link>
            <div>
              <div className="flex items-center gap-3">
                <h1 className="text-2xl font-bold text-gray-900">
                  {invoice.invoiceCode}
                </h1>
                <Badge className={statusStyles[invoice.status]}>
                  {invoice.statusDisplayName}
                </Badge>
              </div>
              <p className="mt-1 text-sm text-gray-500">
                {invoice.groomName} &amp; {invoice.brideName} &middot;{" "}
                {formatDate(invoice.weddingDate)} — {invoice.shiftDisplayName}
              </p>
            </div>
          </div>

          {/* Action buttons */}
          <div className="flex items-center gap-2 pl-14 sm:pl-0">
            <Link href={`/bookings/${invoice.bookingId}`}>
              <Button variant="outline" className="gap-2">
                <FileText className="h-4 w-4" />
                Xem đặt tiệc
              </Button>
            </Link>

            {/* "In phiếu" — only shown when PAID */}
            {isPaid && (
              <Button
                variant="outline"
                className="gap-2 border-rose-300 text-rose-700 hover:bg-rose-50"
                onClick={handlePrint}
              >
                <Printer className="h-4 w-4" />
                In phiếu hóa đơn
              </Button>
            )}

            {/* "Thêm thanh toán" dropdown */}
            {canAddPayment && (
              <div className="relative" ref={dropdownRef}>
                <button
                  onClick={() => setDropdownOpen((o) => !o)}
                  className="inline-flex items-center gap-2 rounded-md bg-rose-600 px-3 py-2 text-sm font-medium text-white shadow-sm transition hover:bg-rose-700 focus:outline-none focus:ring-2 focus:ring-rose-500 focus:ring-offset-1"
                >
                  <CreditCard className="h-4 w-4" />
                  Thêm thanh toán
                  <ChevronDown
                    className={cn(
                      "h-4 w-4 transition-transform",
                      dropdownOpen && "rotate-180"
                    )}
                  />
                </button>

                {dropdownOpen && (
                  <div className="absolute right-0 z-30 mt-1 w-60 rounded-lg border border-gray-200 bg-white py-1 shadow-lg">
                    <button
                      className="flex w-full items-center gap-3 px-4 py-2.5 text-sm text-gray-700 transition hover:bg-gray-50"
                      onClick={() => {
                        setDropdownOpen(false);
                        setActiveModal("payos");
                      }}
                    >
                      <QrCode className="h-4 w-4 text-rose-500" />
                      <div className="text-left">
                        <p className="font-medium">Chuyển khoản (QR)</p>
                        <p className="text-xs text-gray-400">
                          Thanh toán qua mã QR PayOS
                        </p>
                      </div>
                    </button>
                    <button
                      className="flex w-full items-center gap-3 px-4 py-2.5 text-sm text-gray-700 transition hover:bg-gray-50"
                      onClick={() => {
                        setDropdownOpen(false);
                        setActiveModal("cash");
                      }}
                    >
                      <Banknote className="h-4 w-4 text-emerald-500" />
                      <div className="text-left">
                        <p className="font-medium">Tiền mặt</p>
                        <p className="text-xs text-gray-400">
                          Ghi nhận thanh toán tiền mặt
                        </p>
                      </div>
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>

        {/* ── Main invoice table ─────────────────────────────────────── */}
        <div className="overflow-x-auto rounded-lg border border-gray-300 bg-white shadow-sm">
          <table className="w-full border-collapse text-sm">
            <colgroup>
              <col className="w-16" />
              <col />
              <col className="w-24" />
              <col className="w-36" />
              <col className="w-40" />
            </colgroup>

            <tbody>
              {/* ══ PHẦN ĐẦU ══════════════════════════════════════════ */}
              <tr>
                <td colSpan={5} className="border-b-2 border-gray-300 p-0">
                  <div className="grid grid-cols-3 text-sm">
                    <HCell
                      label="Tên chú rể:"
                      value={invoice.groomName}
                      className="border-b border-r border-gray-200"
                    />
                    <HCell
                      label="Tên cô dâu:"
                      value={invoice.brideName}
                      className="border-b border-r border-gray-200"
                    />
                    <HCell
                      label="Ngày thanh toán:"
                      value={formatDate(invoice.paymentDate)}
                      className="border-b border-gray-200"
                    />

                    <HCell
                      label="Số lượng bàn:"
                      value={
                        invoice.reserveTables > 0
                          ? `${invoice.tableCount} + ${invoice.reserveTables} dự trữ = ${invoice.tableCount + invoice.reserveTables} bàn`
                          : `${invoice.tableCount} bàn`
                      }
                      className="border-b border-r border-gray-200"
                    />
                    <HCell
                      label="Đơn giá bàn:"
                      value={formatCurrency(invoice.tablePrice)}
                      className="border-b border-r border-gray-200"
                    />
                    <HCell
                      label="Tổng tiền bàn:"
                      value={formatCurrency(invoice.totalTableAmount)}
                      className="border-b border-gray-200"
                      valueClassName="font-semibold"
                    />

                    <HCell
                      label="Mã hóa đơn:"
                      value={invoice.invoiceCode}
                      className="border-b border-r border-gray-200"
                      valueClassName="font-mono"
                    />
                    <HCell
                      label="Mã đặt tiệc:"
                      value={invoice.bookingCode}
                      className="border-b border-r border-gray-200"
                      valueClassName="font-mono"
                    />
                    <HCell
                      label="Số điện thoại:"
                      value={invoice.phone}
                      className="border-b border-gray-200"
                    />

                    <HCell
                      label="Ngày lập hóa đơn:"
                      value={formatDate(invoice.paymentDate)}
                      className="border-b border-r border-gray-200"
                    />
                    <HCell
                      label="Ngày tạo:"
                      value={formatDateTime(invoice.createdAt)}
                      className="border-b border-r border-gray-200"
                    />
                    <HCell
                      label="Cập nhật:"
                      value={formatDateTime(invoice.updatedAt)}
                      className="border-b border-gray-200"
                    />

                    <div className="col-span-3 p-3 text-center">
                      <span className="text-xs text-gray-500">Sảnh tiệc:</span>
                      <div className="mt-0.5 text-base font-bold text-gray-900">
                        {invoice.hallName}
                      </div>
                    </div>
                  </div>
                </td>
              </tr>

              {/* ══ HEADER CỘT PHẦN THÂN ═════════════════════════════ */}
              <tr className="bg-gray-100 text-gray-700">
                <th className="border-b border-r border-gray-300 px-3 py-2.5 text-center font-semibold">
                  STT
                </th>
                <th className="border-b border-r border-gray-300 px-3 py-2.5 text-left font-semibold">
                  Dịch Vụ
                </th>
                <th className="border-b border-r border-gray-300 px-3 py-2.5 text-center font-semibold">
                  Số Lượng
                </th>
                <th className="border-b border-r border-gray-300 px-3 py-2.5 text-right font-semibold">
                  Đơn Giá
                </th>
                <th className="border-b border-gray-300 px-3 py-2.5 text-right font-semibold">
                  Thành Tiền
                </th>
              </tr>

              {/* ══ DỊCH VỤ ══════════════════════════════════════════ */}
              {invoice.services.map((s, i) => (
                <tr key={s.serviceId} className="hover:bg-gray-50">
                  <td className="border-b border-r border-gray-200 px-3 py-2 text-center text-gray-500">
                    1.{i + 1}
                  </td>
                  <td className="border-b border-r border-gray-200 px-3 py-2 font-medium text-gray-900">
                    {s.serviceName}
                  </td>
                  <td className="border-b border-r border-gray-200 px-3 py-2 text-center">
                    {s.quantity}
                  </td>
                  <td className="border-b border-r border-gray-200 px-3 py-2 text-right text-gray-600">
                    {formatCurrency(s.unitPrice)}
                  </td>
                  <td className="border-b border-gray-200 px-3 py-2 text-right font-medium">
                    {formatCurrency(s.amount)}
                  </td>
                </tr>
              ))}

              {invoice.services.length > 0 && invoice.foods.length > 0 && (
                <tr>
                  <td
                    colSpan={5}
                    className="border-b-2 border-dashed border-gray-400 p-0"
                  />
                </tr>
              )}

              {/* ══ MÓN ĂN ═══════════════════════════════════════════ */}
              {invoice.foods.map((f, i) => (
                <tr key={f.foodId} className="hover:bg-gray-50">
                  <td className="border-b border-r border-gray-200 px-3 py-2 text-center text-gray-500">
                    2.{i + 1}
                  </td>
                  <td className="border-b border-r border-gray-200 px-3 py-2 font-medium text-gray-900">
                    {f.foodName}
                  </td>
                  <td className="border-b border-r border-gray-200 px-3 py-2 text-center">
                    {f.quantity}
                  </td>
                  <td className="border-b border-r border-gray-200 px-3 py-2 text-right text-gray-600">
                    {formatCurrency(f.unitPrice)}
                  </td>
                  <td className="border-b border-gray-200 px-3 py-2 text-right font-medium">
                    {formatCurrency(f.amount)}
                  </td>
                </tr>
              ))}

              {invoice.services.length === 0 && invoice.foods.length === 0 && (
                <tr>
                  <td
                    colSpan={5}
                    className="border-b border-gray-200 px-3 py-10 text-center text-gray-400"
                  >
                    Không có dịch vụ hoặc món ăn.
                  </td>
                </tr>
              )}

              {/* ══ PHẦN CUỐI ════════════════════════════════════════ */}

              <tr className="bg-gray-50 font-semibold text-gray-800">
                <td colSpan={4} className="border-b border-t-2 border-gray-300 px-3 py-2.5">
                  Tổng tiền dịch vụ
                </td>
                <td className="border-b border-t-2 border-gray-300 px-3 py-2.5 text-right">
                  {formatCurrency(totalServiceFoodAmount)}
                </td>
              </tr>
              <tr className="text-gray-500">
                <td className="border-b border-r border-gray-200 px-3 py-1.5" />
                <td colSpan={3} className="border-b border-r border-gray-200 px-3 py-1.5 pl-8 text-xs italic">
                  ↳ Tổng tiền dịch vụ
                </td>
                <td className="border-b border-gray-200 px-3 py-1.5 text-right text-xs">
                  {formatCurrency(invoice.totalServiceAmount)}
                </td>
              </tr>
              <tr className="text-gray-500">
                <td className="border-b border-r border-gray-200 px-3 py-1.5" />
                <td colSpan={3} className="border-b border-r border-gray-200 px-3 py-1.5 pl-8 text-xs italic">
                  ↳ Tổng tiền món ăn
                </td>
                <td className="border-b border-gray-200 px-3 py-1.5 text-right text-xs">
                  {formatCurrency(invoice.totalFoodAmount)}
                </td>
              </tr>

              <tr className="bg-gray-100 font-bold text-gray-900">
                <td colSpan={4} className="border-b border-gray-300 px-3 py-3 text-base">
                  Tổng tiền hóa đơn
                </td>
                <td className="border-b border-gray-300 px-3 py-3 text-right text-base">
                  {formatCurrency(invoice.totalAmount)}
                </td>
              </tr>

              <tr className="text-gray-700">
                <td colSpan={4} className="border-b border-gray-200 px-3 py-2.5">
                  Tiền đặt cọc
                </td>
                <td className="border-b border-gray-200 px-3 py-2.5 text-right font-medium text-green-600">
                  {formatCurrency(invoice.depositAmount)}
                </td>
              </tr>

              {invoice.penaltyAmount > 0 && (
                <tr className="text-gray-700">
                  <td colSpan={4} className="border-b border-gray-200 px-3 py-2.5">
                    Tiền phạt trễ hạn ({invoice.penaltyDays} ngày ×{" "}
                    {invoice.penaltyRate}%)
                  </td>
                  <td className="border-b border-gray-200 px-3 py-2.5 text-right font-medium text-red-600">
                    + {formatCurrency(invoice.penaltyAmount)}
                  </td>
                </tr>
              )}

              <tr className="font-semibold text-gray-900">
                <td colSpan={4} className="border-b-2 border-gray-300 px-3 py-2.5">
                  Còn lại phải thanh toán
                </td>
                <td
                  className={cn(
                    "border-b-2 border-gray-300 px-3 py-2.5 text-right",
                    invoice.remainingAmount > 0 ? "text-rose-600" : "text-green-600"
                  )}
                >
                  {formatCurrency(invoice.remainingAmount)}
                </td>
              </tr>

              {/* ══ LỊCH SỬ THANH TOÁN ═══════════════════════════════ */}
              <tr>
                <td colSpan={5} className="p-0">
                  <div className="flex items-center gap-2 border-b border-gray-200 bg-gray-50 px-4 py-3 font-semibold text-gray-800">
                    <CreditCard className="h-4 w-4 text-blue-500" />
                    Lịch sử thanh toán
                    <span className="text-xs font-normal text-gray-400">
                      ({invoice.payments.length} lần)
                    </span>
                  </div>

                  {invoice.payments.length > 0 ? (
                    <table className="w-full border-collapse text-sm">
                      <thead>
                        <tr className="bg-gray-100 text-xs text-gray-600">
                          <th className="w-10 border-b border-r border-gray-200 px-3 py-2 text-center font-semibold">#</th>
                          <th className="border-b border-r border-gray-200 px-3 py-2 text-left font-semibold">Ngày thanh toán</th>
                          <th className="border-b border-r border-gray-200 px-3 py-2 text-left font-semibold">Phương thức</th>
                          <th className="border-b border-r border-gray-200 px-3 py-2 text-right font-semibold">Số tiền</th>
                          <th className="border-b border-r border-gray-200 px-3 py-2 text-left font-semibold">Mã tham chiếu</th>
                          <th className="border-b border-gray-200 px-3 py-2 text-left font-semibold">Ghi chú</th>
                        </tr>
                      </thead>
                      <tbody>
                        {invoice.payments.map((p, idx) => (
                          <tr key={p.id} className="hover:bg-gray-50">
                            <td className="border-b border-r border-gray-200 px-3 py-2 text-center text-gray-500">
                              {idx + 1}
                            </td>
                            <td className="border-b border-r border-gray-200 px-3 py-2">
                              {formatDateTime(p.paymentDate)}
                            </td>
                            <td className="border-b border-r border-gray-200 px-3 py-2">
                              <Badge variant="outline">
                                {p.paymentMethodDisplayName}
                              </Badge>
                            </td>
                            <td className="border-b border-r border-gray-200 px-3 py-2 text-right font-medium text-green-600">
                              {formatCurrency(p.amount)}
                            </td>
                            <td className="border-b border-r border-gray-200 px-3 py-2 text-gray-500">
                              {p.referenceCode || "—"}
                            </td>
                            <td className="border-b border-gray-200 px-3 py-2 text-gray-500">
                              {p.notes || "—"}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  ) : (
                    <div className="flex flex-col items-center justify-center py-10">
                      <Banknote className="h-8 w-8 text-gray-300" />
                      <p className="mt-2 text-sm text-gray-400">
                        Chưa có khoản thanh toán nào.
                      </p>
                    </div>
                  )}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      {/* ── Modals ──────────────────────────────────────────────────── */}
      {activeModal === "payos" && (
        <PayOSQRModal
          invoiceId={id}
          onClose={() => setActiveModal(null)}
          onPaymentComplete={handlePaymentSuccess}
        />
      )}

      {activeModal === "cash" && invoice && (
        <CashPaymentModal
          invoice={invoice}
          onClose={() => setActiveModal(null)}
          onSuccess={handlePaymentSuccess}
        />
      )}
    </>
  );
}

// ── Helper component for header info cells ───────────────────────────

function HCell({
  label,
  value,
  className,
  valueClassName,
}: {
  label: string;
  value: React.ReactNode;
  className?: string;
  valueClassName?: string;
}) {
  return (
    <div className={cn("p-3", className)}>
      <span className="text-xs text-gray-500">{label}</span>
      <div className={cn("mt-0.5 font-medium text-gray-900", valueClassName)}>
        {value}
      </div>
    </div>
  );
}
