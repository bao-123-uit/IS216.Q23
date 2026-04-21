"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import {
  Plus,
  Search,
  CalendarHeart,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  FilterX,
  Eye,
  Sparkles,
  TriangleAlert,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { searchBookings } from "@/lib/api/bookings";
import { getActiveHalls } from "@/lib/api/halls";
import { formatCurrency, formatDate } from "@/lib/formatters";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent } from "@/components/ui/card";
import {
  Table,
  TableHeader,
  TableBody,
  TableRow,
  TableHead,
  TableCell,
} from "@/components/ui/table";
import { FilterCalendarPicker } from "@/components/ui/filter-calendar-picker";

import type { BookingStatus, BookingSearchRequest, BookingResponse } from "@/types";

// ── Cancel risk helper ───────────────────────────────────────────────

type RiskLevel = "HIGH" | "MEDIUM" | null;

function getCancelRisk(b: BookingResponse): RiskLevel {
  if (b.status !== "PENDING") return null;
  const ratio = b.totalAmount > 0 ? b.depositAmount / b.totalAmount : 0;
  if (ratio < 0.10) return "HIGH";
  if (ratio < 0.30) return "MEDIUM";
  return null;
}

// ── NL search parser ─────────────────────────────────────────────────

interface ParsedSearch {
  groomName?: string;
  brideName?: string;
  weddingDate?: string; // YYYY-MM-DD or YYYY-MM
  status?: BookingStatus;
}

function parseNLQuery(q: string): ParsedSearch {
  const result: ParsedSearch = {};
  const lower = q.toLowerCase();

  // Month: "tháng 6", "tháng 06"
  const monthMatch = lower.match(/tháng\s+(\d{1,2})/);
  if (monthMatch) {
    const m = monthMatch[1].padStart(2, "0");
    const yearMatch = lower.match(/năm\s+(20\d{2})/);
    const y = yearMatch ? yearMatch[1] : new Date().getFullYear().toString();
    result.weddingDate = `${y}-${m}`;
  }

  // Status keywords
  if (/chờ xác nhận|chờ xác nhận|pending/.test(lower)) result.status = "PENDING";
  else if (/đã xác nhận|confirmed/.test(lower)) result.status = "CONFIRMED";
  else if (/hoàn thành|completed/.test(lower)) result.status = "COMPLETED";
  else if (/đã hủy|cancelled/.test(lower)) result.status = "CANCELLED";

  // Name: anything that looks like a Vietnamese proper name (after "của" / "gia đình")
  const nameMatch =
    q.match(/(?:của|gia đình|nhà)\s+([^\s,]+(?:\s+[^\s,]+)?)/i) ||
    q.match(/([A-ZÁÀẢÃẠĂẮẰẲẴẶÂẤẦẨẪẬĐÉÈẺẼẸÊẾỀỂỄỆÍÌỈĨỊÓÒỎÕỌÔỐỒỔỖỘƠỚỜỞỠỢÚÙỦŨỤƯỨỪỬỮỰÝỲỶỸỴ][a-záàảãạăắằẳẵặâấầẩẫậđéèẻẽẹêếềểễệíìỉĩịóòỏõọôốồổỗộơớờởỡợúùủũụưứừửữựýỳỷỹỵ]+(?:\s+[A-ZÁÀẢÃẠĂẮẰẲẴẶÂẤẦẨẪẬĐÉÈẺẼẸÊẾỀỂỄỆÍÌỈĨỊÓÒỎÕỌÔỐỒỔỖỘƠỚỜỞỠỢÚÙỦŨỤƯỨỪỬỮỰÝỲỶỸỴ][a-záàảãạăắằẳẵặâấầẩẫậđéèẻẽẹêếềểễệíìỉĩịóòỏõọôốồổỗộơớờởỡợúùủũụưứừửữựýỳỷỹỵ]+)+)/);
  if (nameMatch) {
    result.groomName = nameMatch[1].trim();
  }

  return result;
}

const PAGE_SIZE = 10;

const STATUS_OPTIONS: { value: BookingStatus | ""; label: string }[] = [
  { value: "", label: "Tất cả trạng thái" },
  { value: "PENDING", label: "Chờ xác nhận" },
  { value: "CONFIRMED", label: "Đã xác nhận" },
  { value: "COMPLETED", label: "Hoàn thành" },
  { value: "CANCELLED", label: "Đã hủy" },
];

const statusStyles: Record<BookingStatus, string> = {
  PENDING: "bg-yellow-100 text-yellow-700",
  CONFIRMED: "bg-blue-100 text-blue-700",
  COMPLETED: "bg-green-100 text-green-700",
  CANCELLED: "bg-gray-100 text-gray-500",
};

export default function BookingsPage() {
  const router = useRouter();
  const { hasRole } = useAuth();
  const canCreate = hasRole(["ADMIN", "MANAGER", "STAFF"]);

  // ── Search filters ─────────────────────────────────────────────────

  const [page, setPage] = useState(0);
  const [groomName, setGroomName] = useState("");
  const [brideName, setBrideName] = useState("");
  const [weddingDate, setWeddingDate] = useState("");
  const [hallId, setHallId] = useState("");
  const [status, setStatus] = useState<BookingStatus | "">("");

  // ── NL Search ──────────────────────────────────────────────────────

  const [nlQuery, setNlQuery] = useState("");
  const [nlParsedHint, setNlParsedHint] = useState<string | null>(null);

  function applyNLSearch() {
    if (!nlQuery.trim()) return;
    const parsed = parseNLQuery(nlQuery);
    if (parsed.groomName) setGroomName(parsed.groomName);
    if (parsed.brideName) setBrideName(parsed.brideName);
    if (parsed.status) setStatus(parsed.status);
    if (parsed.weddingDate) {
      // YYYY-MM → use as weddingDate (partial match via groomName hack; set the date field to first day of month)
      const parts = parsed.weddingDate.split("-");
      if (parts.length === 2) {
        setWeddingDate(`${parts[0]}-${parts[1]}-01`);
        setNlParsedHint(`Lọc tháng ${parseInt(parts[1])}/${parts[0]}`);
      } else {
        setWeddingDate(parsed.weddingDate);
        setNlParsedHint(null);
      }
    }
    setPage(0);
  }

  const searchParams: BookingSearchRequest = {
    groomName: groomName || undefined,
    brideName: brideName || undefined,
    weddingDate: weddingDate || undefined,
    hallId: hallId || undefined,
    status: status || undefined,
  };

  const hasFilters = !!(groomName || brideName || weddingDate || hallId || status);

  // ── Queries ────────────────────────────────────────────────────────

  const bookingsQuery = useQuery({
    queryKey: ["bookings", searchParams, page, PAGE_SIZE],
    queryFn: () => searchBookings(searchParams, page, PAGE_SIZE),
  });

  const hallsQuery = useQuery({
    queryKey: ["halls", "active"],
    queryFn: getActiveHalls,
  });

  const bookings = bookingsQuery.data;
  const halls = hallsQuery.data ?? [];

  // ── Handlers ───────────────────────────────────────────────────────

  function clearFilters() {
    setGroomName("");
    setBrideName("");
    setWeddingDate("");
    setHallId("");
    setStatus("");
    setNlQuery("");
    setNlParsedHint(null);
    setPage(0);
  }

  function handleFilterChange() {
    setPage(0);
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Tra cứu tiệc cưới
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Tìm kiếm và quản lý đặt tiệc cưới.
          </p>
        </div>
        {canCreate && (
          <Link href="/bookings/new">
            <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
              <Plus className="h-4 w-4" />
              Đặt tiệc mới
            </Button>
          </Link>
        )}
      </div>

      {/* GoatAI Natural Language Search */}
      <div className="flex gap-2">
        <div className="relative flex-1">
          <Sparkles className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-violet-400" />
          <Input
            placeholder='GoatAI Search — ví dụ: "Tìm tiệc của gia đình Nguyễn tháng 6"'
            value={nlQuery}
            onChange={(e) => setNlQuery(e.target.value)}
            onKeyDown={(e) => e.key === "Enter" && applyNLSearch()}
            className="pl-9 border-violet-200 bg-violet-50/40 placeholder:text-gray-400 focus-visible:ring-violet-400"
          />
        </div>
        <Button
          type="button"
          onClick={applyNLSearch}
          disabled={!nlQuery.trim()}
          className="gap-1.5 bg-violet-600 hover:bg-violet-700 text-white"
        >
          <Sparkles className="h-3.5 w-3.5" />
          Tìm
        </Button>
      </div>
      {nlParsedHint && (
        <p className="text-xs text-violet-600 -mt-3">
          GoatAI: {nlParsedHint}
        </p>
      )}

      {/* Search filters */}
      <Card>
        <CardContent className="p-4">
          <div className="space-y-3">
            {/* Row 1: Tên chú rể + Tên cô dâu */}
            <div className="grid gap-3 sm:grid-cols-2">
              <div className="relative">
                <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
                <Input
                  placeholder="Tên chú rể..."
                  value={groomName}
                  onChange={(e) => {
                    setGroomName(e.target.value);
                    handleFilterChange();
                  }}
                  className="pl-9"
                />
              </div>
              <div className="relative">
                <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
                <Input
                  placeholder="Tên cô dâu..."
                  value={brideName}
                  onChange={(e) => {
                    setBrideName(e.target.value);
                    handleFilterChange();
                  }}
                  className="pl-9"
                />
              </div>
            </div>

            {/* Row 2: Ngày cưới + Sảnh + Trạng thái */}
            <div className="grid gap-3 sm:grid-cols-3">
              <FilterCalendarPicker
                value={weddingDate}
                placeholder="Ấn để chọn ngày..."
                onChange={(v) => {
                  setWeddingDate(v);
                  handleFilterChange();
                }}
              />
              <select
                value={hallId}
                onChange={(e) => {
                  setHallId(e.target.value);
                  handleFilterChange();
                }}
                className="h-10 rounded-md border border-gray-300 bg-white px-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
              >
                <option value="">Tất cả sảnh</option>
                {halls.map((h) => (
                  <option key={h.id} value={h.id}>
                    {h.name}
                  </option>
                ))}
              </select>
              <select
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value as BookingStatus | "");
                  handleFilterChange();
                }}
                className="h-10 rounded-md border border-gray-300 bg-white px-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
              >
                {STATUS_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
            </div>

            {/* Clear filters */}
            {hasFilters && (
              <div className="flex justify-end">
                <Button
                  variant="ghost"
                  size="sm"
                  className="gap-1 text-gray-500"
                  onClick={clearFilters}
                >
                  <FilterX className="h-4 w-4" />
                  Xóa bộ lọc
                </Button>
              </div>
            )}
          </div>
        </CardContent>
      </Card>

      {/* Error */}
      {bookingsQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải danh sách đặt tiệc. Vui lòng thử lại sau.
        </div>
      )}

      {/* Results */}
      <Card>
        <CardContent className="p-0">
          {bookingsQuery.isLoading ? (
            <TableSkeleton />
          ) : bookings && bookings.content.length > 0 ? (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-10">#</TableHead>
                    <TableHead className="w-28">Mã</TableHead>
                    <TableHead>Tên Chú Rể</TableHead>
                    <TableHead>Tên Cô Dâu</TableHead>
                    <TableHead>Sảnh</TableHead>
                    <TableHead className="w-28">Ngày</TableHead>
                    <TableHead className="w-36 text-center">Giờ</TableHead>
                    <TableHead className="w-24 text-center">Số Lượng Bàn</TableHead>
                    <TableHead className="text-right">Tổng Tiền</TableHead>
                    <TableHead className="text-center">Trạng Thái</TableHead>
                    <TableHead className="w-12" />
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {bookings.content.map((b, idx) => (
                    <TableRow key={b.id}>
                      <TableCell className="text-gray-500">
                        {page * PAGE_SIZE + idx + 1}
                      </TableCell>
                      <TableCell>
                        <span className="font-mono text-xs text-gray-500">
                          {b.code}
                        </span>
                      </TableCell>
                      <TableCell>
                        <Link
                          href={`/bookings/${b.id}`}
                          className="font-medium text-gray-900 hover:text-rose-600 hover:underline"
                        >
                          {b.groomName}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <Link
                          href={`/bookings/${b.id}`}
                          className="font-medium text-gray-900 hover:text-rose-600 hover:underline"
                        >
                          {b.brideName}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <div>
                          <span className="text-sm">{b.hallName}</span>
                          <p className="text-xs text-gray-400">
                            {b.hallTypeName}
                          </p>
                        </div>
                      </TableCell>
                      <TableCell className="text-sm">
                        {formatDate(b.weddingDate)}
                      </TableCell>
                      <TableCell className="text-center text-sm">
                        {b.shift === "MORNING" ? "10:30 - 14:30" : "17:30 - 21:30"}
                      </TableCell>
                      <TableCell className="text-center">
                        {b.tableCount}
                        {b.reserveTables > 0 && (
                          <span className="text-xs text-gray-400">
                            {" "}
                            (+{b.reserveTables})
                          </span>
                        )}
                      </TableCell>
                      <TableCell className="text-right font-medium">
                        {formatCurrency(b.totalAmount)}
                      </TableCell>
                      <TableCell className="text-center">
                        <div className="flex flex-col items-center gap-1">
                          <Badge className={statusStyles[b.status]}>
                            {b.statusDisplayName}
                          </Badge>
                          {getCancelRisk(b) === "HIGH" && (
                            <span
                              title={`Cọc thấp (${((b.depositAmount / b.totalAmount) * 100).toFixed(0)}%) — rủi ro hủy cao`}
                              className="flex items-center gap-0.5 rounded-full bg-red-100 px-1.5 py-0.5 text-[10px] font-semibold text-red-700"
                            >
                              <TriangleAlert className="h-2.5 w-2.5" />
                              Rủi ro cao
                            </span>
                          )}
                          {getCancelRisk(b) === "MEDIUM" && (
                            <span
                              title={`Cọc ${((b.depositAmount / b.totalAmount) * 100).toFixed(0)}% — cân nhắc liên hệ khách`}
                              className="flex items-center gap-0.5 rounded-full bg-orange-100 px-1.5 py-0.5 text-[10px] font-semibold text-orange-700"
                            >
                              <TriangleAlert className="h-2.5 w-2.5" />
                              Chú ý
                            </span>
                          )}
                        </div>
                      </TableCell>
                      <TableCell>
                        <Button
                          variant="ghost"
                          size="icon"
                          onClick={() => router.push(`/bookings/${b.id}`)}
                        >
                          <Eye className="h-4 w-4" />
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {/* Pagination */}
              {bookings.totalPages > 1 && (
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
                        bookings.totalElements
                      )}
                    </span>{" "}
                    trên{" "}
                    <span className="font-medium">
                      {bookings.totalElements}
                    </span>{" "}
                    đặt tiệc
                  </p>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={bookings.first}
                      onClick={() => setPage((p) => p - 1)}
                    >
                      <ChevronLeft className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={bookings.last}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      <ChevronRight className="h-4 w-4" />
                    </Button>
                  </div>
                </div>
              )}
            </>
          ) : (
            /* Empty state */
            <div className="flex flex-col items-center justify-center py-16">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-gray-100">
                <CalendarHeart className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {hasFilters
                  ? "Không tìm thấy đặt tiệc nào"
                  : "Chưa có đặt tiệc nào"}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {hasFilters
                  ? "Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm."
                  : "Bắt đầu bằng cách tạo đặt tiệc mới."}
              </p>
              {hasFilters ? (
                <Button
                  variant="outline"
                  className="mt-4 gap-2"
                  onClick={clearFilters}
                >
                  <FilterX className="h-4 w-4" />
                  Xóa bộ lọc
                </Button>
              ) : (
                canCreate && (
                  <Link href="/bookings/new" className="mt-4">
                    <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                      <Plus className="h-4 w-4" />
                      Đặt tiệc mới
                    </Button>
                  </Link>
                )
              )}
            </div>
          )}
        </CardContent>
      </Card>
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
          <div className="h-4 w-20 animate-pulse rounded bg-gray-100" />
          <div className="space-y-1">
            <div className="h-4 w-36 animate-pulse rounded bg-gray-200" />
            <div className="h-3 w-24 animate-pulse rounded bg-gray-100" />
          </div>
          <div className="h-4 w-24 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-20 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-12 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-28 animate-pulse rounded bg-gray-200" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
        </div>
      ))}
    </div>
  );
}
