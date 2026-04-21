"use client";

import { useState, useEffect, useMemo, useRef } from "react";
import { useParams, useRouter, useSearchParams } from "next/navigation";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { AxiosError } from "axios";
import {
  ArrowLeft,
  Pencil,
  Trash2,
  AlertCircle,
  BellRing,
  Power,
  PowerOff,
  Image as ImageIcon,
  Search,
  Star,
  Users,
  Check,
  MessageSquare,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import {
  getServiceById,
  updateService,
  deleteService,
  activateService,
  deactivateService,
  getServiceReviews,
} from "@/lib/api/services";
import { getActiveStaffUsers } from "@/lib/api/users";
import { getBookingsByService } from "@/lib/api/bookings";
import type { StaffBookingInfo } from "@/lib/api/bookings";
import {
  weddingServiceSchema,
  type WeddingServiceFormData,
} from "@/lib/validations";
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
import type { ApiResponse, UserResponse } from "@/types";

// ── Constants ────────────────────────────────────────────────────────

const STAFF_TYPE_LABELS: Record<string, string> = {
  WAITSTAFF: "Phục vụ bàn",
  RUNNER: "Chạy bàn",
  RECEPTIONIST: "Lễ tân",
  PG_PB: "PG/PB",
  BARTENDER: "Pha chế",
  KITCHEN_STAFF: "Bếp",
  DECORATOR: "Trang trí",
  HOUSEKEEPING: "Dọn dẹp",
  SECURITY_VALET: "Bảo vệ/Giữ xe",
  SOUND_LIGHTING_TECHNICIAN: "Âm thanh/Ánh sáng",
  MC: "MC",
  MUSICIANS_BAND: "Ban nhạc",
  PHOTOGRAPHER: "Nhiếp ảnh",
  VIDEOGRAPHER: "Quay phim",
  MAKEUP_ARTIST: "Trang điểm",
  CHAUFFEUR_DRIVER: "Lái xe",
  BAKER_PASTRY_CHEF: "Bánh cưới",
};

const AVATAR_COLORS = [
  "bg-rose-400", "bg-blue-400", "bg-green-500", "bg-purple-400",
  "bg-amber-400", "bg-teal-400", "bg-pink-400", "bg-indigo-400",
];

function getAvatarColor(name: string) {
  const code = name.charCodeAt(0) + (name.charCodeAt(name.length - 1) || 0);
  return AVATAR_COLORS[code % AVATAR_COLORS.length];
}

function getInitials(fullName: string) {
  const parts = fullName.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[parts.length - 2][0] + parts[parts.length - 1][0]).toUpperCase();
}

// ── Shared sub-components ────────────────────────────────────────────

function StaffAvatar({
  user,
  size = "md",
}: {
  user: UserResponse;
  size?: "sm" | "md" | "lg";
}) {
  const sizeClass =
    size === "sm" ? "h-7 w-7 text-[11px]" :
    size === "lg" ? "h-11 w-11 text-sm" :
    "h-9 w-9 text-xs";
  return (
    <div
      title={user.fullName}
      className={cn(
        "rounded-full flex items-center justify-center text-white font-semibold shrink-0",
        getAvatarColor(user.fullName),
        sizeClass
      )}
    >
      {getInitials(user.fullName)}
    </div>
  );
}

function StarDisplay({ rating, max = 5 }: { rating: number | null; max?: number }) {
  if (rating == null) return <span className="text-sm text-gray-400">Chưa có đánh giá</span>;
  const rounded = Math.round(rating * 2) / 2;
  return (
    <div className="flex items-center gap-1">
      {Array.from({ length: max }).map((_, i) => (
        <Star
          key={i}
          className={cn(
            "h-5 w-5",
            i < rounded ? "text-amber-400 fill-amber-400" : "text-gray-200"
          )}
        />
      ))}
      <span className="ml-2 text-base font-semibold text-gray-900">{rating.toFixed(1)}</span>
      <span className="text-sm text-gray-500">/ 5</span>
    </div>
  );
}

// ── Staff picker (edit mode) ─────────────────────────────────────────

function StaffPickerSection({
  allUsers,
  selectedIds,
  onToggle,
}: {
  allUsers: UserResponse[];
  selectedIds: string[];
  onToggle: (id: string) => void;
}) {
  const [staffSearch, setStaffSearch] = useState("");

  const activeStaff = allUsers.filter((u) => u.isActive);

  const filtered = activeStaff.filter((u) =>
    !staffSearch ||
    u.fullName.toLowerCase().includes(staffSearch.toLowerCase()) ||
    (u.staffType && (STAFF_TYPE_LABELS[u.staffType] ?? u.staffType).toLowerCase().includes(staffSearch.toLowerCase()))
  );

  const selectedUsers = selectedIds
    .map((id) => allUsers.find((u) => u.id === id))
    .filter((u): u is UserResponse => u !== undefined);

  return (
    <div className="space-y-4 rounded-lg border border-gray-200 p-4">
      <div className="flex items-center gap-2">
        <Users className="h-4 w-4 text-rose-500" />
        <p className="text-sm font-medium text-gray-900">Nhân viên đề cử cho dịch vụ</p>
        {selectedIds.length > 0 && (
          <span className="ml-auto text-xs text-gray-500">
            Đã chọn {selectedIds.length} nhân viên
          </span>
        )}
      </div>

      {/* Search */}
      <div className="relative">
        <Search className="absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-gray-400" />
        <input
          type="text"
          placeholder="Tìm nhân viên theo tên hoặc chuyên môn..."
          value={staffSearch}
          onChange={(e) => setStaffSearch(e.target.value)}
          className="w-full rounded-md border border-gray-300 bg-white py-2 pl-8 pr-3 text-sm focus:outline-none focus:ring-2 focus:ring-rose-500 focus:border-transparent"
        />
      </div>

      {/* Grid card selection */}
      {activeStaff.length === 0 ? (
        <p className="py-4 text-center text-sm text-gray-400">
          Không có nhân viên nào đang hoạt động trong hệ thống.
        </p>
      ) : filtered.length === 0 ? (
        <p className="py-4 text-center text-sm text-gray-400">
          Không tìm thấy nhân viên phù hợp.
        </p>
      ) : (
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-3 max-h-64 overflow-y-auto pr-1">
          {filtered.map((u) => {
            const isSelected = selectedIds.includes(u.id);
            return (
              <button
                key={u.id}
                type="button"
                onClick={() => onToggle(u.id)}
                className={cn(
                  "relative flex flex-col items-center gap-2 rounded-lg border-2 p-3 text-center transition-all",
                  isSelected
                    ? "border-rose-500 bg-rose-50"
                    : "border-gray-200 bg-white hover:border-rose-300 hover:bg-rose-50/40"
                )}
              >
                {isSelected && (
                  <div className="absolute right-1.5 top-1.5 flex h-4 w-4 items-center justify-center rounded-full bg-rose-500">
                    <Check className="h-2.5 w-2.5 text-white" />
                  </div>
                )}
                <StaffAvatar user={u} size="lg" />
                <div className="w-full">
                  <p className="text-xs font-medium text-gray-900 leading-tight line-clamp-2">
                    {u.fullName}
                  </p>
                  {u.staffType && (
                    <span className="mt-1 inline-block rounded-full bg-gray-100 px-1.5 py-0.5 text-[10px] text-gray-600">
                      {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                    </span>
                  )}
                </div>
                <div className="flex items-center gap-2">
                  <span className="flex items-center gap-0.5 text-[10px] text-emerald-600">
                    <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" />
                    Đang làm
                  </span>
                  {u.rating != null && (
                    <span className="flex items-center gap-0.5 text-[10px] text-gray-500">
                      <Star className="h-2.5 w-2.5 fill-amber-400 text-amber-400" />
                      {u.rating.toFixed(1)}
                    </span>
                  )}
                </div>
              </button>
            );
          })}
        </div>
      )}

      {/* Selected staff table */}
      {selectedUsers.length > 0 && (
        <div className="border-t border-gray-100 pt-3">
          <p className="mb-2 text-xs font-medium text-gray-500">Nhân viên đã chọn:</p>
          <div className="overflow-hidden rounded-lg border border-gray-200">
            <table className="w-full text-sm">
              <tbody className="divide-y divide-gray-100">
                {selectedUsers.map((u) => (
                  <tr key={u.id} className="bg-white">
                    <td className="py-2 pl-3">
                      <div className="flex items-center gap-2">
                        <StaffAvatar user={u} size="sm" />
                        <span className="font-medium text-gray-900 text-xs">{u.fullName}</span>
                      </div>
                    </td>
                    <td className="py-2 px-2">
                      <div className="flex items-center gap-2 flex-wrap">
                        {u.staffType && (
                          <span className="rounded-full bg-blue-50 px-2 py-0.5 text-[10px] font-medium text-blue-700">
                            {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                          </span>
                        )}
                        <span className="flex items-center gap-0.5 text-[10px] text-emerald-600">
                          <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" />
                          Đang làm
                        </span>
                      </div>
                    </td>
                    <td className="py-2 px-2 text-xs text-gray-500">
                      {u.yearsOfExperience != null ? `${u.yearsOfExperience} năm KN` : "—"}
                    </td>
                    <td className="py-2 pr-3">
                      {u.rating != null ? (
                        <span className="flex items-center gap-0.5 text-xs">
                          <Star className="h-3 w-3 fill-amber-400 text-amber-400" />
                          <span className="font-medium text-gray-700">{u.rating.toFixed(1)}</span>
                        </span>
                      ) : (
                        <span className="text-xs text-gray-400">—</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}

// ── Main page ────────────────────────────────────────────────────────

export default function ServiceDetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();

  const canManage = hasRole(["ADMIN", "MANAGER"]);
  const canDelete = hasRole("ADMIN");

  const [isEditing, setIsEditing] = useState(
    searchParams.get("edit") === "true"
  );
  const [serverError, setServerError] = useState("");
  const [deleteConfirm, setDeleteConfirm] = useState(false);
  const [selectedStaffIds, setSelectedStaffIds] = useState<string[]>([]);

  // ── Queries ──────────────────────────────────────────────────────

  const serviceQuery = useQuery({
    queryKey: ["services", id],
    queryFn: () => getServiceById(id),
  });

  const usersQuery = useQuery({
    queryKey: ["users", "active-staff"],
    queryFn: getActiveStaffUsers,
  });

  const serviceBookingsQuery = useQuery({
    queryKey: ["bookings", "byService", id],
    queryFn: () => getBookingsByService(id),
    enabled: !!id,
  });

  const reviewsQuery = useQuery({
    queryKey: ["services", id, "reviews"],
    queryFn: () => getServiceReviews(id),
    enabled: !isEditing,
    retry: false,
  });

  const service = serviceQuery.data;
  const allUsers = usersQuery.data ?? [];

  // ── Form ─────────────────────────────────────────────────────────

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    formState: { errors, isDirty },
  } = useForm<WeddingServiceFormData>({
    resolver: zodResolver(weddingServiceSchema),
  });

  const watchedBorderColor = watch("borderColor");
  const watchedImagePath = watch("imagePath");

  useEffect(() => {
    if (service) {
      reset({
        code: service.code,
        name: service.name,
        unitPrice: service.unitPrice,
        unit: service.unit ?? "",
        description: service.description ?? "",
        imagePath: service.imagePath ?? "",
        borderColor: service.borderColor ?? "#e5e7eb",
        isActive: service.isActive,
        qualifiedStaffIds: service.qualifiedStaffIds ?? [],
      });
      setSelectedStaffIds(service.qualifiedStaffIds ?? []);
    }
  }, [service, reset]);

  // ── Mutations ────────────────────────────────────────────────────

  const updateMutation = useMutation({
    mutationFn: (data: WeddingServiceFormData) =>
      updateService(id, {
        code: data.code,
        name: data.name,
        unitPrice: data.unitPrice,
        unit: data.unit || undefined,
        description: data.description || undefined,
        imagePath: data.imagePath || undefined,
        borderColor: data.borderColor || undefined,
        isActive: data.isActive,
        qualifiedStaffIds: selectedStaffIds.length > 0 ? selectedStaffIds : null,
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(["services", id], updated);
      queryClient.invalidateQueries({ queryKey: ["services"] });
      setIsEditing(false);
      setServerError("");
    },
    onError: (error) => {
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

  const deleteMutation = useMutation({
    mutationFn: () => deleteService(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["services"] });
      router.push("/services");
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Xóa thất bại. Dịch vụ có thể đang được sử dụng."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
      setDeleteConfirm(false);
    },
  });

  const toggleActiveMutation = useMutation({
    mutationFn: () =>
      service?.isActive ? deactivateService(id) : activateService(id),
    onSuccess: (updated) => {
      queryClient.setQueryData(["services", id], updated);
      queryClient.invalidateQueries({ queryKey: ["services"] });
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(apiError?.message || "Thay đổi trạng thái thất bại.");
      }
    },
  });

  // ── Handlers ─────────────────────────────────────────────────────

  function onSubmit(data: WeddingServiceFormData) {
    setServerError("");
    updateMutation.mutate(data);
  }

  function handleCancel() {
    setIsEditing(false);
    setServerError("");
    if (service) {
      reset({
        code: service.code,
        name: service.name,
        unitPrice: service.unitPrice,
        unit: service.unit ?? "",
        description: service.description ?? "",
        imagePath: service.imagePath ?? "",
        borderColor: service.borderColor ?? "#e5e7eb",
        isActive: service.isActive,
        qualifiedStaffIds: service.qualifiedStaffIds ?? [],
      });
      setSelectedStaffIds(service.qualifiedStaffIds ?? []);
    }
  }

  function toggleStaff(uid: string) {
    setSelectedStaffIds((prev) =>
      prev.includes(uid) ? prev.filter((x) => x !== uid) : [...prev, uid]
    );
  }

  // ── Loading ───────────────────────────────────────────────────────

  if (serviceQuery.isLoading) {
    return (
      <div className="mx-auto max-w-2xl space-y-6">
        <div className="flex items-center gap-4">
          <div className="h-10 w-10 animate-pulse rounded-md bg-gray-200" />
          <div className="space-y-2">
            <div className="h-6 w-48 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-32 animate-pulse rounded bg-gray-100" />
          </div>
        </div>
        <Card>
          <CardContent className="p-6 space-y-4">
            {Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="space-y-2">
                <div className="h-4 w-24 animate-pulse rounded bg-gray-200" />
                <div className="h-10 w-full animate-pulse rounded bg-gray-100" />
              </div>
            ))}
          </CardContent>
        </Card>
      </div>
    );
  }

  // ── Not found ─────────────────────────────────────────────────────

  if (serviceQuery.isError || !service) {
    return (
      <div className="mx-auto max-w-2xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href="/services">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Chi tiết dịch vụ</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-gray-200 bg-white py-16">
          <BellRing className="h-12 w-12 text-gray-300" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">Không tìm thấy dịch vụ</h3>
          <p className="mt-1 text-sm text-gray-500">
            Dịch vụ không tồn tại hoặc đã bị xóa.
          </p>
          <Link href="/services" className="mt-4">
            <Button variant="outline">Quay lại danh sách</Button>
          </Link>
        </div>
      </div>
    );
  }

  // ── Derived data for view mode ────────────────────────────────────

  const qualifiedStaff = (service.qualifiedStaffIds ?? [])
    .map((uid) => allUsers.find((u) => u.id === uid))
    .filter((u): u is UserResponse => u !== undefined);

  const reviews = reviewsQuery.data ?? [];

  // ── Render ────────────────────────────────────────────────────────

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4">
          <Link href="/services">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <div>
            <h1 className="text-2xl font-bold text-gray-900">
              {isEditing ? "Chỉnh sửa dịch vụ" : service.name}
            </h1>
            <p className="mt-1 text-sm text-gray-500">
              {isEditing
                ? "Cập nhật thông tin dịch vụ."
                : `${service.code}${service.unit ? ` — ${service.unit}` : ""}`}
            </p>
          </div>
        </div>
        {canManage && !isEditing && (
          <div className="flex gap-2">
            <Button
              variant="outline"
              size="sm"
              className="gap-2"
              isLoading={toggleActiveMutation.isPending}
              onClick={() => toggleActiveMutation.mutate()}
            >
              {service.isActive ? (
                <>
                  <PowerOff className="h-4 w-4" />
                  <span className="hidden sm:inline">Ngừng</span>
                </>
              ) : (
                <>
                  <Power className="h-4 w-4" />
                  <span className="hidden sm:inline">Kích hoạt</span>
                </>
              )}
            </Button>
            <Button
              variant="outline"
              size="sm"
              className="gap-2"
              onClick={() => setIsEditing(true)}
            >
              <Pencil className="h-4 w-4" />
              <span className="hidden sm:inline">Sửa</span>
            </Button>
            {canDelete && (
              <Button
                variant="outline"
                size="sm"
                className="gap-2 text-red-600 hover:bg-red-50 hover:text-red-700"
                onClick={() => setDeleteConfirm(true)}
              >
                <Trash2 className="h-4 w-4" />
                <span className="hidden sm:inline">Xóa</span>
              </Button>
            )}
          </div>
        )}
      </div>

      {/* Server error */}
      {serverError && (
        <div className="flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {serverError}
        </div>
      )}

      {/* Content */}
      {isEditing ? (
        /* ── Edit mode ──────────────────────────────────────────── */
        <Card>
          <CardHeader>
            <CardTitle>Thông tin dịch vụ</CardTitle>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-5">
              {/* Mã dịch vụ */}
              <div className="space-y-2">
                <Label htmlFor="code" required>Mã dịch vụ</Label>
                <Input
                  id="code"
                  placeholder="VD: DV001"
                  error={errors.code?.message}
                  {...register("code")}
                />
              </div>

              {/* Tên dịch vụ */}
              <div className="space-y-2">
                <Label htmlFor="name" required>Tên dịch vụ</Label>
                <Input
                  id="name"
                  placeholder="VD: Trang trí hoa tươi"
                  error={errors.name?.message}
                  {...register("name")}
                />
              </div>

              {/* Đơn giá + Đơn vị */}
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="space-y-2">
                  <Label htmlFor="unitPrice" required>Đơn giá (VND)</Label>
                  <Input
                    id="unitPrice"
                    type="number"
                    min={0}
                    step={1000}
                    placeholder="VD: 500000"
                    error={errors.unitPrice?.message}
                    {...register("unitPrice", { valueAsNumber: true })}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="unit">Đơn vị tính</Label>
                  <Input
                    id="unit"
                    placeholder="VD: bộ, gói, buổi..."
                    error={errors.unit?.message}
                    {...register("unit")}
                  />
                </div>
              </div>

              {/* Trạng thái */}
              <div className="flex items-center justify-between rounded-lg border border-gray-200 px-4 py-3">
                <div>
                  <p className="text-sm font-medium text-gray-900">Trạng thái</p>
                  <p className="text-xs text-gray-500">
                    Dịch vụ không hoạt động sẽ không thể thêm vào đặt tiệc mới.
                  </p>
                </div>
                <label className="relative inline-flex cursor-pointer items-center">
                  <input
                    type="checkbox"
                    className="peer sr-only"
                    {...register("isActive")}
                  />
                  <div className="peer h-6 w-11 rounded-full bg-gray-200 after:absolute after:left-[2px] after:top-[2px] after:h-5 after:w-5 after:rounded-full after:bg-white after:transition-all after:content-[''] peer-checked:bg-rose-600 peer-checked:after:translate-x-full peer-focus:outline-none" />
                </label>
              </div>

              {/* Nhân viên đề cử */}
              <StaffPickerSection
                allUsers={allUsers}
                selectedIds={selectedStaffIds}
                onToggle={toggleStaff}
              />

              {/* Mô tả */}
              <div className="space-y-2">
                <Label htmlFor="description">Mô tả</Label>
                <textarea
                  id="description"
                  rows={3}
                  placeholder="Mô tả chi tiết về dịch vụ..."
                  className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-rose-500 focus:border-transparent resize-none"
                  {...register("description")}
                />
                {errors.description && (
                  <p className="text-xs text-red-600">{errors.description.message}</p>
                )}
              </div>

              {/* Đường dẫn ảnh + Preview khung */}
              <div className="space-y-3">
                <Label htmlFor="imagePath">Đường dẫn ảnh</Label>
                <div className="flex items-start gap-3">
                  <div
                    className="shrink-0 h-16 w-16 rounded-md overflow-hidden flex items-center justify-center bg-gray-50"
                    style={{
                      borderWidth: "2px",
                      borderStyle: "solid",
                      borderColor: watchedBorderColor || "#e5e7eb",
                    }}
                  >
                    {watchedImagePath ? (
                      // eslint-disable-next-line @next/next/no-img-element
                      <img
                        src={watchedImagePath}
                        alt="preview"
                        className="h-full w-full object-cover"
                        onError={(e) => {
                          (e.currentTarget as HTMLImageElement).style.display = "none";
                        }}
                      />
                    ) : (
                      <ImageIcon className="h-6 w-6 text-gray-300" />
                    )}
                  </div>
                  <div className="flex-1 space-y-2">
                    <Input
                      id="imagePath"
                      placeholder="https://example.com/image.jpg"
                      error={errors.imagePath?.message}
                      {...register("imagePath")}
                    />
                    <p className="text-xs text-gray-500">Nhập URL đường dẫn ảnh dịch vụ.</p>
                  </div>
                </div>
              </div>

              {/* Màu viền khung ảnh */}
              <div className="space-y-2">
                <Label htmlFor="borderColor">Màu viền khung ảnh</Label>
                <div className="flex items-center gap-3">
                  <input
                    type="color"
                    id="borderColor"
                    className="h-10 w-14 cursor-pointer rounded-md border border-gray-300 p-1"
                    {...register("borderColor")}
                  />
                  <Input
                    placeholder="#e5e7eb"
                    value={watchedBorderColor ?? ""}
                    onChange={(e) => setValue("borderColor", e.target.value, { shouldDirty: true })}
                    className="w-36"
                    error={errors.borderColor?.message}
                  />
                  <span className="text-xs text-gray-500">Màu CSS (hex, tên màu, rgb...)</span>
                </div>
              </div>

              {/* Actions */}
              <div className="flex justify-end gap-3 pt-2">
                <Button type="button" variant="outline" onClick={handleCancel}>
                  Hủy
                </Button>
                <Button
                  type="submit"
                  className="bg-rose-600 hover:bg-rose-700"
                  isLoading={updateMutation.isPending}
                  disabled={!isDirty && selectedStaffIds.join(",") === (service.qualifiedStaffIds ?? []).join(",")}
                >
                  Lưu thay đổi
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>
      ) : (
        /* ── View mode ──────────────────────────────────────────── */
        <>
          <Card>
            <CardHeader>
              <CardTitle>Thông tin dịch vụ</CardTitle>
              <CardDescription>Chi tiết dịch vụ tiệc cưới.</CardDescription>
            </CardHeader>
            <CardContent>
              <dl className="divide-y divide-gray-100">
                <DetailRow
                  label="Mã dịch vụ"
                  value={<span className="font-mono text-sm">{service.code}</span>}
                />
                <DetailRow label="Tên dịch vụ" value={service.name} />
                <DetailRow
                  label="Đơn giá"
                  value={
                    <span className="text-base font-semibold text-gray-900">
                      {service.formattedPrice}
                    </span>
                  }
                />
                <DetailRow label="Đơn vị tính" value={service.unit || "Không có"} />
                <DetailRow
                  label="Mô tả"
                  value={
                    service.description ? (
                      <span className="whitespace-pre-wrap">{service.description}</span>
                    ) : (
                      "Không có"
                    )
                  }
                />
                <DetailRow
                  label="Trạng thái"
                  value={
                    <Badge variant={service.isActive ? "success" : "secondary"}>
                      {service.isActive ? "Hoạt động" : "Ngừng hoạt động"}
                    </Badge>
                  }
                />
                <DetailRow
                  label="Ngày tạo"
                  value={new Date(service.createdAt).toLocaleString("vi-VN")}
                />
                <DetailRow
                  label="Cập nhật lần cuối"
                  value={new Date(service.updatedAt).toLocaleString("vi-VN")}
                />
              </dl>

              {/* Ảnh dịch vụ */}
              <div className="mt-6 border-t border-gray-100 pt-6">
                <p className="mb-3 text-sm font-medium text-gray-500">Ảnh dịch vụ</p>
                <div className="flex items-start gap-4">
                  <div
                    className={cn(
                      "shrink-0 h-24 w-24 rounded-lg overflow-hidden flex items-center justify-center",
                      !service.imagePath && "bg-gray-50"
                    )}
                    style={{
                      borderWidth: "3px",
                      borderStyle: "solid",
                      borderColor: service.borderColor || "#e5e7eb",
                    }}
                  >
                    {service.imagePath ? (
                      // eslint-disable-next-line @next/next/no-img-element
                      <img
                        src={service.imagePath}
                        alt={service.name}
                        className="h-full w-full object-cover"
                      />
                    ) : (
                      <ImageIcon className="h-8 w-8 text-gray-300" />
                    )}
                  </div>
                  <div className="space-y-1 text-sm">
                    <p className="text-gray-500">
                      <span className="font-medium text-gray-700">Đường dẫn: </span>
                      {service.imagePath ? (
                        <a
                          href={service.imagePath}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="text-rose-600 hover:underline break-all"
                        >
                          {service.imagePath}
                        </a>
                      ) : (
                        "Chưa có ảnh"
                      )}
                    </p>
                    <p className="flex items-center gap-2 text-gray-500">
                      <span className="font-medium text-gray-700">Màu viền: </span>
                      {service.borderColor ? (
                        <>
                          <span
                            className="inline-block h-4 w-4 rounded border border-gray-200"
                            style={{ backgroundColor: service.borderColor }}
                          />
                          <span>{service.borderColor}</span>
                        </>
                      ) : (
                        "Mặc định"
                      )}
                    </p>
                  </div>
                </div>
              </div>
            </CardContent>
          </Card>

          {/* ── Nhân viên đề cử cho dịch vụ ── */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Users className="h-4 w-4 text-rose-500" />
                Nhân viên đề cử cho dịch vụ
              </CardTitle>
              <CardDescription>
                Danh sách nhân viên có chuyên môn phù hợp với dịch vụ này.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {qualifiedStaff.length === 0 ? (
                <div className="flex flex-col items-center justify-center py-8 text-center">
                  <Users className="h-8 w-8 text-gray-300" />
                  <p className="mt-2 text-sm text-gray-500">
                    Chưa có nhân viên nào được đề cử cho dịch vụ này.
                  </p>
                </div>
              ) : (
                <div className="overflow-hidden rounded-lg border border-gray-200">
                  <table className="w-full text-sm">
                    <thead className="bg-gray-50">
                      <tr className="text-left">
                        <th className="py-2.5 pl-3 pr-2 text-xs font-medium text-gray-500">Nhân viên</th>
                        <th className="py-2.5 px-2 text-xs font-medium text-gray-500">Chuyên môn</th>
                        <th className="py-2.5 px-2 text-xs font-medium text-gray-500">Kinh nghiệm</th>
                        <th className="py-2.5 pr-3 text-xs font-medium text-gray-500">Đánh giá</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                      {qualifiedStaff.map((u) => (
                        <tr key={u.id} className="bg-white hover:bg-gray-50">
                          <td className="py-3 pl-3 pr-2">
                            <div className="flex items-center gap-2.5">
                              <StaffAvatar user={u} size="sm" />
                              <div>
                                <p className="font-medium text-gray-900">{u.fullName}</p>
                                <span className={cn(
                                  "inline-flex items-center gap-1 text-[10px]",
                                  u.isActive ? "text-emerald-600" : "text-gray-400"
                                )}>
                                  <span className={cn("h-1.5 w-1.5 rounded-full", u.isActive ? "bg-emerald-500" : "bg-gray-400")} />
                                  {u.isActive ? "Đang làm việc" : "Nghỉ"}
                                </span>
                              </div>
                            </div>
                          </td>
                          <td className="py-3 px-2">
                            {u.staffType ? (
                              <span className="rounded-full bg-blue-50 px-2 py-0.5 text-xs font-medium text-blue-700">
                                {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                              </span>
                            ) : (
                              <span className="text-gray-400">—</span>
                            )}
                          </td>
                          <td className="py-3 px-2 text-gray-600">
                            {u.yearsOfExperience != null ? `${u.yearsOfExperience} năm` : "—"}
                          </td>
                          <td className="py-3 pr-3">
                            {u.rating != null ? (
                              <span className="flex items-center gap-0.5">
                                <Star className="h-3.5 w-3.5 fill-amber-400 text-amber-400" />
                                <span className="text-sm font-medium text-gray-700">
                                  {u.rating.toFixed(1)}
                                </span>
                              </span>
                            ) : (
                              <span className="text-gray-400">—</span>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </CardContent>
          </Card>

          {/* ── Đánh giá sao dịch vụ ── */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Star className="h-4 w-4 text-amber-400 fill-amber-400" />
                Đánh giá sao dịch vụ
              </CardTitle>
              <CardDescription>
                Điểm chất lượng trung bình từ các tiệc đã sử dụng dịch vụ này.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <StarDisplay rating={service.rating} />
            </CardContent>
          </Card>

          {/* ── Đánh giá dịch vụ (nhận xét từ khách) ── */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <MessageSquare className="h-4 w-4 text-blue-500" />
                Đánh giá dịch vụ
              </CardTitle>
              <CardDescription>
                Nhận xét của khách hàng sau tiệc.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {reviewsQuery.isLoading ? (
                <div className="space-y-3">
                  {Array.from({ length: 3 }).map((_, i) => (
                    <div key={i} className="h-16 animate-pulse rounded-lg bg-gray-100" />
                  ))}
                </div>
              ) : reviewsQuery.isError || reviews.length === 0 ? (
                <div className="flex flex-col items-center justify-center py-8 text-center">
                  <MessageSquare className="h-8 w-8 text-gray-300" />
                  <p className="mt-2 text-sm text-gray-500">
                    Chưa có đánh giá nào cho dịch vụ này.
                  </p>
                </div>
              ) : (
                <div className="space-y-3">
                  {reviews.map((review) => (
                    <div
                      key={review.id}
                      className="rounded-lg border border-gray-100 bg-gray-50 p-4"
                    >
                      <div className="flex items-start justify-between gap-3">
                        <div className="flex-1">
                          {review.customerName && (
                            <p className="text-sm font-medium text-gray-900">
                              {review.customerName}
                            </p>
                          )}
                          {review.serviceComment && (
                            <p className="mt-1 text-sm text-gray-700">
                              {review.serviceComment}
                            </p>
                          )}
                          {review.bookingDate && (
                            <p className="mt-1.5 text-xs text-gray-400">
                              {new Date(review.bookingDate).toLocaleDateString("vi-VN")}
                            </p>
                          )}
                        </div>
                        {review.serviceRating != null && (
                          <div className="flex items-center gap-0.5 shrink-0">
                            {Array.from({ length: 5 }).map((_, i) => (
                              <Star
                                key={i}
                                className={cn(
                                  "h-4 w-4",
                                  i < (review.serviceRating ?? 0)
                                    ? "fill-amber-400 text-amber-400"
                                    : "text-gray-200"
                                )}
                              />
                            ))}
                          </div>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </>
      )}

      {/* Service booking calendar */}
      {!isEditing && (
        <ServiceCalendar
          bookings={serviceBookingsQuery.data ?? []}
          isLoading={serviceBookingsQuery.isLoading}
        />
      )}

      {/* Delete confirmation dialog */}
      {deleteConfirm && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setDeleteConfirm(false)}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
            <h3 className="text-lg font-semibold text-gray-900">Xác nhận xóa dịch vụ</h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xóa dịch vụ{" "}
              <span className="font-semibold">{service.name}</span> ({service.code})?
              Hành động này không thể hoàn tác.
            </p>

            {deleteMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xóa thất bại. Dịch vụ có thể đang được sử dụng trong đặt tiệc.
              </div>
            )}

            <div className="mt-5 flex justify-end gap-3">
              <Button
                variant="outline"
                onClick={() => {
                  setDeleteConfirm(false);
                  deleteMutation.reset();
                }}
              >
                Hủy
              </Button>
              <Button
                variant="destructive"
                isLoading={deleteMutation.isPending}
                onClick={() => deleteMutation.mutate()}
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

// ── Calendar helpers ─────────────────────────────────────────────────

const MONTH_NAMES_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];
const DAY_NAMES_VI = ["CN", "T2", "T3", "T4", "T5", "T6", "T7"];

// ── Service Booking Calendar ──────────────────────────────────────────

function ServiceCalendar({
  bookings,
  isLoading,
}: {
  bookings: StaffBookingInfo[];
  isLoading: boolean;
}) {
  const router = useRouter();
  const today = new Date();
  const [viewYear, setViewYear] = useState(today.getFullYear());
  const [viewMonth, setViewMonth] = useState(today.getMonth());
  const [popupDate, setPopupDate] = useState<string | null>(null);
  const [popupAnchor, setPopupAnchor] = useState<DOMRect | null>(null);
  const popupRef = useRef<HTMLDivElement>(null);

  const todayStr = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;

  const bookingMap = useMemo(() => {
    const m = new Map<string, StaffBookingInfo[]>();
    for (const b of bookings) {
      const list = m.get(b.weddingDate) ?? [];
      list.push(b);
      m.set(b.weddingDate, list);
    }
    return m;
  }, [bookings]);

  const firstDow = new Date(viewYear, viewMonth, 1).getDay();
  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();

  useEffect(() => {
    if (!popupDate) return;
    function handler(e: MouseEvent) {
      if (popupRef.current && !popupRef.current.contains(e.target as Node)) {
        setPopupDate(null);
      }
    }
    document.addEventListener("mousedown", handler);
    return () => document.removeEventListener("mousedown", handler);
  }, [popupDate]);

  function prevMonth() {
    if (viewMonth === 0) { setViewMonth(11); setViewYear((y) => y - 1); }
    else setViewMonth((m) => m - 1);
  }
  function nextMonth() {
    if (viewMonth === 11) { setViewMonth(0); setViewYear((y) => y + 1); }
    else setViewMonth((m) => m + 1);
  }

  return (
    <Card>
      <CardHeader className="pb-3">
        <div className="flex items-center justify-between">
          <CardTitle className="flex items-center gap-2 text-base">
            <CalendarDays className="h-5 w-5 text-rose-500" />
            Lịch xuất hiện trong tiệc
          </CardTitle>
          <div className="flex items-center gap-1">
            <Button variant="ghost" size="icon" className="h-7 w-7" onClick={prevMonth}>
              <ChevronLeft className="h-4 w-4" />
            </Button>
            <span className="w-28 text-center text-sm font-medium text-gray-700">
              {MONTH_NAMES_VI[viewMonth]} {viewYear}
            </span>
            <Button variant="ghost" size="icon" className="h-7 w-7" onClick={nextMonth}>
              <ChevronRight className="h-4 w-4" />
            </Button>
          </div>
        </div>
      </CardHeader>
      <CardContent>
        {isLoading ? (
          <div className="h-52 animate-pulse rounded-md bg-gray-100" />
        ) : (
          <>
            <div className="grid grid-cols-7 mb-1">
              {DAY_NAMES_VI.map((d) => (
                <div key={d} className="py-1 text-center text-xs font-medium text-gray-400">
                  {d}
                </div>
              ))}
            </div>

            <div className="relative grid grid-cols-7 gap-0.5">
              {Array.from({ length: firstDow }).map((_, i) => (
                <div key={`pad-${i}`} />
              ))}

              {Array.from({ length: daysInMonth }).map((_, idx) => {
                const day = idx + 1;
                const dateStr = `${viewYear}-${String(viewMonth + 1).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
                const dayBookings = bookingMap.get(dateStr) ?? [];
                const hasMorning = dayBookings.some((b) => b.shift === "MORNING");
                const hasEvening = dayBookings.some((b) => b.shift === "EVENING");
                const isToday = dateStr === todayStr;
                const isOpen = popupDate === dateStr;

                return (
                  <div
                    key={day}
                    className={cn(
                      "flex flex-col items-center rounded-md px-0.5 py-1.5 text-xs transition-colors",
                      dayBookings.length > 0 ? "cursor-pointer hover:bg-gray-50" : "cursor-default",
                      isToday && "bg-rose-50",
                      isOpen && "ring-1 ring-rose-400",
                    )}
                    onClick={(e) => {
                      if (!dayBookings.length) return;
                      if (isOpen) { setPopupDate(null); return; }
                      setPopupDate(dateStr);
                      setPopupAnchor(e.currentTarget.getBoundingClientRect());
                    }}
                  >
                    <span className={cn("font-medium", isToday ? "text-rose-600 font-bold" : "text-gray-700")}>
                      {day}
                    </span>
                    <div className="mt-0.5 flex h-2 items-center gap-0.5">
                      {hasMorning && <span className="h-1.5 w-1.5 rounded-full bg-rose-400" />}
                      {hasEvening && <span className="h-1.5 w-1.5 rounded-full bg-blue-400" />}
                    </div>
                  </div>
                );
              })}
            </div>

            <div className="mt-3 flex flex-wrap gap-x-5 gap-y-1.5 border-t border-gray-100 pt-3 text-xs text-gray-500">
              <span className="flex items-center gap-1.5">
                <span className="h-2 w-2 rounded-full bg-rose-400" />Ca sáng
              </span>
              <span className="flex items-center gap-1.5">
                <span className="h-2 w-2 rounded-full bg-blue-400" />Ca tối
              </span>
              <span className="flex items-center gap-1.5">
                <span className="inline-block h-4 w-4 rounded-md bg-rose-50 ring-1 ring-rose-300" />
                Hôm nay
              </span>
            </div>

            {popupDate && popupAnchor && (() => {
              const bs = bookingMap.get(popupDate) ?? [];
              const [y, mo, d] = popupDate.split("-").map(Number);
              const label = new Date(y, mo - 1, d).toLocaleDateString("vi-VN", {
                weekday: "long", day: "numeric", month: "long", year: "numeric",
              });
              return (
                <div
                  ref={popupRef}
                  className="fixed z-50 w-64 rounded-lg border border-gray-200 bg-white p-3 shadow-xl"
                  style={{
                    top: popupAnchor.bottom + 8 + window.scrollY,
                    left: Math.min(popupAnchor.left, window.innerWidth - 272),
                  }}
                >
                  <p className="mb-2 border-b border-gray-100 pb-1.5 text-xs font-semibold capitalize text-gray-500">
                    {label}
                  </p>
                  <div className="max-h-52 space-y-1 overflow-y-auto">
                    {bs.map((b) => (
                      <button
                        key={b.id}
                        className="w-full rounded-md px-2 py-1.5 text-left transition-colors hover:bg-gray-50"
                        onClick={() => router.push(`/bookings/${b.id}`)}
                      >
                        <div className="flex items-center gap-1.5">
                          <span className={cn(
                            "shrink-0 rounded px-1.5 py-0.5 text-xs font-medium",
                            b.shift === "MORNING" ? "bg-rose-100 text-rose-700" : "bg-blue-100 text-blue-700",
                          )}>
                            {b.shift === "MORNING" ? "Sáng" : "Tối"}
                          </span>
                          <span className="truncate font-mono text-xs text-gray-500">{b.code}</span>
                        </div>
                        <p className="mt-0.5 truncate text-xs text-gray-700">
                          {b.groomName} &amp; {b.brideName}
                        </p>
                      </button>
                    ))}
                  </div>
                </div>
              );
            })()}
          </>
        )}
      </CardContent>
    </Card>
  );
}

// ── Detail row ──────────────────────────────────────────────────────

function DetailRow({
  label,
  value,
}: {
  label: string;
  value: React.ReactNode;
}) {
  return (
    <div className="flex flex-col gap-1 py-3 sm:flex-row sm:items-center sm:gap-4">
      <dt className="w-40 shrink-0 text-sm text-gray-500">{label}</dt>
      <dd className="text-sm font-medium text-gray-900">{value}</dd>
    </div>
  );
}
