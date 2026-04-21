"use client";

import { useState, useCallback } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { AxiosError } from "axios";
import {
  Plus,
  Search,
  MoreHorizontal,
  Pencil,
  Trash2,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Power,
  PowerOff,
  Lock,
  Unlock,
  UsersRound,
  Shield,
  ShieldCheck,
  UserCog,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import {
  getUsers,
  createUser,
  updateUser,
  deleteUser,
  activateUser,
  deactivateUser,
  unlockUser,
} from "@/lib/api/users";
import { userSchema, type UserFormData } from "@/lib/validations";
import { formatDateTime } from "@/lib/formatters";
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

import type { ApiResponse, UserRole, UserResponse } from "@/types";

const PAGE_SIZE = 10;

const roleStyles: Record<UserRole, string> = {
  ADMIN: "bg-red-100 text-red-700",
  MANAGER: "bg-blue-100 text-blue-700",
  STAFF: "bg-gray-100 text-gray-700",
};

const roleIcons: Record<UserRole, React.ReactNode> = {
  ADMIN: <Shield className="mr-1.5 h-3 w-3" />,
  MANAGER: <ShieldCheck className="mr-1.5 h-3 w-3" />,
  STAFF: <UserCog className="mr-1.5 h-3 w-3" />,
};

const ROLE_OPTIONS: { value: UserRole; label: string }[] = [
  { value: "ADMIN", label: "Admin" },
  { value: "MANAGER", label: "Manager" },
  { value: "STAFF", label: "Staff" },
];

export default function UsersPage() {
  const queryClient = useQueryClient();
  const { user: currentUser } = useAuth();

  // ── State ──────────────────────────────────────────────────────────

  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [showForm, setShowForm] = useState(false);
  const [editTarget, setEditTarget] = useState<UserResponse | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<UserResponse | null>(null);
  const [serverError, setServerError] = useState("");

  // ── Query ──────────────────────────────────────────────────────────

  const usersQuery = useQuery({
    queryKey: ["users", page, PAGE_SIZE],
    queryFn: () => getUsers(page, PAGE_SIZE),
  });

  const users = usersQuery.data;

  // Client-side search filter
  const filtered =
    users?.content.filter((u) => {
      if (!search) return true;
      const q = search.toLowerCase();
      return (
        u.username.toLowerCase().includes(q) ||
        u.fullName.toLowerCase().includes(q) ||
        u.email.toLowerCase().includes(q)
      );
    }) ?? [];

  // ── Form ───────────────────────────────────────────────────────────

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<UserFormData>({
    resolver: zodResolver(userSchema),
  });

  function openCreateForm() {
    setEditTarget(null);
    setServerError("");
    reset({
      username: "",
      email: "",
      fullName: "",
      password: "",
      role: "STAFF",
      isActive: true,
    });
    setShowForm(true);
  }

  function openEditForm(u: UserResponse) {
    setEditTarget(u);
    setServerError("");
    reset({
      username: u.username,
      email: u.email,
      fullName: u.fullName,
      password: undefined,
      role: u.role,
      isActive: u.isActive,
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
    mutationFn: (data: UserFormData) =>
      createUser({
        username: data.username,
        email: data.email,
        fullName: data.fullName || "",
        password: data.password,
        role: data.role,
        isActive: data.isActive,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] });
      closeForm();
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Tạo người dùng thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  const updateMutation = useMutation({
    mutationFn: (data: UserFormData) =>
      updateUser(editTarget!.id, {
        username: data.username,
        email: data.email,
        fullName: data.fullName || "",
        password: data.password || undefined,
        role: data.role,
        isActive: data.isActive,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] });
      closeForm();
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message ||
            "Cập nhật người dùng thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => deleteUser(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] });
      setDeleteTarget(null);
    },
  });

  const toggleActiveMutation = useMutation({
    mutationFn: ({ id, isActive }: { id: string; isActive: boolean }) =>
      isActive ? deactivateUser(id) : activateUser(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] });
    },
  });

  const unlockMutation = useMutation({
    mutationFn: (id: string) => unlockUser(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["users"] });
    },
  });

  // ── Handlers ───────────────────────────────────────────────────────

  function onSubmit(data: UserFormData) {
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
  const isSelf = (u: UserResponse) => u.id === currentUser?.id;

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">
            Quản lý người dùng
          </h1>
          <p className="mt-1 text-sm text-gray-500">
            Quản lý tài khoản nhân viên trong hệ thống.
          </p>
        </div>
        <Button
          className="gap-2 bg-rose-600 hover:bg-rose-700"
          onClick={openCreateForm}
        >
          <Plus className="h-4 w-4" />
          Thêm người dùng
        </Button>
      </div>

      {/* Search */}
      <Card>
        <CardContent className="p-4">
          <div className="relative">
            <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
            <Input
              placeholder="Tìm kiếm theo tên, username hoặc email..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="pl-9"
            />
          </div>
        </CardContent>
      </Card>

      {/* Error */}
      {usersQuery.isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải danh sách người dùng. Vui lòng thử lại sau.
        </div>
      )}

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {usersQuery.isLoading ? (
            <TableSkeleton />
          ) : filtered.length > 0 ? (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-12">#</TableHead>
                    <TableHead>Người dùng</TableHead>
                    <TableHead>Email</TableHead>
                    <TableHead className="text-center">Vai trò</TableHead>
                    <TableHead className="text-center">Trạng thái</TableHead>
                    <TableHead>Đăng nhập cuối</TableHead>
                    <TableHead className="w-16 text-center">
                      Thao tác
                    </TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {filtered.map((u, idx) => (
                    <TableRow
                      key={u.id}
                      className={cn(isSelf(u) && "bg-rose-50/40")}
                    >
                      <TableCell className="text-gray-500">
                        {page * PAGE_SIZE + idx + 1}
                      </TableCell>
                      <TableCell>
                        <div className="min-w-0">
                          <div className="flex items-center gap-1.5">
                            <span className="font-medium text-gray-900 truncate">
                              {u.fullName || u.username}
                            </span>
                            {isSelf(u) && (
                              <Badge
                                variant="outline"
                                className="text-[10px] px-1.5 py-0 leading-4 shrink-0"
                              >
                                Bạn
                              </Badge>
                            )}
                            {u.isLocked && (
                              <Lock className="h-3.5 w-3.5 text-red-500 shrink-0" />
                            )}
                          </div>
                          <p className="text-xs text-gray-500 truncate">
                            @{u.username}
                          </p>
                        </div>
                      </TableCell>
                      <TableCell className="text-sm text-gray-600 truncate max-w-[200px]">
                        {u.email}
                      </TableCell>
                      <TableCell className="text-center">
                        <Badge className={cn("gap-0", roleStyles[u.role])}>
                          {roleIcons[u.role]}
                          {u.roleDisplayName}
                        </Badge>
                      </TableCell>
                      <TableCell className="text-center">
                        {u.isLocked ? (
                          <Badge className="bg-red-100 text-red-700">
                            Bị khóa
                          </Badge>
                        ) : (
                          <Badge
                            variant={u.isActive ? "success" : "secondary"}
                          >
                            {u.isActive ? "Hoạt động" : "Ngừng"}
                          </Badge>
                        )}
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {u.lastLoginAt
                          ? formatDateTime(u.lastLoginAt)
                          : "Chưa đăng nhập"}
                      </TableCell>
                      <TableCell className="text-center">
                        <DropdownMenu>
                          <DropdownMenuTrigger asChild>
                            <Button variant="ghost" size="icon">
                              <MoreHorizontal className="h-4 w-4" />
                            </Button>
                          </DropdownMenuTrigger>
                          <DropdownMenuContent align="end">
                            <DropdownMenuItem
                              onClick={() => openEditForm(u)}
                            >
                              <Pencil className="mr-2 h-4 w-4" />
                              Chỉnh sửa
                            </DropdownMenuItem>

                            {/* Toggle active (not self) */}
                            {!isSelf(u) && (
                              <DropdownMenuItem
                                onClick={() =>
                                  toggleActiveMutation.mutate({
                                    id: u.id,
                                    isActive: u.isActive,
                                  })
                                }
                              >
                                {u.isActive ? (
                                  <>
                                    <PowerOff className="mr-2 h-4 w-4" />
                                    Vô hiệu hóa
                                  </>
                                ) : (
                                  <>
                                    <Power className="mr-2 h-4 w-4" />
                                    Kích hoạt
                                  </>
                                )}
                              </DropdownMenuItem>
                            )}

                            {/* Unlock */}
                            {u.isLocked && (
                              <DropdownMenuItem
                                onClick={() => unlockMutation.mutate(u.id)}
                              >
                                <Unlock className="mr-2 h-4 w-4" />
                                Mở khóa
                              </DropdownMenuItem>
                            )}

                            {/* Delete (not self) */}
                            {!isSelf(u) && (
                              <>
                                <DropdownMenuSeparator />
                                <DropdownMenuItem
                                  className="text-red-600 focus:bg-red-50 focus:text-red-600"
                                  onClick={() => setDeleteTarget(u)}
                                >
                                  <Trash2 className="mr-2 h-4 w-4" />
                                  Xóa
                                </DropdownMenuItem>
                              </>
                            )}
                          </DropdownMenuContent>
                        </DropdownMenu>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {/* Pagination */}
              {users && users.totalPages > 1 && (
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
                        users.totalElements
                      )}
                    </span>{" "}
                    trên{" "}
                    <span className="font-medium">
                      {users.totalElements}
                    </span>{" "}
                    người dùng
                  </p>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={users.first}
                      onClick={() => setPage((p) => p - 1)}
                    >
                      <ChevronLeft className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={users.last}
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
                <UsersRound className="h-7 w-7 text-gray-400" />
              </div>
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {search
                  ? "Không tìm thấy người dùng nào"
                  : "Chưa có người dùng nào"}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {search
                  ? "Thử thay đổi từ khóa tìm kiếm."
                  : "Bắt đầu bằng cách thêm người dùng mới."}
              </p>
              {!search && (
                <Button
                  className="mt-4 gap-2 bg-rose-600 hover:bg-rose-700"
                  onClick={openCreateForm}
                >
                  <Plus className="h-4 w-4" />
                  Thêm người dùng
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
          <div className="relative z-10 w-full max-w-lg rounded-lg bg-white p-6 shadow-xl max-h-[90vh] overflow-y-auto">
            <h3 className="text-lg font-semibold text-gray-900">
              {editTarget ? "Chỉnh sửa người dùng" : "Thêm người dùng mới"}
            </h3>
            <p className="mt-1 text-sm text-gray-500">
              {editTarget
                ? `Cập nhật thông tin @${editTarget.username}.`
                : "Tạo tài khoản mới cho nhân viên."}
            </p>

            <form
              onSubmit={handleSubmit(onSubmit)}
              className="mt-5 space-y-4"
            >
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="space-y-2">
                  <Label htmlFor="username" required>
                    Tên đăng nhập
                  </Label>
                  <Input
                    id="username"
                    placeholder="VD: nguyenvana"
                    error={errors.username?.message}
                    disabled={!!editTarget}
                    {...register("username")}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="email" required>
                    Email
                  </Label>
                  <Input
                    id="email"
                    type="email"
                    placeholder="VD: email@example.com"
                    error={errors.email?.message}
                    {...register("email")}
                  />
                </div>
              </div>

              <div className="space-y-2">
                <Label htmlFor="fullName">Họ và tên</Label>
                <Input
                  id="fullName"
                  placeholder="VD: Nguyễn Văn A"
                  error={errors.fullName?.message}
                  {...register("fullName")}
                />
              </div>

              <div className="space-y-2">
                <Label htmlFor="password" required={!editTarget}>
                  {editTarget ? "Mật khẩu mới (bỏ trống nếu không đổi)" : "Mật khẩu"}
                </Label>
                <Input
                  id="password"
                  type="password"
                  placeholder={
                    editTarget
                      ? "Để trống nếu không thay đổi"
                      : "Tối thiểu 8 ký tự"
                  }
                  error={errors.password?.message}
                  {...register("password")}
                />
              </div>

              <div className="space-y-2">
                <Label htmlFor="role" required>
                  Vai trò
                </Label>
                <select
                  id="role"
                  {...register("role")}
                  className="flex h-10 w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
                >
                  {ROLE_OPTIONS.map((r) => (
                    <option key={r.value} value={r.value}>
                      {r.label}
                    </option>
                  ))}
                </select>
                {errors.role && (
                  <p className="text-xs text-red-500">
                    {errors.role.message}
                  </p>
                )}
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
                      Tạo mới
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
              Xác nhận xóa người dùng
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xóa tài khoản{" "}
              <span className="font-semibold">
                {deleteTarget.fullName || deleteTarget.username}
              </span>{" "}
              (@{deleteTarget.username})? Người dùng sẽ không thể đăng nhập
              sau khi bị xóa.
            </p>

            {deleteMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xóa người dùng thất bại. Vui lòng thử lại.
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
          <div className="space-y-1 flex-1">
            <div className="h-4 w-32 animate-pulse rounded bg-gray-200" />
            <div className="h-3 w-20 animate-pulse rounded bg-gray-100" />
          </div>
          <div className="h-4 w-40 animate-pulse rounded bg-gray-100" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-100" />
          <div className="h-4 w-28 animate-pulse rounded bg-gray-100" />
        </div>
      ))}
    </div>
  );
}
