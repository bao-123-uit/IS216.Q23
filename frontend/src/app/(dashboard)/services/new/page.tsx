"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { AxiosError } from "axios";
import { ArrowLeft, AlertCircle, Image as ImageIcon, Search, Star, Users, Check } from "lucide-react";

import { createService } from "@/lib/api/services";
import { getActiveStaffUsers } from "@/lib/api/users";
import { weddingServiceSchema, type WeddingServiceFormData } from "@/lib/validations";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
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

function StaffAvatar({ user, size = "md" }: { user: UserResponse; size?: "sm" | "md" | "lg" }) {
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

// ── Staff picker section ─────────────────────────────────────────────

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

export default function NewServicePage() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [serverError, setServerError] = useState("");
  const [selectedStaffIds, setSelectedStaffIds] = useState<string[]>([]);

  const usersQuery = useQuery({
    queryKey: ["users", "active-staff"],
    queryFn: getActiveStaffUsers,
  });

  const allUsers = usersQuery.data ?? [];

  const {
    register,
    handleSubmit,
    watch,
    setValue,
    formState: { errors },
  } = useForm<WeddingServiceFormData>({
    resolver: zodResolver(weddingServiceSchema),
    defaultValues: {
      code: "",
      name: "",
      unitPrice: undefined,
      unit: "",
      description: "",
      imagePath: "",
      borderColor: "#e5e7eb",
      isActive: true,
      qualifiedStaffIds: [],
    },
  });

  const watchedBorderColor = watch("borderColor");
  const watchedImagePath = watch("imagePath");
  const watchedIsActive = watch("isActive");

  const createMutation = useMutation({
    mutationFn: createService,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["services"] });
      router.push("/services");
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Tạo dịch vụ thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  function onSubmit(data: WeddingServiceFormData) {
    setServerError("");
    createMutation.mutate({
      code: data.code.toUpperCase(),
      name: data.name,
      unitPrice: data.unitPrice,
      unit: data.unit || undefined,
      description: data.description || undefined,
      imagePath: data.imagePath || undefined,
      borderColor: data.borderColor || undefined,
      isActive: data.isActive,
      qualifiedStaffIds: selectedStaffIds.length > 0 ? selectedStaffIds : null,
    });
  }

  function toggleStaff(uid: string) {
    setSelectedStaffIds((prev) =>
      prev.includes(uid) ? prev.filter((x) => x !== uid) : [...prev, uid]
    );
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      {/* Header */}
      <div className="flex items-center gap-4">
        <Link href="/services">
          <Button variant="ghost" size="icon">
            <ArrowLeft className="h-5 w-5" />
          </Button>
        </Link>
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Thêm dịch vụ mới</h1>
          <p className="mt-1 text-sm text-gray-500">
            Tạo dịch vụ mới vào danh mục tiệc cưới.
          </p>
        </div>
      </div>

      {/* Form */}
      <Card>
        <CardHeader>
          <CardTitle>Thông tin dịch vụ</CardTitle>
        </CardHeader>
        <CardContent>
          {serverError && (
            <div className="mb-5 flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
              <AlertCircle className="h-4 w-4 shrink-0" />
              {serverError}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-5">
            {/* Mã dịch vụ */}
            <div className="space-y-2">
              <Label htmlFor="code" required>Mã dịch vụ</Label>
              <Input
                id="code"
                placeholder="Nhập mã dịch vụ (VD: DV001)"
                error={errors.code?.message}
                {...register("code")}
              />
            </div>

            {/* Tên dịch vụ */}
            <div className="space-y-2">
              <Label htmlFor="name" required>Tên dịch vụ</Label>
              <Input
                id="name"
                placeholder="Nhập tên dịch vụ (VD: Trang trí hoa tươi)"
                error={errors.name?.message}
                {...register("name")}
              />
            </div>

            {/* Đơn giá + Đơn vị */}
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="unitPrice" required>Đơn giá (VNĐ)</Label>
                <Input
                  id="unitPrice"
                  type="number"
                  min={0}
                  step={1000}
                  placeholder="Nhập đơn giá (VD: 2000000)"
                  error={errors.unitPrice?.message}
                  {...register("unitPrice", { valueAsNumber: true })}
                />
              </div>
              <div className="space-y-2">
                <Label htmlFor="unit">Đơn vị tính</Label>
                <Input
                  id="unit"
                  placeholder="Nhập đơn vị (VD: bộ, gói, lần)"
                  error={errors.unit?.message}
                  {...register("unit")}
                />
                <p className="text-xs text-gray-500">Không bắt buộc. Ví dụ: bộ, gói, lần, tiệc.</p>
              </div>
            </div>

            {/* Trạng thái */}
            <div className="flex items-center justify-between rounded-lg border border-gray-200 px-4 py-3">
              <div>
                <p className="text-sm font-medium text-gray-900">Trạng thái</p>
                <p className="text-xs text-gray-500">
                  {watchedIsActive
                    ? "Dịch vụ đang hoạt động và có thể thêm vào đặt tiệc."
                    : "Dịch vụ ngừng hoạt động, không thể thêm vào đặt tiệc mới."}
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
                placeholder="Mô tả chi tiết về dịch vụ (không bắt buộc)..."
                className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-rose-500 focus:border-transparent resize-none"
                {...register("description")}
              />
              {errors.description && (
                <p className="text-xs text-red-600">{errors.description.message}</p>
              )}
            </div>

            {/* Đường dẫn ảnh + Preview */}
            <div className="space-y-3">
              <Label htmlFor="imagePath">Đường dẫn ảnh dịch vụ</Label>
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
                  <p className="text-xs text-gray-500">
                    Nhập URL đường dẫn ảnh dịch vụ. Ảnh sẽ được lưu vào cột image_path.
                  </p>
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
                  onChange={(e) =>
                    setValue("borderColor", e.target.value, { shouldDirty: true })
                  }
                  className="w-36"
                  error={errors.borderColor?.message}
                />
                <span className="text-xs text-gray-500">Màu CSS (hex, tên màu, rgb...)</span>
              </div>
              <p className="text-xs text-gray-500">
                Màu viền sẽ hiển thị trong danh sách và trang chi tiết dịch vụ.
              </p>
            </div>

            {/* Actions */}
            <div className="flex justify-end gap-3 pt-2">
              <Link href="/services">
                <Button type="button" variant="outline">Hủy</Button>
              </Link>
              <Button
                type="submit"
                className="bg-rose-600 hover:bg-rose-700"
                isLoading={createMutation.isPending}
              >
                Tạo dịch vụ
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
