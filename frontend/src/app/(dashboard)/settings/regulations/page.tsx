"use client";

import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { AxiosError } from "axios";
import {
  AlertCircle,
  ShieldCheck,
  ShieldOff,
  Percent,
  Save,
  Info,
  CheckCircle2,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import {
  getPenaltySettings,
  updateSettingValue,
} from "@/lib/api/settings";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Card,
  CardContent,
  CardHeader,
  CardTitle,
  CardDescription,
} from "@/components/ui/card";

import type { ApiResponse } from "@/types";

export default function RegulationsPage() {
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const isAdmin = hasRole("ADMIN");

  // ── State ──────────────────────────────────────────────────────────

  const [penaltyRate, setPenaltyRate] = useState("");
  const [rateInitialized, setRateInitialized] = useState(false);
  const [serverError, setServerError] = useState("");
  const [successMessage, setSuccessMessage] = useState("");

  // ── Query ──────────────────────────────────────────────────────────

  const penaltyQuery = useQuery({
    queryKey: ["settings", "penalty"],
    queryFn: getPenaltySettings,
  });

  const penalty = penaltyQuery.data;

  // Sync penaltyRate input from server data (once).
  // DB stores as decimal fraction (0.01 = 1%/day); display as percentage.
  if (penalty && !rateInitialized) {
    setPenaltyRate(
      parseFloat((penalty.penaltyRate * 100).toFixed(4)).toString()
    );
    setRateInitialized(true);
  }

  // ── Mutations ──────────────────────────────────────────────────────

  const toggleMutation = useMutation({
    mutationFn: (enabled: boolean) =>
      updateSettingValue("PENALTY_ENABLED", String(enabled)),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["settings", "penalty"] });
      setServerError("");
      showSuccess(
        penalty?.penaltyEnabled
          ? "Đã tắt quy định phạt trễ hạn."
          : "Đã bật quy định phạt trễ hạn."
      );
    },
    onError: (error) => {
      setSuccessMessage("");
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Cập nhật thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  const rateMutation = useMutation({
    mutationFn: (rate: string) =>
      updateSettingValue("PENALTY_RATE", rate),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["settings", "penalty"] });
      setServerError("");
      showSuccess("Đã cập nhật tỷ lệ phạt trễ hạn.");
    },
    onError: (error) => {
      setSuccessMessage("");
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Cập nhật tỷ lệ phạt thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  // ── Handlers ───────────────────────────────────────────────────────

  function handleToggle() {
    if (!penalty) return;
    setServerError("");
    setSuccessMessage("");
    toggleMutation.mutate(!penalty.penaltyEnabled);
  }

  function handleSaveRate() {
    const rateNum = parseFloat(penaltyRate);
    if (isNaN(rateNum) || rateNum < 0 || rateNum > 100) {
      setServerError("Tỷ lệ phạt phải là số từ 0 đến 100.");
      return;
    }
    setServerError("");
    setSuccessMessage("");
    // Convert percentage → decimal fraction before saving (e.g. 1% → 0.01)
    rateMutation.mutate((rateNum / 100).toString());
  }

  function showSuccess(msg: string) {
    setSuccessMessage(msg);
    setTimeout(() => setSuccessMessage(""), 4000);
  }

  const rateChanged =
    penalty &&
    parseFloat(penaltyRate) !==
      parseFloat((penalty.penaltyRate * 100).toFixed(4));

  // ── Loading ────────────────────────────────────────────────────────

  if (penaltyQuery.isLoading) {
    return (
      <div className="space-y-6">
        <div>
          <div className="h-7 w-56 animate-pulse rounded bg-gray-200" />
          <div className="mt-2 h-4 w-80 animate-pulse rounded bg-gray-100" />
        </div>
        {Array.from({ length: 2 }).map((_, i) => (
          <Card key={i}>
            <CardContent className="p-6 space-y-4">
              <div className="h-5 w-40 animate-pulse rounded bg-gray-200" />
              <div className="h-10 w-full animate-pulse rounded bg-gray-100" />
              <div className="h-4 w-60 animate-pulse rounded bg-gray-100" />
            </CardContent>
          </Card>
        ))}
      </div>
    );
  }

  // ── Error ──────────────────────────────────────────────────────────

  if (penaltyQuery.isError) {
    return (
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Quy định phạt trễ hạn
          </h1>
        </div>
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải cài đặt quy định. Vui lòng thử lại sau.
        </div>
      </div>
    );
  }

  if (!penalty) return null;

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">
          Quy định phạt trễ hạn
        </h1>
        <p className="mt-1 text-sm text-gray-500">
          Thiết lập quy định phạt thanh toán trễ hạn (QD4). Chỉ ADMIN mới có
          thể thay đổi.
        </p>
      </div>

      {/* Success message */}
      {successMessage && (
        <div className="flex items-center gap-2 rounded-lg border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700">
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          {successMessage}
        </div>
      )}

      {/* Server error */}
      {serverError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {serverError}
        </div>
      )}

      {/* ── Toggle bật/tắt phạt trễ ──────────────────────────────── */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            {penalty.penaltyEnabled ? (
              <ShieldCheck className="h-5 w-5 text-green-600" />
            ) : (
              <ShieldOff className="h-5 w-5 text-gray-400" />
            )}
            Tính năng phạt trễ hạn
          </CardTitle>
          <CardDescription>
            Khi bật, hệ thống sẽ tự động tính tiền phạt nếu thanh toán hóa đơn
            sau ngày tổ chức tiệc cưới.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {/* Status display */}
          <div className="flex items-center justify-between rounded-lg border border-gray-200 p-4">
            <div className="flex items-center gap-3">
              <div
                className={cn(
                  "flex h-10 w-10 items-center justify-center rounded-full",
                  penalty.penaltyEnabled ? "bg-green-100" : "bg-gray-100"
                )}
              >
                {penalty.penaltyEnabled ? (
                  <ShieldCheck className="h-5 w-5 text-green-600" />
                ) : (
                  <ShieldOff className="h-5 w-5 text-gray-400" />
                )}
              </div>
              <div>
                <p className="text-sm font-medium text-gray-900">
                  {penalty.penaltyEnabled
                    ? "Đang bật — Phạt trễ hạn được áp dụng"
                    : "Đang tắt — Không phạt trễ hạn"}
                </p>
                <p className="text-xs text-gray-500">
                  {penalty.penaltyEnabled
                    ? `Tỷ lệ phạt hiện tại: ${parseFloat((penalty.penaltyRate * 100).toFixed(4))}% mỗi ngày trễ`
                    : "Hóa đơn sẽ không bị tính tiền phạt khi thanh toán trễ."}
                </p>
              </div>
            </div>
            {isAdmin && (
              <Button
                variant={penalty.penaltyEnabled ? "outline" : "default"}
                className={cn(
                  "gap-2 shrink-0",
                  !penalty.penaltyEnabled &&
                    "bg-green-600 hover:bg-green-700"
                )}
                isLoading={toggleMutation.isPending}
                onClick={handleToggle}
              >
                {penalty.penaltyEnabled ? (
                  <>
                    <ShieldOff className="h-4 w-4" />
                    Tắt phạt trễ
                  </>
                ) : (
                  <>
                    <ShieldCheck className="h-4 w-4" />
                    Bật phạt trễ
                  </>
                )}
              </Button>
            )}
          </div>

          {/* Info box */}
          <div className="flex items-start gap-2 rounded-md border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-800">
            <Info className="mt-0.5 h-4 w-4 shrink-0" />
            <div>
              <p className="font-medium">Quy định phạt trễ hạn (QD4)</p>
              <p className="mt-0.5 text-blue-700">
                Tiền phạt = Số ngày trễ x Tỷ lệ phạt (%) x Tổng tiền hóa đơn.
                Ngày trễ được tính từ ngày tổ chức tiệc đến ngày thanh toán.
              </p>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* ── Tỷ lệ phạt ───────────────────────────────────────────── */}
      <Card
        className={cn(
          !penalty.penaltyEnabled && "opacity-60 pointer-events-none"
        )}
      >
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <Percent className="h-5 w-5 text-amber-600" />
            Tỷ lệ phạt trễ hạn
          </CardTitle>
          <CardDescription>
            Phần trăm tổng tiền hóa đơn bị phạt cho mỗi ngày thanh toán trễ.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex items-end gap-3">
            <div className="flex-1 max-w-xs space-y-2">
              <Label htmlFor="penaltyRate">Tỷ lệ phạt (%/ngày)</Label>
              <div className="relative">
                <Input
                  id="penaltyRate"
                  type="number"
                  step="0.01"
                  min="0"
                  max="100"
                  placeholder="VD: 1"
                  value={penaltyRate}
                  onChange={(e) => {
                    setPenaltyRate(e.target.value);
                    setServerError("");
                  }}
                  disabled={!isAdmin}
                />
                <span className="absolute right-3 top-1/2 -translate-y-1/2 text-sm text-gray-400">
                  %
                </span>
              </div>
            </div>
            {isAdmin && (
              <Button
                className="gap-2 bg-rose-600 hover:bg-rose-700"
                disabled={!rateChanged}
                isLoading={rateMutation.isPending}
                onClick={handleSaveRate}
              >
                <Save className="h-4 w-4" />
                Lưu thay đổi
              </Button>
            )}
          </div>

          {/* Preview */}
          {penalty.penaltyEnabled && (
            <div className="rounded-lg border border-gray-200 bg-gray-50 p-4">
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wider">
                Ví dụ minh họa
              </p>
              <div className="mt-2 space-y-1.5 text-sm text-gray-700">
                <p>
                  Tổng tiền hóa đơn:{" "}
                  <span className="font-semibold">100.000.000 VNĐ</span>
                </p>
                <p>
                  Thanh toán trễ: <span className="font-semibold">3 ngày</span>
                </p>
                <p>
                  Tỷ lệ phạt:{" "}
                  <span className="font-semibold">
                    {penaltyRate || "0"}%
                  </span>
                  /ngày
                </p>
                <div className="border-t border-gray-200 pt-1.5 mt-1.5">
                  <p className="font-semibold text-red-600">
                    Tiền phạt = 3 x {penaltyRate || "0"}% x 100.000.000 ={" "}
                    {(() => {
                      const rate = parseFloat(penaltyRate) || 0;
                      const amount = 3 * (rate / 100) * 100_000_000;
                      return new Intl.NumberFormat("vi-VN", {
                        style: "currency",
                        currency: "VND",
                        maximumFractionDigits: 0,
                      }).format(amount);
                    })()}
                  </p>
                </div>
              </div>
            </div>
          )}

          {!isAdmin && (
            <p className="text-xs text-gray-400">
              Chỉ quản trị viên (ADMIN) mới có thể thay đổi tỷ lệ phạt.
            </p>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
