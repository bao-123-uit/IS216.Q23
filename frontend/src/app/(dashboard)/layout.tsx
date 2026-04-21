"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  LayoutDashboard,
  Building2,
  UtensilsCrossed,
  BellRing,
  CalendarHeart,
  Receipt,
  BarChart3,
  TrendingUp,
  Users,
  Settings,
  Tags,
  ScrollText,
  Menu,
  X,
  LogOut,
  ChevronDown,
  type LucideIcon,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { useUIStore } from "@/stores/ui-store";
import { getNavItemsByRole, type NavItem } from "@/config/navigation";
import { siteConfig } from "@/config/site";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";

// ── Icon map ────────────────────────────────────────────────────────

const iconMap: Record<string, LucideIcon> = {
  LayoutDashboard,
  Building2,
  UtensilsCrossed,
  ConciergeBell: BellRing,
  CalendarHeart,
  Receipt,
  BarChart3,
  TrendingUp,
  Users,
  Settings,
  Tags,
  ScrollText,
};

// ── Sidebar nav item ────────────────────────────────────────────────

function SidebarItem({
  item,
  collapsed,
}: {
  item: NavItem;
  collapsed: boolean;
}) {
  const pathname = usePathname();
  const isActive =
    pathname === item.href ||
    (item.href !== "/dashboard" && pathname.startsWith(item.href));
  const hasChildren = item.children && item.children.length > 0;
  const [open, setOpen] = useState(isActive);

  const Icon = iconMap[item.icon];

  if (hasChildren) {
    return (
      <div>
        <button
          onClick={() => setOpen((prev) => !prev)}
          className={cn(
            "flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors",
            isActive
              ? "bg-rose-50 text-rose-700"
              : "text-gray-600 hover:bg-gray-100 hover:text-gray-900"
          )}
        >
          {Icon && <Icon className="h-5 w-5 shrink-0" />}
          {!collapsed && (
            <>
              <span className="flex-1 text-left">{item.label}</span>
              <ChevronDown
                className={cn(
                  "h-4 w-4 shrink-0 transition-transform",
                  open && "rotate-180"
                )}
              />
            </>
          )}
        </button>

        {!collapsed && open && (
          <div className="ml-4 mt-1 space-y-1 border-l border-gray-200 pl-3">
            {item.children!.map((child) => (
              <SidebarItem key={child.href} item={child} collapsed={false} />
            ))}
          </div>
        )}
      </div>
    );
  }

  return (
    <Link
      href={item.href}
      className={cn(
        "flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors",
        isActive
          ? "bg-rose-50 text-rose-700"
          : "text-gray-600 hover:bg-gray-100 hover:text-gray-900"
      )}
      title={collapsed ? item.label : undefined}
    >
      {Icon && <Icon className="h-5 w-5 shrink-0" />}
      {!collapsed && <span>{item.label}</span>}
    </Link>
  );
}

// ── Role badge ──────────────────────────────────────────────────────

const roleLabelMap: Record<string, string> = {
  ADMIN: "Quản trị viên",
  MANAGER: "Quản lý",
  STAFF: "Nhân viên",
};

// ── Dashboard layout ────────────────────────────────────────────────

export default function DashboardLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const { user, isLoading, isAuthenticated, logout } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  const sidebarOpen = useUIStore((s) => s.sidebarOpen);
  const toggleSidebar = useUIStore((s) => s.toggleSidebar);
  const setSidebarOpen = useUIStore((s) => s.setSidebarOpen);

  const [mobileOpen, setMobileOpen] = useState(false);

  // Close mobile sidebar on route change
  useEffect(() => {
    setMobileOpen(false);
  }, [pathname]);

  // Close mobile sidebar on resize to desktop
  useEffect(() => {
    function handleResize() {
      if (window.innerWidth >= 1024) setMobileOpen(false);
    }
    window.addEventListener("resize", handleResize);
    return () => window.removeEventListener("resize", handleResize);
  }, []);

  if (isLoading || !isAuthenticated || !user) {
    return (
      <div className="flex h-screen items-center justify-center">
        <div className="flex flex-col items-center gap-3">
          <svg
            className="h-8 w-8 animate-spin text-rose-600"
            viewBox="0 0 24 24"
            fill="none"
          >
            <circle
              className="opacity-25"
              cx="12"
              cy="12"
              r="10"
              stroke="currentColor"
              strokeWidth="4"
            />
            <path
              className="opacity-75"
              fill="currentColor"
              d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"
            />
          </svg>
          <p className="text-sm text-gray-500">Đang tải...</p>
        </div>
      </div>
    );
  }

  const navItems = getNavItemsByRole(user.role);

  async function handleLogout() {
    await logout();
    router.replace("/login");
  }

  const sidebarContent = (
    <div className="flex h-full flex-col">
      {/* Brand */}
      <div className="flex h-16 shrink-0 items-center gap-3 border-b border-gray-200 px-4">
        <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-rose-600 text-sm font-bold text-white">
          G
        </div>
        {(sidebarOpen || mobileOpen) && (
          <span className="text-lg font-bold text-gray-900">
            {siteConfig.name}
          </span>
        )}
      </div>

      {/* Nav items */}
      <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-4">
        {navItems.map((item) => (
          <SidebarItem
            key={item.href}
            item={item}
            collapsed={!sidebarOpen && !mobileOpen}
          />
        ))}
      </nav>

      {/* User info at bottom */}
      <div className="shrink-0 border-t border-gray-200 p-4">
        {(sidebarOpen || mobileOpen) ? (
          <div className="space-y-3">
            <div className="min-w-0">
              <p className="truncate text-sm font-medium text-gray-900">
                {user.fullName || user.username}
              </p>
              <p className="truncate text-xs text-gray-500">
                {roleLabelMap[user.role] || user.role} &middot;{" "}
                {user.tenantName}
              </p>
            </div>
            <Button
              variant="ghost"
              size="sm"
              className="w-full justify-start gap-2 text-gray-600 hover:text-red-600"
              onClick={handleLogout}
            >
              <LogOut className="h-4 w-4" />
              Đăng xuất
            </Button>
          </div>
        ) : (
          <button
            onClick={handleLogout}
            className="flex w-full justify-center text-gray-500 hover:text-red-600"
            title="Đăng xuất"
          >
            <LogOut className="h-5 w-5" />
          </button>
        )}
      </div>
    </div>
  );

  return (
    <div className="flex h-screen overflow-hidden bg-gray-50">
      {/* Desktop sidebar */}
      <aside
        className={cn(
          "hidden lg:flex lg:flex-col border-r border-gray-200 bg-white transition-all duration-300",
          sidebarOpen ? "lg:w-64" : "lg:w-[72px]"
        )}
      >
        {sidebarContent}
      </aside>

      {/* Mobile sidebar overlay */}
      {mobileOpen && (
        <div className="fixed inset-0 z-40 lg:hidden">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative z-50 flex h-full w-64 flex-col bg-white shadow-xl">
            <button
              onClick={() => setMobileOpen(false)}
              className="absolute right-3 top-4 rounded-md p-1 text-gray-500 hover:bg-gray-100 hover:text-gray-700"
            >
              <X className="h-5 w-5" />
            </button>
            {sidebarContent}
          </aside>
        </div>
      )}

      {/* Main area */}
      <div className="flex flex-1 flex-col overflow-hidden">
        {/* Top header */}
        <header className="flex h-16 shrink-0 items-center justify-between border-b border-gray-200 bg-white px-4 lg:px-6">
          <div className="flex items-center gap-3">
            {/* Mobile hamburger */}
            <button
              onClick={() => setMobileOpen(true)}
              className="rounded-md p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-700 lg:hidden"
            >
              <Menu className="h-5 w-5" />
            </button>

            {/* Desktop sidebar toggle */}
            <button
              onClick={toggleSidebar}
              className="hidden rounded-md p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-700 lg:block"
            >
              <Menu className="h-5 w-5" />
            </button>
          </div>

          {/* Header right */}
          <div className="flex items-center gap-3">
            <div className="hidden text-right sm:block">
              <p className="text-sm font-medium text-gray-700">
                {user.fullName || user.username}
              </p>
              <p className="text-xs text-gray-500">{user.tenantName}</p>
            </div>
            <div className="flex h-9 w-9 items-center justify-center rounded-full bg-rose-100 text-sm font-semibold text-rose-700">
              {(user.fullName || user.username).charAt(0).toUpperCase()}
            </div>
          </div>
        </header>

        {/* Page content */}
        <main className="flex-1 overflow-y-auto p-4 lg:p-6">{children}</main>
      </div>
    </div>
  );
}
