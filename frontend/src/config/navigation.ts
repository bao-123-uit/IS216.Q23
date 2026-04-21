export type Role = "ADMIN" | "MANAGER" | "STAFF";

export interface NavItem {
  label: string;
  href: string;
  icon: string;
  roles: Role[];
  children?: NavItem[];
}

export const mainNavItems: NavItem[] = [
  {
    label: "Tổng quan",
    href: "/dashboard",
    icon: "LayoutDashboard",
    roles: ["ADMIN", "MANAGER", "STAFF"],
  },
  {
    label: "Sảnh tiệc",
    href: "/halls",
    icon: "Building2",
    roles: ["ADMIN", "MANAGER", "STAFF"],
  },
  {
    label: "Thực đơn",
    href: "/foods",
    icon: "UtensilsCrossed",
    roles: ["ADMIN", "MANAGER", "STAFF"],
  },
  {
    label: "Dịch vụ",
    href: "/services",
    icon: "ConciergeBell",
    roles: ["ADMIN", "MANAGER", "STAFF"],
  },
  {
    label: "Đặt tiệc",
    href: "/bookings",
    icon: "CalendarHeart",
    roles: ["ADMIN", "MANAGER", "STAFF"],
    children: [
      {
        label: "Danh sách đặt tiệc",
        href: "/bookings",
        icon: "CalendarHeart",
        roles: ["ADMIN", "MANAGER", "STAFF"],
      },
      {
        label: "Lịch đặt tiệc",
        href: "/bookings/calendar",
        icon: "CalendarDays",
        roles: ["ADMIN", "MANAGER", "STAFF"],
      },
    ],
  },
  {
    label: "Hóa đơn",
    href: "/invoices",
    icon: "Receipt",
    roles: ["ADMIN", "MANAGER", "STAFF"],
  },
  {
    label: "Báo cáo",
    href: "/reports",
    icon: "BarChart3",
    roles: ["ADMIN", "MANAGER"],
    children: [
      {
        label: "Doanh thu tháng",
        href: "/reports/monthly",
        icon: "TrendingUp",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        label: "Phân tích sảnh",
        href: "/reports/halls",
        icon: "Building2",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        label: "Thực đơn & Dịch vụ",
        href: "/reports/menu",
        icon: "UtensilsCrossed",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        label: "Đặt tiệc & Trạng thái",
        href: "/reports/bookings",
        icon: "CalendarDays",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        label: "Theo dõi tài chính",
        href: "/reports/financial",
        icon: "Wallet",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        label: "Hiệu suất nhân viên",
        href: "/reports/staff",
        icon: "Users",
        roles: ["ADMIN", "MANAGER"],
      },
    ],
  },
  {
    label: "Nhân viên",
    href: "/staff",
    icon: "Briefcase",
    roles: ["ADMIN", "MANAGER"],
    children: [
      {
        label: "Danh sách nhân viên",
        href: "/staff",
        icon: "Users",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        label: "Lịch làm việc",
        href: "/staff/work-schedule",
        icon: "CalendarDays",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        label: "Lịch nghỉ làm",
        href: "/staff/schedule",
        icon: "CalendarDays",
        roles: ["ADMIN", "MANAGER"],
      },
    ],
  },
  {
    label: "Người dùng",
    href: "/users",
    icon: "Users",
    roles: ["ADMIN"],
  },
  {
    label: "Cài đặt",
    href: "/settings",
    icon: "Settings",
    roles: ["ADMIN"],
    children: [
      {
        label: "Loại sảnh",
        href: "/settings/hall-types",
        icon: "Tags",
        roles: ["ADMIN"],
      },
      {
        label: "Quy định",
        href: "/settings/regulations",
        icon: "ScrollText",
        roles: ["ADMIN"],
      },
    ],
  },
];

export function getNavItemsByRole(role: Role): NavItem[] {
  return mainNavItems
    .filter((item) => item.roles.includes(role))
    .map((item) => ({
      ...item,
      children: item.children?.filter((child) => child.roles.includes(role)),
    }));
}
