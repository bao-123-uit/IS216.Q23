"use client";

import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { AxiosError } from "axios";
import { X, Banknote, AlertCircle, CheckCircle2, ArrowLeft } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { addPayment } from "@/lib/api/invoices";
import { paymentSchema, type PaymentFormData } from "@/lib/validations";
import { formatCurrency, formatDate } from "@/lib/formatters";
import type { ApiResponse, InvoiceResponse } from "@/types";

interface Props {
  invoice: InvoiceResponse;
  onClose: () => void;
  onSuccess: () => void;
}

type Step = "form" | "confirm";

export default function CashPaymentModal({ invoice, onClose, onSuccess }: Props) {
  const [step, setStep] = useState<Step>("form");
  const [pendingData, setPendingData] = useState<PaymentFormData | null>(null);
  const [serverError, setServerError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<PaymentFormData>({
    resolver: zodResolver(paymentSchema),
    defaultValues: {
      amount: invoice.remainingAmount > 0 ? invoice.remainingAmount : undefined,
      paymentMethod: "CASH",
    },
  });

  // ── Step 1: validate → go to confirm ───────────────────────────
  function onFormSubmit(data: PaymentFormData) {
    setPendingData(data);
    setServerError("");
    setStep("confirm");
  }

  // ── Step 2: actually POST ───────────────────────────────────────
  async function onConfirm() {
    if (!pendingData) return;
    setIsSubmitting(true);
    setServerError("");

    try {
      await addPayment(invoice.id, pendingData);
      onSuccess();
    } catch (error) {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message ?? "Thêm thanh toán thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
      setStep("form");
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      {/* Backdrop */}
      <div
        className="absolute inset-0 bg-black/60 backdrop-blur-sm"
        onClick={onClose}
      />

      {/* Modal */}
      <div className="relative z-10 w-full max-w-md rounded-2xl bg-white shadow-2xl overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between bg-gradient-to-r from-emerald-500 to-teal-500 px-6 py-4">
          <div className="flex items-center gap-3">
            {step === "confirm" && (
              <button
                onClick={() => setStep("form")}
                className="rounded-full p-1 text-white/80 transition hover:bg-white/20 hover:text-white"
              >
                <ArrowLeft className="h-4 w-4" />
              </button>
            )}
            <div>
              <h3 className="text-lg font-bold text-white">
                {step === "form" ? "Thanh toán tiền mặt" : "Xác nhận thanh toán"}
              </h3>
              <p className="text-sm text-emerald-100">
                {invoice.invoiceCode} &mdash; {invoice.groomName} &amp;{" "}
                {invoice.brideName}
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="rounded-full p-1.5 text-white/80 transition hover:bg-white/20 hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* ── STEP 1: FORM ─────────────────────────────────────── */}
        {step === "form" && (
          <form onSubmit={handleSubmit(onFormSubmit)} className="p-6 space-y-4">
            {/* Context info */}
            <div className="rounded-lg bg-gray-50 border border-gray-200 px-4 py-3 text-sm grid grid-cols-2 gap-x-4 gap-y-1">
              <span className="text-gray-500">Ngày cưới:</span>
              <span className="font-medium">{formatDate(invoice.weddingDate)}</span>
              <span className="text-gray-500">Sảnh:</span>
              <span className="font-medium">{invoice.hallName}</span>
              <span className="text-gray-500">Tổng hóa đơn:</span>
              <span className="font-medium">{formatCurrency(invoice.totalAmount)}</span>
              {invoice.penaltyAmount > 0 && (
                <>
                  <span className="text-red-500">Phạt trễ hạn:</span>
                  <span className="font-medium text-red-600">
                    + {formatCurrency(invoice.penaltyAmount)}
                  </span>
                </>
              )}
              <span className="text-gray-500 font-semibold">Còn lại:</span>
              <span className="font-bold text-rose-600">
                {formatCurrency(invoice.remainingAmount)}
              </span>
            </div>

            {/* Amount */}
            <div className="space-y-1.5">
              <Label htmlFor="cash-amount" required>
                Số tiền thanh toán (VND)
              </Label>
              <Input
                id="cash-amount"
                type="number"
                placeholder={String(invoice.remainingAmount)}
                error={errors.amount?.message}
                {...register("amount", { valueAsNumber: true })}
              />
              {!errors.amount && (
                <p className="text-xs text-gray-400">
                  Mặc định: số tiền còn lại{" "}
                  {formatCurrency(invoice.remainingAmount)}
                </p>
              )}
            </div>

            {/* Payment method (CASH locked) */}
            <div className="space-y-1.5">
              <Label htmlFor="cash-method" required>
                Phương thức thanh toán
              </Label>
              <input
                id="cash-method"
                type="hidden"
                value="CASH"
                {...register("paymentMethod")}
              />
              <div className="flex h-10 w-full items-center rounded-md border border-gray-300 bg-gray-50 px-3 text-sm text-gray-700">
                <Banknote className="mr-2 h-4 w-4 text-emerald-500" />
                Tiền mặt (Cash)
              </div>
            </div>

            {/* Reference code */}
            <div className="space-y-1.5">
              <Label htmlFor="cash-ref">Mã tham chiếu</Label>
              <Input
                id="cash-ref"
                placeholder="Số biên lai, phiếu thu… (tùy chọn)"
                error={errors.referenceCode?.message}
                {...register("referenceCode")}
              />
            </div>

            {/* Notes */}
            <div className="space-y-1.5">
              <Label htmlFor="cash-notes">Ghi chú</Label>
              <Input
                id="cash-notes"
                placeholder="Ghi chú thêm (tùy chọn)"
                error={errors.notes?.message}
                {...register("notes")}
              />
            </div>

            {serverError && (
              <div className="flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                <AlertCircle className="h-4 w-4 shrink-0" />
                {serverError}
              </div>
            )}

            <div className="flex justify-end gap-3 pt-1">
              <Button type="button" variant="outline" onClick={onClose}>
                Hủy
              </Button>
              <Button
                type="submit"
                className="gap-2 bg-emerald-600 hover:bg-emerald-700"
              >
                <Banknote className="h-4 w-4" />
                Tiếp tục
              </Button>
            </div>
          </form>
        )}

        {/* ── STEP 2: CONFIRM ──────────────────────────────────── */}
        {step === "confirm" && pendingData && (
          <div className="p-6 space-y-5">
            <div className="flex flex-col items-center gap-2 text-center">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-emerald-100">
                <CheckCircle2 className="h-8 w-8 text-emerald-600" />
              </div>
              <h4 className="text-base font-semibold text-gray-900">
                Xác nhận ghi nhận thanh toán?
              </h4>
              <p className="text-sm text-gray-500">
                Thao tác này sẽ ghi nhận khoản thanh toán vào hệ thống.
              </p>
            </div>

            {/* Summary */}
            <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-sm space-y-2">
              <SummaryRow
                label="Hóa đơn"
                value={invoice.invoiceCode}
                mono
              />
              <SummaryRow
                label="Đôi uyên ương"
                value={`${invoice.groomName} & ${invoice.brideName}`}
              />
              <SummaryRow
                label="Số tiền"
                value={formatCurrency(pendingData.amount)}
                valueClassName="font-bold text-emerald-700 text-base"
              />
              <SummaryRow label="Phương thức" value="Tiền mặt" />
              {pendingData.referenceCode && (
                <SummaryRow
                  label="Mã tham chiếu"
                  value={pendingData.referenceCode}
                  mono
                />
              )}
              {pendingData.notes && (
                <SummaryRow label="Ghi chú" value={pendingData.notes} />
              )}
            </div>

            {serverError && (
              <div className="flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                <AlertCircle className="h-4 w-4 shrink-0" />
                {serverError}
              </div>
            )}

            <div className="flex gap-3">
              <Button
                variant="outline"
                className="flex-1"
                onClick={() => setStep("form")}
                disabled={isSubmitting}
              >
                Sửa lại
              </Button>
              <Button
                className="flex-1 gap-2 bg-emerald-600 hover:bg-emerald-700"
                onClick={onConfirm}
                isLoading={isSubmitting}
              >
                <CheckCircle2 className="h-4 w-4" />
                Xác nhận
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

// ── Helper ───────────────────────────────────────────────────────────

function SummaryRow({
  label,
  value,
  mono,
  valueClassName,
}: {
  label: string;
  value: string;
  mono?: boolean;
  valueClassName?: string;
}) {
  return (
    <div className="flex justify-between gap-2">
      <span className="text-gray-500">{label}:</span>
      <span
        className={[
          "text-right",
          mono ? "font-mono" : "",
          valueClassName ?? "font-medium text-gray-800",
        ]
          .filter(Boolean)
          .join(" ")}
      >
        {value}
      </span>
    </div>
  );
}
