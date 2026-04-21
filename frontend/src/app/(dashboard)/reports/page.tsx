import Link from "next/link";
import {
  TrendingUp,
  Building2,
  UtensilsCrossed,
  CalendarDays,
  Wallet,
  Users,
  ChevronRight,
} from "lucide-react";

const REPORTS = [
  {
    href: "/reports/monthly",
    title: "Doanh thu theo tháng",
    description: "BM5 — Thống kê doanh thu theo từng ngày trong tháng, biểu đồ phân cấp Sunburst theo sảnh và hạng mục.",
    icon: TrendingUp,
    accent: "rose",
    iconBg: "bg-rose-50",
    iconColor: "text-rose-600",
    badge: "BM5",
    badgeColor: "bg-rose-100 text-rose-700",
  },
  {
    href: "/reports/halls",
    title: "Phân tích sảnh tiệc",
    description: "Tỷ lệ lấp đầy, doanh thu trung bình mỗi tiệc cưới theo sảnh, so sánh hiệu suất giữa các sảnh.",
    icon: Building2,
    accent: "orange",
    iconBg: "bg-orange-50",
    iconColor: "text-orange-600",
    badge: "Sảnh",
    badgeColor: "bg-orange-100 text-orange-700",
  },
  {
    href: "/reports/menu",
    title: "Thực đơn & Dịch vụ",
    description: "Món ăn được đặt nhiều nhất, xu hướng biến động giá, dịch vụ phổ biến trong các tiệc cưới.",
    icon: UtensilsCrossed,
    accent: "emerald",
    iconBg: "bg-emerald-50",
    iconColor: "text-emerald-600",
    badge: "Menu",
    badgeColor: "bg-emerald-100 text-emerald-700",
  },
  {
    href: "/reports/bookings",
    title: "Đặt tiệc & Trạng thái",
    description: "Phân bổ trạng thái đặt tiệc, dự báo tiệc sắp tổ chức, tỷ lệ huỷ và xác nhận.",
    icon: CalendarDays,
    accent: "blue",
    iconBg: "bg-blue-50",
    iconColor: "text-blue-600",
    badge: "Booking",
    badgeColor: "bg-blue-100 text-blue-700",
  },
  {
    href: "/reports/financial",
    title: "Theo dõi tài chính",
    description: "Công nợ chưa thanh toán, tiến độ đặt cọc, phát sinh tiền phạt theo hóa đơn.",
    icon: Wallet,
    accent: "purple",
    iconBg: "bg-purple-50",
    iconColor: "text-purple-600",
    badge: "Tài chính",
    badgeColor: "bg-purple-100 text-purple-700",
  },
  {
    href: "/reports/staff",
    title: "Hiệu suất nhân viên",
    description: "Số tiệc cưới tư vấn, doanh thu quản lý, tỷ lệ chuyển đổi theo từng nhân viên.",
    icon: Users,
    accent: "amber",
    iconBg: "bg-amber-50",
    iconColor: "text-amber-600",
    badge: "Nhân viên",
    badgeColor: "bg-amber-100 text-amber-700",
  },
] as const;

const BORDER_MAP: Record<string, string> = {
  rose:    "hover:border-rose-300",
  orange:  "hover:border-orange-300",
  emerald: "hover:border-emerald-300",
  blue:    "hover:border-blue-300",
  purple:  "hover:border-purple-300",
  amber:   "hover:border-amber-300",
};

export default function ReportsHubPage() {
  return (
    <div className="space-y-8">
      {/* Header */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">Báo cáo & Thống kê</h1>
        <p className="mt-1 text-sm text-gray-500">
          Chọn loại báo cáo để xem phân tích chi tiết về hoạt động kinh doanh.
        </p>
      </div>

      {/* Report cards grid */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {REPORTS.map((r) => {
          const Icon = r.icon;
          return (
            <Link
              key={r.href}
              href={r.href}
              className={[
                "group relative flex flex-col gap-4 rounded-xl border border-gray-200 bg-white p-5 shadow-sm",
                "transition-all duration-200 hover:shadow-md",
                BORDER_MAP[r.accent],
              ].join(" ")}
            >
              {/* Icon + badge row */}
              <div className="flex items-start justify-between">
                <div className={`flex h-11 w-11 items-center justify-center rounded-xl ${r.iconBg}`}>
                  <Icon className={`h-5 w-5 ${r.iconColor}`} />
                </div>
                <span className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${r.badgeColor}`}>
                  {r.badge}
                </span>
              </div>

              {/* Title + description */}
              <div className="flex-1">
                <h2 className="text-sm font-semibold text-gray-900 group-hover:text-gray-700">
                  {r.title}
                </h2>
                <p className="mt-1 text-xs leading-relaxed text-gray-500">{r.description}</p>
              </div>

              {/* Footer arrow */}
              <div className="flex items-center gap-1 text-xs font-medium text-gray-400 group-hover:text-gray-600">
                Xem báo cáo
                <ChevronRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
              </div>
            </Link>
          );
        })}
      </div>
    </div>
  );
}
