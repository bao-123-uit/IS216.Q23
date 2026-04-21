"use client";

import { useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { AxiosError } from "axios";
import {
  ArrowLeft,
  AlertCircle,
  Receipt,
  CalendarHeart,
  Users,
  UtensilsCrossed,
  BellRing,
  Info,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { getBookingById } from "@/lib/api/bookings";
import { createInvoice, invoiceExistsByBookingId } from "@/lib/api/invoices";
import { invoiceSchema, type InvoiceFormData } from "@/lib/validations";
import { formatCurrency, formatDate } from "@/lib/formatters";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import {
  Card,
  CardContent,
  CardHeader,
  CardTitle,
  CardDescription,
} from "@/components/ui/card";
import {
  Table,
  TableHeader,
  TableBody,
  TableRow,
  TableHead,
  TableCell,
} from "@/components/ui/table";

import type { ApiResponse } from "@/types";

export default function NewInvoicePage() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const bookingId = searchParams.get("bookingId") ?? "";

  const [serverError, setServerError] = useState("");

  // ── Queries ──────────────────────────────────────────────────────────

  const bookingQuery = useQuery({
    queryKey: ["bookings", bookingId],
    queryFn: () => getBookingById(bookingId),
    enabled: !!bookingId,
  });

  const invoiceExistsQuery = useQuery({
    queryKey: ["invoices", "exists", bookingId],
    queryFn: () => invoiceExistsByBookingId(bookingId),
    enabled: !!bookingId,
  });

  const booking = bookingQuery.data;
  const invoiceExists = invoiceExistsQuery.data === true;

  // ── Form ─────────────────────────────────────────────────────────────

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors },
  } = useForm<InvoiceFormData>({
    resolver: zodResolver(invoiceSchema),
    defaultValues: {
      bookingId,
      paymentDate: new Date().toISOString().split("T")[0],
    },
  });

  const paymentDate = watch("paymentDate");

  // ── Mutation ─────────────────────────────────────────────────────────

  const createMutation = useMutation({
    mutationFn: (data: InvoiceFormData) => createInvoice(data),
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ["invoices"] });
      queryClient.invalidateQueries({
        queryKey: ["invoices", "exists", bookingId],
      });
      router.push(`/invoices/${created.id}`);
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Lập hóa đơn thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  // ── Handlers ─────────────────────────────────────────────────────────

  function onSubmit(data: InvoiceFormData) {
    setServerError("");
    createMutation.mutate(data);
  }

  // ── Penalty preview ──────────────────────────────────────────────────

  const penaltyInfo = (() => {
    if (!booking || !paymentDate) return null;
    const wedding = new Date(booking.weddingDate);
    const payment = new Date(paymentDate);
    const diffTime = payment.getTime() - wedding.getTime();
    const diffDays = Math.ceil(diffTime / (1000 * 60 * 60 * 24));
    return diffDays > 0 ? diffDays : 0;
  })();

  // ── No bookingId ─────────────────────────────────────────────────────

  if (!bookingId) {
    return (
      <div className="mx-auto max-w-3xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href="/invoices">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Lập hóa đơn</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-gray-200 bg-white py-16">
          <Receipt className="h-12 w-12 text-gray-300" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">
            Thiếu thông tin đặt tiệc
          </h3>
          <p className="mt-1 text-sm text-gray-500">
            Vui lòng lập hóa đơn từ trang chi tiết đặt tiệc.
          </p>
          <Link href="/bookings" className="mt-4">
            <Button variant="outline">Đến trang tra cứu tiệc</Button>
          </Link>
        </div>
      </div>
    );
  }

  // ── Loading ──────────────────────────────────────────────────────────

  if (bookingQuery.isLoading) {
    return (
      <div className="mx-auto max-w-3xl space-y-6">
        <div className="flex items-center gap-4">
          <div className="h-10 w-10 animate-pulse rounded-md bg-gray-200" />
          <div className="space-y-2">
            <div className="h-6 w-48 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-32 animate-pulse rounded bg-gray-100" />
          </div>
        </div>
        {Array.from({ length: 3 }).map((_, i) => (
          <Card key={i}>
            <CardContent className="p-6 space-y-4">
              <div className="h-5 w-40 animate-pulse rounded bg-gray-200" />
              <div className="h-20 w-full animate-pulse rounded bg-gray-100" />
            </CardContent>
          </Card>
        ))}
      </div>
    );
  }

  // ── Not found / Error ────────────────────────────────────────────────

  if (bookingQuery.isError || !booking) {
    return (
      <div className="mx-auto max-w-3xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href="/invoices">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Lập hóa đơn</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-gray-200 bg-white py-16">
          <CalendarHeart className="h-12 w-12 text-gray-300" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">
            Không tìm thấy đặt tiệc
          </h3>
          <p className="mt-1 text-sm text-gray-500">
            Đặt tiệc không tồn tại hoặc đã bị xóa.
          </p>
          <Link href="/bookings" className="mt-4">
            <Button variant="outline">Quay lại tra cứu</Button>
          </Link>
        </div>
      </div>
    );
  }

  // ── Invoice already exists ───────────────────────────────────────────

  if (invoiceExists) {
    return (
      <div className="mx-auto max-w-3xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href={`/bookings/${bookingId}`}>
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Lập hóa đơn</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-yellow-200 bg-yellow-50 py-16">
          <Receipt className="h-12 w-12 text-yellow-400" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">
            Đặt tiệc này đã có hóa đơn
          </h3>
          <p className="mt-1 text-sm text-gray-500">
            Hóa đơn đã được lập cho đặt tiệc{" "}
            <span className="font-medium">{booking.code}</span>.
          </p>
          <Link href={`/bookings/${bookingId}`} className="mt-4">
            <Button variant="outline">Quay lại chi tiết đặt tiệc</Button>
          </Link>
        </div>
      </div>
    );
  }

  // ── Invalid booking status ───────────────────────────────────────────

  const canCreateInvoice =
    booking.status === "CONFIRMED" || booking.status === "COMPLETED";

  if (!canCreateInvoice) {
    return (
      <div className="mx-auto max-w-3xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href={`/bookings/${bookingId}`}>
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Lập hóa đơn</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-red-200 bg-red-50 py-16">
          <AlertCircle className="h-12 w-12 text-red-300" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">
            Không thể lập hóa đơn
          </h3>
          <p className="mt-1 text-sm text-gray-500">
            Chỉ có thể lập hóa đơn cho đặt tiệc ở trạng thái{" "}
            <span className="font-medium">Đã xác nhận</span> hoặc{" "}
            <span className="font-medium">Hoàn thành</span>.
          </p>
          <Link href={`/bookings/${bookingId}`} className="mt-4">
            <Button variant="outline">Quay lại chi tiết đặt tiệc</Button>
          </Link>
        </div>
      </div>
    );
  }

  // ── Render ───────────────────────────────────────────────────────────

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      {/* Header */}
      <div className="flex items-center gap-4">
        <Link href={`/bookings/${bookingId}`}>
          <Button variant="ghost" size="icon">
            <ArrowLeft className="h-5 w-5" />
          </Button>
        </Link>
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Lập hóa đơn</h1>
          <p className="mt-1 text-sm text-gray-500">
            Lập hóa đơn thanh toán cho đặt tiệc{" "}
            <span className="font-mono font-medium">{booking.code}</span>
          </p>
        </div>
      </div>

      {/* Server error */}
      {serverError && (
        <div className="flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {serverError}
        </div>
      )}

      {/* Booking summary */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <CalendarHeart className="h-5 w-5 text-rose-500" />
            Thông tin đặt tiệc
          </CardTitle>
          <CardDescription>
            Mã đặt tiệc: {booking.code} — {booking.statusDisplayName}
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="grid gap-4 sm:grid-cols-2">
            <InfoItem
              label="Cô dâu & Chú rể"
              value={booking.coupleDisplayName}
            />
            <InfoItem label="Số điện thoại" value={booking.phone} />
            <InfoItem label="Sảnh" value={`${booking.hallName} (${booking.hallTypeName})`} />
            <InfoItem
              label="Ngày tiệc"
              value={`${formatDate(booking.weddingDate)} — ${booking.shiftDisplayName}`}
            />
            <InfoItem
              label="Số bàn"
              value={
                booking.reserveTables > 0
                  ? `${booking.tableCount} bàn (+${booking.reserveTables} dự trữ)`
                  : `${booking.tableCount} bàn`
              }
            />
            <InfoItem
              label="Đơn giá bàn"
              value={formatCurrency(booking.tablePrice)}
            />
          </div>
        </CardContent>
      </Card>

      {/* Food items */}
      {booking.foods.length > 0 && (
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base">
              <UtensilsCrossed className="h-4 w-4 text-orange-500" />
              Thực đơn ({booking.foods.length} món)
            </CardTitle>
          </CardHeader>
          <CardContent className="p-0">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Món ăn</TableHead>
                  <TableHead className="text-right">Đơn giá</TableHead>
                  <TableHead className="text-center">SL</TableHead>
                  <TableHead className="text-right">Thành tiền</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {booking.foods.map((f) => (
                  <TableRow key={f.id}>
                    <TableCell className="text-sm">{f.foodName}</TableCell>
                    <TableCell className="text-right text-sm">
                      {formatCurrency(f.unitPrice)}
                    </TableCell>
                    <TableCell className="text-center text-sm">
                      {f.quantity}
                    </TableCell>
                    <TableCell className="text-right text-sm font-medium">
                      {formatCurrency(f.amount)}
                    </TableCell>
                  </TableRow>
                ))}
                <TableRow className="bg-gray-50">
                  <TableCell
                    colSpan={3}
                    className="text-right text-sm font-medium"
                  >
                    Tổng thực đơn
                  </TableCell>
                  <TableCell className="text-right text-sm font-semibold">
                    {formatCurrency(booking.foodAmount)}
                  </TableCell>
                </TableRow>
              </TableBody>
            </Table>
          </CardContent>
        </Card>
      )}

      {/* Service items */}
      {booking.services.length > 0 && (
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base">
              <BellRing className="h-4 w-4 text-blue-500" />
              Dịch vụ ({booking.services.length} dịch vụ)
            </CardTitle>
          </CardHeader>
          <CardContent className="p-0">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Dịch vụ</TableHead>
                  <TableHead className="text-right">Đơn giá</TableHead>
                  <TableHead className="text-center">SL</TableHead>
                  <TableHead className="text-right">Thành tiền</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {booking.services.map((s) => (
                  <TableRow key={s.id}>
                    <TableCell className="text-sm">{s.serviceName}</TableCell>
                    <TableCell className="text-right text-sm">
                      {formatCurrency(s.unitPrice)}
                    </TableCell>
                    <TableCell className="text-center text-sm">
                      {s.quantity}
                    </TableCell>
                    <TableCell className="text-right text-sm font-medium">
                      {formatCurrency(s.amount)}
                    </TableCell>
                  </TableRow>
                ))}
                <TableRow className="bg-gray-50">
                  <TableCell
                    colSpan={3}
                    className="text-right text-sm font-medium"
                  >
                    Tổng dịch vụ
                  </TableCell>
                  <TableCell className="text-right text-sm font-semibold">
                    {formatCurrency(booking.serviceAmount)}
                  </TableCell>
                </TableRow>
              </TableBody>
            </Table>
          </CardContent>
        </Card>
      )}

      {/* Cost summary + Payment date form */}
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
        <input type="hidden" {...register("bookingId")} />

        {/* Payment date */}
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Receipt className="h-5 w-5 text-green-600" />
              Thông tin hóa đơn
            </CardTitle>
            <CardDescription>
              Chọn ngày thanh toán để tính tiền phạt (nếu có).
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="paymentDate" required>
                Ngày thanh toán
              </Label>
              <Input
                id="paymentDate"
                type="date"
                error={errors.paymentDate?.message}
                {...register("paymentDate")}
              />
            </div>

            {penaltyInfo !== null && penaltyInfo > 0 && (
              <div className="flex items-start gap-2 rounded-md border border-yellow-200 bg-yellow-50 px-4 py-3 text-sm text-yellow-800">
                <Info className="mt-0.5 h-4 w-4 shrink-0" />
                <div>
                  <p className="font-medium">Thanh toán trễ hạn</p>
                  <p className="mt-0.5 text-yellow-700">
                    Ngày thanh toán trễ {penaltyInfo} ngày so với ngày tiệc (
                    {formatDate(booking.weddingDate)}). Tiền phạt sẽ được tính
                    tự động theo quy định.
                  </p>
                </div>
              </div>
            )}
          </CardContent>
        </Card>

        {/* Cost breakdown */}
        <Card>
          <CardHeader>
            <CardTitle>Tổng hợp chi phí</CardTitle>
          </CardHeader>
          <CardContent>
            <dl className="space-y-3">
              <CostRow
                label={`Tiền bàn (${booking.tableCount + booking.reserveTables} bàn × ${formatCurrency(booking.tablePrice)})`}
                value={formatCurrency(booking.tableAmount)}
              />
              {booking.foodAmount > 0 && (
                <CostRow
                  label={`Tiền thực đơn (${booking.foods.length} món)`}
                  value={formatCurrency(booking.foodAmount)}
                />
              )}
              {booking.serviceAmount > 0 && (
                <CostRow
                  label={`Tiền dịch vụ (${booking.services.length} dịch vụ)`}
                  value={formatCurrency(booking.serviceAmount)}
                />
              )}
              <div className="border-t border-gray-200 pt-3">
                <CostRow
                  label="Tổng cộng"
                  value={formatCurrency(booking.totalAmount)}
                  bold
                />
              </div>
              {booking.depositAmount > 0 && (
                <CostRow
                  label="Tiền đặt cọc"
                  value={`-${formatCurrency(booking.depositAmount)}`}
                  className="text-green-600"
                />
              )}
              {penaltyInfo !== null && penaltyInfo > 0 && (
                <CostRow
                  label={`Tiền phạt trễ hạn (${penaltyInfo} ngày)`}
                  value="Tính theo quy định"
                  className="text-yellow-600 italic"
                />
              )}
              <div className="border-t border-gray-200 pt-3">
                <CostRow
                  label="Còn lại (ước tính)"
                  value={formatCurrency(booking.remainingAmount)}
                  bold
                  className="text-rose-600"
                />
              </div>
            </dl>

            <p className="mt-4 text-xs text-gray-400">
              * Số tiền còn lại và tiền phạt chính xác sẽ được hệ thống tính
              toán khi lập hóa đơn.
            </p>
          </CardContent>
        </Card>

        {/* Actions */}
        <div className="flex justify-end gap-3">
          <Link href={`/bookings/${bookingId}`}>
            <Button type="button" variant="outline">
              Hủy
            </Button>
          </Link>
          <Button
            type="submit"
            className="gap-2 bg-rose-600 hover:bg-rose-700"
            isLoading={createMutation.isPending}
          >
            <Receipt className="h-4 w-4" />
            Lập hóa đơn
          </Button>
        </div>
      </form>
    </div>
  );
}

// ── Helper components ────────────────────────────────────────────────

function InfoItem({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <p className="text-xs font-medium text-gray-500">{label}</p>
      <p className="mt-0.5 text-sm font-medium text-gray-900">{value}</p>
    </div>
  );
}

function CostRow({
  label,
  value,
  bold = false,
  className,
}: {
  label: string;
  value: string;
  bold?: boolean;
  className?: string;
}) {
  return (
    <div
      className={cn(
        "flex items-center justify-between text-sm",
        bold && "font-semibold",
        className
      )}
    >
      <dt className={cn("text-gray-600", bold && "text-gray-900")}>{label}</dt>
      <dd className={cn("font-medium", bold && "text-base")}>{value}</dd>
    </div>
  );
}
