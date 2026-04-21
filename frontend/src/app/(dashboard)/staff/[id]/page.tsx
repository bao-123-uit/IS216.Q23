"use client";

import { useState, useMemo, useRef, useEffect } from "react";
import { useParams, useRouter } from "next/navigation";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { AxiosError } from "axios";
import {
  ArrowLeft,
  Save,
  Power,
  PowerOff,
  Star,
  CalendarOff,
  Loader2,
  ChevronLeft,
  ChevronRight,
  Calendar,
  CalendarHeart,
} from "lucide-react";
import Link from "next/link";

import { getUserById, updateUser } from "@/lib/api/users";
import { getBookingsByStaff, type StaffBookingInfo } from "@/lib/api/bookings";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import type { ApiResponse } from "@/types";

// ── Validation schema ─────────────────────────────────────────────────

const passwordRegex =
  /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$/;

const staffEditSchema = z.object({
  email: z.string().min(1, "Email không được để trống").email("Email không hợp lệ"),
  fullName: z.string().max(255).optional(),
  password: z
    .string()
    .refine(
      (v) => !v || (v.length >= 8 && v.length <= 100 && passwordRegex.test(v)),
      "Mật khẩu phải từ 8-100 ký tự, có chữ hoa, thường, số và ký tự đặc biệt (@$!%*?&)"
    )
    .optional(),
  staffType: z.string().optional(),
  yearsOfExperience: z
    .number({ error: "Không hợp lệ" })
    .int()
    .min(0)
    .max(50)
    .optional()
    .nullable(),
  notes: z.string().max(2000).optional(),
  isActive: z.boolean(),
});

type StaffEditForm = z.infer<typeof staffEditSchema>;

// ── Staff type labels ─────────────────────────────────────────────────

const STAFF_TYPE_LABELS: Record<string, string> = {
  WAITSTAFF: "Phục vụ bàn",
  RUNNER: "Truyền đồ ăn",
  RECEPTIONIST: "Lễ tân",
  PG_PB: "PG / PB",
  BARTENDER: "Pha chế",
  KITCHEN_STAFF: "Bếp",
  DECORATOR: "Trang trí",
  HOUSEKEEPING: "Vệ sinh",
  SECURITY_VALET: "Bảo vệ / Giữ xe",
  SOUND_LIGHTING_TECHNICIAN: "Âm thanh / Ánh sáng",
  MC: "MC",
  MUSICIANS_BAND: "Ban nhạc",
  PHOTOGRAPHER: "Nhiếp ảnh",
  VIDEOGRAPHER: "Quay phim",
  MAKEUP_ARTIST: "Trang điểm",
  CHAUFFEUR_DRIVER: "Tài xế",
  BAKER_PASTRY_CHEF: "Làm bánh",
};

const STAFF_TYPE_OPTIONS = Object.entries(STAFF_TYPE_LABELS).map(
  ([value, label]) => ({ value, label })
);

// ── Star rating display ───────────────────────────────────────────────

function StarRating({ value }: { value: number | null }) {
  if (value === null || value === undefined) return null;
  const full = Math.floor(value);
  const hasHalf = value - full >= 0.5;
  return (
    <div className="flex items-center gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star
          key={i}
          className={cn(
            "h-4 w-4",
            i < full
              ? "fill-yellow-400 text-yellow-400"
              : i === full && hasHalf
              ? "fill-yellow-200 text-yellow-400"
              : "text-gray-300"
          )}
        />
      ))}
      <span className="ml-1.5 text-sm font-medium text-gray-700">
        {value.toFixed(1)}
      </span>
    </div>
  );
}

// ── Work calendar ─────────────────────────────────────────────────────

const MONTH_NAMES_VI = [
  "Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4",
  "Tháng 5", "Tháng 6", "Tháng 7", "Tháng 8",
  "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12",
];

const DAY_NAMES_VI = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];

function WorkCalendar({
  offSchedules,
  assignedBookings,
}: {
  offSchedules: { date: string; shift: "MORNING" | "EVENING" }[] | null;
  assignedBookings: StaffBookingInfo[];
}) {
  const router = useRouter();
  const today = new Date();
  const [viewYear, setViewYear] = useState(today.getFullYear());
  const [viewMonth, setViewMonth] = useState(today.getMonth());
  // popup state: which date was clicked
  const [popupDate, setPopupDate] = useState<string | null>(null);
  const [popupAnchor, setPopupAnchor] = useState<{ top: number; left: number } | null>(null);
  const popupRef = useRef<HTMLDivElement>(null);

  // Close popup when clicking outside
  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (popupRef.current && !popupRef.current.contains(e.target as Node)) {
        setPopupDate(null);
      }
    }
    if (popupDate) document.addEventListener("mousedown", handleClick);
    return () => document.removeEventListener("mousedown", handleClick);
  }, [popupDate]);

  const offSet = useMemo(() => {
    const s = new Set<string>();
    for (const e of offSchedules ?? []) s.add(`${e.date}_${e.shift}`);
    return s;
  }, [offSchedules]);

  // Map date string → list of bookings on that date
  const bookingMap = useMemo(() => {
    const m = new Map<string, StaffBookingInfo[]>();
    for (const b of assignedBookings) {
      const list = m.get(b.weddingDate) ?? [];
      list.push(b);
      m.set(b.weddingDate, list);
    }
    return m;
  }, [assignedBookings]);

  const firstDay = new Date(viewYear, viewMonth, 1);
  const startOffset = (firstDay.getDay() + 6) % 7;
  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
  const totalCells = Math.ceil((startOffset + daysInMonth) / 7) * 7;
  const todayStr = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;

  function prevMonth() {
    if (viewMonth === 0) { setViewMonth(11); setViewYear((y) => y - 1); }
    else setViewMonth((m) => m - 1);
  }
  function nextMonth() {
    if (viewMonth === 11) { setViewMonth(0); setViewYear((y) => y + 1); }
    else setViewMonth((m) => m + 1);
  }
  function goToday() {
    setViewYear(today.getFullYear());
    setViewMonth(today.getMonth());
  }

  const thisMonthOffCount = (offSchedules ?? []).filter((e) => {
    const d = new Date(e.date);
    return d.getFullYear() === viewYear && d.getMonth() === viewMonth;
  }).length;

  const thisMonthBookingCount = assignedBookings.filter((b) => {
    const d = new Date(b.weddingDate);
    return d.getFullYear() === viewYear && d.getMonth() === viewMonth;
  }).length;

  function handleDayClick(dateStr: string, e: React.MouseEvent<HTMLDivElement>) {
    const bookings = bookingMap.get(dateStr);
    if (!bookings?.length) return;
    const rect = (e.currentTarget as HTMLDivElement).getBoundingClientRect();
    const containerRect = (e.currentTarget.closest(".calendar-container") as HTMLElement)?.getBoundingClientRect();
    setPopupDate(dateStr);
    setPopupAnchor({
      top: rect.bottom - (containerRect?.top ?? 0) + 4,
      left: rect.left - (containerRect?.left ?? 0),
    });
  }

  const popupBookings = popupDate ? (bookingMap.get(popupDate) ?? []) : [];

  return (
    <div className="calendar-container relative">
      {/* Nav */}
      <div className="flex items-center justify-between mb-3">
        <button type="button" onClick={prevMonth} className="rounded p-1.5 hover:bg-gray-100 text-gray-600 transition-colors">
          <ChevronLeft className="h-4 w-4" />
        </button>
        <div className="flex items-center gap-2">
          <span className="text-sm font-semibold text-gray-800">
            {MONTH_NAMES_VI[viewMonth]} {viewYear}
          </span>
          {(viewYear !== today.getFullYear() || viewMonth !== today.getMonth()) && (
            <button type="button" onClick={goToday} className="text-[10px] text-blue-500 hover:underline">
              Hôm nay
            </button>
          )}
        </div>
        <button type="button" onClick={nextMonth} className="rounded p-1.5 hover:bg-gray-100 text-gray-600 transition-colors">
          <ChevronRight className="h-4 w-4" />
        </button>
      </div>

      <div className="flex gap-4 mb-2 text-xs">
        {thisMonthOffCount > 0 && (
          <span className="text-orange-600 font-medium">{thisMonthOffCount} ca nghỉ</span>
        )}
        {thisMonthBookingCount > 0 && (
          <span className="text-rose-600 font-medium flex items-center gap-1">
            <CalendarHeart className="h-3 w-3" />
            {thisMonthBookingCount} tiệc được giao
          </span>
        )}
      </div>

      {/* Day headers */}
      <div className="grid grid-cols-7 mb-1">
        {DAY_NAMES_VI.map((d) => (
          <div key={d} className="text-center text-[11px] font-medium text-gray-400 py-1">{d}</div>
        ))}
      </div>

      {/* Day cells */}
      <div className="grid grid-cols-7 gap-0.5">
        {Array.from({ length: totalCells }).map((_, i) => {
          const dayNum = i - startOffset + 1;
          if (dayNum < 1 || dayNum > daysInMonth) return <div key={i} className="h-12" />;

          const dateStr = `${viewYear}-${String(viewMonth + 1).padStart(2, "0")}-${String(dayNum).padStart(2, "0")}`;
          const isToday = dateStr === todayStr;
          const hasMorningOff = offSet.has(`${dateStr}_MORNING`);
          const hasEveningOff = offSet.has(`${dateStr}_EVENING`);
          const dayBookings = bookingMap.get(dateStr) ?? [];
          const hasBooking = dayBookings.length > 0;
          const isPopupOpen = popupDate === dateStr;

          return (
            <div
              key={i}
              onClick={(e) => handleDayClick(dateStr, e)}
              className={cn(
                "h-12 flex flex-col items-center justify-center rounded-md text-xs relative gap-0.5 transition-colors",
                isToday && "bg-pink-100 ring-1 ring-pink-300",
                !isToday && (hasMorningOff || hasEveningOff) && "bg-red-50",
                !isToday && !hasMorningOff && !hasEveningOff && !hasBooking && "hover:bg-gray-50",
                hasBooking && !isToday && "hover:bg-rose-50 cursor-pointer",
                isPopupOpen && "ring-2 ring-rose-400"
              )}
            >
              <span className={cn(
                "text-xs leading-none",
                isToday ? "text-pink-700 font-bold"
                  : (hasMorningOff || hasEveningOff) ? "text-red-700 font-medium"
                  : "text-gray-700"
              )}>
                {dayNum}
              </span>

              {/* Shift dots row */}
              <div className="flex gap-0.5 items-center">
                {hasMorningOff
                  ? <span className="h-1.5 w-1.5 rounded-full bg-red-500" title="Ca sáng nghỉ" />
                  : <span className="h-1.5 w-1.5 rounded-full bg-blue-300" title="Ca sáng: có thể làm" />}
                {hasEveningOff
                  ? <span className="h-1.5 w-1.5 rounded-full bg-orange-400" title="Ca tối nghỉ" />
                  : <span className="h-1.5 w-1.5 rounded-full bg-blue-300" title="Ca tối: có thể làm" />}
              </div>

              {/* Booking dot */}
              {hasBooking && (
                <span
                  className="h-1.5 w-1.5 rounded-full bg-rose-500"
                  title={`${dayBookings.length} tiệc được giao`}
                />
              )}
            </div>
          );
        })}
      </div>

      {/* Booking popup */}
      {popupDate && popupAnchor && popupBookings.length > 0 && (
        <div
          ref={popupRef}
          style={{ top: popupAnchor.top, left: popupAnchor.left }}
          className="absolute z-50 bg-white border border-gray-200 rounded-lg shadow-lg p-3 min-w-[220px] max-w-[280px]"
        >
          <p className="text-xs font-semibold text-gray-500 mb-2">
            Tiệc ngày {new Date(popupDate + "T00:00:00").toLocaleDateString("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric" })}
          </p>
          <div className="space-y-1.5">
            {popupBookings.map((b) => (
              <button
                key={b.id}
                type="button"
                onClick={() => router.push(`/bookings/${b.id}`)}
                className="w-full text-left rounded-md hover:bg-rose-50 px-2 py-1.5 transition-colors group"
              >
                <div className="flex items-center gap-1.5">
                  <CalendarHeart className="h-3.5 w-3.5 text-rose-400 shrink-0" />
                  <span className="text-xs font-medium text-gray-800 group-hover:text-rose-700 truncate">
                    {b.coupleDisplayName}
                  </span>
                </div>
                <div className="ml-5 flex gap-2 mt-0.5">
                  <span className="text-[10px] text-gray-400">{b.code}</span>
                  <span className="text-[10px] text-gray-400">
                    {b.shift === "MORNING" ? "Ca sáng" : "Ca tối"}
                  </span>
                </div>
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Legend */}
      <div className="mt-3 flex flex-wrap gap-3 pt-2 border-t border-gray-100 text-[11px] text-gray-500">
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-blue-300" />
          Ca có thể làm
        </div>
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-red-500" />
          Nghỉ ca sáng
        </div>
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-orange-400" />
          Nghỉ ca tối
        </div>
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-rose-500" />
          Có tiệc được giao
        </div>
        <div className="flex items-center gap-1">
          <span className="h-2 w-2 rounded-full bg-pink-400" />
          Hôm nay
        </div>
      </div>
    </div>
  );
}

// ── Page ──────────────────────────────────────────────────────────────

export default function StaffDetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const queryClient = useQueryClient();
  const [serverError, setServerError] = useState("");
  const [saveSuccess, setSaveSuccess] = useState(false);

  // ── Query ──────────────────────────────────────────────────────────

  const { data: user, isLoading, isError } = useQuery({
    queryKey: ["user", id],
    queryFn: () => getUserById(id),
    enabled: !!id,
  });

  const {
    data: assignedBookings = [],
    isError: bookingsError,
    error: bookingsErrorObj,
  } = useQuery({
    queryKey: ["staff-bookings", id],
    queryFn: () => getBookingsByStaff(id),
    enabled: !!id,
    retry: 1,
  });

  const {
    register,
    handleSubmit,
    watch,
    reset,
    setValue,
    formState: { errors, isDirty },
  } = useForm<StaffEditForm>({
    resolver: zodResolver(staffEditSchema),
    values: user
      ? {
          email: user.email,
          fullName: user.fullName ?? "",
          password: "",
          staffType: user.staffType ?? "",
          yearsOfExperience: user.yearsOfExperience ?? null,
          notes: user.notes ?? "",
          isActive: user.isActive,
        }
      : undefined,
  });

  const isActive = watch("isActive");

  // ── Mutations ──────────────────────────────────────────────────────

  const updateMutation = useMutation({
    mutationFn: (data: StaffEditForm) =>
      updateUser(id, {
        username: user!.username,
        email: data.email,
        fullName: data.fullName || "",
        password: data.password || undefined,
        role: user!.role,
        isActive: data.isActive,
        staffType: data.staffType || null,
        yearsOfExperience: data.yearsOfExperience ?? null,
        notes: data.notes || null,
        offSchedules: user!.offSchedules
          ? JSON.stringify(user!.offSchedules)
          : null,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["user", id] });
      queryClient.invalidateQueries({ queryKey: ["staff-all-users"] });
      setSaveSuccess(true);
      reset(undefined, { keepValues: true });
      setTimeout(() => setSaveSuccess(false), 3000);
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiErr = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiErr?.message || "Cập nhật thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  function onSubmit(data: StaffEditForm) {
    setServerError("");
    setSaveSuccess(false);
    updateMutation.mutate(data);
  }

  // ── Loading / Error states ─────────────────────────────────────────

  if (isLoading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="h-8 w-8 animate-spin text-gray-400" />
      </div>
    );
  }

  if (isError || !user) {
    return (
      <div className="space-y-4 max-w-2xl mx-auto">
        <Link href="/staff">
          <Button variant="ghost" size="sm" className="gap-2">
            <ArrowLeft className="h-4 w-4" />
            Quay lại
          </Button>
        </Link>
        <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          Không thể tải thông tin nhân viên. Vui lòng thử lại sau.
        </div>
      </div>
    );
  }

  const offScheduleCount = user.offSchedules?.length ?? 0;

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="space-y-6 max-w-2xl mx-auto">
      {/* Header */}
      <div className="flex items-center gap-4">
        <Link href="/staff">
          <Button variant="ghost" size="icon">
            <ArrowLeft className="h-5 w-5" />
          </Button>
        </Link>
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold text-gray-900 truncate">
              {user.fullName || user.username}
            </h1>
            <Badge variant={user.isActive ? "success" : "secondary"}>
              {user.isActive ? "Hoạt động" : "Ngừng"}
            </Badge>
          </div>
          <p className="mt-0.5 text-sm text-gray-500">@{user.username}</p>
        </div>
      </div>

      {/* Info summary cards */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <div className="rounded-lg border border-gray-200 bg-white p-3 text-center">
          <p className="text-xs text-gray-500">Vai trò</p>
          <p className="mt-0.5 text-sm font-semibold text-gray-800">
            {user.roleDisplayName}
          </p>
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-3 text-center">
          <p className="text-xs text-gray-500">Loại NV</p>
          <p className="mt-0.5 text-sm font-semibold text-indigo-700">
            {user.staffType
              ? (STAFF_TYPE_LABELS[user.staffType] ?? user.staffType)
              : "—"}
          </p>
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-3 text-center">
          <p className="text-xs text-gray-500">Đánh giá</p>
          <div className="mt-0.5 flex justify-center">
            {user.rating != null ? (
              <StarRating value={user.rating} />
            ) : (
              <span className="text-sm text-gray-400">—</span>
            )}
          </div>
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-3 text-center">
          <p className="text-xs text-gray-500">Lịch nghỉ</p>
          <div className="mt-0.5 flex items-center justify-center gap-1">
            {offScheduleCount > 0 ? (
              <>
                <CalendarOff className="h-4 w-4 text-orange-500" />
                <span className="text-sm font-semibold text-orange-600">
                  {offScheduleCount} ca
                </span>
              </>
            ) : (
              <span className="text-sm text-gray-400">Không có</span>
            )}
          </div>
        </div>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
        {/* Thông tin tài khoản */}
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Thông tin tài khoản</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="space-y-2">
              <Label>Tên đăng nhập</Label>
              <Input value={user.username} disabled className="bg-gray-50" />
              <p className="text-xs text-gray-500">
                Tên đăng nhập không thể thay đổi sau khi tạo.
              </p>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="email" required>
                  Email
                </Label>
                <Input
                  id="email"
                  type="email"
                  error={errors.email?.message}
                  {...register("email")}
                />
              </div>
              <div className="space-y-2">
                <Label htmlFor="fullName">Họ và tên</Label>
                <Input
                  id="fullName"
                  error={errors.fullName?.message}
                  {...register("fullName")}
                />
              </div>
            </div>

            <div className="space-y-2">
              <Label htmlFor="password">
                Mật khẩu mới{" "}
                <span className="text-gray-400 font-normal">(bỏ trống nếu không đổi)</span>
              </Label>
              <Input
                id="password"
                type="password"
                placeholder="Để trống nếu không thay đổi"
                error={errors.password?.message}
                {...register("password")}
              />
            </div>

          </CardContent>
        </Card>

        {/* Thông tin chuyên môn */}
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Thông tin chuyên môn</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="staffType">Loại nhân viên</Label>
                <select
                  id="staffType"
                  {...register("staffType")}
                  className="flex h-10 w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
                >
                  <option value="">— Chưa phân loại —</option>
                  {STAFF_TYPE_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>
                      {o.label}
                    </option>
                  ))}
                </select>
              </div>

              <div className="space-y-2">
                <Label htmlFor="yearsOfExperience">Số năm kinh nghiệm</Label>
                <Input
                  id="yearsOfExperience"
                  type="number"
                  min={0}
                  max={50}
                  placeholder="VD: 3"
                  error={errors.yearsOfExperience?.message}
                  {...register("yearsOfExperience", {
                    setValueAs: (v) =>
                      v === "" || v === null ? null : Number(v),
                  })}
                />
              </div>
            </div>

            <div className="space-y-2">
              <Label htmlFor="notes">Ghi chú</Label>
              <textarea
                id="notes"
                rows={3}
                placeholder="Ghi chú về nhiệm vụ, trách nhiệm, kỹ năng..."
                {...register("notes")}
                className="flex w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm placeholder:text-gray-400 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent resize-none"
              />
              {errors.notes && (
                <p className="text-xs text-red-500">{errors.notes.message}</p>
              )}
            </div>

            {/* Rating (read-only) */}
            {user.rating != null && (
              <div className="rounded-md bg-gray-50 border border-gray-100 px-3 py-2">
                <p className="text-xs text-gray-500 mb-1">
                  Đánh giá trung bình (tự động tính từ tiệc)
                </p>
                <StarRating value={user.rating} />
              </div>
            )}
          </CardContent>
        </Card>

        {/* Toggle trạng thái hoạt động */}
        <Card>
          <CardContent className="py-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-3">
                {isActive ? (
                  <Power className="h-5 w-5 text-green-500" />
                ) : (
                  <PowerOff className="h-5 w-5 text-gray-400" />
                )}
                <div>
                  <p className="text-sm font-medium text-gray-800">
                    Trạng thái hoạt động
                  </p>
                  <p className="text-xs text-gray-500">
                    {isActive
                      ? "Nhân viên đang hoạt động và có thể nhận việc"
                      : "Nhân viên đã ngừng hoạt động"}
                  </p>
                </div>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={isActive}
                onClick={() =>
                  setValue("isActive", !isActive, { shouldDirty: true })
                }
                className={cn(
                  "relative inline-flex h-6 w-11 shrink-0 items-center rounded-full transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2",
                  isActive
                    ? "bg-green-500 focus-visible:ring-green-500"
                    : "bg-gray-300 focus-visible:ring-gray-400"
                )}
              >
                <span
                  className={cn(
                    "inline-block h-4 w-4 transform rounded-full bg-white shadow transition-transform",
                    isActive ? "translate-x-6" : "translate-x-1"
                  )}
                />
              </button>
            </div>
          </CardContent>
        </Card>

        {/* Lịch nghỉ — always shown */}
        <Card>
          <CardHeader>
            <div className="flex items-center justify-between">
              <CardTitle className="text-base flex items-center gap-2">
                <CalendarOff className="h-4 w-4 text-orange-500" />
                Lịch nghỉ
                {offScheduleCount > 0 && (
                  <Badge className="bg-orange-100 text-orange-700 font-normal text-xs">
                    {offScheduleCount} ca
                  </Badge>
                )}
              </CardTitle>
              <Link href="/staff/schedule">
                <Button variant="outline" size="sm">
                  Quản lý lịch nghỉ
                </Button>
              </Link>
            </div>
          </CardHeader>
          <CardContent>
            {offScheduleCount === 0 ? (
              <p className="text-sm text-gray-400">
                Không có lịch nghỉ nào. Nhân viên có thể làm việc tất cả các ca.
              </p>
            ) : (
              <div className="space-y-1.5 max-h-48 overflow-y-auto">
                {user.offSchedules!.map((entry, idx) => (
                  <div
                    key={idx}
                    className="flex items-center justify-between rounded-md bg-orange-50 px-3 py-1.5 text-sm"
                  >
                    <span className="text-gray-700">
                      {new Date(entry.date).toLocaleDateString("vi-VN", {
                        weekday: "short",
                        year: "numeric",
                        month: "2-digit",
                        day: "2-digit",
                      })}
                    </span>
                    <Badge
                      className={
                        entry.shift === "MORNING"
                          ? "bg-amber-100 text-amber-700"
                          : "bg-indigo-100 text-indigo-700"
                      }
                    >
                      {entry.shift === "MORNING" ? "Ca sáng" : "Ca tối"}
                    </Badge>
                  </div>
                ))}
              </div>
            )}
            <p className="mt-2 text-xs text-gray-400">
              Để thêm/xóa lịch nghỉ, vào trang{" "}
              <Link href="/staff/schedule" className="underline text-blue-500">
                Lịch nghỉ làm
              </Link>
              .
            </p>
          </CardContent>
        </Card>

        {/* Lịch làm — monthly calendar */}
        <Card>
          <CardHeader>
            <CardTitle className="text-base flex items-center gap-2">
              <Calendar className="h-4 w-4 text-blue-500" />
              Lịch làm việc
            </CardTitle>
          </CardHeader>
          <CardContent>
            {bookingsError && (
              <p className="text-xs text-red-500 mb-2">
                Lỗi tải lịch tiệc:{" "}
                {(bookingsErrorObj as Error)?.message ?? "Không xác định"}
              </p>
            )}
            <WorkCalendar offSchedules={user.offSchedules} assignedBookings={assignedBookings} />
          </CardContent>
        </Card>

        {/* Errors / Success */}
        {serverError && (
          <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
            {serverError}
          </div>
        )}
        {saveSuccess && (
          <div className="rounded-md border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700">
            Cập nhật thành công!
          </div>
        )}

        {/* Actions */}
        <div className="flex justify-end gap-3">
          <Link href="/staff">
            <Button type="button" variant="outline">
              Hủy
            </Button>
          </Link>
          <Button
            type="submit"
            className="gap-2 bg-rose-600 hover:bg-rose-700"
            isLoading={updateMutation.isPending}
            disabled={!isDirty && !updateMutation.isPending}
          >
            <Save className="h-4 w-4" />
            Lưu thay đổi
          </Button>
        </div>
      </form>
    </div>
  );
}
