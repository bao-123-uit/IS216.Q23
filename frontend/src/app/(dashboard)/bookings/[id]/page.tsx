"use client";

import { useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { AxiosError } from "axios";
import {
  ArrowLeft,
  CalendarHeart,
  AlertCircle,
  Phone,
  Building2,
  CalendarDays,
  Users,
  Receipt,
  Ban,
  FileText,
  CheckCircle,
  Pencil,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { getBookingById, confirmBooking, cancelBooking } from "@/lib/api/bookings";
import { invoiceExistsByBookingId } from "@/lib/api/invoices";
import { formatCurrency, formatDate } from "@/lib/formatters";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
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
import type { ApiResponse, BookingStatus } from "@/types";

const statusStyles: Record<BookingStatus, string> = {
  PENDING: "bg-yellow-100 text-yellow-700",
  CONFIRMED: "bg-blue-100 text-blue-700",
  COMPLETED: "bg-green-100 text-green-700",
  CANCELLED: "bg-gray-100 text-gray-500",
};

export default function BookingDetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const canManage = hasRole(["ADMIN", "MANAGER"]);
  const [cancelConfirm, setCancelConfirm] = useState(false);
  const [confirmDialog, setConfirmDialog] = useState(false);
  const [serverError, setServerError] = useState("");

  // ── Queries ────────────────────────────────────────────────────────

  const bookingQuery = useQuery({
    queryKey: ["bookings", id],
    queryFn: () => getBookingById(id),
  });

  const invoiceExistsQuery = useQuery({
    queryKey: ["invoices", "exists", id],
    queryFn: () => invoiceExistsByBookingId(id),
    enabled: !!bookingQuery.data,
  });

  const booking = bookingQuery.data;
  const invoiceExists = invoiceExistsQuery.data ?? false;

  // ── Mutations ──────────────────────────────────────────────────────

  const confirmMutation = useMutation({
    mutationFn: () => confirmBooking(id),
    onSuccess: (updated) => {
      queryClient.setQueryData(["bookings", id], updated);
      queryClient.invalidateQueries({ queryKey: ["bookings"] });
      setConfirmDialog(false);
      setServerError("");
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Xác nhận đặt tiệc thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
      setConfirmDialog(false);
    },
  });

  const cancelMutation = useMutation({
    mutationFn: () => cancelBooking(id),
    onSuccess: (updated) => {
      queryClient.setQueryData(["bookings", id], updated);
      queryClient.invalidateQueries({ queryKey: ["bookings"] });
      setCancelConfirm(false);
      setServerError("");
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Hủy đặt tiệc thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
      setCancelConfirm(false);
    },
  });

  // ── Loading ────────────────────────────────────────────────────────

  if (bookingQuery.isLoading) {
    return (
      <div className="mx-auto max-w-4xl space-y-6">
        <div className="flex items-center gap-4">
          <div className="h-10 w-10 animate-pulse rounded-md bg-gray-200" />
          <div className="space-y-2">
            <div className="h-6 w-56 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-32 animate-pulse rounded bg-gray-100" />
          </div>
        </div>
        {Array.from({ length: 3 }).map((_, i) => (
          <Card key={i}>
            <CardContent className="p-6 space-y-3">
              <div className="h-5 w-32 animate-pulse rounded bg-gray-200" />
              <div className="h-4 w-full animate-pulse rounded bg-gray-100" />
              <div className="h-4 w-3/4 animate-pulse rounded bg-gray-100" />
            </CardContent>
          </Card>
        ))}
      </div>
    );
  }

  // ── Not found ──────────────────────────────────────────────────────

  if (bookingQuery.isError || !booking) {
    return (
      <div className="mx-auto max-w-4xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href="/bookings">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Chi tiết tiệc</h1>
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
            <Button variant="outline">Quay lại danh sách</Button>
          </Link>
        </div>
      </div>
    );
  }

  const canEdit =
    canManage &&
    (booking.status === "PENDING" || booking.status === "CONFIRMED");

  const canConfirm = canManage && booking.status === "PENDING";

  const canCancel =
    canManage &&
    (booking.status === "PENDING" || booking.status === "CONFIRMED");

  const canCreateInvoice =
    canManage &&
    !invoiceExists &&
    (booking.status === "CONFIRMED" || booking.status === "COMPLETED");

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-4">
          <Link href="/bookings">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-2xl font-bold text-gray-900">
                {booking.coupleDisplayName}
              </h1>
              <Badge className={statusStyles[booking.status]}>
                {booking.statusDisplayName}
              </Badge>
            </div>
            <p className="mt-1 text-sm text-gray-500">
              Mã: {booking.code} &middot; {booking.weddingDateTimeDisplay}
            </p>
          </div>
        </div>
        <div className="flex gap-2 pl-14 sm:pl-0">
          {canEdit && (
            <Link href={`/bookings/${id}/edit`}>
              <Button variant="outline" className="gap-2">
                <Pencil className="h-4 w-4" />
                Chỉnh sửa
              </Button>
            </Link>
          )}
          {canCreateInvoice && (
            <Link href={`/invoices/new?bookingId=${booking.id}`}>
              <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                <Receipt className="h-4 w-4" />
                Lập hóa đơn
              </Button>
            </Link>
          )}
          {invoiceExists && (
            <Link href={`/invoices/new?bookingId=${booking.id}`}>
              <Button variant="outline" className="gap-2">
                <FileText className="h-4 w-4" />
                Xem hóa đơn
              </Button>
            </Link>
          )}
          {canConfirm && (
            <Button
              className="gap-2 bg-blue-600 hover:bg-blue-700"
              onClick={() => setConfirmDialog(true)}
            >
              <CheckCircle className="h-4 w-4" />
              Xác nhận tiệc
            </Button>
          )}
          {canCancel && (
            <Button
              variant="outline"
              className="gap-2 text-red-600 hover:bg-red-50 hover:text-red-700"
              onClick={() => setCancelConfirm(true)}
            >
              <Ban className="h-4 w-4" />
              Hủy tiệc
            </Button>
          )}
        </div>
      </div>

      {serverError && (
        <div className="flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {serverError}
        </div>
      )}

      {/* ── Summary cards ─────────────────────────────────────────── */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <MiniCard
          icon={<Phone className="h-4 w-4 text-gray-500" />}
          label="Liên hệ"
          value={booking.phone}
        />
        <MiniCard
          icon={<Building2 className="h-4 w-4 text-gray-500" />}
          label="Sảnh tiệc"
          value={`${booking.hallName} (${booking.hallTypeName})`}
        />
        <MiniCard
          icon={<CalendarDays className="h-4 w-4 text-gray-500" />}
          label="Ngày tiệc"
          value={`${formatDate(booking.weddingDate)} — ${booking.shiftDisplayName}`}
        />
        <MiniCard
          icon={<Users className="h-4 w-4 text-gray-500" />}
          label="Số bàn"
          value={
            booking.reserveTables > 0
              ? `${booking.tableCount} + ${booking.reserveTables} dự trữ`
              : `${booking.tableCount} bàn`
          }
        />
      </div>

      {/* ── Chi tiết tiệc ────────────────────────────────────────── */}
      <Card>
        <CardHeader>
          <CardTitle>Thông tin tiệc</CardTitle>
        </CardHeader>
        <CardContent>
          <dl className="grid gap-x-8 gap-y-3 sm:grid-cols-2">
            <DetailItem label="Chú rể" value={booking.groomName} />
            <DetailItem label="Cô dâu" value={booking.brideName} />
            <DetailItem label="Số điện thoại" value={booking.phone} />
            <DetailItem
              label="Sảnh"
              value={`${booking.hallName} — ${booking.hallTypeName} (${booking.hallTypeCode})`}
            />
            <DetailItem
              label="Ngày đãi tiệc"
              value={formatDate(booking.weddingDate)}
            />
            <DetailItem label="Ca tiệc" value={booking.shiftDisplayName} />
            <DetailItem
              label="Số bàn chính"
              value={`${booking.tableCount} bàn`}
            />
            <DetailItem
              label="Bàn dự trữ"
              value={`${booking.reserveTables} bàn`}
            />
            <DetailItem
              label="Đơn giá bàn"
              value={formatCurrency(booking.tablePrice)}
            />
            <DetailItem
              label="Tiền đặt cọc"
              value={formatCurrency(booking.depositAmount)}
            />
            {booking.notes && (
              <div className="sm:col-span-2">
                <DetailItem label="Ghi chú" value={booking.notes} />
              </div>
            )}
            <DetailItem
              label="Ngày tạo"
              value={new Date(booking.createdAt).toLocaleString("vi-VN")}
            />
            <DetailItem
              label="Cập nhật"
              value={new Date(booking.updatedAt).toLocaleString("vi-VN")}
            />
          </dl>
        </CardContent>
      </Card>

      {/* ── Thực đơn ─────────────────────────────────────────────── */}
      <Card>
        <CardHeader>
          <CardTitle>
            Thực đơn{" "}
            <span className="text-sm font-normal text-gray-400">
              ({booking.foods.length} món)
            </span>
          </CardTitle>
        </CardHeader>
        <CardContent className="p-0">
          {booking.foods.length > 0 ? (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="w-12">#</TableHead>
                  <TableHead>Mã</TableHead>
                  <TableHead>Tên món</TableHead>
                  <TableHead className="text-right">Đơn giá</TableHead>
                  <TableHead className="text-center">SL</TableHead>
                  <TableHead className="text-right">Thành tiền</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {booking.foods.map((f, idx) => (
                  <TableRow key={f.id}>
                    <TableCell className="text-gray-500">{idx + 1}</TableCell>
                    <TableCell>
                      <span className="font-mono text-xs text-gray-500">
                        {f.foodCode}
                      </span>
                    </TableCell>
                    <TableCell className="font-medium">{f.foodName}</TableCell>
                    <TableCell className="text-right">
                      {formatCurrency(f.unitPrice)}
                    </TableCell>
                    <TableCell className="text-center">{f.quantity}</TableCell>
                    <TableCell className="text-right font-medium">
                      {formatCurrency(f.amount)}
                    </TableCell>
                  </TableRow>
                ))}
                <TableRow className="bg-gray-50 font-semibold">
                  <TableCell colSpan={5} className="text-right">
                    Tổng thực đơn
                  </TableCell>
                  <TableCell className="text-right">
                    {formatCurrency(booking.foodAmount)}
                  </TableCell>
                </TableRow>
              </TableBody>
            </Table>
          ) : (
            <p className="px-6 py-8 text-center text-sm text-gray-400">
              Không có món ăn nào.
            </p>
          )}
        </CardContent>
      </Card>

      {/* ── Dịch vụ ──────────────────────────────────────────────── */}
      <Card>
        <CardHeader>
          <CardTitle>
            Dịch vụ{" "}
            <span className="text-sm font-normal text-gray-400">
              ({booking.services.length} dịch vụ)
            </span>
          </CardTitle>
        </CardHeader>
        <CardContent className="p-0">
          {booking.services.length > 0 ? (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="w-12">#</TableHead>
                  <TableHead>Mã</TableHead>
                  <TableHead>Tên dịch vụ</TableHead>
                  <TableHead className="text-right">Đơn giá</TableHead>
                  <TableHead className="text-center">SL</TableHead>
                  <TableHead className="text-right">Thành tiền</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {booking.services.map((s, idx) => (
                  <TableRow key={s.id}>
                    <TableCell className="text-gray-500">{idx + 1}</TableCell>
                    <TableCell>
                      <span className="font-mono text-xs text-gray-500">
                        {s.serviceCode}
                      </span>
                    </TableCell>
                    <TableCell className="font-medium">
                      {s.serviceName}
                    </TableCell>
                    <TableCell className="text-right">
                      {formatCurrency(s.unitPrice)}
                    </TableCell>
                    <TableCell className="text-center">{s.quantity}</TableCell>
                    <TableCell className="text-right font-medium">
                      {formatCurrency(s.amount)}
                    </TableCell>
                  </TableRow>
                ))}
                <TableRow className="bg-gray-50 font-semibold">
                  <TableCell colSpan={5} className="text-right">
                    Tổng dịch vụ
                  </TableCell>
                  <TableCell className="text-right">
                    {formatCurrency(booking.serviceAmount)}
                  </TableCell>
                </TableRow>
              </TableBody>
            </Table>
          ) : (
            <p className="px-6 py-8 text-center text-sm text-gray-400">
              Không có dịch vụ nào.
            </p>
          )}
        </CardContent>
      </Card>

      {/* ── Tổng kết chi phí ──────────────────────────────────────── */}
      <Card>
        <CardHeader>
          <CardTitle>Tổng kết chi phí</CardTitle>
        </CardHeader>
        <CardContent>
          <dl className="space-y-2 text-sm">
            <SummaryRow
              label={`Tiền bàn (${booking.totalTables} bàn x ${formatCurrency(booking.tablePrice)})`}
              value={formatCurrency(booking.tableAmount)}
            />
            <SummaryRow
              label="Tiền thực đơn"
              value={formatCurrency(booking.foodAmount)}
            />
            <SummaryRow
              label="Tiền dịch vụ"
              value={formatCurrency(booking.serviceAmount)}
            />
            <div className="border-t border-gray-200 pt-2">
              <SummaryRow
                label="Tổng cộng"
                value={formatCurrency(booking.totalAmount)}
                bold
              />
            </div>
            <SummaryRow
              label="Tiền đặt cọc"
              value={`- ${formatCurrency(booking.depositAmount)}`}
              className="text-green-600"
            />
            <div className="border-t border-gray-200 pt-2">
              <SummaryRow
                label="Còn lại"
                value={formatCurrency(booking.remainingAmount)}
                bold
                className="text-rose-600"
              />
            </div>
          </dl>
        </CardContent>
      </Card>

      {/* ── Confirm dialog ────────────────────────────────────────── */}
      {confirmDialog && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setConfirmDialog(false)}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">
              Xác nhận tiệc cưới
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xác nhận tiệc cưới của{" "}
              <span className="font-semibold">
                {booking.coupleDisplayName}
              </span>{" "}
              vào ngày {formatDate(booking.weddingDate)}?
            </p>

            {confirmMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xác nhận thất bại. Vui lòng thử lại.
              </div>
            )}

            <div className="mt-5 flex justify-end gap-3">
              <Button
                variant="outline"
                onClick={() => {
                  setConfirmDialog(false);
                  confirmMutation.reset();
                }}
              >
                Quay lại
              </Button>
              <Button
                className="bg-blue-600 hover:bg-blue-700"
                isLoading={confirmMutation.isPending}
                onClick={() => confirmMutation.mutate()}
              >
                Xác nhận
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* ── Cancel confirmation dialog ────────────────────────────── */}
      {cancelConfirm && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setCancelConfirm(false)}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">
              Xác nhận hủy tiệc
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn hủy tiệc cưới của{" "}
              <span className="font-semibold">
                {booking.coupleDisplayName}
              </span>{" "}
              vào ngày {formatDate(booking.weddingDate)}? Hành động này không
              thể hoàn tác.
            </p>

            {cancelMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Hủy tiệc thất bại. Vui lòng thử lại.
              </div>
            )}

            <div className="mt-5 flex justify-end gap-3">
              <Button
                variant="outline"
                onClick={() => {
                  setCancelConfirm(false);
                  cancelMutation.reset();
                }}
              >
                Quay lại
              </Button>
              <Button
                variant="destructive"
                isLoading={cancelMutation.isPending}
                onClick={() => cancelMutation.mutate()}
              >
                Hủy tiệc
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

// ── Helper components ───────────────────────────────────────────────

function MiniCard({
  icon,
  label,
  value,
}: {
  icon: React.ReactNode;
  label: string;
  value: string;
}) {
  return (
    <div className="flex items-center gap-3 rounded-lg border border-gray-200 bg-white px-4 py-3">
      {icon}
      <div className="min-w-0">
        <p className="text-xs text-gray-500">{label}</p>
        <p className="truncate text-sm font-medium text-gray-900">{value}</p>
      </div>
    </div>
  );
}

function DetailItem({
  label,
  value,
}: {
  label: string;
  value: React.ReactNode;
}) {
  return (
    <div className="flex flex-col gap-0.5">
      <dt className="text-xs text-gray-500">{label}</dt>
      <dd className="text-sm font-medium text-gray-900">{value}</dd>
    </div>
  );
}

function SummaryRow({
  label,
  value,
  bold,
  className,
}: {
  label: string;
  value: string;
  bold?: boolean;
  className?: string;
}) {
  return (
    <div className={cn("flex justify-between", className)}>
      <dt className={bold ? "text-base font-semibold text-gray-900" : "text-gray-500"}>
        {label}
      </dt>
      <dd className={bold ? "text-base font-bold" : "font-medium"}>
        {value}
      </dd>
    </div>
  );
}
