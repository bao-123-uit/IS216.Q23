"use client";

import { useRouter } from "next/navigation";
import {
  Menu,
  Bell,
  LogOut,
  User,
  KeyRound,
  ChevronDown,
} from "lucide-react";
import { useUIStore } from "@/stores/ui-store";
import { useAuthStore } from "@/stores/auth-store";
import { Badge } from "@/components/ui/badge";
import {
  DropdownMenu,
  DropdownMenuTrigger,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuLabel,
} from "@/components/ui/dropdown-menu";

// ---------- Role badge variant ----------

const roleBadgeVariant: Record<string, "default" | "success" | "warning"> = {
  ADMIN: "success",
  MANAGER: "default",
  STAFF: "warning",
};

const roleDisplayName: Record<string, string> = {
  ADMIN: "Quản trị viên",
  MANAGER: "Quản lý",
  STAFF: "Nhân viên",
};

// ---------- Header ----------

export function Header() {
  const router = useRouter();
  const { toggleSidebar } = useUIStore();
  const { user, logout } = useAuthStore();

  const handleLogout = async () => {
    try {
      await logout();
      router.push("/login");
    } catch {
      // Logout failed silently — force redirect
      router.push("/login");
    }
  };

  return (
    <header
      className="sticky top-0 z-30 flex h-16 items-center gap-4 border-b border-gray-200 bg-white px-4"
    >
      {/* Hamburger — mobile & collapse toggle */}
      <button
        type="button"
        onClick={toggleSidebar}
        className="inline-flex items-center justify-center rounded-md p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-700 lg:hidden"
        aria-label="Toggle sidebar"
      >
        <Menu className="h-5 w-5" />
      </button>

      {/* Spacer */}
      <div className="flex-1" />

      {/* ---------- Right section ---------- */}
      <div className="flex items-center gap-2">
        {/* Notification bell (placeholder) */}
        <button
          type="button"
          className="relative inline-flex items-center justify-center rounded-md p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-700"
          aria-label="Thông báo"
        >
          <Bell className="h-5 w-5" />
        </button>

        {/* ---------- User menu dropdown ---------- */}
        {user && (
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <button
                type="button"
                className="flex items-center gap-2 rounded-lg px-2 py-1.5 text-sm hover:bg-gray-100 focus:outline-none"
              >
                {/* Avatar */}
                <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-blue-100 text-sm font-semibold text-blue-700">
                  {user.fullName?.charAt(0)?.toUpperCase() ?? "U"}
                </div>

                {/* Name + role (hidden on small screens) */}
                <div className="hidden items-start gap-1 md:flex md:flex-col">
                  <span className="max-w-[140px] truncate font-medium text-gray-900">
                    {user.fullName}
                  </span>
                  <Badge variant={roleBadgeVariant[user.role] ?? "default"} className="text-[10px] leading-tight">
                    {roleDisplayName[user.role] ?? user.role}
                  </Badge>
                </div>

                <ChevronDown className="hidden h-4 w-4 text-gray-400 md:block" />
              </button>
            </DropdownMenuTrigger>

            <DropdownMenuContent align="end" className="w-56">
              {/* User info header */}
              <DropdownMenuLabel className="font-normal">
                <div className="flex flex-col gap-1">
                  <p className="truncate text-sm font-medium text-gray-900">
                    {user.fullName}
                  </p>
                  <p className="truncate text-xs text-gray-500">
                    {user.username} &middot; {user.tenantName}
                  </p>
                </div>
              </DropdownMenuLabel>

              <DropdownMenuSeparator />

              {/* Profile */}
              <DropdownMenuItem
                onSelect={() => router.push("/profile")}
                className="gap-2"
              >
                <User className="h-4 w-4" />
                Thông tin cá nhân
              </DropdownMenuItem>

              {/* Change password */}
              <DropdownMenuItem
                onSelect={() => router.push("/change-password")}
                className="gap-2"
              >
                <KeyRound className="h-4 w-4" />
                Đổi mật khẩu
              </DropdownMenuItem>

              <DropdownMenuSeparator />

              {/* Logout */}
              <DropdownMenuItem
                onSelect={handleLogout}
                className="gap-2 text-red-600 focus:bg-red-50 focus:text-red-700"
              >
                <LogOut className="h-4 w-4" />
                Đăng xuất
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        )}
      </div>
    </header>
  );
}
