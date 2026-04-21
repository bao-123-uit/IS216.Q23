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
  Building2,
  Image as ImageIcon,
  Search,
  Star,
  X,
  Check,
  Users,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import {
  getHallById,
  updateHall,
  deleteHall,
  getActiveHallTypes,
} from "@/lib/api/halls";
import { getActiveStaffUsers } from "@/lib/api/users";
import { searchBookings } from "@/lib/api/bookings";
import { hallSchema, type HallFormData } from "@/lib/validations";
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
import type { ApiResponse, UserResponse, BookingResponse } from "@/types";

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
        (u.staffType && STAFF_TYPE_LABELS[u.staffType]?.toLowerCase().includes(q))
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
                  {u.staffType ? (STAFF_TYPE_LABELS[u.staffType] ?? u.staffType) : "—"}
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

// ── Calendar helpers ──────────────────────────────────────────────────

const MONTH_NAMES_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];
const DAY_NAMES_VI = ["CN", "T2", "T3", "T4", "T5", "T6", "T7"];

// ── Hall Booking Calendar ──────────────────────────────────────────────

function HallCalendar({
  bookings,
  isLoading,
}: {
  bookings: BookingResponse[];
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
    const m = new Map<string, BookingResponse[]>();
    for (const b of bookings) {
      if (b.status === "CANCELLED") continue;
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
            Lịch đặt tiệc của sảnh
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
            {/* Day-of-week header */}
            <div className="grid grid-cols-7 mb-1">
              {DAY_NAMES_VI.map((d) => (
                <div key={d} className="py-1 text-center text-xs font-medium text-gray-400">
                  {d}
                </div>
              ))}
            </div>

            {/* Day cells */}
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

            {/* Legend */}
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

            {/* Popup */}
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

// ── Star rating display ────────────────────────────────────────────────

function StarRating({ rating }: { rating: number | null }) {
  if (rating == null) return <span className="text-gray-400 text-sm">Chưa có đánh giá</span>;

  const full = Math.floor(rating);
  const half = rating - full >= 0.5;

  return (
    <div className="flex items-center gap-1" title={`${rating.toFixed(1)} / 5`}>
      {Array.from({ length: 5 }).map((_, i) => (
        <Star
          key={i}
          className={cn(
            "h-5 w-5",
            i < full
              ? "fill-yellow-400 text-yellow-400"
              : i === full && half
                ? "fill-yellow-200 text-yellow-400"
                : "fill-gray-100 text-gray-300"
          )}
        />
      ))}
      <span className="ml-1 text-sm font-medium text-gray-700">
        {rating.toFixed(1)}
        <span className="text-gray-400 font-normal"> / 5</span>
      </span>
    </div>
  );
}

// ── Main page ──────────────────────────────────────────────────────────

export default function HallDetailPage() {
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

  // ── Queries ──────────────────────────────────────────────────────────

  const hallQuery = useQuery({
    queryKey: ["halls", id],
    queryFn: () => getHallById(id),
  });

  const hallBookingsQuery = useQuery({
    queryKey: ["bookings", "byHall", id],
    queryFn: () => searchBookings({ hallId: id }, 0, 500),
    enabled: !!id,
  });

  const hallTypesQuery = useQuery({
    queryKey: ["hallTypes", "active"],
    queryFn: getActiveHallTypes,
    enabled: isEditing,
  });

  const usersQuery = useQuery({
    queryKey: ["users", "active"],
    queryFn: getActiveStaffUsers,
  });

  const hall = hallQuery.data;
  const hallTypes = hallTypesQuery.data ?? [];
  const allStaff = usersQuery.data ?? [];

  // ── Form ─────────────────────────────────────────────────────────────

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    formState: { errors, isDirty },
  } = useForm<HallFormData>({
    resolver: zodResolver(hallSchema),
  });

  const watchedBorderColor = watch("borderColor");
  const watchedImagePath = watch("imagePath");

  useEffect(() => {
    if (hall) {
      reset({
        name: hall.name,
        hallTypeId: hall.hallTypeId,
        maxTables: hall.maxTables,
        description: hall.description ?? "",
        imagePath: hall.imagePath ?? "",
        borderColor: hall.borderColor ?? "#e5e7eb",
        isActive: hall.isActive,
      });
      setSelectedStaffIds(hall.qualifiedStaffIds ?? []);
    }
  }, [hall, reset]);

  // ── Mutations ────────────────────────────────────────────────────────

  const updateMutation = useMutation({
    mutationFn: (data: HallFormData) =>
      updateHall(id, {
        name: data.name,
        hallTypeId: data.hallTypeId,
        maxTables: data.maxTables,
        description: data.description || null,
        imagePath: data.imagePath || null,
        borderColor: data.borderColor || undefined,
        isActive: data.isActive,
        qualifiedStaffIds:
          selectedStaffIds.length > 0 ? selectedStaffIds : null,
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(["halls", id], updated);
      queryClient.invalidateQueries({ queryKey: ["halls"] });
      setIsEditing(false);
      setServerError("");
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Cập nhật sảnh thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  const deleteMutation = useMutation({
    mutationFn: () => deleteHall(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["halls"] });
      router.push("/halls");
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message ||
            "Xóa sảnh thất bại. Sảnh có thể đang được sử dụng."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
      setDeleteConfirm(false);
    },
  });

  // ── Handlers ─────────────────────────────────────────────────────────

  function onSubmit(data: HallFormData) {
    setServerError("");
    updateMutation.mutate(data);
  }

  function handleCancel() {
    setIsEditing(false);
    setServerError("");
    if (hall) {
      reset({
        name: hall.name,
        hallTypeId: hall.hallTypeId,
        maxTables: hall.maxTables,
        description: hall.description ?? "",
        imagePath: hall.imagePath ?? "",
        borderColor: hall.borderColor ?? "#e5e7eb",
        isActive: hall.isActive,
      });
      setSelectedStaffIds(hall.qualifiedStaffIds ?? []);
    }
  }

  // Staff map for detail view
  const staffMap = useMemo(
    () => new Map(allStaff.map((u) => [u.id, u])),
    [allStaff]
  );

  // ── Loading state ────────────────────────────────────────────────────

  if (hallQuery.isLoading) {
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
            {Array.from({ length: 3 }).map((_, i) => (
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

  // ── Error state ──────────────────────────────────────────────────────

  if (hallQuery.isError || !hall) {
    return (
      <div className="mx-auto max-w-2xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href="/halls">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Chi tiết sảnh</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-gray-200 bg-white py-16">
          <Building2 className="h-12 w-12 text-gray-300" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">
            Không tìm thấy sảnh
          </h3>
          <p className="mt-1 text-sm text-gray-500">
            Sảnh không tồn tại hoặc đã bị xóa.
          </p>
          <Link href="/halls" className="mt-4">
            <Button variant="outline">Quay lại danh sách</Button>
          </Link>
        </div>
      </div>
    );
  }

  // ── Render ───────────────────────────────────────────────────────────

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4">
          <Link href="/halls">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <div>
            <h1 className="text-2xl font-bold text-gray-900">
              {isEditing ? "Chỉnh sửa sảnh" : hall.name}
            </h1>
            <p className="mt-1 text-sm text-gray-500">
              {isEditing
                ? "Cập nhật thông tin sảnh tiệc."
                : `${hall.hallTypeName} (${hall.hallTypeCode})`}
            </p>
          </div>
        </div>
        {canManage && !isEditing && (
          <div className="flex gap-2">
            <Button
              variant="outline"
              className="gap-2"
              onClick={() => setIsEditing(true)}
            >
              <Pencil className="h-4 w-4" />
              Sửa
            </Button>
            {canDelete && (
              <Button
                variant="outline"
                className="gap-2 text-red-600 hover:bg-red-50 hover:text-red-700"
                onClick={() => setDeleteConfirm(true)}
              >
                <Trash2 className="h-4 w-4" />
                Xóa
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
        /* ── Edit mode ──────────────────────────────────────────────── */
        <Card>
          <CardHeader>
            <CardTitle>Thông tin sảnh</CardTitle>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-5">
              {/* Tên sảnh */}
              <div className="space-y-2">
                <Label htmlFor="name" required>
                  Tên sảnh
                </Label>
                <Input
                  id="name"
                  placeholder="Nhập tên sảnh"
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
                ) : (
                  <div className="w-full">
                    <select
                      id="hallTypeId"
                      className={`flex h-10 w-full rounded-md border bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent ${
                        errors.hallTypeId
                          ? "border-red-500 focus:ring-red-500"
                          : "border-gray-300"
                      }`}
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
                  placeholder="Nhập số bàn tối đa"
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
                  className={`flex w-full rounded-md border bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent resize-none ${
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

              {/* Trạng thái — moved above image */}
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

              {/* Đường dẫn ảnh + Preview khung */}
              <div className="space-y-3">
                <Label htmlFor="imagePath">Đường dẫn ảnh</Label>
                <div className="flex items-start gap-3">
                  {/* Preview */}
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
                          (
                            e.currentTarget as HTMLImageElement
                          ).style.display = "none";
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
                      Nhập URL đường dẫn ảnh sảnh tiệc.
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
                      setValue("borderColor", e.target.value, {
                        shouldDirty: true,
                      })
                    }
                    className="w-36"
                    error={errors.borderColor?.message}
                  />
                  <span className="text-xs text-gray-500">
                    Màu CSS (hex, tên màu, rgb...)
                  </span>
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
                <Button type="button" variant="outline" onClick={handleCancel}>
                  Hủy
                </Button>
                <Button
                  type="submit"
                  className="bg-rose-600 hover:bg-rose-700"
                  isLoading={updateMutation.isPending}
                  disabled={!isDirty && selectedStaffIds.join(",") === (hall.qualifiedStaffIds ?? []).join(",")}
                >
                  Lưu thay đổi
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>
      ) : (
        /* ── View mode ──────────────────────────────────────────────── */
        <Card>
          <CardHeader>
            <CardTitle>Thông tin sảnh</CardTitle>
            <CardDescription>Chi tiết sảnh tiệc cưới.</CardDescription>
          </CardHeader>
          <CardContent>
            <dl className="divide-y divide-gray-100">
              <DetailRow label="Tên sảnh" value={hall.name} />
              <DetailRow
                label="Loại sảnh"
                value={
                  <Badge variant="outline">
                    {hall.hallTypeName} ({hall.hallTypeCode})
                  </Badge>
                }
              />
              <DetailRow
                label="Số bàn tối đa"
                value={`${hall.maxTables} bàn`}
              />
              <DetailRow
                label="Trạng thái"
                value={
                  <Badge variant={hall.isActive ? "success" : "secondary"}>
                    {hall.isActive ? "Hoạt động" : "Ngừng hoạt động"}
                  </Badge>
                }
              />
              {hall.description && (
                <DetailRow label="Mô tả" value={hall.description} />
              )}
              <DetailRow
                label="Ngày tạo"
                value={new Date(hall.createdAt).toLocaleString("vi-VN")}
              />
              <DetailRow
                label="Cập nhật lần cuối"
                value={new Date(hall.updatedAt).toLocaleString("vi-VN")}
              />
            </dl>

            {/* ── Đánh giá sao sảnh ── */}
            <div className="mt-6 border-t border-gray-100 pt-5">
              <p className="mb-3 text-sm font-medium text-gray-500">
                Đánh giá sao sảnh
              </p>
              <StarRating rating={hall.rating} />
            </div>

            {/* ── Nhân viên đề cử ── */}
            <div className="mt-6 border-t border-gray-100 pt-5">
              <div className="flex items-center gap-2 mb-3">
                <Users className="h-4 w-4 text-gray-400" />
                <p className="text-sm font-medium text-gray-500">
                  Nhân viên đề cử cho dịch vụ
                </p>
                {hall.qualifiedStaffIds && hall.qualifiedStaffIds.length > 0 && (
                  <Badge variant="secondary" className="text-xs">
                    {hall.qualifiedStaffIds.length} nhân viên
                  </Badge>
                )}
              </div>

              {!hall.qualifiedStaffIds || hall.qualifiedStaffIds.length === 0 ? (
                <p className="text-sm text-gray-400">
                  Chưa có nhân viên được đề cử.
                </p>
              ) : (
                <div className="rounded-md border border-gray-200 overflow-hidden">
                  <div className="grid grid-cols-3 gap-0 bg-gray-50 px-3 py-2 text-xs font-semibold text-gray-600 border-b border-gray-200">
                    <span>Tên nhân viên</span>
                    <span className="text-center">Vai trò</span>
                    <span className="text-right">Kinh nghiệm</span>
                  </div>
                  <div className="divide-y divide-gray-100">
                    {hall.qualifiedStaffIds.map((sid) => {
                      const u = staffMap.get(sid);
                      return (
                        <div
                          key={sid}
                          className="grid grid-cols-3 gap-2 px-3 py-2 text-sm items-center hover:bg-gray-50 transition-colors"
                        >
                          <div className="flex items-center gap-2">
                            <div
                              className={cn(
                                "h-7 w-7 shrink-0 rounded-full flex items-center justify-center text-white text-xs font-medium",
                                u ? getAvatarColor(sid) : "bg-gray-300"
                              )}
                            >
                              {u ? getInitials(u.fullName) : "?"}
                            </div>
                            <Link
                              href={`/staff/${sid}`}
                              className="truncate font-medium text-gray-900 hover:text-rose-600 hover:underline"
                            >
                              {u?.fullName ?? sid.slice(0, 8) + "…"}
                            </Link>
                          </div>
                          <span className="text-center text-gray-600">
                            {u?.staffType
                              ? (STAFF_TYPE_LABELS[u.staffType] ?? u.staffType)
                              : "—"}
                          </span>
                          <span className="text-right text-gray-500">
                            {u?.yearsOfExperience != null
                              ? `${u.yearsOfExperience} năm`
                              : "—"}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>

            {/* ── Ảnh sảnh ── */}
            <div className="mt-6 border-t border-gray-100 pt-5">
              <p className="mb-3 text-sm font-medium text-gray-500">Ảnh sảnh</p>
              <div className="flex items-start gap-4">
                <div
                  className={cn(
                    "shrink-0 h-24 w-24 rounded-lg overflow-hidden flex items-center justify-center",
                    !hall.imagePath && "bg-gray-50"
                  )}
                  style={{
                    borderWidth: "3px",
                    borderStyle: "solid",
                    borderColor: hall.borderColor || "#e5e7eb",
                  }}
                >
                  {hall.imagePath ? (
                    // eslint-disable-next-line @next/next/no-img-element
                    <img
                      src={hall.imagePath}
                      alt={hall.name}
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <ImageIcon className="h-8 w-8 text-gray-300" />
                  )}
                </div>
                <div className="space-y-1 text-sm">
                  <p className="text-gray-500">
                    <span className="font-medium text-gray-700">
                      Đường dẫn:{" "}
                    </span>
                    {hall.imagePath ? (
                      <a
                        href={hall.imagePath}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="text-rose-600 hover:underline break-all"
                      >
                        {hall.imagePath}
                      </a>
                    ) : (
                      "Chưa có ảnh"
                    )}
                  </p>
                  <p className="flex items-center gap-2 text-gray-500">
                    <span className="font-medium text-gray-700">
                      Màu viền:{" "}
                    </span>
                    {hall.borderColor ? (
                      <>
                        <span
                          className="inline-block h-4 w-4 rounded border border-gray-200"
                          style={{ backgroundColor: hall.borderColor }}
                        />
                        <span>{hall.borderColor}</span>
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
      )}

      {/* Hall booking calendar */}
      {!isEditing && (
        <HallCalendar
          bookings={hallBookingsQuery.data?.content ?? []}
          isLoading={hallBookingsQuery.isLoading}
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
            <h3 className="text-lg font-semibold text-gray-900">
              Xác nhận xóa sảnh
            </h3>
            <p className="mt-2 text-sm text-gray-600">
              Bạn có chắc chắn muốn xóa sảnh{" "}
              <span className="font-semibold">{hall.name}</span>? Hành động này
              không thể hoàn tác.
            </p>

            {deleteMutation.isError && (
              <div className="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                Xóa thất bại. Sảnh có thể đang được sử dụng trong đặt tiệc.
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

// ── Detail row component ───────────────────────────────────────────────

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
