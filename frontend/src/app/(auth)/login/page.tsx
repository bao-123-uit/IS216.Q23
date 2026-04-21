"use client";

import { useState } from "react";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { AxiosError } from "axios";

import { useAuth } from "@/providers/auth-provider";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import type { ApiResponse } from "@/types";

const loginFormSchema = z.object({
  tenantCode: z
    .string()
    .min(1, "Mã đơn vị không được để trống")
    .max(50, "Mã đơn vị không được vượt quá 50 ký tự"),
  username: z
    .string()
    .min(1, "Tên đăng nhập không được để trống")
    .max(255, "Tên đăng nhập không được vượt quá 255 ký tự"),
  password: z
    .string()
    .min(6, "Mật khẩu phải từ 6-100 ký tự")
    .max(100, "Mật khẩu phải từ 6-100 ký tự"),
});

type LoginFormData = z.infer<typeof loginFormSchema>;

export default function LoginPage() {
  const { login } = useAuth();
  const [serverError, setServerError] = useState("");

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormData>({
    resolver: zodResolver(loginFormSchema),
    defaultValues: {
      tenantCode: "",
      username: "",
      password: "",
    },
  });

  async function onSubmit(data: LoginFormData) {
    setServerError("");

    try {
      await login(data.tenantCode, {
        username: data.username,
        password: data.password,
      });
    } catch (error) {
      if (error instanceof AxiosError) {
        const apiError = error.response?.data as ApiResponse | undefined;
        setServerError(
          apiError?.message || "Đăng nhập thất bại. Vui lòng thử lại."
        );
      } else {
        setServerError("Đã xảy ra lỗi. Vui lòng thử lại sau.");
      }
    }
  }

  return (
    <div>
      <div className="mb-8">
        <h2 className="text-2xl font-bold text-gray-900">Đăng nhập</h2>
        <p className="mt-2 text-sm text-gray-600">
          Nhập thông tin để truy cập hệ thống
        </p>
      </div>

      {serverError && (
        <div className="mb-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {serverError}
        </div>
      )}

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-5">
        <div className="space-y-2">
          <Label htmlFor="tenantCode" required>
            Mã đơn vị
          </Label>
          <Input
            id="tenantCode"
            placeholder="Nhập mã đơn vị"
            autoComplete="organization"
            error={errors.tenantCode?.message}
            {...register("tenantCode")}
          />
        </div>

        <div className="space-y-2">
          <Label htmlFor="username" required>
            Tên đăng nhập
          </Label>
          <Input
            id="username"
            placeholder="Nhập tên đăng nhập"
            autoComplete="username"
            error={errors.username?.message}
            {...register("username")}
          />
        </div>

        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <Label htmlFor="password" required>
              Mật khẩu
            </Label>
            <Link
              href="/forgot-password"
              className="text-xs text-rose-600 hover:text-rose-700 hover:underline"
            >
              Quên mật khẩu?
            </Link>
          </div>
          <Input
            id="password"
            type="password"
            placeholder="Nhập mật khẩu"
            autoComplete="current-password"
            error={errors.password?.message}
            {...register("password")}
          />
        </div>

        <Button type="submit" className="w-full bg-rose-600 hover:bg-rose-700" isLoading={isSubmitting}>
          Đăng nhập
        </Button>
      </form>

      <p className="mt-6 text-center text-sm text-gray-500">
        Chưa có tài khoản?{" "}
        <Link
          href="/register"
          className="font-medium text-rose-600 hover:text-rose-700 hover:underline"
        >
          Đăng ký ngay
        </Link>
      </p>
    </div>
  );
}
