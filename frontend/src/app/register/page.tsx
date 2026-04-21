"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { AxiosError } from "axios";
import {
  Building2,
  CheckCircle2,
  ChevronRight,
  Globe,
  Lock,
  Mail,
  Phone,
  Shield,
  Sparkles,
  User,
} from "lucide-react";

import { registerTenant } from "@/lib/api/auth";
import { useAuth } from "@/providers/auth-provider";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import type { ApiResponse } from "@/types";

// ── Validation schema ────────────────────────────────────────────────

const schema = z
  .object({
    // Section 1: Company
    tenantName: z
      .string()
      .min(1, "Tên công ty không được để trống")
      .max(255, "Tên công ty không được vượt quá 255 ký tự"),
    tenantAddress: z.string().max(500, "Địa chỉ không được vượt quá 500 ký tự").optional(),
    tenantPhone: z
      .string()
      .max(20, "Số điện thoại không được vượt quá 20 ký tự")
      .regex(/^\+?[0-9]{9,15}$/, "Số điện thoại không hợp lệ (9-15 chữ số)")
      .optional()
      .or(z.literal("")),
    // Section 2: Admin account
    adminFullName: z
      .string()
      .min(1, "Họ và tên không được để trống")
      .max(255, "Họ và tên không được vượt quá 255 ký tự"),
    adminUsername: z
      .string()
      .min(3, "Tên đăng nhập phải từ 3–50 ký tự")
      .max(50, "Tên đăng nhập phải từ 3–50 ký tự")
      .regex(/^[a-zA-Z0-9_]{3,50}$/, "Tên đăng nhập chỉ chứa chữ cái, số và dấu gạch dưới"),
    adminEmail: z
      .string()
      .min(1, "Email không được để trống")
      .email("Email không hợp lệ")
      .max(255, "Email không được vượt quá 255 ký tự"),
    adminPassword: z
      .string()
      .min(8, "Mật khẩu phải từ 8–100 ký tự")
      .max(100, "Mật khẩu phải từ 8–100 ký tự"),
    adminConfirmPassword: z.string().min(1, "Xác nhận mật khẩu không được để trống"),
  })
  .refine((d) => d.adminPassword === d.adminConfirmPassword, {
    path: ["adminConfirmPassword"],
    message: "Xác nhận mật khẩu không khớp",
  });

type FormData = z.infer<typeof schema>;

// ── Page component ───────────────────────────────────────────────────

export default function RegisterPage() {
  const router = useRouter();
  const { setSession } = useAuth();
  const [serverError, setServerError] = useState("");

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormData>({
    resolver: zodResolver(schema),
    defaultValues: {
      tenantName: "",
      tenantAddress: "",
      tenantPhone: "",
      adminFullName: "",
      adminUsername: "",
      adminEmail: "",
      adminPassword: "",
      adminConfirmPassword: "",
    },
  });

  async function onSubmit(data: FormData) {
    setServerError("");
    try {
      const result = await registerTenant({
        tenantName: data.tenantName,
        tenantAddress: data.tenantAddress || undefined,
        tenantPhone: data.tenantPhone || undefined,
        adminFullName: data.adminFullName,
        adminUsername: data.adminUsername,
        adminEmail: data.adminEmail,
        adminPassword: data.adminPassword,
        adminConfirmPassword: data.adminConfirmPassword,
      });
      setSession(result);
      router.push("/dashboard");
    } catch (error) {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(apiError?.message || "Đăng ký thất bại. Vui lòng thử lại.");
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    }
  }

  return (
    <div className="flex min-h-screen">
      {/* ── Left panel — branding (PC only) ─────────────────────── */}
      <aside className="hidden lg:flex lg:w-[45%] flex-shrink-0 flex-col justify-between bg-gradient-to-br from-violet-600 via-violet-700 to-indigo-800 p-10 text-white sticky top-0 h-screen">
        <div>
          <Link href="/" className="flex items-center gap-2 text-xl font-bold tracking-tight">
            <Sparkles className="h-5 w-5" />
            GoatWeddings
          </Link>
        </div>

        <div className="space-y-8">
          <div className="space-y-3">
            <p className="text-sm font-medium uppercase tracking-widest text-violet-300">
              Bắt đầu hành trình
            </p>
            <h1 className="text-4xl font-bold leading-tight">
              Đăng ký nhà hàng
              <br />
              tiệc cưới của bạn
            </h1>
            <p className="text-lg text-white/75 max-w-sm">
              Tạo tài khoản miễn phí và quản lý toàn bộ hoạt động tiệc cưới
              từ một nền tảng duy nhất.
            </p>
          </div>

          <ul className="space-y-4">
            {[
              { icon: Globe, text: "Quản lý sảnh tiệc, thực đơn và dịch vụ" },
              { icon: Shield, text: "Theo dõi đặt tiệc & hóa đơn thời gian thực" },
              { icon: Sparkles, text: "GoatAI tối ưu lịch nhân viên & dự đoán khách" },
            ].map(({ icon: Icon, text }) => (
              <li key={text} className="flex items-start gap-3">
                <div className="mt-0.5 flex h-6 w-6 flex-shrink-0 items-center justify-center rounded-full bg-white/20">
                  <Icon className="h-3.5 w-3.5" />
                </div>
                <span className="text-white/85">{text}</span>
              </li>
            ))}
          </ul>

          <div className="flex items-center gap-3 rounded-xl bg-white/10 px-4 py-3">
            <CheckCircle2 className="h-5 w-5 text-emerald-300 flex-shrink-0" />
            <p className="text-sm text-white/80">
              Miễn phí hoàn toàn — không cần thẻ tín dụng
            </p>
          </div>
        </div>

        <p className="text-sm text-white/50">
          &copy; {new Date().getFullYear()} GoatWeddings. All rights reserved.
        </p>
      </aside>

      {/* ── Right panel — form ───────────────────────────────────── */}
      <main className="flex flex-1 flex-col">
        {/* Mobile header */}
        <div className="lg:hidden bg-gradient-to-br from-violet-600 to-indigo-700 px-6 pt-10 pb-8 text-white">
          <Link href="/" className="flex items-center gap-2 text-lg font-bold">
            <Sparkles className="h-4 w-4" />
            GoatWeddings
          </Link>
          <h2 className="mt-3 text-2xl font-bold">Đăng ký nhà hàng</h2>
          <p className="mt-1 text-sm text-white/75">Tạo tài khoản quản lý tiệc cưới</p>
        </div>

        {/* Scrollable form area */}
        <div className="flex-1 overflow-y-auto px-6 py-8 lg:px-12 lg:py-10">
          <div className="mx-auto max-w-xl">
            {/* PC heading */}
            <div className="mb-8 hidden lg:block">
              <h2 className="text-2xl font-bold text-gray-900">Đăng ký tài khoản</h2>
              <p className="mt-1 text-sm text-gray-500">
                Điền thông tin để bắt đầu sử dụng GoatWeddings
              </p>
            </div>

            {serverError && (
              <div className="mb-6 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
                {serverError}
              </div>
            )}

            <form onSubmit={handleSubmit(onSubmit)} className="space-y-8 pb-24 lg:pb-0">
              {/* ── Section 1: Company info ─────────────────────── */}
              <section className="space-y-5">
                <div className="flex items-center gap-2">
                  <div className="flex h-7 w-7 items-center justify-center rounded-full bg-violet-100">
                    <Building2 className="h-4 w-4 text-violet-600" />
                  </div>
                  <h3 className="font-semibold text-gray-800">Thông tin công ty</h3>
                </div>

                <div className="space-y-2">
                  <Label htmlFor="tenantName" required>
                    Tên nhà hàng / công ty
                  </Label>
                  <Input
                    id="tenantName"
                    placeholder="Vd: Nhà hàng Tiệc Cưới Hoa Sen"
                    autoComplete="organization"
                    error={errors.tenantName?.message}
                    {...register("tenantName")}
                  />
                </div>

                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="space-y-2">
                    <Label htmlFor="tenantPhone">
                      <Phone className="inline h-3.5 w-3.5 mr-1 text-gray-400" />
                      Số điện thoại
                    </Label>
                    <Input
                      id="tenantPhone"
                      placeholder="0901 234 567"
                      autoComplete="tel"
                      error={errors.tenantPhone?.message}
                      {...register("tenantPhone")}
                    />
                  </div>
                  <div className="space-y-2 sm:col-span-1 col-span-2">
                    <Label htmlFor="tenantAddress">Địa chỉ</Label>
                    <Input
                      id="tenantAddress"
                      placeholder="Số nhà, đường, quận, thành phố"
                      autoComplete="street-address"
                      error={errors.tenantAddress?.message}
                      {...register("tenantAddress")}
                    />
                  </div>
                </div>
              </section>

              {/* Divider */}
              <div className="relative">
                <div className="absolute inset-0 flex items-center">
                  <div className="w-full border-t border-gray-200" />
                </div>
                <div className="relative flex justify-center">
                  <span className="bg-white px-3 text-xs text-gray-400 uppercase tracking-wider">
                    Tài khoản quản trị viên
                  </span>
                </div>
              </div>

              {/* ── Section 2: Admin account ────────────────────── */}
              <section className="space-y-5">
                <div className="flex items-center gap-2">
                  <div className="flex h-7 w-7 items-center justify-center rounded-full bg-indigo-100">
                    <User className="h-4 w-4 text-indigo-600" />
                  </div>
                  <h3 className="font-semibold text-gray-800">Tài khoản quản trị</h3>
                </div>

                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="space-y-2 sm:col-span-2">
                    <Label htmlFor="adminFullName" required>
                      Họ và tên
                    </Label>
                    <Input
                      id="adminFullName"
                      placeholder="Nguyễn Văn A"
                      autoComplete="name"
                      error={errors.adminFullName?.message}
                      {...register("adminFullName")}
                    />
                  </div>

                  <div className="space-y-2">
                    <Label htmlFor="adminUsername" required>
                      <User className="inline h-3.5 w-3.5 mr-1 text-gray-400" />
                      Tên đăng nhập
                    </Label>
                    <Input
                      id="adminUsername"
                      placeholder="admin_hoa_sen"
                      autoComplete="username"
                      error={errors.adminUsername?.message}
                      {...register("adminUsername")}
                    />
                  </div>

                  <div className="space-y-2">
                    <Label htmlFor="adminEmail" required>
                      <Mail className="inline h-3.5 w-3.5 mr-1 text-gray-400" />
                      Email
                    </Label>
                    <Input
                      id="adminEmail"
                      type="email"
                      placeholder="admin@hoasen.vn"
                      autoComplete="email"
                      error={errors.adminEmail?.message}
                      {...register("adminEmail")}
                    />
                  </div>

                  <div className="space-y-2">
                    <Label htmlFor="adminPassword" required>
                      <Lock className="inline h-3.5 w-3.5 mr-1 text-gray-400" />
                      Mật khẩu
                    </Label>
                    <Input
                      id="adminPassword"
                      type="password"
                      placeholder="Tối thiểu 8 ký tự"
                      autoComplete="new-password"
                      error={errors.adminPassword?.message}
                      {...register("adminPassword")}
                    />
                  </div>

                  <div className="space-y-2">
                    <Label htmlFor="adminConfirmPassword" required>
                      <Lock className="inline h-3.5 w-3.5 mr-1 text-gray-400" />
                      Xác nhận mật khẩu
                    </Label>
                    <Input
                      id="adminConfirmPassword"
                      type="password"
                      placeholder="Nhập lại mật khẩu"
                      autoComplete="new-password"
                      error={errors.adminConfirmPassword?.message}
                      {...register("adminConfirmPassword")}
                    />
                  </div>
                </div>
              </section>

              {/* Submit button — PC inline */}
              <div className="hidden lg:block pt-2">
                <Button
                  type="submit"
                  className="w-full bg-violet-600 hover:bg-violet-700 text-white gap-2"
                  isLoading={isSubmitting}
                >
                  {!isSubmitting && <ChevronRight className="h-4 w-4" />}
                  Đăng ký ngay
                </Button>
                <p className="mt-4 text-center text-sm text-gray-500">
                  Đã có tài khoản?{" "}
                  <Link href="/login" className="font-medium text-violet-600 hover:text-violet-700 hover:underline">
                    Đăng nhập
                  </Link>
                </p>
              </div>
            </form>

            {/* Mobile login link */}
            <p className="mt-6 text-center text-sm text-gray-500 lg:hidden">
              Đã có tài khoản?{" "}
              <Link href="/login" className="font-medium text-violet-600 hover:underline">
                Đăng nhập
              </Link>
            </p>
          </div>
        </div>

        {/* ── Sticky CTA — mobile only ─────────────────────────── */}
        <div
          className="lg:hidden fixed bottom-0 left-0 right-0 border-t border-gray-200 bg-white/95 backdrop-blur-sm px-6 py-3"
          style={{ paddingBottom: "calc(0.75rem + env(safe-area-inset-bottom))" }}
        >
          <Button
            type="button"
            className="w-full bg-violet-600 hover:bg-violet-700 text-white gap-2 h-14 text-base font-semibold"
            isLoading={isSubmitting}
            onClick={handleSubmit(onSubmit)}
          >
            {!isSubmitting && <ChevronRight className="h-5 w-5" />}
            Đăng ký ngay
          </Button>
        </div>
      </main>
    </div>
  );
}
