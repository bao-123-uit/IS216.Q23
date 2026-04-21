"use client";

import { useEffect, useRef, useState } from "react";
import { X, Loader2, CheckCircle2, AlertCircle, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { createPayOSLink, checkPayosPayment } from "@/lib/api/invoices";
import { formatCurrency, formatDate } from "@/lib/formatters";
import type { PayOSLinkResponse } from "@/types";

interface Props {
  invoiceId: string;
  onClose: () => void;
  onPaymentComplete: () => void;
}

type ModalState = "loading" | "ready" | "confirmed" | "error";

const POLL_INTERVAL_MS = 5_000;

export default function PayOSQRModal({
  invoiceId,
  onClose,
  onPaymentComplete,
}: Props) {
  const [state, setState] = useState<ModalState>("loading");
  const [qrData, setQrData] = useState<PayOSLinkResponse | null>(null);
  const [loadError, setLoadError] = useState("");
  const [pollCount, setPollCount] = useState(0);

  // Store initial remainingAmount for comparison during polling
  const initialRemainingRef = useRef<number | null>(null);
  const pollTimerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  // ── Load QR on mount ────────────────────────────────────────────
  useEffect(() => {
    let cancelled = false;
    async function fetchQR() {
      try {
        const data = await createPayOSLink(invoiceId);
        if (!cancelled) {
          setQrData(data);
          setState("ready");
        }
      } catch {
        if (!cancelled) {
          setLoadError("Không thể tạo mã QR. Vui lòng thử lại.");
          setState("error");
        }
      }
    }
    fetchQR();
    return () => {
      cancelled = true;
    };
  }, [invoiceId]);

  // ── Polling ────────────────────────────────────────────────────
  useEffect(() => {
    if (state !== "ready" || !qrData) return;

    const orderCode = qrData.orderCode;

    pollTimerRef.current = setInterval(async () => {
      try {
        // Ask the backend to call PayOS API directly and record payment if confirmed.
        // This works on localhost (where PayOS cannot POST to a webhook URL)
        // as well as in production. The returned invoice reflects the current DB state.
        const invoice = await checkPayosPayment(invoiceId, orderCode);
        setPollCount((c) => c + 1);

        if (invoice.status === "PAID" || invoice.remainingAmount <= 0) {
          clearInterval(pollTimerRef.current!);
          setState("confirmed");
          setTimeout(() => {
            onPaymentComplete();
          }, 1800);
        }
      } catch {
        // silent — keep polling
      }
    }, POLL_INTERVAL_MS);

    return () => {
      if (pollTimerRef.current) clearInterval(pollTimerRef.current);
    };
  }, [state, qrData, invoiceId, onPaymentComplete]);

  // ── Close cleans up ────────────────────────────────────────────
  function handleClose() {
    if (pollTimerRef.current) clearInterval(pollTimerRef.current);
    onClose();
  }

  async function handleRetry() {
    setState("loading");
    setLoadError("");
    try {
      const data = await createPayOSLink(invoiceId);
      setQrData(data);
      initialRemainingRef.current = null;
      setState("ready");
    } catch {
      setLoadError("Không thể tạo mã QR. Vui lòng thử lại.");
      setState("error");
    }
  }

  // ── QR image URL ───────────────────────────────────────────────
  const qrImageUrl = qrData
    ? `https://api.qrserver.com/v1/create-qr-code/?size=300x300&data=${encodeURIComponent(
        qrData.qrCode
      )}`
    : null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      {/* Backdrop */}
      <div
        className="absolute inset-0 bg-black/60 backdrop-blur-sm"
        onClick={handleClose}
      />

      {/* Modal */}
      <div className="relative z-10 w-full max-w-lg rounded-2xl bg-white shadow-2xl overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between bg-gradient-to-r from-rose-500 to-pink-500 px-6 py-4">
          <div>
            <h3 className="text-lg font-bold text-white">
              Thanh toán chuyển khoản
            </h3>
            <p className="text-sm text-rose-100">
              Quét mã QR để thanh toán qua ngân hàng
            </p>
          </div>
          <button
            onClick={handleClose}
            className="rounded-full p-1.5 text-white/80 transition hover:bg-white/20 hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6">
          {/* ── Loading ───────────────────────────────────────── */}
          {state === "loading" && (
            <div className="flex flex-col items-center gap-4 py-10">
              <Loader2 className="h-10 w-10 animate-spin text-rose-500" />
              <p className="text-sm text-gray-500">Đang tạo mã QR thanh toán…</p>
            </div>
          )}

          {/* ── Error ─────────────────────────────────────────── */}
          {state === "error" && (
            <div className="flex flex-col items-center gap-4 py-10">
              <AlertCircle className="h-10 w-10 text-red-400" />
              <p className="text-sm text-red-600">{loadError}</p>
              <Button
                variant="outline"
                className="gap-2"
                onClick={handleRetry}
              >
                <RefreshCw className="h-4 w-4" />
                Thử lại
              </Button>
            </div>
          )}

          {/* ── Confirmed ─────────────────────────────────────── */}
          {state === "confirmed" && (
            <div className="flex flex-col items-center gap-4 py-10">
              <CheckCircle2 className="h-14 w-14 text-green-500" />
              <p className="text-lg font-semibold text-green-700">
                Thanh toán thành công!
              </p>
              <p className="text-sm text-gray-500">
                Đang cập nhật hóa đơn…
              </p>
            </div>
          )}

          {/* ── Ready ─────────────────────────────────────────── */}
          {state === "ready" && qrData && qrImageUrl && (
            <div className="space-y-5">
              {/* QR Code */}
              <div className="flex justify-center">
                <div className="rounded-2xl border-4 border-rose-100 p-3 shadow-inner">
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={qrImageUrl}
                    alt="QR Code thanh toán"
                    width={240}
                    height={240}
                    className="block"
                  />
                </div>
              </div>

              {/* Amount badges */}
              <div className="grid grid-cols-2 gap-3">
                <div className="rounded-lg bg-rose-50 p-3 text-center">
                  <p className="text-xs text-gray-500">Số tiền quét QR</p>
                  <p className="mt-0.5 text-lg font-bold text-rose-600">
                    {formatCurrency(qrData.actualAmount)}
                  </p>
                  <p className="text-xs text-gray-400">(chế độ thử nghiệm)</p>
                </div>
                <div className="rounded-lg bg-gray-50 p-3 text-center">
                  <p className="text-xs text-gray-500">Tổng thực tế</p>
                  <p className="mt-0.5 text-lg font-bold text-gray-800">
                    {formatCurrency(qrData.grandTotal)}
                  </p>
                  {qrData.late && (
                    <p className="text-xs text-orange-500">
                      Bao gồm phạt trễ hạn
                    </p>
                  )}
                </div>
              </div>

              {/* Transfer description */}
              <div className="rounded-lg border border-gray-200 bg-gray-50 p-4 text-sm">
                <p className="mb-2 font-semibold text-gray-700">
                  Thông tin chuyển khoản
                </p>
                <div className="space-y-1.5 text-gray-600">
                  <InfoLine label="Mã hóa đơn" value={qrData.invoiceCode} mono />
                  <InfoLine label="Mã đặt tiệc" value={qrData.bookingCode} mono />
                  <InfoLine
                    label="Đôi uyên ương"
                    value={`${qrData.groomName} & ${qrData.brideName}`}
                  />
                  <InfoLine
                    label="Ngày cưới"
                    value={formatDate(qrData.weddingDate)}
                  />
                  <InfoLine
                    label="Tổng hóa đơn"
                    value={formatCurrency(qrData.totalAmount)}
                  />
                  {qrData.late && (
                    <>
                      <InfoLine
                        label={`Phạt trễ (${qrData.penaltyDays} ngày × ${qrData.penaltyRate}%)`}
                        value={`+ ${formatCurrency(qrData.penaltyAmount)}`}
                        valueClassName="text-red-600"
                      />
                      <InfoLine
                        label="Tổng sau phạt"
                        value={formatCurrency(qrData.grandTotal)}
                        valueClassName="font-semibold text-gray-900"
                      />
                    </>
                  )}
                  <InfoLine
                    label="Nội dung CK"
                    value={qrData.invoiceCode}
                    mono
                    valueClassName="font-semibold text-rose-700"
                  />
                </div>
              </div>

              {/* Polling status */}
              <div className="flex items-center justify-center gap-2 text-xs text-gray-400">
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                <span>
                  Đang chờ xác nhận thanh toán
                  {pollCount > 0 && ` (đã kiểm tra ${pollCount} lần)`}…
                </span>
              </div>

              {/* Checkout URL */}
              <div className="text-center">
                <a
                  href={qrData.checkoutUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-sm text-blue-600 underline hover:text-blue-800"
                >
                  Mở trang thanh toán PayOS
                </a>
              </div>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="border-t border-gray-100 px-6 py-4 text-center">
          <Button variant="outline" onClick={handleClose} className="w-full">
            Đóng
          </Button>
        </div>
      </div>
    </div>
  );
}

// ── Small helper ─────────────────────────────────────────────────────

function InfoLine({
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
      <span className="shrink-0 text-gray-500">{label}:</span>
      <span
        className={[
          "text-right",
          mono ? "font-mono" : "",
          valueClassName ?? "text-gray-800",
        ]
          .filter(Boolean)
          .join(" ")}
      >
        {value}
      </span>
    </div>
  );
}
