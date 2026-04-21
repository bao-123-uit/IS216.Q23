"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { useMutation } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { AxiosError } from "axios";
import { ArrowLeft, UserPlus, Eye, EyeOff } from "lucide-react";
import Link from "next/link";

import { createUser } from "@/lib/api/users";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import type { ApiResponse } from "@/types";

// ── Validation schema ─────────────────────────────────────────────────

const passwordRegex =
  /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$/;

const staffCreateSchema = z.object({
  username: z
    .string()
    .min(3, "Tên đăng nhập phải từ 3-50 ký tự")
    .max(50)
    .refine((v) => /^[a-zA-Z0-9_]+$/.test(v), "Chỉ chứa chữ cái, số và dấu gạch dưới"),
  email: z.string().min(1, "Email không được để trống").email("Email không hợp lệ"),
  fullName: z.string().max(255).optional(),
  password: z
    .string()
    .min(8, "Mật khẩu phải từ 8-100 ký tự")
    .max(100)
    .refine(
      (v) => passwordRegex.test(v),
      "Mật khẩu phải chứa ít nhất 1 chữ hoa, 1 chữ thường, 1 số và 1 ký tự đặc biệt (@$!%*?&)"
    ),
  staffType: z.string().optional(),
  yearsOfExperience: z
    .number({ error: "Không hợp lệ" })
    .int()
    .min(0, "Không được âm")
    .max(50, "Tối đa 50 năm")
    .optional()
    .nullable(),
  notes: z.string().max(2000).optional(),
  isActive: z.boolean().optional(),
});

type StaffCreateForm = z.infer<typeof staffCreateSchema>;

// ── Staff type options ────────────────────────────────────────────────

const STAFF_TYPE_OPTIONS = [
  { value: "WAITSTAFF", label: "Phục vụ bàn" },
  { value: "RUNNER", label: "Truyền đồ ăn" },
  { value: "RECEPTIONIST", label: "Lễ tân" },
  { value: "PG_PB", label: "PG / PB" },
  { value: "BARTENDER", label: "Pha chế" },
  { value: "KITCHEN_STAFF", label: "Bếp" },
  { value: "DECORATOR", label: "Trang trí" },
  { value: "HOUSEKEEPING", label: "Vệ sinh" },
  { value: "SECURITY_VALET", label: "Bảo vệ / Giữ xe" },
  { value: "SOUND_LIGHTING_TECHNICIAN", label: "Âm thanh / Ánh sáng" },
  { value: "MC", label: "MC" },
  { value: "MUSICIANS_BAND", label: "Ban nhạc" },
  { value: "PHOTOGRAPHER", label: "Nhiếp ảnh" },
  { value: "VIDEOGRAPHER", label: "Quay phim" },
  { value: "MAKEUP_ARTIST", label: "Trang điểm" },
  { value: "CHAUFFEUR_DRIVER", label: "Tài xế" },
  { value: "BAKER_PASTRY_CHEF", label: "Làm bánh" },
];

// ── Page ──────────────────────────────────────────────────────────────

export default function NewStaffPage() {
  const router = useRouter();
  const [serverError, setServerError] = useState("");
  const [showPassword, setShowPassword] = useState(false);

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors },
  } = useForm<StaffCreateForm>({
    resolver: zodResolver(staffCreateSchema),
    defaultValues: { isActive: true },
  });

  const isActive = watch("isActive");

  const createMutation = useMutation({
    mutationFn: (data: StaffCreateForm) =>
      createUser({
        username: data.username,
        email: data.email,
        fullName: data.fullName || "",
        password: data.password,
        role: "STAFF",
        isActive: data.isActive ?? true,
        staffType: data.staffType || null,
        yearsOfExperience: data.yearsOfExperience ?? null,
        notes: data.notes || null,
      }),
    onSuccess: (created) => {
      router.push(`/staff/${created.id}`);
    },
    onError: (error) => {
      if (error instanceof AxiosError) {
        const apiErr = error.response?.data as ApiResponse | undefined;
        setServerError(apiErr?.message || "Tạo nhân viên thất bại. Vui lòng thử lại.");
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    },
  });

  function onSubmit(data: StaffCreateForm) {
    setServerError("");
    createMutation.mutate(data);
  }

  return (
    <div className="space-y-6 max-w-2xl mx-auto">
      {/* Header */}
      <div className="flex items-center gap-4">
        <Link href="/staff">
          <Button variant="ghost" size="icon">
            <ArrowLeft className="h-5 w-5" />
          </Button>
        </Link>
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Thêm nhân viên mới</h1>
          <p className="mt-1 text-sm text-gray-500">
            Tạo tài khoản mới cho nhân viên trong hệ thống.
          </p>
        </div>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
        {/* Thông tin tài khoản */}
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Thông tin tài khoản</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="username" required>
                  Tên đăng nhập
                </Label>
                <Input
                  id="username"
                  placeholder="VD: nguyenvana"
                  error={errors.username?.message}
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

            {/* Password with eye toggle */}
            <div className="space-y-2">
              <Label htmlFor="password" required>
                Mật khẩu
              </Label>
              <div className="relative">
                <Input
                  id="password"
                  type={showPassword ? "text" : "password"}
                  placeholder="Tối thiểu 8 ký tự, có chữ hoa, chữ thường, số và ký tự đặc biệt"
                  className="pr-10"
                  error={errors.password?.message}
                  {...register("password")}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-400 hover:text-gray-600 focus:outline-none"
                  tabIndex={-1}
                  aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                >
                  {showPassword ? (
                    <EyeOff className="h-4 w-4" />
                  ) : (
                    <Eye className="h-4 w-4" />
                  )}
                </button>
              </div>
            </div>

            <div className="flex items-center gap-3">
              <input
                id="isActive"
                type="checkbox"
                className="h-4 w-4 rounded border-gray-300 text-rose-600 focus:ring-rose-500"
                {...register("isActive")}
              />
              <label
                htmlFor="isActive"
                className="text-sm text-gray-700 cursor-pointer select-none"
              >
                Kích hoạt tài khoản ngay sau khi tạo
              </label>
              {isActive ? (
                <span className="text-xs text-green-600 font-medium">(Hoạt động)</span>
              ) : (
                <span className="text-xs text-gray-500">(Ngừng hoạt động)</span>
              )}
            </div>
          </CardContent>
        </Card>

        {/* Thông tin nhân viên */}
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
          </CardContent>
        </Card>

        {/* Server error */}
        {serverError && (
          <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
            {serverError}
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
            isLoading={createMutation.isPending}
          >
            <UserPlus className="h-4 w-4" />
            Tạo nhân viên
          </Button>
        </div>
      </form>
    </div>
  );
}
