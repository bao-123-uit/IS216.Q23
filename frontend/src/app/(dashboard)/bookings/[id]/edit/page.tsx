"use client";

import { useState, useEffect, useRef } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { useForm, useFieldArray } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { AxiosError } from "axios";
import {
  ArrowLeft, AlertCircle, Plus, Trash2, Check, Image as ImageIcon,
  Star, Users, X, Search, CalendarHeart, CalendarDays,
} from "lucide-react";
import { cn } from "@/lib/utils";

import { getBookingById, updateBooking, getBusyHallStaff } from "@/lib/api/bookings";
import { getActiveHalls } from "@/lib/api/halls";
import { getActiveFoods } from "@/lib/api/foods";
import { getActiveServices } from "@/lib/api/services";
import { getActiveStaffUsers } from "@/lib/api/users";
import { bookingSchema, type BookingFormData } from "@/lib/validations";
import { formatCurrency } from "@/lib/formatters";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import {
  Card,
  CardContent,
  CardHeader,
  CardTitle,
  CardDescription,
} from "@/components/ui/card";
import type { ApiResponse, FoodResponse, WeddingServiceResponse, UserResponse } from "@/types";
import { HallAvailabilityCalendar } from "@/components/forms/hall-availability-calendar";

// ── Constants ────────────────────────────────────────────────────────

const FOOD_CATEGORIES = [
  { value: "", label: "Tất cả" },
  { value: "APPETIZER", label: "Khai vị" },
  { value: "MAIN_COURSE", label: "Món chính" },
  { value: "DESSERT", label: "Tráng miệng" },
  { value: "BEVERAGE", label: "Đồ uống" },
];

const FOOD_PRICE_SORTS = [
  { value: "", label: "Mặc định" },
  { value: "price_asc", label: "Giá tăng dần" },
  { value: "price_desc", label: "Giá giảm dần" },
];

const SERVICE_PRICE_SORTS = [
  { value: "", label: "Mặc định" },
  { value: "price_asc", label: "Giá tăng dần" },
  { value: "price_desc", label: "Giá giảm dần" },
];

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

// ── Helpers ──────────────────────────────────────────────────────────

function getAvatarColor(name: string) {
  const code = name.charCodeAt(0) + (name.charCodeAt(name.length - 1) || 0);
  return AVATAR_COLORS[code % AVATAR_COLORS.length];
}

function getInitials(fullName: string) {
  const parts = fullName.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[parts.length - 2][0] + parts[parts.length - 1][0]).toUpperCase();
}

function isStaffOff(
  user: UserResponse,
  date: string,
  shift?: "MORNING" | "EVENING"
): boolean {
  if (!user.offSchedules?.length || !date) return false;
  return user.offSchedules.some(
    (entry) => entry.date === date && (!shift || entry.shift === shift)
  );
}

function isAllStaffBusy(
  qualifiedStaffIds: string[] | null | undefined,
  userMap: Map<string, UserResponse>,
  date: string
): boolean {
  if (!qualifiedStaffIds?.length || !date) return false;
  return qualifiedStaffIds.every((id) => {
    const u = userMap.get(id);
    return u ? isStaffOff(u, date) : false;
  });
}

// ── Sub-components ───────────────────────────────────────────────────

function MiniStarRating({ rating }: { rating: number | null }) {
  if (rating == null) return null;
  const full = Math.round(rating);
  return (
    <div className="flex items-center gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star
          key={i}
          className={cn(
            "h-2.5 w-2.5",
            i < full ? "fill-amber-400 text-amber-400" : "fill-gray-300 text-gray-300"
          )}
        />
      ))}
      <span className="ml-0.5 text-[10px] text-gray-500">{rating.toFixed(1)}</span>
    </div>
  );
}

function StaffAvatar({ user, size = "sm" }: { user: UserResponse; size?: "xs" | "sm" | "md" }) {
  const sizeClass =
    size === "xs" ? "h-6 w-6 text-[9px]" :
    size === "md" ? "h-9 w-9 text-xs" :
    "h-7 w-7 text-[11px]";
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

// ── Staff assignment popup ────────────────────────────────────────────

interface StaffPopupState {
  type: "food" | "service";
  itemId: string;
  itemName: string;
  qualifiedIds: string[];
}

function StaffAssignmentPopup({
  popup,
  allUsers,
  assignedIds,
  weddingDate,
  shift,
  onToggle,
  onClose,
}: {
  popup: StaffPopupState;
  allUsers: UserResponse[];
  assignedIds: string[];
  weddingDate: string;
  shift: "MORNING" | "EVENING" | undefined;
  onToggle: (uid: string) => void;
  onClose: () => void;
}) {
  const [search, setSearch] = useState("");

  const activeUsers = allUsers.filter((u) => u.isActive);
  const filtered = activeUsers.filter(
    (u) =>
      !search ||
      u.fullName.toLowerCase().includes(search.toLowerCase()) ||
      (u.staffType &&
        (STAFF_TYPE_LABELS[u.staffType] ?? u.staffType)
          .toLowerCase()
          .includes(search.toLowerCase()))
  );

  const selectedUsers = assignedIds
    .map((id) => allUsers.find((u) => u.id === id))
    .filter((u): u is UserResponse => u !== undefined);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      <div className="absolute inset-0 bg-black/50" onClick={onClose} />
      <div className="relative z-10 flex h-[90vh] w-full max-w-lg flex-col rounded-xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-gray-200 p-4">
          <div>
            <div className="flex items-center gap-2">
              <Users className="h-4 w-4 text-rose-500" />
              <h3 className="font-semibold text-gray-900">Nhân viên thực hiện</h3>
            </div>
            <p className="mt-0.5 text-xs text-gray-500 line-clamp-1">
              {popup.type === "food" ? "Món:" : "Dịch vụ:"}{" "}
              <span className="font-medium text-gray-700">{popup.itemName}</span>
            </p>
          </div>
          <button onClick={onClose} className="rounded p-1 hover:bg-gray-100">
            <X className="h-4 w-4 text-gray-500" />
          </button>
        </div>

        <div className="flex flex-1 flex-col gap-3 overflow-hidden p-4">
          {/* Search */}
          <div className="relative shrink-0">
            <Search className="absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-gray-400" />
            <input
              type="text"
              placeholder="Tìm nhân viên..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full rounded-md border border-gray-300 bg-white py-2 pl-8 pr-3 text-sm focus:outline-none focus:ring-2 focus:ring-rose-500"
            />
          </div>

          {/* Staff grid */}
          <div className="grid grid-cols-2 gap-2 overflow-y-auto sm:grid-cols-3">
            {filtered.map((u) => {
              const isSelected = assignedIds.includes(u.id);
              const isQualified = popup.qualifiedIds.includes(u.id);
              const isBusy = !!weddingDate && isStaffOff(u, weddingDate, shift);
              return (
                <button
                  key={u.id}
                  type="button"
                  disabled={isBusy}
                  onClick={() => !isBusy && onToggle(u.id)}
                  className={cn(
                    "relative flex flex-col items-center gap-1.5 rounded-lg border-2 p-2.5 text-center transition-all",
                    isBusy
                      ? "border-gray-300 bg-gray-100 cursor-not-allowed opacity-60"
                      : isSelected
                      ? "border-rose-500 bg-rose-50"
                      : "border-gray-200 bg-white hover:border-rose-300 hover:bg-rose-50/40"
                  )}
                >
                  {isBusy && (
                    <div className="absolute inset-0 z-10 flex flex-col items-center justify-center gap-0.5 rounded-lg bg-gray-900/55">
                      <span className="rounded bg-gray-800 px-1.5 py-0.5 text-[10px] font-semibold text-white">
                        Bận
                      </span>
                      <span className="text-[9px] text-gray-200 leading-tight text-center px-1">
                        {shift === "MORNING" ? "Ca sáng" : shift === "EVENING" ? "Ca tối" : "Ngày này"}
                      </span>
                    </div>
                  )}
                  {isSelected && !isBusy && (
                    <div className="absolute right-1 top-1 flex h-4 w-4 items-center justify-center rounded-full bg-rose-500">
                      <Check className="h-2.5 w-2.5 text-white" />
                    </div>
                  )}
                  {isQualified && !isSelected && !isBusy && (
                    <div className="absolute left-1 top-1 rounded bg-amber-100 px-1 py-0.5 text-[9px] font-medium text-amber-700">
                      Đề cử
                    </div>
                  )}
                  <StaffAvatar user={u} size="md" />
                  <div className="w-full">
                    <p className="text-[11px] font-medium text-gray-900 leading-tight line-clamp-2">
                      {u.fullName}
                    </p>
                    {u.staffType && (
                      <span className="mt-0.5 inline-block rounded-full bg-gray-100 px-1.5 py-0.5 text-[9px] text-gray-600">
                        {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                      </span>
                    )}
                  </div>
                  {u.rating != null && (
                    <div className="flex items-center gap-0.5">
                      <Star className="h-2.5 w-2.5 fill-amber-400 text-amber-400" />
                      <span className="text-[10px] text-gray-500">{u.rating.toFixed(1)}</span>
                    </div>
                  )}
                </button>
              );
            })}
          </div>

          {/* Selected summary */}
          {selectedUsers.length > 0 && (
            <div className="shrink-0 border-t border-gray-100 pt-3">
              <p className="mb-1.5 text-[11px] font-medium text-gray-500">
                Đã chọn {selectedUsers.length} nhân viên:
              </p>
              <div className="flex flex-wrap gap-1.5">
                {selectedUsers.map((u) => (
                  <div
                    key={u.id}
                    className="flex items-center gap-1 rounded-full bg-rose-50 border border-rose-200 px-2 py-0.5"
                  >
                    <StaffAvatar user={u} size="xs" />
                    <span className="text-[11px] font-medium text-rose-700">{u.fullName}</span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        <div className="border-t border-gray-200 p-4">
          <Button className="w-full bg-rose-600 hover:bg-rose-700" onClick={onClose}>
            Xác nhận ({assignedIds.length} nhân viên)
          </Button>
        </div>
      </div>
    </div>
  );
}

// ── Mini staff chips for table cell ──────────────────────────────────

function AssignedStaffCell({
  assignedIds,
  allUsers,
  onClick,
}: {
  assignedIds: string[];
  allUsers: UserResponse[];
  onClick: () => void;
}) {
  const staff = assignedIds
    .map((id) => allUsers.find((u) => u.id === id))
    .filter((u): u is UserResponse => u !== undefined);

  return (
    <button
      type="button"
      onClick={onClick}
      className="flex items-center gap-1 rounded-md border border-dashed border-gray-300 px-2 py-1 text-xs text-gray-500 hover:border-rose-400 hover:text-rose-600 transition-colors"
    >
      {staff.length > 0 ? (
        <>
          <div className="flex -space-x-1">
            {staff.slice(0, 3).map((u) => (
              <StaffAvatar key={u.id} user={u} size="xs" />
            ))}
          </div>
          <span>{staff.length} NV</span>
        </>
      ) : (
        <>
          <Users className="h-3 w-3" />
          <span>Chọn</span>
        </>
      )}
    </button>
  );
}

// ── Hall staff picker modal ───────────────────────────────────────────

const HALL_STAFF_TYPES = ["WAITSTAFF", "RUNNER", "RECEPTIONIST", "PG_PB"];

function HallStaffPickerModal({
  allUsers,
  assignedIds,
  busyIds,
  weddingDate,
  shift,
  onToggle,
  onClose,
}: {
  allUsers: UserResponse[];
  assignedIds: string[];
  busyIds: Set<string>;
  weddingDate: string;
  shift: "MORNING" | "EVENING" | undefined;
  onToggle: (uid: string) => void;
  onClose: () => void;
}) {
  const [search, setSearch] = useState("");

  const candidates = allUsers.filter(
    (u) => u.isActive && u.staffType && HALL_STAFF_TYPES.includes(u.staffType)
  );
  const filtered = candidates.filter(
    (u) =>
      !search ||
      u.fullName.toLowerCase().includes(search.toLowerCase()) ||
      (u.staffType &&
        (STAFF_TYPE_LABELS[u.staffType] ?? u.staffType)
          .toLowerCase()
          .includes(search.toLowerCase()))
  );

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center">
      <div className="absolute inset-0 bg-black/50" onClick={onClose} />
      <div className="relative z-10 flex h-[90vh] w-full max-w-lg flex-col rounded-xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-gray-200 p-4">
          <div>
            <div className="flex items-center gap-2">
              <Users className="h-4 w-4 text-blue-500" />
              <h3 className="font-semibold text-gray-900">Thêm nhân viên phục vụ sảnh</h3>
            </div>
            <p className="mt-0.5 text-xs text-gray-500">
              Phục vụ bàn · Chạy bàn · Lễ tân · PG/PB
            </p>
          </div>
          <button type="button" onClick={onClose} className="rounded p-1 hover:bg-gray-100">
            <X className="h-4 w-4 text-gray-500" />
          </button>
        </div>

        <div className="flex flex-1 flex-col gap-3 overflow-hidden p-4">
          {/* Search */}
          <div className="relative shrink-0">
            <Search className="absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-gray-400" />
            <input
              type="text"
              placeholder="Tìm nhân viên..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full rounded-md border border-gray-300 bg-white py-2 pl-8 pr-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>

          {/* Staff grid */}
          <div className="grid grid-cols-2 gap-2 overflow-y-auto sm:grid-cols-3">
            {filtered.map((u) => {
              const isSelected = assignedIds.includes(u.id);
              const isBusy = busyIds.has(u.id);
              const isOff = !!weddingDate && isStaffOff(u, weddingDate, shift);
              const isDisabled = isBusy || isOff;
              return (
                <button
                  key={u.id}
                  type="button"
                  disabled={isDisabled}
                  onClick={() => !isDisabled && onToggle(u.id)}
                  className={cn(
                    "relative flex flex-col items-center gap-1.5 rounded-lg border-2 p-2.5 text-center transition-all",
                    isDisabled
                      ? "border-gray-200 bg-gray-50 cursor-not-allowed opacity-60"
                      : isSelected
                      ? "border-blue-500 bg-blue-50"
                      : "border-gray-200 bg-white hover:border-blue-300 hover:bg-blue-50/40"
                  )}
                >
                  {isDisabled && (
                    <div className="absolute inset-0 z-10 flex flex-col items-center justify-center gap-0.5 rounded-lg bg-gray-900/55">
                      <span className="rounded bg-gray-800 px-1.5 py-0.5 text-[10px] font-semibold text-white">
                        {isBusy ? "Bận ca này" : "Nghỉ"}
                      </span>
                      {isBusy && (
                        <span className="text-[9px] text-gray-200 leading-tight text-center px-1">
                          {shift === "MORNING" ? "Ca sáng" : "Ca tối"}
                        </span>
                      )}
                    </div>
                  )}
                  {isSelected && !isDisabled && (
                    <div className="absolute right-1 top-1 flex h-4 w-4 items-center justify-center rounded-full bg-blue-500">
                      <Check className="h-2.5 w-2.5 text-white" />
                    </div>
                  )}
                  <StaffAvatar user={u} size="md" />
                  <div className="w-full">
                    <p className="text-[11px] font-medium text-gray-900 leading-tight line-clamp-2">
                      {u.fullName}
                    </p>
                    {u.staffType && (
                      <span className="mt-0.5 inline-block rounded-full bg-gray-100 px-1.5 py-0.5 text-[9px] text-gray-600">
                        {STAFF_TYPE_LABELS[u.staffType] ?? u.staffType}
                      </span>
                    )}
                    {u.rating != null && <MiniStarRating rating={u.rating} />}
                  </div>
                </button>
              );
            })}
            {filtered.length === 0 && (
              <p className="col-span-3 py-8 text-center text-sm text-gray-400">
                Không tìm thấy nhân viên phù hợp.
              </p>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="flex items-center justify-between border-t border-gray-200 p-4">
          <p className="text-xs text-gray-500">
            Đã chọn:{" "}
            <span className="font-semibold text-blue-600">{assignedIds.length}</span> nhân viên
          </p>
          <button
            type="button"
            onClick={onClose}
            className="rounded-md bg-blue-600 px-4 py-1.5 text-sm font-medium text-white hover:bg-blue-700"
          >
            Xong
          </button>
        </div>
      </div>
    </div>
  );
}

// ── Main page ────────────────────────────────────────────────────────

export default function EditBookingPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const queryClient = useQueryClient();
  const [serverError, setServerError] = useState("");

  // ── Staff assignment state ─────────────────────────────────────────

  const [foodAssignedStaff, setFoodAssignedStaff] = useState<Record<string, string[]>>({});
  const [serviceAssignedStaff, setServiceAssignedStaff] = useState<Record<string, string[]>>({});
  const [hallAssignedStaffIds, setHallAssignedStaffIds] = useState<string[]>([]);
  const [staffPopup, setStaffPopup] = useState<StaffPopupState | null>(null);
  const [calendarOpen, setCalendarOpen] = useState(false);
  const [showHallStaffPicker, setShowHallStaffPicker] = useState(false);

  // ── Load existing booking ──────────────────────────────────────────

  const bookingQuery = useQuery({
    queryKey: ["bookings", id],
    queryFn: () => getBookingById(id),
  });
  const booking = bookingQuery.data;

  // ── Reference data ─────────────────────────────────────────────────

  const hallsQuery = useQuery({
    queryKey: ["halls", "active"],
    queryFn: getActiveHalls,
  });
  const foodsQuery = useQuery({
    queryKey: ["foods", "active"],
    queryFn: getActiveFoods,
  });
  const servicesQuery = useQuery({
    queryKey: ["services", "active"],
    queryFn: getActiveServices,
  });
  const usersQuery = useQuery({
    queryKey: ["users", "active-staff"],
    queryFn: getActiveStaffUsers,
  });

  const halls = hallsQuery.data ?? [];
  const foods = (foodsQuery.data ?? []).filter((f) => f.isActive);
  const services = (servicesQuery.data ?? []).filter((s) => s.isActive);
  const allUsers = usersQuery.data ?? [];
  const userMap = new Map<string, UserResponse>(allUsers.map((u) => [u.id, u]));

  // ── Food grid filters ──────────────────────────────────────────────

  const [foodCategoryFilter, setFoodCategoryFilter] = useState("");
  const [foodPriceSort, setFoodPriceSort] = useState("");
  const [foodMinPrice, setFoodMinPrice] = useState("");
  const [foodMaxPrice, setFoodMaxPrice] = useState("");

  // ── Service grid filters ───────────────────────────────────────────

  const [svcPriceSort, setSvcPriceSort] = useState("");
  const [svcMinPrice, setSvcMinPrice] = useState("");
  const [svcMaxPrice, setSvcMaxPrice] = useState("");

  // ── Form ───────────────────────────────────────────────────────────

  const {
    register,
    handleSubmit,
    control,
    watch,
    reset,
    setValue,
    formState: { errors },
  } = useForm<BookingFormData>({
    resolver: zodResolver(bookingSchema),
    defaultValues: {
      groomName: "",
      brideName: "",
      phone: "",
      hallId: "",
      weddingDate: "",
      shift: undefined,
      tableCount: undefined,
      reserveTables: 0,
      tablePrice: undefined,
      depositAmount: 0,
      notes: "",
      foods: [],
      services: [],
    },
  });

  // ── Populate form once booking data loads ──────────────────────────

  useEffect(() => {
    if (!booking) return;
    reset({
      groomName: booking.groomName,
      brideName: booking.brideName,
      phone: booking.phone,
      hallId: booking.hallId,
      weddingDate: booking.weddingDate,
      shift: booking.shift,
      tableCount: booking.tableCount,
      reserveTables: booking.reserveTables,
      tablePrice: booking.tablePrice,
      depositAmount: booking.depositAmount,
      notes: booking.notes || "",
      foods: booking.foods.map((f) => ({
        foodId: f.foodId,
        unitPrice: f.unitPrice,
        quantity: f.quantity,
        notes: f.notes || "",
      })),
      services: booking.services.map((s) => ({
        serviceId: s.serviceId,
        unitPrice: s.unitPrice,
        quantity: s.quantity,
        notes: s.notes || "",
      })),
    });

    // Initialize staff assignments from existing booking data
    const foodStaffInit: Record<string, string[]> = {};
    (booking.foods ?? []).forEach((f) => {
      foodStaffInit[f.foodId] = f.assignedStaffIds ?? [];
    });
    setFoodAssignedStaff(foodStaffInit);

    const svcStaffInit: Record<string, string[]> = {};
    (booking.services ?? []).forEach((s) => {
      svcStaffInit[s.serviceId] = s.assignedStaffIds ?? [];
    });
    setServiceAssignedStaff(svcStaffInit);

    // NOTE: hallAssignedStaffIds is intentionally NOT set here.
    // It is handled by the combined init+hall-change effect below,
    // which waits for both `booking` and `halls` to be loaded.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [booking]);

  const foodFields = useFieldArray({ control, name: "foods" });
  const serviceFields = useFieldArray({ control, name: "services" });

  const watchedFoods = watch("foods");
  const watchedServices = watch("services");
  const watchedTableCount = watch("tableCount") || 0;
  const watchedReserveTables = watch("reserveTables") || 0;
  const watchedTablePrice = watch("tablePrice") || 0;
  const watchedHallId = watch("hallId");
  const watchedWeddingDate = watch("weddingDate") || "";
  const watchedShift = watch("shift");

  // ── Busy hall staff (for picker) ─────────────────────────────────
  const busyHallStaffQuery = useQuery({
    queryKey: ["busy-hall-staff", watchedWeddingDate, watchedShift, id],
    queryFn: () => getBusyHallStaff(watchedWeddingDate, watchedShift!, id),
    enabled: !!watchedWeddingDate && !!watchedShift,
  });
  const busyHallStaffIds = new Set<string>(busyHallStaffQuery.data ?? []);

  // ── Calendar popup close-on-outside-click ─────────────────────────
  const calendarRef = useRef<HTMLDivElement>(null);
  useEffect(() => {
    function handleClickOutside(e: MouseEvent) {
      if (calendarRef.current && !calendarRef.current.contains(e.target as Node)) {
        setCalendarOpen(false);
      }
    }
    if (calendarOpen) document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, [calendarOpen]);

  // Close calendar when hall changes
  useEffect(() => { setCalendarOpen(false); }, [watchedHallId]);

  // ── Keep a stable ref to allUsers so the effect below doesn't need it as a dep ──
  const allUsersRef = useRef(allUsers);
  useEffect(() => { allUsersRef.current = allUsers; });

  // ── When date or shift changes: strip busy staff from existing assignments ──
  useEffect(() => {
    if (!watchedWeddingDate) return;
    const users = allUsersRef.current;

    const filterBusy = (ids: string[]) =>
      ids.filter((sid) => {
        const u = users.find((u) => u.id === sid);
        return !u || !isStaffOff(u, watchedWeddingDate, watchedShift);
      });

    setFoodAssignedStaff((prev) => {
      const next: Record<string, string[]> = {};
      for (const [itemId, ids] of Object.entries(prev)) {
        next[itemId] = filterBusy(ids);
      }
      return next;
    });

    setServiceAssignedStaff((prev) => {
      const next: Record<string, string[]> = {};
      for (const [itemId, ids] of Object.entries(prev)) {
        next[itemId] = filterBusy(ids);
      }
      return next;
    });

    setHallAssignedStaffIds((prev) => filterBusy(prev));
  }, [watchedWeddingDate, watchedShift]);

  // ── Hall staff: init on first load + reset when user changes hall ──
  // Waits for both `booking` and `halls` before running.
  // - First run: uses saved hallAssignedStaffIds if any, else auto-populates from hall.
  // - Subsequent runs: auto-populates from the newly selected hall.
  const hallStaffInitDone = useRef(false);
  const prevHallIdRef = useRef<string>("");
  useEffect(() => {
    if (!booking || !halls.length) return;

    if (!hallStaffInitDone.current) {
      // ── First initialization ──
      hallStaffInitDone.current = true;
      prevHallIdRef.current = booking.hallId;
      const saved = booking.hallAssignedStaffIds ?? [];
      if (saved.length > 0) {
        setHallAssignedStaffIds(saved);
        return;
      }
      // No saved data → auto-populate from hall qualified staff
      const hall = halls.find((h) => h.id === booking.hallId);
      const qualified = hall?.qualifiedStaffIds ?? [];
      setHallAssignedStaffIds(qualified.filter((sid) => {
        const u = userMap.get(sid);
        return !u || !isStaffOff(u, watchedWeddingDate, watchedShift);
      }));
      return;
    }

    // ── Hall changed by user after init ──
    if (!watchedHallId || watchedHallId === prevHallIdRef.current) return;
    prevHallIdRef.current = watchedHallId;
    const hall = halls.find((h) => h.id === watchedHallId);
    const qualified = hall?.qualifiedStaffIds ?? [];
    setHallAssignedStaffIds(qualified.filter((sid) => {
      const u = userMap.get(sid);
      return !u || !isStaffOff(u, watchedWeddingDate, watchedShift);
    }));
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [watchedHallId, halls, booking]);

  const selectedHall = halls.find((h) => h.id === watchedHallId);

  // ── Filtered lists ─────────────────────────────────────────────────

  const filteredFoods = foods
    .filter((f) => {
      const matchCat = !foodCategoryFilter || f.category === foodCategoryFilter;
      const min = foodMinPrice !== "" ? Number(foodMinPrice) : null;
      const max = foodMaxPrice !== "" ? Number(foodMaxPrice) : null;
      const matchMin = min === null || f.unitPrice >= min;
      const matchMax = max === null || f.unitPrice <= max;
      return matchCat && matchMin && matchMax;
    })
    .sort((a, b) => {
      if (foodPriceSort === "price_asc") return a.unitPrice - b.unitPrice;
      if (foodPriceSort === "price_desc") return b.unitPrice - a.unitPrice;
      return 0;
    });

  const filteredServices = services
    .filter((s) => {
      const min = svcMinPrice !== "" ? Number(svcMinPrice) : null;
      const max = svcMaxPrice !== "" ? Number(svcMaxPrice) : null;
      const matchMin = min === null || s.unitPrice >= min;
      const matchMax = max === null || s.unitPrice <= max;
      return matchMin && matchMax;
    })
    .sort((a, b) => {
      if (svcPriceSort === "price_asc") return a.unitPrice - b.unitPrice;
      if (svcPriceSort === "price_desc") return b.unitPrice - a.unitPrice;
      return 0;
    });

  // ── Cost calculation ───────────────────────────────────────────────

  const totalTables = watchedTableCount + watchedReserveTables;
  const tableAmount = totalTables * watchedTablePrice;

  const foodAmountPerTable = (watchedFoods ?? []).reduce(
    (sum, f) => sum + (f.unitPrice || 0) * (f.quantity || 0),
    0
  );
  const foodAmount = foodAmountPerTable * totalTables;

  const serviceAmount = (watchedServices ?? []).reduce(
    (sum, s) => sum + (s.unitPrice || 0) * (s.quantity || 0),
    0
  );

  const totalAmount = tableAmount + foodAmount + serviceAmount;

  // ── Mutation ───────────────────────────────────────────────────────

  const updateMutation = useMutation({
    mutationFn: (data: BookingFormData) => updateBooking(id, {
      ...data,
      reserveTables: data.reserveTables ?? 0,
      depositAmount: data.depositAmount ?? 0,
      foods: (data.foods ?? []).map((f) => ({
        ...f,
        assignedStaffIds: foodAssignedStaff[f.foodId] ?? null,
      })),
      services: (data.services ?? []).map((s) => ({
        ...s,
        assignedStaffIds: serviceAssignedStaff[s.serviceId] ?? null,
      })),
      hallAssignedStaffIds: hallAssignedStaffIds.length > 0 ? hallAssignedStaffIds : null,
    }),
    onSuccess: (result) => {
      queryClient.setQueryData(["bookings", id], result);
      queryClient.invalidateQueries({ queryKey: ["bookings"] });
      router.push(`/bookings/${id}`);
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Cập nhật đặt tiệc thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  function onSubmit(data: BookingFormData) {
    setServerError("");
    updateMutation.mutate(data);
  }

  // ── Add food / service helpers ─────────────────────────────────────

  function getDefaultAssigned(
    qualifiedIds: string[] | null | undefined,
    date: string
  ): string[] {
    if (!qualifiedIds?.length) return [];
    return qualifiedIds.filter((id) => {
      const u = userMap.get(id);
      return u && !isStaffOff(u, date);
    });
  }

  function handleAddFood(food: FoodResponse) {
    const exists = watchedFoods?.some((f) => f.foodId === food.id);
    if (exists) return;
    foodFields.append({
      foodId: food.id,
      unitPrice: food.unitPrice,
      quantity: 1,
      notes: "",
    });
    setFoodAssignedStaff((prev) => ({
      ...prev,
      [food.id]: getDefaultAssigned(food.qualifiedStaffIds, watchedWeddingDate),
    }));
  }

  function handleRemoveFood(idx: number, foodId: string) {
    foodFields.remove(idx);
    setFoodAssignedStaff((prev) => {
      const next = { ...prev };
      delete next[foodId];
      return next;
    });
  }

  function handleAddService(svc: WeddingServiceResponse) {
    const exists = watchedServices?.some((s) => s.serviceId === svc.id);
    if (exists) return;
    serviceFields.append({
      serviceId: svc.id,
      unitPrice: svc.unitPrice,
      quantity: 1,
      notes: "",
    });
    setServiceAssignedStaff((prev) => ({
      ...prev,
      [svc.id]: getDefaultAssigned(svc.qualifiedStaffIds, watchedWeddingDate),
    }));
  }

  function handleRemoveService(idx: number, svcId: string) {
    serviceFields.remove(idx);
    setServiceAssignedStaff((prev) => {
      const next = { ...prev };
      delete next[svcId];
      return next;
    });
  }

  function toggleStaffInPopup(uid: string) {
    if (!staffPopup) return;
    if (staffPopup.type === "food") {
      setFoodAssignedStaff((prev) => {
        const cur = prev[staffPopup.itemId] ?? [];
        return {
          ...prev,
          [staffPopup.itemId]: cur.includes(uid)
            ? cur.filter((x) => x !== uid)
            : [...cur, uid],
        };
      });
    } else {
      setServiceAssignedStaff((prev) => {
        const cur = prev[staffPopup.itemId] ?? [];
        return {
          ...prev,
          [staffPopup.itemId]: cur.includes(uid)
            ? cur.filter((x) => x !== uid)
            : [...cur, uid],
        };
      });
    }
  }

  const popupAssignedIds =
    staffPopup
      ? staffPopup.type === "food"
        ? (foodAssignedStaff[staffPopup.itemId] ?? [])
        : (serviceAssignedStaff[staffPopup.itemId] ?? [])
      : [];

  // ── Loading state ──────────────────────────────────────────────────

  if (bookingQuery.isLoading) {
    return (
      <div className="mx-auto max-w-4xl space-y-6">
        <div className="flex items-center gap-4">
          <div className="h-10 w-10 animate-pulse rounded-md bg-gray-200" />
          <div className="space-y-2">
            <div className="h-6 w-56 animate-pulse rounded bg-gray-200" />
            <div className="h-4 w-32 animate-pulse rounded bg-gray-100" />
          </div>
        </div>
        {Array.from({ length: 3 }).map((_, i) => (
          <Card key={i}>
            <CardContent className="p-6 space-y-3">
              <div className="h-5 w-32 animate-pulse rounded bg-gray-200" />
              <div className="h-4 w-full animate-pulse rounded bg-gray-100" />
              <div className="h-4 w-3/4 animate-pulse rounded bg-gray-100" />
            </CardContent>
          </Card>
        ))}
      </div>
    );
  }

  if (bookingQuery.isError || !booking) {
    return (
      <div className="mx-auto max-w-4xl space-y-6">
        <div className="flex items-center gap-4">
          <Link href="/bookings">
            <Button variant="ghost" size="icon">
              <ArrowLeft className="h-5 w-5" />
            </Button>
          </Link>
          <h1 className="text-2xl font-bold text-gray-900">Chỉnh sửa tiệc</h1>
        </div>
        <div className="flex flex-col items-center justify-center rounded-lg border border-gray-200 bg-white py-16">
          <CalendarHeart className="h-12 w-12 text-gray-300" />
          <h3 className="mt-4 text-sm font-medium text-gray-900">Không tìm thấy đặt tiệc</h3>
          <Link href="/bookings" className="mt-4">
            <Button variant="outline">Quay lại danh sách</Button>
          </Link>
        </div>
      </div>
    );
  }

  // ── Render ─────────────────────────────────────────────────────────

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {/* Header */}
      <div className="flex items-center gap-4">
        <Link href={`/bookings/${id}`}>
          <Button variant="ghost" size="icon">
            <ArrowLeft className="h-5 w-5" />
          </Button>
        </Link>
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Chỉnh sửa tiệc cưới</h1>
          <p className="mt-1 text-sm text-gray-500">
            Mã: <span className="font-mono">{booking.code}</span>
            {" · "}{booking.coupleDisplayName}
          </p>
        </div>
      </div>

      {serverError && (
        <div className="flex items-center gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {serverError}
        </div>
      )}

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
        {/* ── 1. Thông tin khách hàng ──────────────────────────────── */}
        <Card>
          <CardHeader>
            <CardTitle>Thông tin khách hàng</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="groomName" required>
                  Tên chú rể
                </Label>
                <Input
                  id="groomName"
                  placeholder="Nhập tên chú rể"
                  error={errors.groomName?.message}
                  {...register("groomName")}
                />
              </div>
              <div className="space-y-2">
                <Label htmlFor="brideName" required>
                  Tên cô dâu
                </Label>
                <Input
                  id="brideName"
                  placeholder="Nhập tên cô dâu"
                  error={errors.brideName?.message}
                  {...register("brideName")}
                />
              </div>
            </div>
            <div className="space-y-2 sm:max-w-sm">
              <Label htmlFor="phone" required>
                Số điện thoại
              </Label>
              <Input
                id="phone"
                placeholder="VD: 0901234567"
                error={errors.phone?.message}
                {...register("phone")}
              />
            </div>
          </CardContent>
        </Card>

        {/* ── 2. Thông tin tiệc ────────────────────────────────────── */}
        <Card>
          <CardHeader>
            <CardTitle>Thông tin tiệc</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            {/* Sảnh + Ngày + Ca */}
            <div className="grid gap-4 sm:grid-cols-3">
              <div className="space-y-2">
                <Label htmlFor="hallId" required>
                  Sảnh tiệc
                </Label>
                <select
                  id="hallId"
                  className={`flex h-10 w-full rounded-md border bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent ${
                    errors.hallId
                      ? "border-red-500 focus:ring-red-500"
                      : "border-gray-300"
                  }`}
                  {...register("hallId")}
                >
                  <option value="" disabled>Chọn sảnh</option>
                  {halls.map((h) => (
                    <option key={h.id} value={h.id}>
                      {h.name} ({h.hallTypeName} - tối đa {h.maxTables} bàn)
                    </option>
                  ))}
                </select>
                {errors.hallId && (
                  <p className="text-xs text-red-600">{errors.hallId.message}</p>
                )}
              </div>
              <div className="space-y-2 relative" ref={calendarRef}>
                <Label htmlFor="weddingDate" required>
                  Ngày đãi tiệc
                </Label>
                {/* Hidden input keeps RHF registration + validation */}
                <input type="hidden" {...register("weddingDate")} />
                {/* Clickable trigger */}
                <div
                  onClick={() => watchedHallId && setCalendarOpen((o) => !o)}
                  className={cn(
                    "flex h-10 w-full items-center rounded-md border px-3 text-sm select-none",
                    watchedHallId ? "cursor-pointer" : "cursor-not-allowed",
                    errors.weddingDate
                      ? "border-red-500"
                      : calendarOpen
                      ? "border-blue-400 ring-1 ring-blue-300"
                      : "border-gray-300 hover:border-gray-400",
                    watchedWeddingDate ? "bg-white text-gray-900" : "bg-gray-50"
                  )}
                >
                  <span className="flex-1 truncate">
                    {watchedWeddingDate ? (
                      new Date(watchedWeddingDate + "T00:00:00").toLocaleDateString("vi-VN", {
                        weekday: "short",
                        day: "2-digit",
                        month: "2-digit",
                        year: "numeric",
                      })
                    ) : (
                      <span className="text-gray-400 text-xs">
                        {watchedHallId ? "Ấn để chọn ngày" : "Chọn sảnh trước"}
                      </span>
                    )}
                  </span>
                  <CalendarDays
                    className={cn(
                      "h-4 w-4 shrink-0 ml-1",
                      calendarOpen ? "text-blue-500" : "text-gray-400"
                    )}
                  />
                </div>
                {errors.weddingDate && (
                  <p className="text-xs text-red-600">{errors.weddingDate.message}</p>
                )}
                {/* Calendar popup */}
                {calendarOpen && watchedHallId && (
                  <div className="absolute top-full left-0 z-50 mt-1 w-80 rounded-lg border border-gray-200 bg-white shadow-xl">
                    <HallAvailabilityCalendar
                      hallId={watchedHallId}
                      selectedDate={watchedWeddingDate}
                      currentBookingId={id}
                      onSelectDate={(date, autoShift) => {
                        setValue("weddingDate", date, { shouldDirty: true, shouldValidate: true });
                        if (autoShift) setValue("shift", autoShift, { shouldDirty: true });
                        setCalendarOpen(false);
                      }}
                    />
                  </div>
                )}
              </div>
              <div className="space-y-2">
                <Label htmlFor="shift" required>
                  Ca tiệc
                </Label>
                <select
                  id="shift"
                  className={`flex h-10 w-full rounded-md border bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent ${
                    errors.shift
                      ? "border-red-500 focus:ring-red-500"
                      : "border-gray-300"
                  }`}
                  value={watchedShift ?? ""}
                  {...register("shift")}
                >
                  <option value="" disabled>Chọn ca</option>
                  <option value="MORNING">Buổi sáng</option>
                  <option value="EVENING">Buổi tối</option>
                </select>
                {errors.shift && (
                  <p className="text-xs text-red-600">{errors.shift.message}</p>
                )}
              </div>
            </div>

            {/* Số bàn + Bàn dự trữ + Đơn giá bàn */}
            <div className="grid gap-4 sm:grid-cols-3">
              <div className="space-y-2">
                <Label htmlFor="tableCount" required>
                  Số lượng bàn
                </Label>
                <Input
                  id="tableCount"
                  type="number"
                  min={1}
                  max={selectedHall?.maxTables ?? 500}
                  placeholder="VD: 20"
                  error={errors.tableCount?.message}
                  {...register("tableCount", { valueAsNumber: true })}
                />
                {selectedHall && (
                  <p className="text-xs text-gray-400">
                    Tối đa {selectedHall.maxTables} bàn
                  </p>
                )}
              </div>
              <div className="space-y-2">
                <Label htmlFor="reserveTables">Bàn dự trữ</Label>
                <Input
                  id="reserveTables"
                  type="number"
                  min={0}
                  placeholder="0"
                  error={errors.reserveTables?.message}
                  {...register("reserveTables", { valueAsNumber: true })}
                />
              </div>
              <div className="space-y-2">
                <Label htmlFor="tablePrice" required>
                  Đơn giá bàn (VND)
                </Label>
                <Input
                  id="tablePrice"
                  type="number"
                  min={0}
                  step={1000}
                  placeholder="VD: 1500000"
                  error={errors.tablePrice?.message}
                  {...register("tablePrice", { valueAsNumber: true })}
                />
              </div>
            </div>

            {/* Tiền đặt cọc */}
            <div className="space-y-2 sm:max-w-xs">
              <Label htmlFor="depositAmount">Tiền đặt cọc (VND)</Label>
              <Input
                id="depositAmount"
                type="number"
                min={0}
                step={1000}
                placeholder="0"
                error={errors.depositAmount?.message}
                {...register("depositAmount", { valueAsNumber: true })}
              />
            </div>
          </CardContent>
        </Card>

        {/* ── 3. Thực đơn ──────────────────────────────────────────── */}
        <Card>
          <CardHeader>
            <CardTitle>Thực đơn</CardTitle>
            <CardDescription>
              Nhấn vào thẻ món ăn để thêm vào danh sách. Nhấn lại để bỏ chọn.
              {watchedWeddingDate && (
                <span className="ml-1 text-amber-600">
                  Thẻ tối = toàn bộ nhân viên đề cử đều bận ngày {watchedWeddingDate}.
                </span>
              )}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {/* ── Bộ lọc ─────────────────────────────────────────── */}
            {!foodsQuery.isLoading && foods.length > 0 && (
              <div className="space-y-2 rounded-lg border border-gray-200 bg-gray-50 p-3">
                {/* Category chips */}
                <div className="flex flex-wrap gap-1.5">
                  {FOOD_CATEGORIES.map((cat) => (
                    <button
                      key={cat.value}
                      type="button"
                      onClick={() => setFoodCategoryFilter(cat.value)}
                      className={cn(
                        "rounded-full px-3 py-1 text-xs font-medium transition-all",
                        foodCategoryFilter === cat.value
                          ? "bg-rose-600 text-white shadow-sm"
                          : "bg-white text-gray-600 border border-gray-300 hover:border-rose-400 hover:text-rose-600"
                      )}
                    >
                      {cat.label}
                      {cat.value && (
                        <span className="ml-1 text-[10px] opacity-70">
                          ({foods.filter((f) => f.category === cat.value).length})
                        </span>
                      )}
                    </button>
                  ))}
                </div>

                {/* Price sort + range */}
                <div className="flex flex-wrap items-center gap-2">
                  <span className="shrink-0 text-xs text-gray-500">Giá:</span>
                  <div className="flex gap-1">
                    {FOOD_PRICE_SORTS.map((s) => (
                      <button
                        key={s.value}
                        type="button"
                        onClick={() => setFoodPriceSort(s.value)}
                        className={cn(
                          "rounded-md px-2.5 py-1 text-xs font-medium transition-all border",
                          foodPriceSort === s.value
                            ? "border-rose-500 bg-rose-50 text-rose-700"
                            : "border-gray-300 bg-white text-gray-600 hover:border-rose-300 hover:text-rose-600"
                        )}
                      >
                        {s.label}
                      </button>
                    ))}
                  </div>
                  <div className="flex items-center gap-1.5 ml-2">
                    <input
                      type="number"
                      min={0}
                      placeholder="Từ (VND)"
                      value={foodMinPrice}
                      onChange={(e) => setFoodMinPrice(e.target.value)}
                      className="h-7 w-28 rounded-md border border-gray-300 bg-white px-2 text-xs focus:outline-none focus:ring-1 focus:ring-rose-500"
                    />
                    <span className="text-gray-400 text-xs">—</span>
                    <input
                      type="number"
                      min={0}
                      placeholder="Đến (VND)"
                      value={foodMaxPrice}
                      onChange={(e) => setFoodMaxPrice(e.target.value)}
                      className="h-7 w-28 rounded-md border border-gray-300 bg-white px-2 text-xs focus:outline-none focus:ring-1 focus:ring-rose-500"
                    />
                    {(foodMinPrice || foodMaxPrice) && (
                      <button
                        type="button"
                        onClick={() => { setFoodMinPrice(""); setFoodMaxPrice(""); }}
                        className="text-xs text-gray-400 hover:text-gray-600 underline"
                      >
                        Xóa
                      </button>
                    )}
                  </div>
                </div>

                <p className="text-xs text-gray-400">
                  Hiển thị {filteredFoods.length} / {foods.length} món ăn
                  {foodCategoryFilter || foodMinPrice || foodMaxPrice ? " (đang lọc)" : ""}
                </p>
              </div>
            )}

            {/* ── Food Card Grid ─────────────────────────────────── */}
            {foodsQuery.isLoading ? (
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
                {Array.from({ length: 8 }).map((_, i) => (
                  <div key={i} className="overflow-hidden rounded-lg border-2 border-gray-200">
                    <div className="h-24 animate-pulse bg-gray-100" />
                    <div className="space-y-1.5 p-2">
                      <div className="h-3 w-3/4 animate-pulse rounded bg-gray-200" />
                      <div className="h-3 w-1/2 animate-pulse rounded bg-gray-100" />
                    </div>
                  </div>
                ))}
              </div>
            ) : foods.length === 0 ? (
              <p className="py-6 text-center text-sm text-gray-400">
                Không có món ăn nào đang hoạt động.
              </p>
            ) : filteredFoods.length === 0 ? (
              <p className="py-6 text-center text-sm text-gray-400">
                Không tìm thấy món ăn phù hợp với bộ lọc.
              </p>
            ) : (
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
                {filteredFoods.map((food) => {
                  const isSelected = watchedFoods?.some((f) => f.foodId === food.id);
                  const allBusy = isAllStaffBusy(food.qualifiedStaffIds, userMap, watchedWeddingDate);
                  return (
                    <button
                      key={food.id}
                      type="button"
                      onClick={() => {
                        if (isSelected) {
                          const idx = foodFields.fields.findIndex(
                            (f) => f.foodId === food.id
                          );
                          if (idx !== -1) handleRemoveFood(idx, food.id);
                        } else {
                          handleAddFood(food);
                        }
                      }}
                      className={cn(
                        "relative flex flex-col overflow-hidden rounded-lg border-2 text-left transition-all",
                        isSelected
                          ? "border-rose-500 bg-rose-50 shadow-sm"
                          : "border-gray-200 bg-white hover:border-rose-300 hover:shadow-sm"
                      )}
                    >
                      <div className="relative h-24 w-full overflow-hidden bg-gray-100">
                        {food.imagePath ? (
                          // eslint-disable-next-line @next/next/no-img-element
                          <img
                            src={food.imagePath}
                            alt={food.name}
                            className="h-full w-full object-cover"
                          />
                        ) : (
                          <div className="flex h-full items-center justify-center">
                            <ImageIcon className="h-8 w-8 text-gray-300" />
                          </div>
                        )}
                        {allBusy && (
                          <div className="absolute inset-0 flex flex-col items-center justify-center bg-black/60">
                            <Users className="h-5 w-5 text-white/80" />
                            <span className="mt-0.5 text-[9px] font-medium text-white/90">
                              NV đề cử bận
                            </span>
                          </div>
                        )}
                        <div
                          className={cn(
                            "absolute right-1.5 top-1.5 flex h-5 w-5 items-center justify-center rounded-full border transition-all",
                            isSelected
                              ? "border-rose-500 bg-rose-500"
                              : "border-gray-300 bg-white/90"
                          )}
                        >
                          {isSelected ? (
                            <Check className="h-3 w-3 text-white" />
                          ) : (
                            <Plus className="h-3 w-3 text-gray-400" />
                          )}
                        </div>
                      </div>
                      <div className="flex-1 p-2">
                        <p className="line-clamp-2 text-xs font-semibold leading-snug text-gray-900">
                          {food.name}
                        </p>
                        <p className="mt-1 text-xs font-bold text-rose-600">
                          {food.formattedPrice}
                        </p>
                        <p className="text-xs text-gray-400">
                          {food.categoryDisplayName}
                        </p>
                        <div className="mt-1">
                          <MiniStarRating rating={food.rating} />
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}

            {/* ── Selected foods table ───────────────────────────── */}
            {foodFields.fields.length > 0 && (
              <div className="overflow-hidden rounded-lg border border-gray-200">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="border-b border-gray-200 bg-gray-50 text-xs font-medium text-gray-500">
                      <th className="w-10 px-3 py-2 text-center">STT</th>
                      <th className="w-12 px-3 py-2 text-left">Ảnh</th>
                      <th className="px-3 py-2 text-left">Tên Món Ăn</th>
                      <th className="w-36 px-3 py-2 text-right">Đơn Giá/Bàn</th>
                      <th className="w-24 px-3 py-2 text-center">SL/Bàn</th>
                      <th className="px-3 py-2 text-left">Ghi Chú</th>
                      <th className="w-24 px-3 py-2 text-left">NV Thực Hiện</th>
                      <th className="w-8" />
                    </tr>
                  </thead>
                  <tbody>
                    {foodFields.fields.map((field, idx) => {
                      const food = foods.find((f) => f.id === field.foodId);
                      return (
                        <tr key={field.id} className="border-b border-gray-100 last:border-0">
                          <td className="px-3 py-2 text-center text-gray-500">{idx + 1}</td>
                          <td className="px-3 py-2">
                            <div className="flex h-9 w-9 items-center justify-center overflow-hidden rounded border border-gray-200 bg-gray-50">
                              {food?.imagePath ? (
                                // eslint-disable-next-line @next/next/no-img-element
                                <img src={food.imagePath} alt={food.name} className="h-full w-full object-cover" />
                              ) : (
                                <ImageIcon className="h-4 w-4 text-gray-300" />
                              )}
                            </div>
                          </td>
                          <td className="px-3 py-2">
                            <p className="font-medium text-gray-900">{food?.name ?? field.foodId}</p>
                            <p className="text-xs text-gray-400">{food?.categoryDisplayName}</p>
                          </td>
                          <td className="px-3 py-2 text-right font-semibold text-gray-800">
                            {formatCurrency(watchedFoods?.[idx]?.unitPrice ?? 0)}
                          </td>
                          <td className="px-3 py-2">
                            <div className="flex justify-center">
                              <Input
                                type="number"
                                min={1}
                                className="h-7 w-16 px-1 text-center text-xs"
                                {...register(`foods.${idx}.quantity`, { valueAsNumber: true })}
                              />
                            </div>
                          </td>
                          <td className="px-3 py-2">
                            <Input
                              placeholder="Ghi chú..."
                              className="h-7 text-xs"
                              {...register(`foods.${idx}.notes`)}
                            />
                          </td>
                          <td className="px-3 py-2">
                            <AssignedStaffCell
                              assignedIds={foodAssignedStaff[field.foodId] ?? []}
                              allUsers={allUsers}
                              onClick={() =>
                                setStaffPopup({
                                  type: "food",
                                  itemId: field.foodId,
                                  itemName: food?.name ?? field.foodId,
                                  qualifiedIds: food?.qualifiedStaffIds ?? [],
                                })
                              }
                            />
                          </td>
                          <td className="px-2 py-2">
                            <button
                              type="button"
                              onClick={() => handleRemoveFood(idx, field.foodId)}
                              className="rounded p-1 text-gray-400 hover:bg-red-50 hover:text-red-600"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
                <div className="flex items-center justify-between border-t border-gray-200 bg-gray-50 px-3 py-2">
                  <span className="text-xs text-gray-500">
                    {foodFields.fields.length} món × {totalTables} bàn
                  </span>
                  <span className="text-sm font-semibold text-rose-600">
                    {formatCurrency(foodAmount)}
                  </span>
                </div>
              </div>
            )}
          </CardContent>
        </Card>

        {/* ── 4. Dịch vụ ───────────────────────────────────────────── */}
        <Card>
          <CardHeader>
            <CardTitle>Dịch vụ</CardTitle>
            <CardDescription>
              Nhấn vào thẻ dịch vụ để thêm vào danh sách. Nhấn lại để bỏ chọn.
              {watchedWeddingDate && (
                <span className="ml-1 text-amber-600">
                  Thẻ tối = toàn bộ nhân viên đề cử đều bận ngày {watchedWeddingDate}.
                </span>
              )}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {/* ── Bộ lọc giá ─────────────────────────────────────── */}
            {!servicesQuery.isLoading && services.length > 0 && (
              <div className="space-y-2 rounded-lg border border-gray-200 bg-gray-50 p-3">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="shrink-0 text-xs text-gray-500">Giá:</span>
                  <div className="flex gap-1">
                    {SERVICE_PRICE_SORTS.map((s) => (
                      <button
                        key={s.value}
                        type="button"
                        onClick={() => setSvcPriceSort(s.value)}
                        className={cn(
                          "rounded-md px-2.5 py-1 text-xs font-medium transition-all border",
                          svcPriceSort === s.value
                            ? "border-rose-500 bg-rose-50 text-rose-700"
                            : "border-gray-300 bg-white text-gray-600 hover:border-rose-300 hover:text-rose-600"
                        )}
                      >
                        {s.label}
                      </button>
                    ))}
                  </div>
                  <div className="flex items-center gap-1.5 ml-2">
                    <input
                      type="number"
                      min={0}
                      placeholder="Từ (VND)"
                      value={svcMinPrice}
                      onChange={(e) => setSvcMinPrice(e.target.value)}
                      className="h-7 w-28 rounded-md border border-gray-300 bg-white px-2 text-xs focus:outline-none focus:ring-1 focus:ring-rose-500"
                    />
                    <span className="text-gray-400 text-xs">—</span>
                    <input
                      type="number"
                      min={0}
                      placeholder="Đến (VND)"
                      value={svcMaxPrice}
                      onChange={(e) => setSvcMaxPrice(e.target.value)}
                      className="h-7 w-28 rounded-md border border-gray-300 bg-white px-2 text-xs focus:outline-none focus:ring-1 focus:ring-rose-500"
                    />
                    {(svcMinPrice || svcMaxPrice) && (
                      <button
                        type="button"
                        onClick={() => { setSvcMinPrice(""); setSvcMaxPrice(""); }}
                        className="text-xs text-gray-400 hover:text-gray-600 underline"
                      >
                        Xóa
                      </button>
                    )}
                  </div>
                </div>
                <p className="text-xs text-gray-400">
                  Hiển thị {filteredServices.length} / {services.length} dịch vụ
                  {svcMinPrice || svcMaxPrice ? " (đang lọc)" : ""}
                </p>
              </div>
            )}

            {/* ── Service Card Grid ───────────────────────────────── */}
            {servicesQuery.isLoading ? (
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
                {Array.from({ length: 6 }).map((_, i) => (
                  <div key={i} className="overflow-hidden rounded-lg border-2 border-gray-200">
                    <div className="h-24 animate-pulse bg-gray-100" />
                    <div className="space-y-1.5 p-2">
                      <div className="h-3 w-3/4 animate-pulse rounded bg-gray-200" />
                      <div className="h-3 w-1/2 animate-pulse rounded bg-gray-100" />
                    </div>
                  </div>
                ))}
              </div>
            ) : services.length === 0 ? (
              <p className="py-6 text-center text-sm text-gray-400">
                Không có dịch vụ nào đang hoạt động.
              </p>
            ) : filteredServices.length === 0 ? (
              <p className="py-6 text-center text-sm text-gray-400">
                Không tìm thấy dịch vụ phù hợp với bộ lọc.
              </p>
            ) : (
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
                {filteredServices.map((svc) => {
                  const isSelected = watchedServices?.some((s) => s.serviceId === svc.id);
                  const allBusy = isAllStaffBusy(svc.qualifiedStaffIds, userMap, watchedWeddingDate);
                  return (
                    <button
                      key={svc.id}
                      type="button"
                      onClick={() => {
                        if (isSelected) {
                          const idx = serviceFields.fields.findIndex(
                            (s) => s.serviceId === svc.id
                          );
                          if (idx !== -1) handleRemoveService(idx, svc.id);
                        } else {
                          handleAddService(svc);
                        }
                      }}
                      className={cn(
                        "relative flex flex-col overflow-hidden rounded-lg border-2 text-left transition-all",
                        isSelected
                          ? "border-rose-500 bg-rose-50 shadow-sm"
                          : "border-gray-200 bg-white hover:border-rose-300 hover:shadow-sm"
                      )}
                    >
                      <div
                        className="relative h-24 w-full overflow-hidden bg-gray-100"
                        style={
                          svc.borderColor && !isSelected
                            ? { borderBottom: `2px solid ${svc.borderColor}` }
                            : undefined
                        }
                      >
                        {svc.imagePath ? (
                          // eslint-disable-next-line @next/next/no-img-element
                          <img src={svc.imagePath} alt={svc.name} className="h-full w-full object-cover" />
                        ) : (
                          <div className="flex h-full items-center justify-center">
                            <ImageIcon className="h-8 w-8 text-gray-300" />
                          </div>
                        )}
                        {allBusy && (
                          <div className="absolute inset-0 flex flex-col items-center justify-center bg-black/60">
                            <Users className="h-5 w-5 text-white/80" />
                            <span className="mt-0.5 text-[9px] font-medium text-white/90">
                              NV đề cử bận
                            </span>
                          </div>
                        )}
                        <div
                          className={cn(
                            "absolute right-1.5 top-1.5 flex h-5 w-5 items-center justify-center rounded-full border transition-all",
                            isSelected
                              ? "border-rose-500 bg-rose-500"
                              : "border-gray-300 bg-white/90"
                          )}
                        >
                          {isSelected ? (
                            <Check className="h-3 w-3 text-white" />
                          ) : (
                            <Plus className="h-3 w-3 text-gray-400" />
                          )}
                        </div>
                      </div>
                      <div className="flex-1 p-2">
                        <p className="line-clamp-2 text-xs font-semibold leading-snug text-gray-900">
                          {svc.name}
                        </p>
                        <p className="mt-1 text-xs font-bold text-rose-600">
                          {svc.formattedPrice}
                        </p>
                        <div className="mt-1">
                          <MiniStarRating rating={svc.rating} />
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}

            {/* ── Selected services table ─────────────────────────── */}
            {serviceFields.fields.length > 0 && (
              <div className="overflow-hidden rounded-lg border border-gray-200">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="border-b border-gray-200 bg-gray-50 text-xs font-medium text-gray-500">
                      <th className="w-10 px-3 py-2 text-center">STT</th>
                      <th className="w-12 px-3 py-2 text-left">Ảnh</th>
                      <th className="px-3 py-2 text-left">Dịch Vụ</th>
                      <th className="w-24 px-3 py-2 text-center">Số lượng</th>
                      <th className="w-32 px-3 py-2 text-right">Đơn Giá</th>
                      <th className="px-3 py-2 text-left">Ghi Chú</th>
                      <th className="w-24 px-3 py-2 text-left">NV Thực Hiện</th>
                      <th className="w-8" />
                    </tr>
                  </thead>
                  <tbody>
                    {serviceFields.fields.map((field, idx) => {
                      const svc = services.find((s) => s.id === field.serviceId);
                      return (
                        <tr key={field.id} className="border-b border-gray-100 last:border-0">
                          <td className="px-3 py-2 text-center text-gray-500">{idx + 1}</td>
                          <td className="px-3 py-2">
                            <div
                              className="flex h-9 w-9 items-center justify-center overflow-hidden rounded bg-gray-50"
                              style={{ border: `2px solid ${svc?.borderColor ?? "#e5e7eb"}` }}
                            >
                              {svc?.imagePath ? (
                                // eslint-disable-next-line @next/next/no-img-element
                                <img src={svc.imagePath} alt={svc.name} className="h-full w-full object-cover" />
                              ) : (
                                <ImageIcon className="h-4 w-4 text-gray-300" />
                              )}
                            </div>
                          </td>
                          <td className="px-3 py-2">
                            <p className="font-medium text-gray-900">{svc?.name ?? field.serviceId}</p>
                            {svc?.unit && (
                              <p className="text-xs text-gray-400">Đơn vị: {svc.unit}</p>
                            )}
                          </td>
                          <td className="px-3 py-2">
                            <div className="flex justify-center">
                              <Input
                                type="number"
                                min={1}
                                className="h-7 w-16 px-1 text-center text-xs"
                                {...register(`services.${idx}.quantity`, { valueAsNumber: true })}
                              />
                            </div>
                          </td>
                          <td className="px-3 py-2 text-right font-semibold text-gray-800">
                            {formatCurrency(watchedServices?.[idx]?.unitPrice ?? 0)}
                          </td>
                          <td className="px-3 py-2">
                            <Input
                              placeholder="Ghi chú..."
                              className="h-7 text-xs"
                              {...register(`services.${idx}.notes`)}
                            />
                          </td>
                          <td className="px-3 py-2">
                            <AssignedStaffCell
                              assignedIds={serviceAssignedStaff[field.serviceId] ?? []}
                              allUsers={allUsers}
                              onClick={() =>
                                setStaffPopup({
                                  type: "service",
                                  itemId: field.serviceId,
                                  itemName: svc?.name ?? field.serviceId,
                                  qualifiedIds: svc?.qualifiedStaffIds ?? [],
                                })
                              }
                            />
                          </td>
                          <td className="px-2 py-2">
                            <button
                              type="button"
                              onClick={() => handleRemoveService(idx, field.serviceId)}
                              className="rounded p-1 text-gray-400 hover:bg-red-50 hover:text-red-600"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
                <div className="flex items-center justify-between border-t border-gray-200 bg-gray-50 px-3 py-2">
                  <span className="text-xs text-gray-500">
                    {serviceFields.fields.length} dịch vụ đã chọn
                  </span>
                  <span className="text-sm font-semibold text-rose-600">
                    {formatCurrency(serviceAmount)}
                  </span>
                </div>
              </div>
            )}
          </CardContent>
        </Card>

        {/* ── 5. Nhân viên sẽ tham gia ────────────────────────────── */}
        <Card>
          <CardHeader>
            <div className="flex items-center justify-between">
              <CardTitle className="flex items-center gap-2">
                <Users className="h-5 w-5 text-rose-500" />
                Nhân viên sẽ tham gia
              </CardTitle>
              <button
                type="button"
                onClick={() => setShowHallStaffPicker(true)}
                className="flex items-center gap-1.5 rounded-md border border-blue-200 bg-blue-50 px-3 py-1.5 text-xs font-medium text-blue-700 hover:bg-blue-100 transition-colors"
              >
                <Plus className="h-3.5 w-3.5" />
                Thêm nhân viên sảnh
              </button>
            </div>
            <CardDescription>Tổng hợp nhân viên được phân công cho tiệc này.</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {(() => {
              const rows: Array<{
                key: string; staffId: string;
                category: "hall" | "food" | "service";
                contextId?: string; contextName?: string;
              }> = [];
              hallAssignedStaffIds.forEach((sid) =>
                rows.push({ key: `h-${sid}`, staffId: sid, category: "hall" }));
              (watchedFoods ?? []).forEach((f) => {
                const fn = foods.find((fd) => fd.id === f.foodId)?.name ?? "Món ăn";
                (foodAssignedStaff[f.foodId] ?? []).forEach((sid) =>
                  rows.push({ key: `f-${f.foodId}-${sid}`, staffId: sid, category: "food", contextId: f.foodId, contextName: fn }));
              });
              (watchedServices ?? []).forEach((s) => {
                const sn = services.find((sv) => sv.id === s.serviceId)?.name ?? "Dịch vụ";
                (serviceAssignedStaff[s.serviceId] ?? []).forEach((sid) =>
                  rows.push({ key: `sv-${s.serviceId}-${sid}`, staffId: sid, category: "service", contextId: s.serviceId, contextName: sn }));
              });
              const waitstaffCnt = hallAssignedStaffIds.filter((sid) => userMap.get(sid)?.staffType === "WAITSTAFF").length;
              const nTables = watchedTableCount + watchedReserveTables;
              // hallStatus: optimal (2m≤n≤3m), overstaffed (n<2m), understaffed (n>3m)
              const hallStatus: "optimal" | "overstaffed" | "understaffed" =
                nTables <= 0 ? "optimal"
                : waitstaffCnt === 0 ? "understaffed"
                : nTables >= 2 * waitstaffCnt && nTables <= 3 * waitstaffCnt ? "optimal"
                : nTables < 2 * waitstaffCnt ? "overstaffed"
                : "understaffed";
              const hallPct = nTables <= 0
                ? (waitstaffCnt > 0 ? 100 : 0)
                : waitstaffCnt === 0 ? 0
                : hallStatus === "optimal" ? 100
                : hallStatus === "overstaffed" ? Math.round(2 * waitstaffCnt / nTables * 100)
                : Math.round(3 * waitstaffCnt / nTables * 100);
              const tFoods = (watchedFoods ?? []).length;
              const fWithStaff = (watchedFoods ?? []).filter((f) => (foodAssignedStaff[f.foodId] ?? []).length > 0).length;
              const foodPct = tFoods > 0 ? Math.round(fWithStaff / tFoods * 100) : 100;
              const tSvcs = (watchedServices ?? []).length;
              const sWithStaff = (watchedServices ?? []).filter((s) => (serviceAssignedStaff[s.serviceId] ?? []).length > 0).length;
              const svcPct = tSvcs > 0 ? Math.round(sWithStaff / tSvcs * 100) : 100;
              return (
                <>
                  {rows.length === 0 ? (
                    <p className="text-sm text-gray-400 italic">Chưa có nhân viên nào được phân công.</p>
                  ) : (
                    <div className="rounded-md border border-gray-200 overflow-x-auto">
                      <table className="w-full text-sm min-w-[500px]">
                        <thead>
                          <tr className="bg-gray-50 border-b border-gray-200 text-xs font-semibold text-gray-600">
                            <th className="px-3 py-2 text-left w-8">#</th>
                            <th className="px-3 py-2 text-left">Nhân viên</th>
                            <th className="px-3 py-2 text-left">Vai trò</th>
                            <th className="px-3 py-2 text-left">Phân công</th>
                            <th className="px-2 py-2 w-8"></th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-gray-100">
                          {rows.map((row, idx) => {
                            const u = userMap.get(row.staffId);
                            return (
                              <tr key={row.key} className="hover:bg-gray-50">
                                <td className="px-3 py-2 text-xs text-gray-400">{idx + 1}</td>
                                <td className="px-3 py-2">
                                  <div className="flex items-center gap-1.5">
                                    {u ? <StaffAvatar user={u} size="xs" /> : <div className="h-6 w-6 shrink-0 rounded-full bg-gray-200" />}
                                    <span className="text-xs font-medium text-gray-900">{u?.fullName ?? "—"}</span>
                                  </div>
                                </td>
                                <td className="px-3 py-2 text-xs text-gray-500">
                                  {u?.staffType ? (STAFF_TYPE_LABELS[u.staffType] ?? u.staffType) : "—"}
                                </td>
                                <td className="px-3 py-2">
                                  <span className={cn(
                                    "inline-flex items-center rounded-full px-2 py-0.5 text-[10px] font-medium",
                                    row.category === "hall" ? "bg-blue-50 text-blue-700" :
                                    row.category === "food" ? "bg-amber-50 text-amber-700" :
                                    "bg-purple-50 text-purple-700"
                                  )}>
                                    {row.category === "hall" ? "Sảnh" :
                                     row.category === "food" ? `Thực đơn: ${row.contextName}` :
                                     `Dịch vụ: ${row.contextName}`}
                                  </span>
                                </td>
                                <td className="px-2 py-2">
                                  <button
                                    type="button"
                                    title="Gỡ nhân viên"
                                    onClick={() => {
                                      if (row.category === "hall") {
                                        setHallAssignedStaffIds((prev) => prev.filter((id) => id !== row.staffId));
                                      } else if (row.category === "food") {
                                        setFoodAssignedStaff((prev) => ({ ...prev, [row.contextId!]: (prev[row.contextId!] ?? []).filter((id) => id !== row.staffId) }));
                                      } else {
                                        setServiceAssignedStaff((prev) => ({ ...prev, [row.contextId!]: (prev[row.contextId!] ?? []).filter((id) => id !== row.staffId) }));
                                      }
                                    }}
                                    className="rounded p-0.5 text-gray-400 hover:bg-red-50 hover:text-red-500 transition-colors"
                                  >
                                    <X className="h-3.5 w-3.5" />
                                  </button>
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    </div>
                  )}
                  <div className="space-y-3">
                    <div>
                      <div className="flex items-center justify-between mb-1">
                        <span className="text-xs text-gray-600">Nhân viên phục vụ bàn (WAITSTAFF)</span>
                        <span className={cn("text-xs font-semibold tabular-nums",
                          hallStatus === "optimal" ? "text-green-600" :
                          hallStatus === "overstaffed" ? "text-orange-500" :
                          "text-red-500"
                        )}>{hallPct}%</span>
                      </div>
                      <div className="h-2 w-full rounded-full bg-gray-100 overflow-hidden">
                        <div className={cn("h-full rounded-full transition-all duration-300",
                          hallStatus === "optimal" ? "bg-blue-500" :
                          hallStatus === "overstaffed" ? "bg-orange-400" :
                          "bg-red-400"
                        )} style={{ width: `${Math.min(100, hallPct)}%` }} />
                      </div>
                      {hallStatus === "overstaffed" && <p className="mt-0.5 text-[10px] text-orange-500 font-medium">⚠ Dư thừa nhân sự</p>}
                      {hallStatus === "understaffed" && nTables > 0 && <p className="mt-0.5 text-[10px] text-red-500 font-medium">⚠ Thiếu nhân sự</p>}
                      <p className="mt-0.5 text-[10px] text-gray-400">{waitstaffCnt} WAITSTAFF / {nTables} bàn — tối ưu khi 2m ≤ n ≤ 3m</p>
                    </div>
                    <div>
                      <div className="flex items-center justify-between mb-1">
                        <span className="text-xs text-gray-600">Phân công thực đơn</span>
                        <span className={cn("text-xs font-semibold tabular-nums", foodPct >= 100 ? "text-green-600" : "text-amber-600")}>{fWithStaff}/{tFoods} ({foodPct}%)</span>
                      </div>
                      <div className="h-2 w-full rounded-full bg-gray-100 overflow-hidden">
                        <div className={cn("h-full rounded-full transition-all duration-300", foodPct >= 100 ? "bg-amber-500" : "bg-amber-300")} style={{ width: `${foodPct}%` }} />
                      </div>
                    </div>
                    <div>
                      <div className="flex items-center justify-between mb-1">
                        <span className="text-xs text-gray-600">Phân công dịch vụ</span>
                        <span className={cn("text-xs font-semibold tabular-nums", svcPct >= 100 ? "text-green-600" : "text-amber-600")}>{sWithStaff}/{tSvcs} ({svcPct}%)</span>
                      </div>
                      <div className="h-2 w-full rounded-full bg-gray-100 overflow-hidden">
                        <div className={cn("h-full rounded-full transition-all duration-300", svcPct >= 100 ? "bg-purple-500" : "bg-purple-300")} style={{ width: `${svcPct}%` }} />
                      </div>
                    </div>
                  </div>
                </>
              );
            })()}
          </CardContent>
        </Card>

        {/* ── 6. Ghi chú ───────────────────────────────────────────── */}
        <Card>
          <CardHeader>
            <CardTitle>Ghi chú</CardTitle>
          </CardHeader>
          <CardContent>
            <Textarea
              placeholder="Ghi chú thêm cho tiệc cưới (tùy chọn)..."
              rows={3}
              error={errors.notes?.message}
              {...register("notes")}
            />
          </CardContent>
        </Card>

        {/* ── 6. Tổng kết + Submit ─────────────────────────────────── */}
        <Card>
          <CardHeader>
            <CardTitle>Tổng kết chi phí</CardTitle>
          </CardHeader>
          <CardContent>
            <dl className="space-y-2 text-sm">
              <div className="flex justify-between">
                <dt className="text-gray-500">
                  Tiền bàn ({totalTables} bàn x {formatCurrency(watchedTablePrice)})
                </dt>
                <dd className="font-medium">{formatCurrency(tableAmount)}</dd>
              </div>
              {foodAmount > 0 && (
                <div className="flex justify-between">
                  <dt className="text-gray-500">
                    Thực đơn ({foodFields.fields.length} món × {totalTables} bàn)
                  </dt>
                  <dd className="font-medium">{formatCurrency(foodAmount)}</dd>
                </div>
              )}
              {serviceAmount > 0 && (
                <div className="flex justify-between">
                  <dt className="text-gray-500">
                    Tiền dịch vụ ({serviceFields.fields.length} dịch vụ)
                  </dt>
                  <dd className="font-medium">{formatCurrency(serviceAmount)}</dd>
                </div>
              )}
              <div className="border-t border-gray-200 pt-2">
                <div className="flex justify-between">
                  <dt className="text-base font-semibold text-gray-900">Tổng cộng</dt>
                  <dd className="text-base font-bold text-rose-600">
                    {formatCurrency(totalAmount)}
                  </dd>
                </div>
              </div>
            </dl>

            <div className="mt-6 flex justify-end gap-3">
              <Link href={`/bookings/${id}`}>
                <Button type="button" variant="outline">
                  Hủy
                </Button>
              </Link>
              <Button
                type="submit"
                className="bg-rose-600 hover:bg-rose-700"
                isLoading={updateMutation.isPending}
              >
                Lưu thay đổi
              </Button>
            </div>
          </CardContent>
        </Card>
      </form>

      {/* ── Staff assignment popup ───────────────────────────────────── */}
      {staffPopup && (
        <StaffAssignmentPopup
          popup={staffPopup}
          allUsers={allUsers}
          assignedIds={popupAssignedIds}
          weddingDate={watchedWeddingDate}
          shift={watchedShift}
          onToggle={toggleStaffInPopup}
          onClose={() => setStaffPopup(null)}
        />
      )}
      {showHallStaffPicker && (
        <HallStaffPickerModal
          allUsers={allUsers}
          assignedIds={hallAssignedStaffIds}
          busyIds={busyHallStaffIds}
          weddingDate={watchedWeddingDate}
          shift={watchedShift}
          onToggle={(uid) =>
            setHallAssignedStaffIds((prev) =>
              prev.includes(uid) ? prev.filter((id) => id !== uid) : [...prev, uid]
            )
          }
          onClose={() => setShowHallStaffPicker(false)}
        />
      )}
    </div>
  );
}
