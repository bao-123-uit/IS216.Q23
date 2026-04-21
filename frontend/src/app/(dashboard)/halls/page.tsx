"use client";

import { useState, useCallback, useMemo } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  Plus,
  Search,
  MoreHorizontal,
  Eye,
  Pencil,
  Trash2,
  Building2,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Star,
  X,
  Sparkles,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { getHalls, getActiveHallTypes, deleteHall } from "@/lib/api/halls";
import { getActiveStaffUsers } from "@/lib/api/users";
import { formatCurrency } from "@/lib/formatters";
import { cn } from "@/lib/utils";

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
import {
  DropdownMenu,
  DropdownMenuTrigger,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
} from "@/components/ui/dropdown-menu";

import type { HallResponse, UserResponse } from "@/types";
import GoatAIHallInsightsDrawer from "@/components/bookings/GoatAIHallInsightsDrawer";

const PAGE_SIZE = 10;

// ── Avatar helpers ─────────────────────────────────────────────────

const AVATAR_COLORS = [
  "bg-rose-500",
  "bg-blue-500",
  "bg-green-500",
  "bg-yellow-500",
  "bg-purple-500",
  "bg-pink-500",
  "bg-indigo-500",
  "bg-teal-500",
  "bg-orange-500",
  "bg-cyan-500",
];

function getAvatarColor(id: string) {
  let hash = 0;
  for (let i = 0; i < id.length; i++) hash = (hash + id.charCodeAt(i)) % 10;
  return AVATAR_COLORS[hash];
}

function getInitials(name: string) {
  const parts = name.trim().split(" ");
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (
    parts[0].charAt(0) + parts[parts.length - 1].charAt(0)
  ).toUpperCase();
}

const STAFF_TYPE_LABELS: Record<string, string> = {
  WAITSTAFF: "Phục vụ bàn",
  RUNNER: "Chạy bàn",
  RECEPTIONIST: "Lễ tân",
  PG_PB: "PG/PB",
  CHEF: "Bếp",
  MANAGER: "Quản lý",
};

// ── Staff avatar cell (3 preview + overflow count) ─────────────────

function StaffAvatarCell({
  staffIds,
  staffMap,
  onOpen,
}: {
  staffIds: string[] | null;
  staffMap: Map<string, UserResponse>;
  onOpen: () => void;
}) {
  if (!staffIds || staffIds.length === 0) {
    return <span className="text-gray-400 text-xs">—</span>;
  }

  // Only show active staff (those present in staffMap)
  const activeIds = staffIds.filter((id) => staffMap.has(id));
  if (activeIds.length === 0) {
    return <span className="text-gray-400 text-xs">—</span>;
  }

  const preview = activeIds.slice(0, 3);
  const remaining = activeIds.length - 3;

  return (
    <button
      type="button"
      onClick={(e) => {
        e.stopPropagation();
        onOpen();
      }}
      className="flex items-center hover:opacity-80 transition-opacity cursor-pointer"
    >
      {preview.map((id, i) => {
        const user = staffMap.get(id);
        return (
          <div
            key={id}
            title={
              user
                ? `${user.fullName}${user.staffType ? ` — ${STAFF_TYPE_LABELS[user.staffType] ?? user.staffType}` : ""}`
                : id
            }
            className={cn(
              "h-7 w-7 rounded-full flex items-center justify-center text-white text-xs font-medium border-2 border-white",
              i > 0 && "-ml-1.5",
              user ? getAvatarColor(id) : "bg-gray-400"
            )}
          >
            {user ? getInitials(user.fullName) : "?"}
          </div>
        );
      })}
      {remaining > 0 && (
        <div className="h-7 w-7 rounded-full flex items-center justify-center bg-gray-200 text-gray-600 text-xs font-medium -ml-1.5 border-2 border-white">
          +{remaining}
        </div>
      )}
    </button>
  );
}

// ── Staff popup (9-column grid) ────────────────────────────────────

function StaffPopup({
  hall,
  staffMap,
  onClose,
}: {
  hall: HallResponse;
  staffMap: Map<string, UserResponse>;
  onClose: () => void;
}) {
  const router = useRouter();
  // Only show active staff (those present in staffMap = getActiveStaffUsers)
  const activeStaffIds = (hall.qualifiedStaffIds ?? []).filter((id) =>
    staffMap.has(id)
  );

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-black/50" onClick={onClose} />
      <div className="relative z-10 w-full max-w-2xl rounded-xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b px-5 py-4">
          <div>
            <h3 className="text-base font-semibold text-gray-900">
              Đội ngũ chuyên môn — {hall.name}
            </h3>
            <p className="text-xs text-gray-500 mt-0.5">
              {activeStaffIds.length} nhân viên đang hoạt động
            </p>
          </div>
          <button
            onClick={onClose}
            className="rounded-md p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600 transition-colors"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Grid */}
        <div className="p-5 max-h-[60vh] overflow-y-auto">
          {activeStaffIds.length === 0 ? (
            <p className="text-center text-sm text-gray-500 py-8">
              Chưa có nhân viên được đề cử
            </p>
          ) : (
            <div className="grid grid-cols-9 gap-x-2 gap-y-4">
              {activeStaffIds.map((id) => {
                const user = staffMap.get(id);
                return (
                  <div
                    key={id}
                    className="flex flex-col items-center gap-1 group relative"
                  >
                    {/* Hover tooltip */}
                    <div className="absolute bottom-full left-1/2 -translate-x-1/2 mb-2 hidden group-hover:block z-10 pointer-events-none">
                      <div className="rounded-md bg-gray-900 px-2.5 py-1.5 text-xs text-white whitespace-nowrap shadow-lg">
                        <div className="font-medium">
                          {user?.fullName ?? "Không xác định"}
                        </div>
                        {user?.staffType && (
                          <div className="text-gray-300">
                            {STAFF_TYPE_LABELS[user.staffType] ?? user.staffType}
                          </div>
                        )}
                        {user?.yearsOfExperience != null && (
                          <div className="text-gray-300">
                            {user.yearsOfExperience} năm kinh nghiệm
                          </div>
                        )}
                        <div
                          className={cn(
                            "mt-0.5",
                            user?.isActive ? "text-green-400" : "text-red-400"
                          )}
                        >
                          {user?.isActive ? "Đang làm việc" : "Ngừng hoạt động"}
                        </div>
                      </div>
                    </div>

                    {/* Clickable avatar */}
                    <button
                      type="button"
                      onClick={() => {
                        onClose();
                        router.push(`/staff/${id}`);
                      }}
                      className={cn(
                        "h-9 w-9 rounded-full flex items-center justify-center text-white text-sm font-medium transition-transform hover:scale-110 focus:outline-none focus:ring-2 focus:ring-offset-1 focus:ring-rose-400",
                        user ? getAvatarColor(id) : "bg-gray-400"
                      )}
                    >
                      {user ? getInitials(user.fullName) : "?"}
                    </button>

                    {/* Last name */}
                    <span className="text-[10px] text-gray-600 text-center leading-tight line-clamp-1 w-full px-0.5">
                      {user
                        ? user.fullName.trim().split(" ").at(-1)
                        : id.slice(0, 6)}
                    </span>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

// ── Star rating display ────────────────────────────────────────────

function StarRating({ rating }: { rating: number | null }) {
  if (rating == null) return <span className="text-gray-400 text-xs">—</span>;

  const full = Math.floor(rating);
  const half = rating - full >= 0.5;

  return (
    <div
      className="flex items-center gap-0.5"
      title={`${rating.toFixed(1)} / 5`}
    >
      {Array.from({ length: 5 }).map((_, i) => (
        <Star
          key={i}
          className={cn(
            "h-3.5 w-3.5",
            i < full
              ? "fill-yellow-400 text-yellow-400"
              : i === full && half
                ? "fill-yellow-200 text-yellow-400"
                : "fill-gray-100 text-gray-300"
          )}
        />
      ))}
      <span className="ml-1 text-xs text-gray-500">{rating.toFixed(1)}</span>
    </div>
  );
}

// ── Main page ──────────────────────────────────────────────────────

export default function HallsPage() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const canManage = hasRole(["ADMIN", "MANAGER"]);
  const canDelete = hasRole("ADMIN");

  // ── Filters ──────────────────────────────────────────────────────

  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [hallTypeFilter, setHallTypeFilter] = useState("");
  const [borderColors] = useState<Record<string, string>>(() => {
    if (typeof window === "undefined") return {};
    try {
      const stored = localStorage.getItem("hall-border-colors");
      return stored ? JSON.parse(stored) : {};
    } catch {
      return {};
    }
  });

  // ── Delete confirm ────────────────────────────────────────────────

  const [deleteTarget, setDeleteTarget] = useState<HallResponse | null>(null);
  const [aiOpen, setAiOpen] = useState(false);

  // ── Staff popup ───────────────────────────────────────────────────

  const [staffPopupHall, setStaffPopupHall] = useState<HallResponse | null>(
    null
  );

  // ── Queries ───────────────────────────────────────────────────────

  const hallsQuery = useQuery({
    queryKey: ["halls", page, PAGE_SIZE],
    queryFn: () => getHalls({ page, size: PAGE_SIZE }),
  });

  const hallTypesQuery = useQuery({
    queryKey: ["hallTypes", "active"],
    queryFn: getActiveHallTypes,
  });

  const usersQuery = useQuery({
    queryKey: ["users", "active"],
    queryFn: getActiveStaffUsers,
  });

  const deleteMutation = useMutation({
    mutationFn: deleteHall,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["halls"] });
      setDeleteTarget(null);
    },
  });

  // ── Derived data ──────────────────────────────────────────────────

  const halls = hallsQuery.data;
  const hallTypes = hallTypesQuery.data ?? [];

  const staffMap = useMemo(
    () => new Map((usersQuery.data ?? []).map((u) => [u.id, u])),
    [usersQuery.data]
  );

  // Client-side filtering (search + hall type)
  const filtered =
    halls?.content.filter((h) => {
      const matchSearch =
        !search ||
        h.name.toLowerCase().includes(search.toLowerCase()) ||
        h.hallTypeName.toLowerCase().includes(search.toLowerCase());
      const matchType =
        !hallTypeFilter || h.hallTypeId === hallTypeFilter;
      return matchSearch && matchType;
    }) ?? [];

  // ── Handlers ─────────────────────────────────────────────────────

  const handleDelete = useCallback(() => {
    if (deleteTarget) {
      deleteMutation.mutate(deleteTarget.id);
    }
  }, [deleteTarget, deleteMutation]);

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Danh sách sảnh</h1>
          <p className="mt-1 text-sm text-gray-500">
            Quản lý sảnh tiệc cưới trong hệ thống.
          </p>
        </div>
        {canManage && (
          <Link href="/halls/new">
            <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
              <Plus className="h-4 w-4" />
              Thêm sảnh
            </Button>
          </Link>
        )}
      </div>

      {/* Filters */}
      <Card>
        <CardContent className="p-4">
          <div className="flex flex-col gap-3 sm:flex-row">
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
              <Input
                placeholder="Tìm kiếm theo tên sảnh..."
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                className="pl-9"
              />
            </div>
            <select
              value={hallTypeFilter}
              onChange={(e) => {
                setHallTypeFilter(e.target.value);
                setPage(0);
              }}
              className="h-10 rounded-md border border-gray-300 bg-white px-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
            >
              <option value="">Tất cả loại sảnh</option>
              {hallTypes.map((ht) => (
                <option key={ht.id} value={ht.id}>
                  {ht.name} ({ht.code})
                </option>
              ))}
            </select>
            <Button
              variant="outline"
              onClick={() => setAiOpen(true)}
              className="h-10 gap-2 border-violet-200 text-violet-700 hover:bg-violet-50 hover:border-violet-300 shrink-0"
            >
              <Sparkles className="h-4 w-4" />
              AI Insights
            </Button>
          </div>
        </CardContent>
      </Card>

      {/* Error */}
      {hallsQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải danh sách sảnh. Vui lòng thử lại sau.
        </div>
      )}

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {hallsQuery.isLoading ? (
            <TableSkeleton />
          ) : filtered.length > 0 ? (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-12">#</TableHead>
                    <TableHead className="w-16">Ảnh</TableHead>
                    <TableHead>Tên sảnh</TableHead>
                    <TableHead>Loại sảnh</TableHead>
                    <TableHead className="text-center">
                      Số Lượng Bàn Tối Đa
                    </TableHead>
                    <TableHead className="text-right">
                      Đơn Giá Bàn Tối Thiểu
                    </TableHead>
                    <TableHead>Ghi Chú</TableHead>
                    <TableHead className="text-center">Trạng thái</TableHead>
                    <TableHead className="text-center">
                      Đội ngũ chuyên môn
                    </TableHead>
                    <TableHead className="text-center">Đánh giá</TableHead>
                    {canManage && (
                      <TableHead className="w-16 text-center">
                        Thao tác
                      </TableHead>
                    )}
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {filtered.map((hall, idx) => (
                    <TableRow key={hall.id}>
                      <TableCell className="text-gray-500">
                        {page * PAGE_SIZE + idx + 1}
                      </TableCell>
                      <TableCell>
                        <div
                          className="h-10 w-10 overflow-hidden rounded-md border-2"
                          style={{
                            borderColor: borderColors[hall.id] ?? "#9ca3af",
                          }}
                        >
                          {hall.imagePath ? (
                            <img
                              src={hall.imagePath}
                              alt={hall.name}
                              className="h-full w-full object-cover"
                              onError={(e) => {
                                (
                                  e.target as HTMLImageElement
                                ).style.display = "none";
                              }}
                            />
                          ) : (
                            <div className="flex h-full w-full items-center justify-center bg-gray-50">
                              <Building2 className="h-4 w-4 text-gray-300" />
                            </div>
                          )}
                        </div>
                      </TableCell>
                      <TableCell>
                        <Link
                          href={`/halls/${hall.id}`}
                          className="font-medium text-gray-900 hover:text-rose-600 hover:underline"
                        >
                          {hall.name}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <Badge variant="outline">
                          {hall.hallTypeName} ({hall.hallTypeCode})
                        </Badge>
                      </TableCell>
                      <TableCell className="text-center">
                        {hall.maxTables} bàn
                      </TableCell>
                      <TableCell className="text-right">
                        {formatCurrency(
                          hallTypes.find((ht) => ht.id === hall.hallTypeId)
                            ?.minTablePrice ?? 0
                        )}
                      </TableCell>
                      <TableCell className="text-gray-500 text-sm max-w-[200px] truncate">
                        {hall.description ?? "—"}
                      </TableCell>
                      <TableCell className="text-center">
                        <Badge
                          variant={hall.isActive ? "success" : "secondary"}
                        >
                          {hall.isActive ? "Hoạt động" : "Ngừng"}
                        </Badge>
                      </TableCell>
                      {/* Đội ngũ chuyên môn */}
                      <TableCell className="text-center">
                        <StaffAvatarCell
                          staffIds={hall.qualifiedStaffIds}
                          staffMap={staffMap}
                          onOpen={() => setStaffPopupHall(hall)}
                        />
                      </TableCell>
                      {/* Đánh giá */}
                      <TableCell className="text-center">
                        <StarRating rating={hall.rating} />
                      </TableCell>
                      {canManage && (
                        <TableCell className="text-center">
                          <DropdownMenu>
                            <DropdownMenuTrigger asChild>
                              <Button variant="ghost" size="icon">
                                <MoreHorizontal className="h-4 w-4" />
                              </Button>
                            </DropdownMenuTrigger>
                            <DropdownMenuContent align="end">
                              <DropdownMenuItem
                                onClick={() =>
                                  router.push(`/halls/${hall.id}`)
                                }
                              >
                                <Eye className="mr-2 h-4 w-4" />
                                Xem chi tiết
                              </DropdownMenuItem>
                              <DropdownMenuItem
                                onClick={() =>
                                  router.push(`/halls/${hall.id}?edit=true`)
                                }
                              >
                                <Pencil className="mr-2 h-4 w-4" />
                                Chỉnh sửa
                              </DropdownMenuItem>
                              {canDelete && (
                                <>
                                  <DropdownMenuSeparator />
                                  <DropdownMenuItem
                                    className="text-red-600 focus:bg-red-50 focus:text-red-600"
                                    onClick={() => setDeleteTarget(hall)}
                                  >
                                    <Trash2 className="mr-2 h-4 w-4" />
                                    Xóa
                                  </DropdownMenuItem>
                                </>
                              )}
                            </DropdownMenuContent>
                          </DropdownMenu>
                        </TableCell>
                      )}
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {/* Pagination */}
              {halls && halls.totalPages > 1 && (
                <div className="flex items-center justify-between border-t border-gray-200 px-4 py-3">
                  <p className="text-sm text-gray-500">
                    Hiển thị{" "}
                    <span className="font-medium">
                      {page * PAGE_SIZE + 1}
                    </span>{" "}
                    -{" "}
                    <span className="font-medium">
                      {Math.min(
                        (page + 1) * PAGE_SIZE,
                        halls.totalElements
                      )}
                    </span>{" "}
                    trên{" "}
                    <span className="font-medium">{halls.totalElements}</span>{" "}
                    sảnh
                  </p>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={halls.first}
                      onClick={() => setPage((p) => p - 1)}
                    >
                      <ChevronLeft className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={halls.last}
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
                <Building2 className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {search || hallTypeFilter
                  ? "Không tìm thấy sảnh nào"
                  : "Chưa có sảnh nào"}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {search || hallTypeFilter
                  ? "Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm."
                  : "Bắt đầu bằng cách thêm sảnh mới vào hệ thống."}
              </p>
              {canManage && !search && !hallTypeFilter && (
                <Link href="/halls/new" className="mt-4">
                  <Button className="gap-2 bg-rose-600 hover:bg-rose-700">
                    <Plus className="h-4 w-4" />
                    Thêm sảnh
                  </Button>
                </Link>
              )}
            </div>
          )}
        </CardContent>
      </Card>

      {/* GoatAI Hall Insights */}
      <GoatAIHallInsightsDrawer isOpen={aiOpen} onClose={() => setAiOpen(false)} />

      {/* Staff popup */}
      {staffPopupHall && (
        <StaffPopup
          hall={staffPopupHall}
          staffMap={staffMap}
          onClose={() => setStaffPopupHall(null)}
        />
      )}

      {/* Delete confirmation dialog */}
      {deleteTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setDeleteTarget(null)}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">
              Xác nhận xóa sảnh
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xóa sảnh{" "}
              <span className="font-semibold">{deleteTarget.name}</span>? Hành
              động này không thể hoàn tác.
            </p>

            {deleteMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xóa thất bại. Sảnh có thể đang được sử dụng.
              </div>
            )}

            <div className="mt-5 flex justify-end gap-3">
              <Button
                variant="outline"
                onClick={() => {
                  setDeleteTarget(null);
                  deleteMutation.reset();
                }}
              >
                Hủy
              </Button>
              <Button
                variant="destructive"
                isLoading={deleteMutation.isPending}
                onClick={handleDelete}
              >
                Xóa
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

// ── Table skeleton ─────────────────────────────────────────────────

function TableSkeleton() {
  return (
    <div className="p-4 space-y-3">
      {Array.from({ length: 5 }).map((_, i) => (
        <div key={i} className="flex items-center gap-4">
          <div className="h-4 w-8 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-40 animate-pulse rounded bg-gray-200" />
          <div className="h-4 w-24 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-16 animate-pulse rounded bg-gray-100" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-200" />
        </div>
      ))}
    </div>
  );
}
