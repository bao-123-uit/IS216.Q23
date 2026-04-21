"use client";

import { useState, useMemo } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { AxiosError } from "axios";
import { ArrowLeft, AlertCircle, ImageIcon, Search, Check, X } from "lucide-react";

import { createHall, getActiveHallTypes } from "@/lib/api/halls";
import { getActiveStaffUsers } from "@/lib/api/users";
import { hallSchema, type HallFormData } from "@/lib/validations";
import { cn } from "@/lib/utils";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import type { ApiResponse, UserResponse } from "@/types";

const BORDER_COLORS = [
  { label: "Hồng", hex: "#fb7185" },
  { label: "Đỏ", hex: "#f87171" },
  { label: "Cam", hex: "#fb923c" },
  { label: "Vàng", hex: "#facc15" },
  { label: "Xanh lá", hex: "#4ade80" },
  { label: "Xanh dương", hex: "#60a5fa" },
  { label: "Tím", hex: "#c084fc" },
  { label: "Xám", hex: "#9ca3af" },
];

const LS_KEY = "hall-border-colors";

function saveBorderColor(hallId: string, color: string) {
  try {
    const stored = localStorage.getItem(LS_KEY);
    const map = stored ? JSON.parse(stored) : {};
    map[hallId] = color;
    localStorage.setItem(LS_KEY, JSON.stringify(map));
  } catch {}
}

// ── Constants ─────────────────────────────────────────────────────────

const ELIGIBLE_STAFF_TYPES = ["WAITSTAFF", "RUNNER", "RECEPTIONIST", "PG_PB"];

const STAFF_TYPE_LABELS: Record<string, string> = {
  WAITSTAFF: "Phục vụ bàn",
  RUNNER: "Chạy bàn",
  RECEPTIONIST: "Lễ tân",
  PG_PB: "PG/PB",
};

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

// ── Staff Picker ───────────────────────────────────────────────────────

function StaffPicker({
  allStaff,
  selectedIds,
  onChange,
}: {
  allStaff: UserResponse[];
  selectedIds: string[];
  onChange: (ids: string[]) => void;
}) {
  const [search, setSearch] = useState("");

  const eligible = useMemo(
    () =>
      allStaff.filter(
        (u) =>
          u.isActive &&
          u.staffType != null &&
          ELIGIBLE_STAFF_TYPES.includes(u.staffType)
      ),
    [allStaff]
  );

  const filtered = useMemo(() => {
    if (!search) return eligible;
    const q = search.toLowerCase();
    return eligible.filter(
      (u) =>
        u.fullName.toLowerCase().includes(q) ||
        (u.staffType &&
          STAFF_TYPE_LABELS[u.staffType]?.toLowerCase().includes(q))
    );
  }, [eligible, search]);

  const selectedStaff = useMemo(
    () => allStaff.filter((u) => selectedIds.includes(u.id)),
    [allStaff, selectedIds]
  );

  function toggle(id: string) {
    onChange(
      selectedIds.includes(id)
        ? selectedIds.filter((s) => s !== id)
        : [...selectedIds, id]
    );
  }

  return (
    <div className="space-y-3">
      {/* Search */}
      <div className="relative">
        <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
        <Input
          placeholder="Tìm nhân viên theo tên hoặc vai trò..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="pl-9"
        />
      </div>

      {/* Grid of staff cards */}
      {eligible.length === 0 ? (
        <p className="py-6 text-center text-sm text-gray-500">
          Chưa có nhân viên phù hợp (WAITSTAFF / RUNNER / RECEPTIONIST / PG_PB).
        </p>
      ) : filtered.length === 0 ? (
        <p className="py-4 text-center text-sm text-gray-500">
          Không tìm thấy nhân viên nào.
        </p>
      ) : (
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-3 md:grid-cols-4 max-h-64 overflow-y-auto rounded-md border border-gray-200 p-2">
          {filtered.map((u) => {
            const selected = selectedIds.includes(u.id);
            return (
              <button
                key={u.id}
                type="button"
                onClick={() => toggle(u.id)}
                className={cn(
                  "relative flex flex-col items-center gap-1.5 rounded-lg border-2 p-2.5 text-center transition-all hover:bg-gray-50",
                  selected
                    ? "border-rose-500 bg-rose-50"
                    : "border-gray-200 bg-white"
                )}
              >
                {/* Check mark */}
                {selected && (
                  <div className="absolute right-1.5 top-1.5 flex h-4 w-4 items-center justify-center rounded-full bg-rose-500">
                    <Check className="h-2.5 w-2.5 text-white" />
                  </div>
                )}
                {/* Avatar */}
                <div
                  className={cn(
                    "h-9 w-9 rounded-full flex items-center justify-center text-white text-sm font-medium",
                    getAvatarColor(u.id)
                  )}
                >
                  {getInitials(u.fullName)}
                </div>
                {/* Name */}
                <span className="text-xs font-medium text-gray-900 line-clamp-1 w-full">
                  {u.fullName}
                </span>
                {/* Type badge */}
                {u.staffType && (
                  <span className="text-[10px] text-gray-500">
                    {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                  </span>
                )}
              </button>
            );
          })}
        </div>
      )}

      {/* Selected staff table */}
      {selectedStaff.length > 0 && (
        <div className="rounded-md border border-gray-200">
          <div className="bg-gray-50 px-3 py-2 text-xs font-semibold text-gray-600 border-b border-gray-200">
            Đã chọn ({selectedStaff.length} nhân viên)
          </div>
          <div className="divide-y divide-gray-100">
            {selectedStaff.map((u) => (
              <div
                key={u.id}
                className="grid grid-cols-3 gap-2 px-3 py-2 text-xs items-center"
              >
                <div className="flex items-center gap-2">
                  <div
                    className={cn(
                      "h-6 w-6 shrink-0 rounded-full flex items-center justify-center text-white text-[10px] font-medium",
                      getAvatarColor(u.id)
                    )}
                  >
                    {getInitials(u.fullName)}
                  </div>
                  <span className="truncate font-medium text-gray-900">
                    {u.fullName}
                  </span>
                </div>
                <span className="text-gray-600 text-center">
                  {u.staffType
                    ? STAFF_TYPE_LABELS[u.staffType] ?? u.staffType
                    : "—"}
                </span>
                <div className="flex items-center justify-between">
                  <span className="text-gray-500">
                    {u.yearsOfExperience != null
                      ? `${u.yearsOfExperience} năm KN`
                      : "—"}
                  </span>
                  <button
                    type="button"
                    onClick={() => toggle(u.id)}
                    className="ml-2 rounded p-0.5 text-gray-400 hover:bg-gray-100 hover:text-red-500 transition-colors"
                  >
                    <X className="h-3 w-3" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

// ── Main page ──────────────────────────────────────────────────────────

export default function NewHallPage() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [serverError, setServerError] = useState("");
  const [borderColor, setBorderColor] = useState("#9ca3af");
  const [selectedStaffIds, setSelectedStaffIds] = useState<string[]>([]);

  const hallTypesQuery = useQuery({
    queryKey: ["hallTypes", "active"],
    queryFn: getActiveHallTypes,
  });

  const usersQuery = useQuery({
    queryKey: ["users", "active"],
    queryFn: getActiveStaffUsers,
  });

  const hallTypes = hallTypesQuery.data ?? [];
  const allStaff = usersQuery.data ?? [];

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors },
  } = useForm<HallFormData>({
    resolver: zodResolver(hallSchema),
    defaultValues: {
      name: "",
      hallTypeId: "",
      maxTables: undefined,
      description: "",
      imagePath: "",
      isActive: true,
    },
  });

  const createMutation = useMutation({
    mutationFn: createHall,
    onSuccess: (created) => {
      saveBorderColor(created.id, borderColor);
      queryClient.invalidateQueries({ queryKey: ["halls"] });
      router.push("/halls");
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Tạo sảnh thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  function onSubmit(data: HallFormData) {
    setServerError("");
    createMutation.mutate({
      name: data.name,
      hallTypeId: data.hallTypeId,
      maxTables: data.maxTables,
      description: data.description || null,
      imagePath: data.imagePath || null,
      borderColor: borderColor || undefined,
      isActive: data.isActive ?? true,
      qualifiedStaffIds: selectedStaffIds.length > 0 ? selectedStaffIds : null,
    });
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      {/* Header */}
      <div className="flex items-center gap-4">
        <Link href="/halls">
          <Button variant="ghost" size="icon">
            <ArrowLeft className="h-5 w-5" />
          </Button>
        </Link>
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Thêm sảnh mới</h1>
          <p className="mt-1 text-sm text-gray-500">
            Tạo sảnh tiệc cưới mới trong hệ thống.
          </p>
        </div>
      </div>

      {/* Form */}
      <Card>
        <CardHeader>
          <CardTitle>Thông tin sảnh</CardTitle>
        </CardHeader>
        <CardContent>
          {serverError && (
            <div className="mb-5 flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
              <AlertCircle className="h-4 w-4 shrink-0" />
              {serverError}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-5">
            {/* Tên sảnh */}
            <div className="space-y-2">
              <Label htmlFor="name" required>
                Tên sảnh
              </Label>
              <Input
                id="name"
                placeholder="Nhập tên sảnh (VD: Sảnh Diamond)"
                error={errors.name?.message}
                {...register("name")}
              />
            </div>

            {/* Loại sảnh */}
            <div className="space-y-2">
              <Label htmlFor="hallTypeId" required>
                Loại sảnh
              </Label>
              {hallTypesQuery.isLoading ? (
                <div className="h-10 w-full animate-pulse rounded-md bg-gray-100" />
              ) : hallTypes.length > 0 ? (
                <div className="w-full">
                  <select
                    id="hallTypeId"
                    className={`flex h-10 w-full rounded-md border bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent ${
                      errors.hallTypeId
                        ? "border-red-500 focus:ring-red-500"
                        : "border-gray-300"
                    }`}
                    defaultValue=""
                    {...register("hallTypeId")}
                  >
                    <option value="" disabled>
                      Chọn loại sảnh
                    </option>
                    {hallTypes.map((ht) => (
                      <option key={ht.id} value={ht.id}>
                        {ht.name} ({ht.code}) - {ht.formattedPrice}/bàn
                      </option>
                    ))}
                  </select>
                  {errors.hallTypeId && (
                    <p className="mt-1 text-xs text-red-600">
                      {errors.hallTypeId.message}
                    </p>
                  )}
                </div>
              ) : (
                <div className="rounded-md border border-yellow-200 bg-yellow-50 px-4 py-3 text-sm text-yellow-700">
                  Chưa có loại sảnh nào. Vui lòng{" "}
                  <Link
                    href="/settings/hall-types"
                    className="font-medium underline"
                  >
                    tạo loại sảnh
                  </Link>{" "}
                  trước.
                </div>
              )}
            </div>

            {/* Số bàn tối đa */}
            <div className="space-y-2">
              <Label htmlFor="maxTables" required>
                Số bàn tối đa
              </Label>
              <Input
                id="maxTables"
                type="number"
                min={1}
                max={500}
                placeholder="Nhập số bàn tối đa (VD: 30)"
                error={errors.maxTables?.message}
                {...register("maxTables", { valueAsNumber: true })}
              />
            </div>

            {/* Ghi chú */}
            <div className="space-y-2">
              <Label htmlFor="description">Ghi chú</Label>
              <textarea
                id="description"
                rows={3}
                placeholder="Nhập ghi chú về sảnh (tùy chọn)"
                className={`flex w-full resize-none rounded-md border bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent ${
                  errors.description
                    ? "border-red-500 focus:ring-red-500"
                    : "border-gray-300"
                }`}
                {...register("description")}
              />
              {errors.description && (
                <p className="text-xs text-red-600">
                  {errors.description.message}
                </p>
              )}
            </div>

            {/* Trạng thái — above image */}
            <div className="flex items-center justify-between rounded-lg border border-gray-200 px-4 py-3">
              <div>
                <p className="text-sm font-medium text-gray-900">
                  Trạng thái hoạt động
                </p>
                <p className="text-xs text-gray-500">
                  Sảnh ngừng hoạt động sẽ không thể đặt tiệc mới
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

            {/* Ảnh sảnh */}
            <div className="space-y-2">
              <Label htmlFor="imagePath">Đường dẫn ảnh</Label>
              <div className="flex items-center gap-2">
                <ImageIcon className="h-4 w-4 shrink-0 text-gray-400" />
                <Input
                  id="imagePath"
                  placeholder="https://example.com/image.jpg"
                  error={errors.imagePath?.message}
                  {...register("imagePath")}
                />
              </div>
              {watch("imagePath") && (
                <div className="flex justify-center pt-1">
                  <div
                    className="overflow-hidden rounded-lg border-4"
                    style={{ borderColor }}
                  >
                    <img
                      src={watch("imagePath") ?? ""}
                      alt="Preview"
                      className="h-36 w-56 object-cover"
                      onError={(e) => {
                        (e.target as HTMLImageElement).style.display = "none";
                      }}
                    />
                  </div>
                </div>
              )}
            </div>

            {/* Màu viền khung ảnh */}
            <div className="space-y-2">
              <Label>Màu viền khung ảnh</Label>
              <div className="flex flex-wrap gap-2">
                {BORDER_COLORS.map(({ label, hex }) => (
                  <button
                    key={hex}
                    type="button"
                    title={label}
                    onClick={() => setBorderColor(hex)}
                    className="h-7 w-7 rounded-full transition-transform hover:scale-110"
                    style={{
                      backgroundColor: hex,
                      outline:
                        borderColor === hex ? `3px solid ${hex}` : "none",
                      outlineOffset: "2px",
                    }}
                  />
                ))}
              </div>
            </div>

            {/* Nhân viên đề cử */}
            <div className="space-y-2">
              <Label>
                Nhân viên đề cử cho dịch vụ
                <span className="ml-1 text-xs font-normal text-gray-500">
                  (WAITSTAFF / RUNNER / RECEPTIONIST / PG_PB, đang hoạt động)
                </span>
              </Label>
              {usersQuery.isLoading ? (
                <div className="h-32 w-full animate-pulse rounded-md bg-gray-100" />
              ) : (
                <StaffPicker
                  allStaff={allStaff}
                  selectedIds={selectedStaffIds}
                  onChange={setSelectedStaffIds}
                />
              )}
            </div>

            {/* Actions */}
            <div className="flex justify-end gap-3 pt-2">
              <Link href="/halls">
                <Button type="button" variant="outline">
                  Hủy
                </Button>
              </Link>
              <Button
                type="submit"
                className="bg-rose-600 hover:bg-rose-700"
                isLoading={createMutation.isPending}
                disabled={hallTypes.length === 0}
              >
                Tạo sảnh
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
