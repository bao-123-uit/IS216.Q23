"use client";

import { type ReactNode } from "react";
import { cn } from "@/lib/utils";
import { useUIStore } from "@/stores/ui-store";
import { Sidebar } from "./sidebar";
import { Header } from "./header";

// ---------- Dashboard Layout ----------

interface DashboardLayoutProps {
  children: ReactNode;
}

export function DashboardLayout({ children }: DashboardLayoutProps) {
  const { sidebarOpen } = useUIStore();

  return (
    <div className="min-h-screen bg-gray-50">
      {/* Sidebar (fixed) */}
      <Sidebar />

      {/* Main wrapper — shifts right based on sidebar width */}
      <div
        className={cn(
          "flex min-h-screen flex-col transition-all duration-300",
          sidebarOpen ? "lg:ml-64" : "lg:ml-[70px]"
        )}
      >
        {/* Top bar (sticky) */}
        <Header />

        {/* Page content */}
        <main className="flex-1 px-4 py-6 sm:px-6 lg:px-8">
          {children}
        </main>

        {/* Footer */}
        <footer className="border-t border-gray-200 bg-white px-4 py-4 text-center text-xs text-gray-500 sm:px-6 lg:px-8">
          &copy; {new Date().getFullYear()} GoatWeddings. All rights reserved.
        </footer>
      </div>
    </div>
  );
}
