"use client";

import { useState, useCallback } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { AxiosError } from "axios";
import {
  Plus,
  Pencil,
  Trash2,
  Building2,
  AlertCircle,
  MoreHorizontal,
  Layers,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import {
  getHallTypes,
  createHallType,
  updateHallType,
  deleteHallType,
} from "@/lib/api/halls";
import { hallTypeSchema, type HallTypeFormData } from "@/lib/validations";
import { formatCurrency } from "@/lib/formatters";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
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

import type { ApiResponse, HallTypeResponse } from "@/types";

export default function HallTypesPage() {
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const canManage = hasRole(["ADMIN", "MANAGER"]);
  const canDelete = hasRole("ADMIN");

  // ── State ──────────────────────────────────────────────────────────

  const [showForm, setShowForm] = useState(false);
  const [editTarget, setEditTarget] = useState<HallTypeResponse | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<HallTypeResponse | null>(
    null
  );
  const [serverError, setServerError] = useState("");

  // ── Query ──────────────────────────────────────────────────────────

  const hallTypesQuery = useQuery({
    queryKey: ["hallTypes"],
    queryFn: getHallTypes,
  });

  const hallTypes = hallTypesQuery.data ?? [];

  // ── Form ───────────────────────────────────────────────────────────

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<HallTypeFormData>({
    resolver: zodResolver(hallTypeSchema),
  });

  function openCreateForm() {
    setEditTarget(null);
    setServerError("");
    reset({ code: "", name: "", minTablePrice: 0 });
    setShowForm(true);
  }

  function openEditForm(ht: HallTypeResponse) {
    setEditTarget(ht);
    setServerError("");
    reset({
      code: ht.code,
      name: ht.name,
      minTablePrice: ht.minTablePrice,
    });
    setShowForm(true);
  }

  function closeForm() {
    setShowForm(false);
    setEditTarget(null);
    setServerError("");
    createMutation.reset();
    updateMutation.reset();
    reset();
  }

  // ── Mutations ──────────────────────────────────────────────────────

  const createMutation = useMutation({
    mutationFn: (data: HallTypeFormData) => createHallType(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["hallTypes"] });
      closeForm();
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Thêm loại sảnh thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  const updateMutation = useMutation({
    mutationFn: (data: HallTypeFormData) =>
      updateHallType(editTarget!.id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["hallTypes"] });
      closeForm();
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message ||
            "Cập nhật loại sảnh thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => deleteHallType(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["hallTypes"] });
      setDeleteTarget(null);
    },
  });

  // ── Handlers ───────────────────────────────────────────────────────

  function onSubmit(data: HallTypeFormData) {
    setServerError("");
    if (editTarget) {
      updateMutation.mutate(data);
    } else {
      createMutation.mutate(data);
    }
  }

  const handleDelete = useCallback(() => {
    if (deleteTarget) deleteMutation.mutate(deleteTarget.id);
  }, [deleteTarget, deleteMutation]);

  const isSubmitting = createMutation.isPending || updateMutation.isPending;

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Quản lý loại sảnh
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Thiết lập các loại sảnh tiệc cưới và đơn giá bàn tối thiểu (QD6).
          </p>
        </div>
        {canManage && (
          <Button
            className="gap-2 bg-rose-600 hover:bg-rose-700"
            onClick={openCreateForm}
          >
            <Plus className="h-4 w-4" />
            Thêm loại sảnh
          </Button>
        )}
      </div>

      {/* Error */}
      {hallTypesQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải danh sách loại sảnh. Vui lòng thử lại sau.
        </div>
      )}

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {hallTypesQuery.isLoading ? (
            <TableSkeleton />
          ) : hallTypes.length > 0 ? (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="w-12">#</TableHead>
                  <TableHead className="w-20">Mã</TableHead>
                  <TableHead>Tên loại sảnh</TableHead>
                  <TableHead className="text-right">
                    Đơn giá bàn tối thiểu
                  </TableHead>
                  <TableHead className="text-center">Số sảnh</TableHead>
                  <TableHead className="text-center">Trạng thái</TableHead>
                  {canManage && (
                    <TableHead className="w-16 text-center">
                      Thao tác
                    </TableHead>
                  )}
                </TableRow>
              </TableHeader>
              <TableBody>
                {hallTypes.map((ht, idx) => (
                  <TableRow key={ht.id}>
                    <TableCell className="text-gray-500">{idx + 1}</TableCell>
                    <TableCell>
                      <Badge
                        variant="outline"
                        className="font-mono text-sm font-semibold"
                      >
                        {ht.code}
                      </Badge>
                    </TableCell>
                    <TableCell className="font-medium text-gray-900">
                      {ht.name}
                    </TableCell>
                    <TableCell className="text-right font-medium">
                      {formatCurrency(ht.minTablePrice)}
                    </TableCell>
                    <TableCell className="text-center">
                      {ht.hallCount > 0 ? (
                        <Badge className="bg-blue-100 text-blue-700">
                          {ht.hallCount} sảnh
                        </Badge>
                      ) : (
                        <span className="text-sm text-gray-400">0</span>
                      )}
                    </TableCell>
                    <TableCell className="text-center">
                      <Badge
                        variant={ht.isActive ? "success" : "secondary"}
                      >
                        {ht.isActive ? "Hoạt động" : "Ngừng"}
                      </Badge>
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
                              onClick={() => openEditForm(ht)}
                            >
                              <Pencil className="mr-2 h-4 w-4" />
                              Chỉnh sửa
                            </DropdownMenuItem>
                            {canDelete && (
                              <>
                                <DropdownMenuSeparator />
                                <DropdownMenuItem
                                  className="text-red-600 focus:bg-red-50 focus:text-red-600"
                                  onClick={() => setDeleteTarget(ht)}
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
          ) : (
            /* Empty state */
            <div className="flex flex-col items-center justify-center py-16">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-gray-100">
                <Layers className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                Chưa có loại sảnh nào
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                Bắt đầu bằng cách thêm loại sảnh mới cho hệ thống.
              </p>
              {canManage && (
                <Button
                  className="mt-4 gap-2 bg-rose-600 hover:bg-rose-700"
                  onClick={openCreateForm}
                >
                  <Plus className="h-4 w-4" />
                  Thêm loại sảnh
                </Button>
              )}
            </div>
          )}
        </CardContent>
      </Card>

      {/* ── Create / Edit dialog ──────────────────────────────────── */}
      {showForm && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div className="absolute inset-0 bg-black/50" onClick={closeForm} />
          <div className="relative z-10 w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">
              {editTarget ? "Chỉnh sửa loại sảnh" : "Thêm loại sảnh mới"}
            </h3>
            <p className="mt-1 text-sm text-gray-500">
              {editTarget
                ? `Cập nhật thông tin loại sảnh ${editTarget.code} — ${editTarget.name}.`
                : "Nhập thông tin cho loại sảnh tiệc cưới mới."}
            </p>

            <form
              onSubmit={handleSubmit(onSubmit)}
              className="mt-5 space-y-4"
            >
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="space-y-2">
                  <Label htmlFor="code" required>
                    Mã loại sảnh
                  </Label>
                  <Input
                    id="code"
                    placeholder="A, B, C, D hoặc E"
                    maxLength={1}
                    error={errors.code?.message}
                    disabled={!!editTarget}
                    {...register("code")}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="name" required>
                    Tên loại sảnh
                  </Label>
                  <Input
                    id="name"
                    placeholder="VD: Loại A, Loại B..."
                    error={errors.name?.message}
                    {...register("name")}
                  />
                </div>
              </div>

              <div className="space-y-2">
                <Label htmlFor="minTablePrice" required>
                  Đơn giá bàn tối thiểu (VNĐ)
                </Label>
                <Input
                  id="minTablePrice"
                  type="number"
                  placeholder="VD: 1000000"
                  error={errors.minTablePrice?.message}
                  {...register("minTablePrice", { valueAsNumber: true })}
                />
                <p className="text-xs text-gray-400">
                  Đơn giá bàn khi đặt tiệc không được thấp hơn mức này.
                </p>
              </div>

              {serverError && (
                <div className="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                  {serverError}
                </div>
              )}

              <div className="flex justify-end gap-3 pt-2">
                <Button type="button" variant="outline" onClick={closeForm}>
                  Hủy
                </Button>
                <Button
                  type="submit"
                  className="gap-2 bg-rose-600 hover:bg-rose-700"
                  isLoading={isSubmitting}
                >
                  {editTarget ? (
                    <>
                      <Pencil className="h-4 w-4" />
                      Cập nhật
                    </>
                  ) : (
                    <>
                      <Plus className="h-4 w-4" />
                      Thêm mới
                    </>
                  )}
                </Button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* ── Delete confirmation dialog ────────────────────────────── */}
      {deleteTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => {
              setDeleteTarget(null);
              deleteMutation.reset();
            }}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">
              Xác nhận xóa loại sảnh
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xóa loại sảnh{" "}
              <span className="font-semibold">
                {deleteTarget.code} — {deleteTarget.name}
              </span>
              ? Hành động này không thể hoàn tác.
            </p>

            {deleteTarget.hallCount > 0 && (
              <div className="mt-3 flex items-start gap-2 rounded-md border border-yellow-200 bg-yellow-50 px-3 py-2 text-sm text-yellow-800">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>
                  Loại sảnh này đang có{" "}
                  <span className="font-semibold">
                    {deleteTarget.hallCount} sảnh
                  </span>{" "}
                  liên kết. Xóa có thể thất bại nếu dữ liệu đang được sử dụng.
                </span>
              </div>
            )}

            {deleteMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xóa thất bại. Loại sảnh có thể đang được sử dụng bởi các sảnh
                tiệc.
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

// ── Table skeleton ──────────────────────────────────────────────────

function TableSkeleton() {
  return (
    <div className="p-4 space-y-3">
      {Array.from({ length: 5 }).map((_, i) => (
        <div key={i} className="flex items-center gap-4">
          <div className="h-4 w-8 animate-pulse rounded bg-gray-200" />
          <div className="h-6 w-10 animate-pulse rounded bg-gray-100" />
          <div className="h-4 w-40 animate-pulse rounded bg-gray-200" />
          <div className="flex-1" />
          <div className="h-4 w-28 animate-pulse rounded bg-gray-200" />
          <div className="h-5 w-16 animate-pulse rounded-full bg-gray-100" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
        </div>
      ))}
    </div>
  );
}
