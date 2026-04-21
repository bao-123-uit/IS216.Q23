"use client";

import { useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  LayoutDashboard,
  Building2,
  UtensilsCrossed,
  ConciergeBell,
  CalendarHeart,
  CalendarDays,
  Receipt,
  BarChart3,
  TrendingUp,
  Users,
  Settings,
  Tags,
  ScrollText,
  Wallet,
  Briefcase,
  ChevronDown,
  ChevronLeft,
  Heart,
  type LucideIcon,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { useUIStore } from "@/stores/ui-store";
import { useAuthStore } from "@/stores/auth-store";
import { getNavItemsByRole, type NavItem } from "@/config/navigation";
import { siteConfig } from "@/config/site";

// ---------- Icon map ----------

const iconMap: Record<string, LucideIcon> = {
  LayoutDashboard,
  Building2,
  UtensilsCrossed,
  ConciergeBell,
  CalendarHeart,
  CalendarDays,
  Receipt,
  BarChart3,
  TrendingUp,
  Users,
  Settings,
  Tags,
  ScrollText,
  Wallet,
  Briefcase,
};

function NavIcon({ name, className }: { name: string; className?: string }) {
  const Icon = iconMap[name];
  if (!Icon) return null;
  return <Icon className={className} />;
}

// ---------- Sub-menu item ----------

function SidebarChildItem({ item, collapsed }: { item: NavItem; collapsed: boolean }) {
  const pathname = usePathname();
  const isActive = pathname === item.href;

  if (collapsed) return null;

  return (
    <Link
      href={item.href}
      className={cn(
        "flex items-center gap-3 rounded-md px-3 py-2 pl-11 text-sm transition-colors",
        isActive
          ? "bg-blue-50 text-blue-700 font-medium"
          : "text-gray-600 hover:bg-gray-100 hover:text-gray-900"
      )}
    >
      <NavIcon name={item.icon} className="h-4 w-4 shrink-0" />
      <span className="truncate">{item.label}</span>
    </Link>
  );
}

// ---------- Nav item (top-level) ----------

function SidebarNavItem({ item, collapsed }: { item: NavItem; collapsed: boolean }) {
  const pathname = usePathname();
  const isActive = pathname === item.href || pathname.startsWith(item.href + "/");
  const hasChildren = item.children && item.children.length > 0;

  const [open, setOpen] = useState(isActive && hasChildren);

  // Item without children — simple link
  if (!hasChildren) {
    return (
      <Link
        href={item.href}
        title={collapsed ? item.label : undefined}
        className={cn(
          "flex items-center gap-3 rounded-md px-3 py-2.5 text-sm font-medium transition-colors",
          isActive
            ? "bg-blue-50 text-blue-700"
            : "text-gray-700 hover:bg-gray-100 hover:text-gray-900",
          collapsed && "justify-center px-2"
        )}
      >
        <NavIcon name={item.icon} className="h-5 w-5 shrink-0" />
        {!collapsed && <span className="truncate">{item.label}</span>}
      </Link>
    );
  }

  // Item with children — collapsible group
  return (
    <div>
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        title={collapsed ? item.label : undefined}
        className={cn(
          "flex w-full items-center gap-3 rounded-md px-3 py-2.5 text-sm font-medium transition-colors",
          isActive
            ? "bg-blue-50 text-blue-700"
            : "text-gray-700 hover:bg-gray-100 hover:text-gray-900",
          collapsed && "justify-center px-2"
        )}
      >
        <NavIcon name={item.icon} className="h-5 w-5 shrink-0" />
        {!collapsed && (
          <>
            <span className="flex-1 truncate text-left">{item.label}</span>
            <ChevronDown
              className={cn(
                "h-4 w-4 shrink-0 transition-transform",
                open && "rotate-180"
              )}
            />
          </>
        )}
      </button>

      {/* Sub-menu */}
      {open && !collapsed && (
        <div className="mt-1 space-y-0.5">
          {item.children!.map((child) => (
            <SidebarChildItem key={child.href} item={child} collapsed={collapsed} />
          ))}
        </div>
      )}
    </div>
  );
}

// ---------- Sidebar ----------

export function Sidebar() {
  const { sidebarOpen, toggleSidebar } = useUIStore();
  const { user } = useAuthStore();

  const role = user?.role ?? "STAFF";
  const navItems = getNavItemsByRole(role);

  return (
    <>
      {/* Mobile overlay */}
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/40 lg:hidden"
          onClick={toggleSidebar}
        />
      )}

      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-50 flex flex-col border-r border-gray-200 bg-white transition-all duration-300",
          // Desktop
          sidebarOpen ? "lg:w-64" : "lg:w-[70px]",
          // Mobile — slide in/out
          sidebarOpen ? "w-64 translate-x-0" : "-translate-x-full lg:translate-x-0"
        )}
      >
        {/* ---------- Brand ---------- */}
        <div className="flex h-16 items-center gap-3 border-b border-gray-200 px-4">
          <Heart className="h-7 w-7 shrink-0 text-rose-500" />
          {sidebarOpen && (
            <span className="truncate text-lg font-bold text-gray-900">
              {siteConfig.name}
            </span>
          )}
          {/* Collapse button (desktop) */}
          <button
            type="button"
            onClick={toggleSidebar}
            className="ml-auto hidden rounded-md p-1.5 text-gray-400 hover:bg-gray-100 hover:text-gray-600 lg:flex"
          >
            <ChevronLeft
              className={cn(
                "h-5 w-5 transition-transform",
                !sidebarOpen && "rotate-180"
              )}
            />
          </button>
        </div>

        {/* ---------- Navigation ---------- */}
        <nav className="flex-1 overflow-y-auto px-3 py-4">
          <ul className="space-y-1">
            {navItems.map((item) => (
              <li key={item.href}>
                <SidebarNavItem item={item} collapsed={!sidebarOpen} />
              </li>
            ))}
          </ul>
        </nav>

        {/* ---------- Footer / User info ---------- */}
        {user && (
          <div className="border-t border-gray-200 px-3 py-3">
            <div
              className={cn(
                "flex items-center gap-3 rounded-md px-2 py-2",
                !sidebarOpen && "justify-center"
              )}
            >
              {/* Avatar */}
              <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-blue-100 text-sm font-semibold text-blue-700">
                {user.fullName?.charAt(0)?.toUpperCase() ?? "U"}
              </div>
              {sidebarOpen && (
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium text-gray-900">
                    {user.fullName}
                  </p>
                  <p className="truncate text-xs text-gray-500">{user.role}</p>
                </div>
              )}
            </div>
          </div>
        )}
      </aside>
    </>
  );
}
