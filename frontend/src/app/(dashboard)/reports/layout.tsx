"use client";

import { useState } from "react";
import { Bot } from "lucide-react";
import GoatAIReportModal from "@/components/bookings/GoatAIReportModal";

/**
 * Shared layout for all /reports/* pages.
 * Injects the GoatAI floating action button and full-screen modal
 * so every sub-report page (monthly, halls, menu, bookings, financial, staff)
 * gets the AI Report feature without modifying each page individually.
 */
export default function ReportsLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const [aiOpen, setAiOpen] = useState(false);

  return (
    <div className="relative">
      {children}

      {/* Floating Action Button — visible on all report sub-pages */}
      <button
        onClick={() => setAiOpen(true)}
        className="fixed bottom-6 right-6 z-40 flex items-center gap-2 rounded-full bg-gradient-to-br from-indigo-600 to-violet-600 text-white shadow-lg hover:shadow-xl active:scale-95 transition-all
          px-4 py-3 sm:px-5 sm:py-3"
        style={{ paddingBottom: "max(12px, env(safe-area-inset-bottom))" }}
        title="GoatAI Báo Cáo Thông Minh"
      >
        <Bot className="h-5 w-5 shrink-0" />
        <span className="hidden sm:inline text-sm font-semibold">AI Report</span>
      </button>

      {/* Full-screen modal */}
      <GoatAIReportModal isOpen={aiOpen} onClose={() => setAiOpen(false)} />
    </div>
  );
}
