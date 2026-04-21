"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import {
  Receipt,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  FilterX,
  Eye,
  Sparkles,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { searchInvoices } from "@/lib/api/invoices";
import { formatCurrency, formatDate } from "@/lib/formatters";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { FilterCalendarPicker } from "@/components/ui/filter-calendar-picker";
import { Card, CardContent } from "@/components/ui/card";
import {
  Table,
  TableHeader,
  TableBody,
  TableRow,
  TableHead,
  TableCell,
} from "@/components/ui/table";
import GoatAIInvoiceAlertsDrawer from "@/components/bookings/GoatAIInvoiceAlertsDrawer";

import type { InvoiceStatus } from "@/types";
import type { InvoiceSearchParams } from "@/lib/api/invoices";

const PAGE_SIZE = 10;

const STATUS_OPTIONS: { value: InvoiceStatus | ""; label: string }[] = [
  { value: "", label: "Tất cả trạng thái" },
  { value: "UNPAID", label: "Chưa thanh toán" },
  { value: "PARTIAL", label: "Thanh toán một phần" },
  { value: "PAID", label: "Đã thanh toán" },
];

const statusStyles: Record<InvoiceStatus, string> = {
  UNPAID: "bg-red-100 text-red-700",
  PARTIAL: "bg-yellow-100 text-yellow-700",
  PAID: "bg-green-100 text-green-700",
};

export default function InvoicesPage() {
  const router = useRouter();
  const { hasRole } = useAuth();

  const [aiOpen, setAiOpen] = useState(false);

  // ── Filters ────────────────────────────────────────────────────────

  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<InvoiceStatus | "">("");
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");

  const searchParams: InvoiceSearchParams = {
    status: status || undefined,
    startDate: startDate || undefined,
    endDate: endDate || undefined,
    page,
    size: PAGE_SIZE,
  };

  const hasFilters = !!(status || startDate || endDate);

  // ── Query ──────────────────────────────────────────────────────────

  const invoicesQuery = useQuery({
    queryKey: ["invoices", searchParams],
    queryFn: () => searchInvoices(searchParams),
  });

  const invoices = invoicesQuery.data;

  // ── Handlers ───────────────────────────────────────────────────────

  function clearFilters() {
    setStatus("");
    setStartDate("");
    setEndDate("");
    setPage(0);
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Danh sách hóa đơn
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Quản lý hóa đơn thanh toán tiệc cưới.
          </p>
        </div>
        {hasRole(["ADMIN", "MANAGER"]) && (
          <Button
            variant="outline"
            size="sm"
            className="gap-2 shrink-0 border-red-200 text-red-700 hover:bg-red-50"
            onClick={() => setAiOpen(true)}
          >
            <Sparkles className="h-4 w-4" />
            <span className="hidden sm:inline">Kiểm toán AI</span>
          </Button>
        )}
      </div>

      {/* Filters */}
      <Card>
        <CardContent className="p-4">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
            <div className="space-y-1 flex-1">
              <label className="text-xs font-medium text-gray-500">
                Từ ngày
              </label>
              <FilterCalendarPicker
                value={startDate}
                placeholder="Ấn để chọn ngày..."
                onChange={(v) => { setStartDate(v); setPage(0); }}
              />
            </div>
            <div className="space-y-1 flex-1">
              <label className="text-xs font-medium text-gray-500">
                Đến ngày
              </label>
              <FilterCalendarPicker
                value={endDate}
                placeholder="Ấn để chọn ngày..."
                onChange={(v) => { setEndDate(v); setPage(0); }}
              />
            </div>
            <div className="space-y-1 flex-1">
              <label className="text-xs font-medium text-gray-500">
                Trạng thái
              </label>
              <select
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value as InvoiceStatus | "");
                  setPage(0);
                }}
                className="flex h-10 w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
              >
                {STATUS_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
            </div>
            {hasFilters && (
              <Button
                variant="ghost"
                size="sm"
                className="gap-1 text-gray-500 shrink-0"
                onClick={clearFilters}
              >
                <FilterX className="h-4 w-4" />
                Xóa lọc
              </Button>
            )}
          </div>
        </CardContent>
      </Card>

      {/* Error */}
      {invoicesQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải danh sách hóa đơn. Vui lòng thử lại sau.
        </div>
      )}

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {invoicesQuery.isLoading ? (
            <TableSkeleton />
          ) : invoices && invoices.content.length > 0 ? (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-12">#</TableHead>
                    <TableHead>Mã hóa đơn</TableHead>
                    <TableHead>Cô dâu &amp; Chú rể</TableHead>
                    <TableHead>Ngày tiệc</TableHead>
                    <TableHead>Sảnh</TableHead>
                    <TableHead className="text-right">Tổng tiền</TableHead>
                    <TableHead className="text-right">Còn lại</TableHead>
                    <TableHead className="text-center">Trạng thái</TableHead>
                    <TableHead className="w-12" />
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {invoices.content.map((inv, idx) => (
                    <TableRow key={inv.id}>
                      <TableCell className="text-gray-500">
                        {page * PAGE_SIZE + idx + 1}
                      </TableCell>
                      <TableCell>
                        <Link
                          href={`/invoices/${inv.id}`}
                          className="font-mono text-sm font-medium text-gray-900 hover:text-rose-600 hover:underline"
                        >
                          {inv.invoiceCode}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <div>
                          <span className="text-sm font-medium text-gray-900">
                            {inv.groomName} &amp; {inv.brideName}
                          </span>
                          <p className="text-xs text-gray-500">{inv.phone}</p>
                        </div>
                      </TableCell>
                      <TableCell>
                        <div>
                          <span className="text-sm">
                            {formatDate(inv.weddingDate)}
                          </span>
                          <p className="text-xs text-gray-400">
                            {inv.shiftDisplayName}
                          </p>
                        </div>
                      </TableCell>
                      <TableCell className="text-sm">
                        {inv.hallName}
                      </TableCell>
                      <TableCell className="text-right font-medium">
                        {formatCurrency(inv.totalAmount)}
                      </TableCell>
                      <TableCell
                        className={cn(
                          "text-right font-medium",
                          inv.remainingAmount > 0
                            ? "text-red-600"
                            : "text-green-600"
                        )}
                      >
                        {formatCurrency(inv.remainingAmount)}
                      </TableCell>
                      <TableCell className="text-center">
                        <Badge className={statusStyles[inv.status]}>
                          {inv.statusDisplayName}
                        </Badge>
                      </TableCell>
                      <TableCell>
                        <Button
                          variant="ghost"
                          size="icon"
                          onClick={() => router.push(`/invoices/${inv.id}`)}
                        >
                          <Eye className="h-4 w-4" />
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {/* Pagination */}
              {invoices.totalPages > 1 && (
                <div className="flex items-center justify-between border-t border-gray-200 px-4 py-3">
                  <p className="text-sm text-gray-500">
                    Hiển thị{" "}
                    <span className="font-medium">
                      {page * PAGE_SIZE + 1}
                    </span>
                    {" - "}
                    <span className="font-medium">
                      {Math.min(
                        (page + 1) * PAGE_SIZE,
                        invoices.totalElements
                      )}
                    </span>{" "}
                    trên{" "}
                    <span className="font-medium">
                      {invoices.totalElements}
                    </span>{" "}
                    hóa đơn
                  </p>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={invoices.first}
                      onClick={() => setPage((p) => p - 1)}
                    >
                      <ChevronLeft className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={invoices.last}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      <ChevronRight className="h-4 w-4" />
                    </Button>
                  </div>
                </div>
              )}
            </>
          ) : (
            <div className="flex flex-col items-center justify-center py-16">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-gray-100">
                <Receipt className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {hasFilters
                  ? "Không tìm thấy hóa đơn nào"
                  : "Chưa có hóa đơn nào"}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {hasFilters
                  ? "Thử thay đổi bộ lọc tìm kiếm."
                  : "Hóa đơn sẽ được tạo khi lập hóa đơn cho đặt tiệc."}
              </p>
              {hasFilters && (
                <Button
                  variant="outline"
                  className="mt-4 gap-2"
                  onClick={clearFilters}
                >
                  <FilterX className="h-4 w-4" />
                  Xóa bộ lọc
                </Button>
              )}
            </div>
          )}
        </CardContent>
      </Card>

      <GoatAIInvoiceAlertsDrawer
        isOpen={aiOpen}
        onClose={() => setAiOpen(false)}
      />
    </div>
  );
}

// ── Table skeleton ──────────────────────────────────────────────────

function TableSkeleton() {
  return (
    <div className="p-4 space-y-3">
      {Array.from({ length: 5 }).map((_, i) => (
        <div key={i} className="flex items-center gap-4">
          <div className="h-4 w-8 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-24 animate-pulse rounded bg-gray-100" />
          <div className="space-y-1 flex-1">
            <div className="h-4 w-36 animate-pulse rounded bg-gray-200" />
            <div className="h-3 w-24 animate-pulse rounded bg-gray-100" />
          </div>
          <div className="h-4 w-20 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-20 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-28 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-24 animate-pulse rounded bg-gray-200" />
          <div className="h-5 w-24 animate-pulse rounded-full bg-gray-100" />
        </div>
      ))}
    </div>
  );
}
