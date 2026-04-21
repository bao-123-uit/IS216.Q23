"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import {
  CalendarHeart,
  TrendingUp,
  Receipt,
  Building2,
  ArrowRight,
  AlertCircle,
  CheckCircle2,
  ClipboardList,
  Clock,
  UtensilsCrossed,
  Users,
} from "lucide-react";

import { useAuth } from "@/providers/auth-provider";
import { getCurrentMonthRevenue } from "@/lib/api/reports";
import { searchBookings } from "@/lib/api/bookings";
import { searchInvoices, getAllInvoices } from "@/lib/api/invoices";
import { getActiveHalls, getActiveHallTypes } from "@/lib/api/halls";
import { getPenaltySettings } from "@/lib/api/settings";
import { getActiveFoods } from "@/lib/api/foods";
import { getActiveServices } from "@/lib/api/services";
import { getAllUsers } from "@/lib/api/users";
import { formatCurrency, formatDate } from "@/lib/formatters";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import GoatAIInsightsWidget from "@/components/bookings/GoatAIInsightsWidget";
import type { BookingStatus, InvoiceStatus, BookingResponse, InvoiceResponse, UserResponse } from "@/types";
import type { HallResponse, HallTypeResponse } from "@/types/hall";
import type { FoodResponse } from "@/types/food";
import type { WeddingServiceResponse } from "@/types/service";

// ── To-do list types & helpers ──────────────────────────────────────

type TodoType =
  // ── Existing ──
  | "TODAY"             // #1  Confirmed wedding today
  | "PENDING_CONFIRM"   //     PENDING > 1 day from wedding
  | "NO_MENU"           //     CONFIRMED — no food items
  | "INCOMPLETE_ASSIGN" //     food/service missing staff assignment
  | "UNPAID"            //     Invoice UNPAID near wedding
  | "PARTIAL"           //     Invoice PARTIAL near wedding
  // ── Group 1 — Schedule events ──
  | "TOMORROW"          // #2  CONFIRMED wedding tomorrow
  | "UPCOMING_3D"       // #3  CONFIRMED wedding in 2–3 days
  | "UPCOMING_WEEK"     // #4  aggregate: CONFIRMED weddings in 4–7 days
  | "WEEKEND_BUSY"      // #5  aggregate: bookings this weekend
  | "DOUBLE_SHIFT"      // #6  same hall has both shifts booked same day
  | "HOLIDAY_CLASH"     // #7  booking falls on a national holiday
  | "BUSY_DAY"          // #8  3+ bookings on the same date
  | "MONDAY_WEDDING"    // #9  CONFIRMED booking on a Monday
  | "PENDING_URGENT"    // #10 PENDING booking with wedding TODAY
  | "BUSIEST_WEEK"      // #12 current week is busiest week of the month
  | "NEED_COMPLETE"     // #14 today's CONFIRMED booking needs → COMPLETED
  // ── Group 2 — Booking status ──
  | "PENDING_STALE"     // #15 PENDING created 8–30 days ago, still unconfirmed
  | "PENDING_VERY_STALE"// #24 PENDING created > 30 days ago
  | "PENDING_EXPIRING"  // #16 PENDING wedding < 14 days away
  | "PENDING_NO_DEPOSIT"// #17 PENDING with no deposit collected
  | "NEW_BOOKING"       // #19 any booking created today (fresh, needs review)
  | "SLOT_CONFLICT"     // #20 2+ active bookings same hall + date + shift
  | "COMPLETED_UNPAID"  // #21 COMPLETED but remainingAmount > 0
  | "SLOT_FREED"        // #22 CANCELLED booking whose wedding date is still future
  | "NO_TABLE_COUNT"    // #23 CONFIRMED booking with tableCount = 0
  | "ZERO_AMOUNT"       // #25 CONFIRMED booking with totalAmount = 0
  | "HALL_NO_BOOKING"   // #26 active hall has zero bookings this calendar month
  // ── Group 3 — Thu tiền & hóa đơn ──
  | "UNPAID_URGENT"         // #27 UNPAID invoice + wedding ≤ 7 days
  | "PARTIAL_HEAVY"         // #28 PARTIAL but remaining > 50% of total
  | "CONFIRMED_NO_INVOICE"  // #29 CONFIRMED booking with no invoice in system
  | "OVERDUE_INVOICE"       // #30 UNPAID/PARTIAL invoice with past weddingDate
  | "PENALTY_UNCOLLECTED"   // #32 penaltyAmount > 0 and still unpaid
  | "DUPLICATE_CODE"        // #35 same invoiceCode on ≥ 2 invoices
  | "UNPAID_LAST_MONTH"     // #36 UNPAID/PARTIAL from previous calendar month
  | "COLLECTION_WEEK"       // #37 aggregate: total remaining due in 7 days
  | "COMPLETED_STALE_UNPAID"// #38 COMPLETED > 7 days but still has remaining amount
  | "DEPOSIT_EXCEEDS"       // #39 booking depositAmount > totalAmount (data error)
  | "NO_PAYMENTS_MONTH"     // #40 no payment recorded anywhere in current month
  // ── Group 4 — Thực đơn & món ăn ──
  | "MENU_EMPTY"            // #42 CONFIRMED, no foods, > 30 days ahead
  | "MENU_SPARSE"           // #43 CONFIRMED, < 7 days, only 1–2 food items
  | "MENU_DELETED_ITEM"     // #44 booking food not in active catalog
  | "FOOD_ZERO_PRICE"       // #45 booking food item with unitPrice = 0 (data error)
  | "MENU_LOW_PRICE"        // #46 food cost per table below reasonable threshold
  | "LARGE_PARTY_NO_MENU"   // #47 tableCount > 50, no menu items
  | "SHARED_SPECIAL_ITEM"   // #48 same food in 2+ CONFIRMED bookings on same date
  | "MENU_LATE_UPDATE"      // #49 booking updatedAt within 24h before weddingDate
  | "OFF_SEASON_FOOD"       // #50 hot-pot / soup in hot season (months 4–9)
  | "MENU_STALE_EMPTY"      // #51 created > 3 days, menu still empty
  // ── Group 5 — Dịch vụ ──
  | "NO_SERVICE"           // #52 CONFIRMED, 0 service items, upcoming
  | "SERVICE_DELETED_ITEM" // #53 booking service not in active catalog
  | "VIP_NO_SERVICE"       // #54 high-value booking with 0 services
  | "SERVICE_DEADLINE"     // #55 external-type service unassigned, wedding ≤ 7 days
  | "SERVICE_ZERO_PRICE"   // #56 service item with unitPrice = 0
  | "AV_UNCONFIRMED"       // #57 audio/lighting service unassigned, upcoming
  // ── Group 6 — Nhân viên & phân công ──
  | "STAFF_NEEDED"             // #58 CONFIRMED > 14 days, items unassigned
  | "LOW_WAITSTAFF_RATIO"      // #59 waitstaff count < tableCount / 3
  | "LOW_RUNNER_COUNT"         // #60 < 2 runner-type staff assigned
  | "LOW_RECEPTIONIST_COUNT"   // #61 < 2 receptionist-type staff assigned
  | "LOW_PG_COUNT"             // #62 < 2 PG/PB staff assigned
  | "STAFF_OFF_SCHEDULE"       // #63 assigned staff has off-schedule on booking date+shift
  | "STAFF_DOUBLE_BOOKED"      // #64 same staff in 2+ bookings same date+shift
  | "NEW_STAFF_UNASSIGNED"     // #65 staff active < 30 days, not in any booking
  | "STAFF_PROFILE_STALE"      // #66 staff profile not updated > 1 year
  | "ALL_MORNING_ASSIGNED"     // #67 all MORNING bookings this week fully staffed (positive)
  | "ABSENT_URGENT_REASSIGN"   // #68 off-schedule staff on booking ≤ 3 days away
  | "DANGEROUSLY_LOW_WAITSTAFF"// #69 > 20 tables, ≤ 1 waitstaff
  | "WEEKEND_LEAVE"            // #72 staff off-schedule on a weekend booking
  | "LOW_ASSIGNMENT_RATE"      // #73 < 70% items assigned this month
  | "UNSUBSTITUTED_LEAVE"      // #74 off-schedule staff is sole assignee on an item
  | "EVENING_UNDERSTAFFED"     // #75 evening shift short vs morning on same day
  // ── Group 7 — Sảnh & cơ sở vật chất ──
  | "HALL_QUICK_TURNOVER"      // #76 hall has both shifts booked same day — cleanup urgency
  | "HALL_MAINTENANCE_BOOKING" // #77 inactive hall still has future booking
  | "HALL_NO_TABLE_PRICE"      // #78 upcoming CONFIRMED booking with tablePrice = 0
  | "HALL_NO_TYPE"             // #79 hall has no hall type assigned
  | "HALL_NO_QUALIFIED_STAFF"  // #80 hall has upcoming bookings but qualifiedStaffIds empty
  | "HALL_LONG_IDLE"           // #81 hall has no bookings in the past 30 days
  | "HALL_OVER_CAPACITY"       // #82 booking totalTables > hall maxTables
  // ── Group 8 — Báo cáo & theo dõi kinh doanh ──
  | "BOOKING_DECLINE"          // #83 this month bookings < last month * 0.7
  | "NO_COMPLETED_MID_MONTH"   // #84 past 15th, still no COMPLETED booking this month
  | "REVENUE_BELOW_TARGET"     // #85 this-month payments < last-month * 0.5
  | "HIGH_CANCELLATION_RATE"   // #86 > 10% bookings this month CANCELLED
  | "REPORT_OVERDUE"           // #87 first 10 days of month — reminder to export report
  | "HALL_60_DAY_IDLE"         // #88 hall with no completed event in past 60 days
  | "HOLIDAY_OPPORTUNITY"      // #89 upcoming commercial holiday with no bookings near it
  | "NEXT_MONTH_LOW"           // #90 next calendar month < 3 confirmed bookings
  // ── Group 9 — Quản trị hệ thống & cài đặt ──
  | "USER_NO_STAFFTYPE"        // #91 active STAFF user with no staffType set
  | "INACTIVE_STAFF_ASSIGNED"  // #92 inactive user still in upcoming booking assignees
  | "PENALTY_NOT_CONFIGURED"   // #93 penalty settings not enabled or rate = 0
  | "HALL_TYPE_NO_HALLS"       // #94 active hall type with hallCount = 0
  | "PRICE_STALE"              // #95 food or service not updated in > 6 months
  | "ANOMALOUS_DATA"           // #96 booking/invoice with negative amounts or invalid values
  // ── Group 10 — Chăm sóc khách hàng ──
  | "BIRTHDAY_NEAR_WEDDING"    // #97 notes mention birthday near wedding date
  | "RETURNING_CUSTOMER"       // #98 same phone in 2+ different bookings
  | "RECENT_COMPLETED"         // #99 COMPLETED 0–7 days ago — send thank-you
  | "DEPOSIT_NO_MENU";         // #100 PENDING + deposit paid + 30 days no menu

type Urgency = "critical" | "warning" | "info";

interface TodoItem {
  key: string;
  type: TodoType;
  urgency: Urgency;
  title: string;
  detail: string;
  link: string;
  daysUntil: number;
}

const TODO_TYPE_META: Record<TodoType, { label: string; icon: React.ReactNode }> = {
  TODAY:             { label: "Hôm nay",         icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  PENDING_CONFIRM:   { label: "Chờ xác nhận",    icon: <Clock className="h-3.5 w-3.5" /> },
  NO_MENU:           { label: "Thiếu thực đơn",  icon: <UtensilsCrossed className="h-3.5 w-3.5" /> },
  INCOMPLETE_ASSIGN: { label: "Chưa phân công",  icon: <Users className="h-3.5 w-3.5" /> },
  UNPAID:            { label: "Chưa thanh toán", icon: <Receipt className="h-3.5 w-3.5" /> },
  PARTIAL:           { label: "Thiếu tiền",      icon: <Receipt className="h-3.5 w-3.5" /> },
  TOMORROW:          { label: "Ngày mai",         icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  UPCOMING_3D:       { label: "3 ngày tới",       icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  UPCOMING_WEEK:     { label: "Trong tuần",       icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  WEEKEND_BUSY:      { label: "Cuối tuần",        icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  DOUBLE_SHIFT:      { label: "2 ca / sảnh",      icon: <AlertCircle className="h-3.5 w-3.5" /> },
  HOLIDAY_CLASH:     { label: "Ngày lễ",          icon: <AlertCircle className="h-3.5 w-3.5" /> },
  BUSY_DAY:          { label: "Ngày bận",         icon: <AlertCircle className="h-3.5 w-3.5" /> },
  MONDAY_WEDDING:    { label: "Thứ Hai",          icon: <Clock className="h-3.5 w-3.5" /> },
  PENDING_URGENT:    { label: "Khẩn cấp",         icon: <AlertCircle className="h-3.5 w-3.5" /> },
  BUSIEST_WEEK:       { label: "Tuần bận nhất",   icon: <TrendingUp className="h-3.5 w-3.5" /> },
  NEED_COMPLETE:      { label: "Cần hoàn tất",    icon: <CheckCircle2 className="h-3.5 w-3.5" /> },
  PENDING_STALE:      { label: "Tồn > 7 ngày",   icon: <Clock className="h-3.5 w-3.5" /> },
  PENDING_VERY_STALE: { label: "Bỏ quên",         icon: <Clock className="h-3.5 w-3.5" /> },
  PENDING_EXPIRING:   { label: "Sắp hết hạn",     icon: <AlertCircle className="h-3.5 w-3.5" /> },
  PENDING_NO_DEPOSIT: { label: "Chưa đặt cọc",    icon: <Receipt className="h-3.5 w-3.5" /> },
  NEW_BOOKING:        { label: "Mới hôm nay",     icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  SLOT_CONFLICT:      { label: "Xung đột lịch",   icon: <AlertCircle className="h-3.5 w-3.5" /> },
  COMPLETED_UNPAID:   { label: "HT chưa thu tiền",icon: <Receipt className="h-3.5 w-3.5" /> },
  SLOT_FREED:         { label: "Sảnh vừa trống",  icon: <Building2 className="h-3.5 w-3.5" /> },
  NO_TABLE_COUNT:     { label: "Thiếu số bàn",    icon: <AlertCircle className="h-3.5 w-3.5" /> },
  ZERO_AMOUNT:        { label: "Chưa nhập giá",   icon: <Receipt className="h-3.5 w-3.5" /> },
  HALL_NO_BOOKING:    { label: "Sảnh trống tháng",icon: <Building2 className="h-3.5 w-3.5" /> },
  // ── Group 3 ──
  UNPAID_URGENT:         { label: "Tiền tiệc khẩn",    icon: <Receipt className="h-3.5 w-3.5" /> },
  PARTIAL_HEAVY:         { label: "Còn nợ nhiều",       icon: <Receipt className="h-3.5 w-3.5" /> },
  CONFIRMED_NO_INVOICE:  { label: "Chưa lập HĐ",        icon: <ClipboardList className="h-3.5 w-3.5" /> },
  OVERDUE_INVOICE:       { label: "Hóa đơn trễ",        icon: <AlertCircle className="h-3.5 w-3.5" /> },
  PENALTY_UNCOLLECTED:   { label: "Tiền phạt chưa thu", icon: <Receipt className="h-3.5 w-3.5" /> },
  DUPLICATE_CODE:        { label: "Mã trùng lặp",       icon: <AlertCircle className="h-3.5 w-3.5" /> },
  UNPAID_LAST_MONTH:     { label: "Nợ tháng trước",     icon: <Receipt className="h-3.5 w-3.5" /> },
  COLLECTION_WEEK:       { label: "Thu tiền tuần này",  icon: <TrendingUp className="h-3.5 w-3.5" /> },
  COMPLETED_STALE_UNPAID:{ label: "HT nợ lâu dài",      icon: <Receipt className="h-3.5 w-3.5" /> },
  DEPOSIT_EXCEEDS:       { label: "Cọc > Tổng tiền",    icon: <AlertCircle className="h-3.5 w-3.5" /> },
  NO_PAYMENTS_MONTH:     { label: "Tháng không thu",    icon: <TrendingUp className="h-3.5 w-3.5" /> },
  // ── Group 4 ──
  MENU_EMPTY:            { label: "Chưa lên thực đơn", icon: <UtensilsCrossed className="h-3.5 w-3.5" /> },
  MENU_SPARSE:           { label: "Thực đơn sơ sài",   icon: <UtensilsCrossed className="h-3.5 w-3.5" /> },
  MENU_DELETED_ITEM:     { label: "Món đã xóa",         icon: <AlertCircle className="h-3.5 w-3.5" /> },
  FOOD_ZERO_PRICE:       { label: "Món giá = 0",        icon: <AlertCircle className="h-3.5 w-3.5" /> },
  MENU_LOW_PRICE:        { label: "Thực đơn rẻ bất thường", icon: <Receipt className="h-3.5 w-3.5" /> },
  LARGE_PARTY_NO_MENU:   { label: "> 50 bàn không menu",icon: <AlertCircle className="h-3.5 w-3.5" /> },
  SHARED_SPECIAL_ITEM:   { label: "Món trùng lặp ngày", icon: <UtensilsCrossed className="h-3.5 w-3.5" /> },
  MENU_LATE_UPDATE:      { label: "Sửa menu sát giờ",   icon: <Clock className="h-3.5 w-3.5" /> },
  OFF_SEASON_FOOD:       { label: "Món trái mùa",        icon: <UtensilsCrossed className="h-3.5 w-3.5" /> },
  MENU_STALE_EMPTY:      { label: "Menu trống > 3 ngày",icon: <UtensilsCrossed className="h-3.5 w-3.5" /> },
  // ── Group 5 ──
  NO_SERVICE:            { label: "Chưa chọn dịch vụ", icon: <ClipboardList className="h-3.5 w-3.5" /> },
  SERVICE_DELETED_ITEM:  { label: "DV đã ngừng cung cấp", icon: <AlertCircle className="h-3.5 w-3.5" /> },
  VIP_NO_SERVICE:        { label: "VIP thiếu dịch vụ",  icon: <AlertCircle className="h-3.5 w-3.5" /> },
  SERVICE_DEADLINE:      { label: "DV sắp deadline",     icon: <Clock className="h-3.5 w-3.5" /> },
  SERVICE_ZERO_PRICE:    { label: "DV chưa định giá",    icon: <Receipt className="h-3.5 w-3.5" /> },
  AV_UNCONFIRMED:        { label: "Âm thanh chưa xác nhận", icon: <AlertCircle className="h-3.5 w-3.5" /> },
  // ── Group 6 ──
  STAFF_NEEDED:              { label: "Cần phân công NV",      icon: <Users className="h-3.5 w-3.5" /> },
  LOW_WAITSTAFF_RATIO:       { label: "Thiếu phục vụ bàn",     icon: <Users className="h-3.5 w-3.5" /> },
  LOW_RUNNER_COUNT:          { label: "Thiếu runner",           icon: <Users className="h-3.5 w-3.5" /> },
  LOW_RECEPTIONIST_COUNT:    { label: "Thiếu lễ tân",           icon: <Users className="h-3.5 w-3.5" /> },
  LOW_PG_COUNT:              { label: "Thiếu PG/PB",            icon: <Users className="h-3.5 w-3.5" /> },
  STAFF_OFF_SCHEDULE:        { label: "NV đã đăng ký nghỉ",    icon: <AlertCircle className="h-3.5 w-3.5" /> },
  STAFF_DOUBLE_BOOKED:       { label: "NV trùng lịch",          icon: <AlertCircle className="h-3.5 w-3.5" /> },
  NEW_STAFF_UNASSIGNED:      { label: "NV mới chưa phân công", icon: <Users className="h-3.5 w-3.5" /> },
  STAFF_PROFILE_STALE:       { label: "Hồ sơ NV cũ",           icon: <Clock className="h-3.5 w-3.5" /> },
  ALL_MORNING_ASSIGNED:      { label: "Ca sáng đủ nhân viên",  icon: <CheckCircle2 className="h-3.5 w-3.5" /> },
  ABSENT_URGENT_REASSIGN:    { label: "Tái phân công khẩn",    icon: <AlertCircle className="h-3.5 w-3.5" /> },
  DANGEROUSLY_LOW_WAITSTAFF: { label: "> 20 bàn, 1 phục vụ",  icon: <AlertCircle className="h-3.5 w-3.5" /> },
  WEEKEND_LEAVE:             { label: "NV nghỉ cuối tuần",     icon: <Clock className="h-3.5 w-3.5" /> },
  LOW_ASSIGNMENT_RATE:       { label: "Phân công < 70%",       icon: <TrendingUp className="h-3.5 w-3.5" /> },
  UNSUBSTITUTED_LEAVE:       { label: "Nghỉ chưa có người thay",icon: <AlertCircle className="h-3.5 w-3.5" /> },
  EVENING_UNDERSTAFFED:      { label: "Ca tối thiếu NV",       icon: <Users className="h-3.5 w-3.5" /> },
  // ── Group 7 ──
  HALL_QUICK_TURNOVER:       { label: "Sảnh đổi ca nhanh",    icon: <Building2 className="h-3.5 w-3.5" /> },
  HALL_MAINTENANCE_BOOKING:  { label: "Sảnh ngừng có booking",icon: <AlertCircle className="h-3.5 w-3.5" /> },
  HALL_NO_TABLE_PRICE:       { label: "Sảnh chưa có giá bàn", icon: <Receipt className="h-3.5 w-3.5" /> },
  HALL_NO_TYPE:              { label: "Sảnh chưa có loại",    icon: <AlertCircle className="h-3.5 w-3.5" /> },
  HALL_NO_QUALIFIED_STAFF:   { label: "Sảnh thiếu NV đủ điều kiện", icon: <Users className="h-3.5 w-3.5" /> },
  HALL_LONG_IDLE:            { label: "Sảnh trống > 30 ngày", icon: <Building2 className="h-3.5 w-3.5" /> },
  HALL_OVER_CAPACITY:        { label: "Vượt sức chứa sảnh",   icon: <AlertCircle className="h-3.5 w-3.5" /> },
  // ── Group 8 ──
  BOOKING_DECLINE:           { label: "Tiệc giảm > 30%",      icon: <TrendingUp className="h-3.5 w-3.5" /> },
  NO_COMPLETED_MID_MONTH:    { label: "Giữa tháng chưa HT",   icon: <AlertCircle className="h-3.5 w-3.5" /> },
  REVENUE_BELOW_TARGET:      { label: "Doanh thu < 50% tháng trước", icon: <TrendingUp className="h-3.5 w-3.5" /> },
  HIGH_CANCELLATION_RATE:    { label: "Hủy > 10%",            icon: <AlertCircle className="h-3.5 w-3.5" /> },
  REPORT_OVERDUE:            { label: "Nhắc xuất báo cáo",    icon: <ClipboardList className="h-3.5 w-3.5" /> },
  HALL_60_DAY_IDLE:          { label: "Sảnh trống > 60 ngày", icon: <Building2 className="h-3.5 w-3.5" /> },
  HOLIDAY_OPPORTUNITY:       { label: "Cơ hội ngày lễ",       icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  NEXT_MONTH_LOW:            { label: "Tháng sau < 3 tiệc",   icon: <TrendingUp className="h-3.5 w-3.5" /> },
  // ── Group 9 ──
  USER_NO_STAFFTYPE:         { label: "NV chưa phân loại",    icon: <Users className="h-3.5 w-3.5" /> },
  INACTIVE_STAFF_ASSIGNED:   { label: "NV vô hiệu trong tiệc",icon: <AlertCircle className="h-3.5 w-3.5" /> },
  PENALTY_NOT_CONFIGURED:    { label: "Chưa cấu hình tiền phạt", icon: <Receipt className="h-3.5 w-3.5" /> },
  HALL_TYPE_NO_HALLS:        { label: "Loại sảnh trống",      icon: <Building2 className="h-3.5 w-3.5" /> },
  PRICE_STALE:               { label: "Giá cũ > 6 tháng",    icon: <Clock className="h-3.5 w-3.5" /> },
  ANOMALOUS_DATA:            { label: "Dữ liệu bất thường",   icon: <AlertCircle className="h-3.5 w-3.5" /> },
  // ── Group 10 ──
  BIRTHDAY_NEAR_WEDDING:     { label: "Sinh nhật gần ngày cưới", icon: <CalendarHeart className="h-3.5 w-3.5" /> },
  RETURNING_CUSTOMER:        { label: "Khách thân thiết",         icon: <Users className="h-3.5 w-3.5" /> },
  RECENT_COMPLETED:          { label: "Vừa hoàn thành — cảm ơn", icon: <CheckCircle2 className="h-3.5 w-3.5" /> },
  DEPOSIT_NO_MENU:           { label: "Cọc > 30 ngày, chưa menu",icon: <UtensilsCrossed className="h-3.5 w-3.5" /> },
};

const URGENCY_STYLE: Record<
  Urgency,
  { border: string; badge: string; dot: string }
> = {
  critical: { border: "border-l-red-500",   badge: "bg-red-100 text-red-700",    dot: "bg-red-500"   },
  warning:  { border: "border-l-amber-400", badge: "bg-amber-100 text-amber-700", dot: "bg-amber-400" },
  info:     { border: "border-l-blue-400",  badge: "bg-blue-100 text-blue-700",   dot: "bg-blue-400"  },
};

// ── Pure helpers ─────────────────────────────────────────────────────

function toDate(s: string) {
  return new Date(s + "T00:00:00");
}

function fmtDate(d: Date) {
  return d.toLocaleDateString("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric" });
}

function shiftLabel(s: string) {
  return s === "MORNING" ? "Ca sáng" : "Ca tối";
}

/** Vietnamese fixed national holidays: [month (1-indexed), day] */
const VN_HOLIDAYS: Array<{ month: number; day: number; name: string }> = [
  { month: 1,  day: 1,  name: "Tết Dương lịch" },
  { month: 4,  day: 30, name: "Ngày 30/4" },
  { month: 5,  day: 1,  name: "Quốc tế Lao động" },
  { month: 9,  day: 2,  name: "Quốc khánh 2/9" },
];

function getHolidayName(d: Date): string | null {
  const m = d.getMonth() + 1;
  const day = d.getDate();
  return VN_HOLIDAYS.find((h) => h.month === m && h.day === day)?.name ?? null;
}

/** Week-of-month (1-based, Mon = start of week) */
function weekOfMonth(d: Date): number {
  const firstDay = new Date(d.getFullYear(), d.getMonth(), 1);
  const offset = (firstDay.getDay() + 6) % 7; // Mon=0
  return Math.ceil((d.getDate() + offset) / 7);
}

// ── Main computation ──────────────────────────────────────────────────

function computeTodoItems(
  bookings: BookingResponse[],
  invoices: InvoiceResponse[],
  halls: HallResponse[],
  allInvoices: InvoiceResponse[],
  activeFoods: FoodResponse[],
  activeServices: WeddingServiceResponse[],
  users: UserResponse[],
  penaltySettings: { penaltyEnabled: boolean; penaltyRate: number } | null,
  hallTypes: HallTypeResponse[],
): TodoItem[] {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const items: TodoItem[] = [];

  const daysFrom = (d: Date) =>
    Math.round((d.getTime() - today.getTime()) / 86_400_000);

  // ── Per-booking scan ─────────────────────────────────────────────

  const upcomingConfirmed: BookingResponse[] = [];

  for (const b of bookings) {
    if (b.status === "CANCELLED" || b.status === "COMPLETED") continue;
    const wDate = toDate(b.weddingDate);
    const days = daysFrom(wDate);
    if (days < 0 || days > 30) continue;

    const urgency: Urgency = days <= 3 ? "critical" : days <= 7 ? "warning" : "info";
    const dateLabel = fmtDate(wDate);
    const dayLabel = days === 0 ? "Hôm nay" : `${days} ngày nữa`;

    // ── #1 TODAY ────────────────────────────────────────────────────
    if (days === 0 && b.status === "CONFIRMED") {
      items.push({
        key: `today-${b.id}`,
        type: "TODAY",
        urgency: "critical",
        title: `Tiệc hôm nay: ${b.coupleDisplayName}`,
        detail: `${b.hallName} — ${shiftLabel(b.shift)}`,
        link: `/bookings/${b.id}`,
        daysUntil: 0,
      });
    }

    // ── #2 TOMORROW ─────────────────────────────────────────────────
    if (days === 1 && b.status === "CONFIRMED") {
      items.push({
        key: `tomorrow-${b.id}`,
        type: "TOMORROW",
        urgency: "warning",
        title: `Chuẩn bị ngày mai: ${b.coupleDisplayName}`,
        detail: `${b.hallName} — ${shiftLabel(b.shift)}`,
        link: `/bookings/${b.id}`,
        daysUntil: 1,
      });
    }

    // ── #3 UPCOMING_3D ──────────────────────────────────────────────
    if (days >= 2 && days <= 3 && b.status === "CONFIRMED") {
      items.push({
        key: `3d-${b.id}`,
        type: "UPCOMING_3D",
        urgency: "warning",
        title: `Sắp diễn ra (D-${days}): ${b.coupleDisplayName}`,
        detail: `${b.hallName} — ${dateLabel}`,
        link: `/bookings/${b.id}`,
        daysUntil: days,
      });
    }

    // ── #7 HOLIDAY_CLASH ────────────────────────────────────────────
    const holidayName = getHolidayName(wDate);
    if (holidayName) {
      items.push({
        key: `holiday-${b.id}`,
        type: "HOLIDAY_CLASH",
        urgency: days <= 3 ? "critical" : "warning",
        title: `Trùng ngày lễ (${holidayName}): ${b.coupleDisplayName}`,
        detail: `Nguy cơ thiếu nhân viên — ${dateLabel} (${dayLabel})`,
        link: `/bookings/${b.id}`,
        daysUntil: days,
      });
    }

    // ── #9 MONDAY_WEDDING ───────────────────────────────────────────
    if (wDate.getDay() === 1 && b.status === "CONFIRMED") {
      items.push({
        key: `monday-${b.id}`,
        type: "MONDAY_WEDDING",
        urgency: "info",
        title: `Tiệc thứ Hai: ${b.coupleDisplayName}`,
        detail: `Khó xếp ca nhân viên — ${dateLabel} | ${shiftLabel(b.shift)}`,
        link: `/bookings/${b.id}`,
        daysUntil: days,
      });
    }

    // ── #10 PENDING_URGENT (PENDING + wedding today) ─────────────────
    if (days === 0 && b.status === "PENDING") {
      items.push({
        key: `urgent-${b.id}`,
        type: "PENDING_URGENT",
        urgency: "critical",
        title: `Khẩn! Tiệc hôm nay chưa xác nhận: ${b.coupleDisplayName}`,
        detail: `${b.hallName} — cần xác nhận ngay`,
        link: `/bookings/${b.id}`,
        daysUntil: 0,
      });
    }

    // ── #14 NEED_COMPLETE (today's CONFIRMED → remind to mark done) ──
    if (days === 0 && b.status === "CONFIRMED") {
      items.push({
        key: `complete-${b.id}`,
        type: "NEED_COMPLETE",
        urgency: "warning",
        title: `Nhớ hoàn tất: ${b.coupleDisplayName}`,
        detail: `Sau tiệc → chuyển trạng thái sang COMPLETED`,
        link: `/bookings/${b.id}`,
        daysUntil: 0,
      });
    }

    // ── PENDING_CONFIRM (PENDING + wedding ≥ 1 day away) ────────────
    if (b.status === "PENDING" && days > 0) {
      items.push({
        key: `pending-${b.id}`,
        type: "PENDING_CONFIRM",
        urgency,
        title: `Cần xác nhận: ${b.coupleDisplayName}`,
        detail: `${b.hallName} — ${dateLabel} (${dayLabel})`,
        link: `/bookings/${b.id}`,
        daysUntil: days,
      });
    }

    if (b.status === "CONFIRMED") {
      upcomingConfirmed.push(b);

      const foods = b.foods ?? [];
      const services = b.services ?? [];

      // ── NO_MENU ───────────────────────────────────────────────────
      if (foods.length === 0) {
        items.push({
          key: `no-menu-${b.id}`,
          type: "NO_MENU",
          urgency,
          title: `Chưa có thực đơn: ${b.coupleDisplayName}`,
          detail: `${b.hallName} — ${dateLabel} (${dayLabel})`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #43 MENU_SPARSE — < 7 days, only 1–2 food items ──────────
      if (days < 7 && foods.length > 0 && foods.length < 3) {
        items.push({
          key: `menu-sparse-${b.id}`,
          type: "MENU_SPARSE",
          urgency: "warning",
          title: `Thực đơn sơ sài: ${b.coupleDisplayName}`,
          detail: `Chỉ ${foods.length} món — tiệc ${fmtDate(wDate)} (${days} ngày nữa)`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #46 MENU_LOW_PRICE — food cost per table unusually low ────
      if (foods.length > 0 && b.totalTables > 0 && b.foodAmount > 0) {
        const foodPerTable = b.foodAmount / b.totalTables;
        if (foodPerTable < 150_000) {
          items.push({
            key: `menu-low-price-${b.id}`,
            type: "MENU_LOW_PRICE",
            urgency: "info",
            title: `Giá thực đơn thấp bất thường: ${b.coupleDisplayName}`,
            detail: `TB ${formatCurrency(Math.round(foodPerTable))}/bàn — ${dateLabel}`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }

      // ── #49 MENU_LATE_UPDATE — menu changed within 24h before wedding
      if (foods.length > 0) {
        const updatedMs = new Date(b.updatedAt).getTime();
        const weddingMs = toDate(b.weddingDate).getTime();
        if (weddingMs - updatedMs < 86_400_000 && weddingMs > updatedMs) {
          items.push({
            key: `late-update-${b.id}`,
            type: "MENU_LATE_UPDATE",
            urgency: days === 0 ? "critical" : "warning",
            title: `Thực đơn sửa sát tiệc: ${b.coupleDisplayName}`,
            detail: `Cập nhật < 24h trước — kiểm tra lại chuẩn bị`,
            link: `/bookings/${b.id}`,
            daysUntil: days,
          });
        }
      }

      // ── #52 NO_SERVICE — CONFIRMED, 0 service items ───────────────
      if (services.length === 0) {
        items.push({
          key: `no-service-${b.id}`,
          type: "NO_SERVICE",
          urgency: days <= 7 ? "warning" : "info",
          title: `Chưa chọn dịch vụ: ${b.coupleDisplayName}`,
          detail: `${b.hallName} — tiệc ${dateLabel} (${dayLabel})`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #55 SERVICE_DEADLINE — external-type service, wedding ≤ 7 days
      if (days <= 7 && days >= 0 && services.length > 0) {
        const externalKeywords = ["mc", "dj", "ban nhạc", "nhiếp ảnh", "quay phim", "hoa", "thuê"];
        const deadlineServices = services.filter((s) => {
          const nameLower = s.serviceName.toLowerCase();
          return (
            externalKeywords.some((kw) => nameLower.includes(kw)) &&
            (s.assignedStaffIds?.length ?? 0) === 0
          );
        });
        if (deadlineServices.length > 0) {
          items.push({
            key: `svc-deadline-${b.id}`,
            type: "SERVICE_DEADLINE",
            urgency: days <= 3 ? "critical" : "warning",
            title: `DV thuê ngoài sắp deadline: ${b.coupleDisplayName}`,
            detail: `${deadlineServices.map((s) => s.serviceName).join(", ")} — còn ${days} ngày`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }

      // ── #56 SERVICE_ZERO_PRICE — service with unitPrice = 0 ───────
      if (services.length > 0) {
        const zeroPriceSvcs = services.filter((s) => s.unitPrice === 0);
        if (zeroPriceSvcs.length > 0) {
          items.push({
            key: `svc-zero-price-${b.id}`,
            type: "SERVICE_ZERO_PRICE",
            urgency: "warning",
            title: `Dịch vụ chưa định giá: ${b.coupleDisplayName}`,
            detail: `${zeroPriceSvcs.map((s) => s.serviceName).join(", ")} — ${dateLabel}`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }

      // ── #57 AV_UNCONFIRMED — audio/lighting unassigned ────────────
      if (services.length > 0 && days <= 14) {
        const avKeywords = ["âm thanh", "ánh sáng", "đèn", "ban nhạc", "dj", "mc", "loa", "âm nhạc", "màn hình"];
        const avUnconfirmed = services.filter((s) => {
          const nameLower = s.serviceName.toLowerCase();
          return (
            avKeywords.some((kw) => nameLower.includes(kw)) &&
            (s.assignedStaffIds?.length ?? 0) === 0
          );
        });
        if (avUnconfirmed.length > 0) {
          items.push({
            key: `av-unconfirmed-${b.id}`,
            type: "AV_UNCONFIRMED",
            urgency: days <= 3 ? "critical" : "warning",
            title: `Âm thanh/ánh sáng chưa xác nhận: ${b.coupleDisplayName}`,
            detail: `${avUnconfirmed.map((s) => s.serviceName).join(", ")} — ${dateLabel}`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }

      // ── INCOMPLETE_ASSIGN (≤ 14 days) ─────────────────────────────
      if (days <= 14) {
        const allItems = [...foods, ...services];
        const unassigned = allItems.filter(
          (i) => (i.assignedStaffIds?.length ?? 0) === 0
        ).length;
        if (unassigned > 0 && allItems.length > 0) {
          items.push({
            key: `assign-${b.id}`,
            type: "INCOMPLETE_ASSIGN",
            urgency,
            title: `Phân công thiếu: ${b.coupleDisplayName}`,
            detail: `${unassigned}/${allItems.length} món / DV chưa có nhân viên — ${dayLabel}`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }
    }
  }

  // ── UNPAID / PARTIAL invoices — upcoming 0–30 days ──────────────

  for (const inv of invoices) {
    if (inv.status === "PAID") continue;
    const wDate = toDate(inv.weddingDate);
    const days = daysFrom(wDate);
    if (days < 0 || days > 30) continue;

    const urgency: Urgency = days <= 3 ? "critical" : days <= 7 ? "warning" : "info";
    const dateLabel = fmtDate(wDate);
    const dayLabel = days === 0 ? "Hôm nay" : `${days} ngày nữa`;
    const couple = `${inv.groomName} & ${inv.brideName}`;

    // Base UNPAID / PARTIAL
    items.push({
      key: `invoice-${inv.id}`,
      type: inv.status === "UNPAID" ? "UNPAID" : "PARTIAL",
      urgency,
      title: `Còn nợ ${formatCurrency(inv.remainingAmount)}: ${couple}`,
      detail: `${dateLabel} (${dayLabel})`,
      link: `/invoices/${inv.id}`,
      daysUntil: days,
    });

    // ── #27 UNPAID_URGENT — UNPAID + wedding ≤ 7 days ────────────
    if (inv.status === "UNPAID" && days <= 7) {
      items.push({
        key: `unpaid-urgent-${inv.id}`,
        type: "UNPAID_URGENT",
        urgency: days <= 3 ? "critical" : "warning",
        title: `Khẩn! Chưa thu tiền: ${couple}`,
        detail: `Còn ${formatCurrency(inv.remainingAmount)} — tiệc ${dayLabel}`,
        link: `/invoices/${inv.id}`,
        daysUntil: days,
      });
    }

    // ── #28 PARTIAL_HEAVY — PARTIAL + remaining > 50% of total ──
    if (inv.status === "PARTIAL" && inv.totalAmount > 0
        && inv.remainingAmount > inv.totalAmount * 0.5) {
      items.push({
        key: `partial-heavy-${inv.id}`,
        type: "PARTIAL_HEAVY",
        urgency,
        title: `Còn nợ nhiều: ${couple}`,
        detail: `${formatCurrency(inv.remainingAmount)} / ${formatCurrency(inv.totalAmount)} — ${dateLabel}`,
        link: `/invoices/${inv.id}`,
        daysUntil: days,
      });
    }
  }

  // ── #4 UPCOMING_WEEK — aggregate for confirmed in 4–7 days ──────

  const week4to7 = upcomingConfirmed.filter((b) => {
    const d = daysFrom(toDate(b.weddingDate));
    return d >= 4 && d <= 7;
  });
  if (week4to7.length > 0) {
    const names = week4to7.map((b) => b.coupleDisplayName).join(", ");
    items.push({
      key: "upcoming-week",
      type: "UPCOMING_WEEK",
      urgency: week4to7.length >= 3 ? "warning" : "info",
      title: `${week4to7.length} tiệc trong 4–7 ngày tới`,
      detail: names.length > 70 ? names.substring(0, 67) + "..." : names,
      link: "/bookings/calendar",
      daysUntil: 4,
    });
  }

  // ── #5 WEEKEND_BUSY — bookings this Sat & Sun ───────────────────

  const dow = today.getDay(); // 0=Sun, 1=Mon, …, 6=Sat
  const toSat = dow === 0 ? 6 : dow === 6 ? 0 : 6 - dow;
  const satDate = new Date(today); satDate.setDate(today.getDate() + toSat);
  const sunDate = new Date(today); sunDate.setDate(today.getDate() + toSat + (toSat === 0 ? 1 : 1));
  const satStr = satDate.toISOString().substring(0, 10);
  const sunStr = sunDate.toISOString().substring(0, 10);
  const weekendBkgs = upcomingConfirmed.filter(
    (b) => b.weddingDate === satStr || b.weddingDate === sunStr
  );
  if (weekendBkgs.length > 0 && toSat <= 6) {
    const satCount = weekendBkgs.filter((b) => b.weddingDate === satStr).length;
    const sunCount = weekendBkgs.filter((b) => b.weddingDate === sunStr).length;
    const parts = [
      satCount > 0 && `Thứ 7: ${satCount} tiệc`,
      sunCount > 0 && `CN: ${sunCount} tiệc`,
    ].filter(Boolean).join(" | ");
    items.push({
      key: "weekend-busy",
      type: "WEEKEND_BUSY",
      urgency: satCount > 0 && sunCount > 0 ? "warning" : "info",
      title: `Cuối tuần này có ${weekendBkgs.length} tiệc`,
      detail: parts,
      link: "/bookings/calendar",
      daysUntil: toSat,
    });
  }

  // ── #6 DOUBLE_SHIFT — same hall, both shifts, same day ──────────

  const hallDayMap = new Map<string, BookingResponse[]>();
  for (const b of upcomingConfirmed) {
    const key = `${b.hallId}|${b.weddingDate}`;
    const arr = hallDayMap.get(key) ?? [];
    arr.push(b);
    hallDayMap.set(key, arr);
  }
  for (const [, group] of hallDayMap) {
    if (group.length < 2) continue;
    const hasMorning = group.some((b) => b.shift === "MORNING");
    const hasEvening = group.some((b) => b.shift === "EVENING");
    if (!hasMorning || !hasEvening) continue;
    const morning = group.find((b) => b.shift === "MORNING")!;
    const evening = group.find((b) => b.shift === "EVENING")!;
    const wDate = toDate(morning.weddingDate);
    const days = daysFrom(wDate);
    items.push({
      key: `double-${morning.hallId}-${morning.weddingDate}`,
      type: "DOUBLE_SHIFT",
      urgency: days <= 3 ? "critical" : "warning",
      title: `Lịch dày: ${morning.hallName} — 2 ca / ${fmtDate(wDate)}`,
      detail: `Sáng: ${morning.coupleDisplayName} | Tối: ${evening.coupleDisplayName}`,
      link: "/bookings/calendar",
      daysUntil: days,
    });

    // ── #76 HALL_QUICK_TURNOVER — cleanup needed between shifts ─────
    items.push({
      key: `turnover-${morning.hallId}-${morning.weddingDate}`,
      type: "HALL_QUICK_TURNOVER",
      urgency: days === 0 ? "critical" : days <= 3 ? "warning" : "info",
      title: `Cần dọn dẹp nhanh: ${morning.hallName}`,
      detail: `2 ca liên tiếp ${fmtDate(wDate)} — sắp xếp nhân lực dọn dẹp giữa ca`,
      link: `/bookings/${morning.id}`,
      daysUntil: days,
    });
  }

  // ── #8 BUSY_DAY — 3+ bookings on same date ──────────────────────

  const dateBuckets = new Map<string, BookingResponse[]>();
  for (const b of upcomingConfirmed) {
    const arr = dateBuckets.get(b.weddingDate) ?? [];
    arr.push(b);
    dateBuckets.set(b.weddingDate, arr);
  }
  for (const [dateStr, group] of dateBuckets) {
    if (group.length < 3) continue;
    const wDate = toDate(dateStr);
    const days = daysFrom(wDate);
    items.push({
      key: `busy-day-${dateStr}`,
      type: "BUSY_DAY",
      urgency: days <= 3 ? "critical" : "warning",
      title: `Ngày bận: ${fmtDate(wDate)} có ${group.length} tiệc`,
      detail: `Cần bố trí nhân lực đặc biệt`,
      link: "/bookings/calendar",
      daysUntil: days,
    });
  }

  // ── #12 BUSIEST_WEEK — current week = most bookings this month ───

  const currentMonth = today.getMonth();
  const currentYear = today.getFullYear();
  const thisWeek = weekOfMonth(today);
  const weekCountMap = new Map<number, number>();
  for (const b of bookings) {
    if (b.status === "CANCELLED" || b.status === "COMPLETED") continue;
    const d = toDate(b.weddingDate);
    if (d.getMonth() !== currentMonth || d.getFullYear() !== currentYear) continue;
    const w = weekOfMonth(d);
    weekCountMap.set(w, (weekCountMap.get(w) ?? 0) + 1);
  }
  if (weekCountMap.size > 0) {
    const maxCount = Math.max(...weekCountMap.values());
    const thisWeekCount = weekCountMap.get(thisWeek) ?? 0;
    if (thisWeekCount === maxCount && maxCount >= 3) {
      items.push({
        key: "busiest-week",
        type: "BUSIEST_WEEK",
        urgency: maxCount >= 5 ? "critical" : "warning",
        title: `Tuần này bận nhất tháng: ${maxCount} tiệc`,
        detail: `Cao điểm — cần bố trí nhân sự tối ưu`,
        link: "/bookings/calendar",
        daysUntil: 0,
      });
    }
  }

  // ── Group 2 — Booking status items ──────────────────────────────

  for (const b of bookings) {
    if (b.status === "CANCELLED") continue;

    const wDate = toDate(b.weddingDate);
    const days = daysFrom(wDate);

    // Compute days since this booking was created (always positive = past)
    const createdDay = new Date(b.createdAt);
    createdDay.setHours(0, 0, 0, 0);
    const daysSinceCreated = Math.round(
      (today.getTime() - createdDay.getTime()) / 86_400_000
    );

    // ── #19 NEW_BOOKING — any booking created today ─────────────────
    if (daysSinceCreated === 0 && b.status !== "COMPLETED") {
      items.push({
        key: `new-booking-${b.id}`,
        type: "NEW_BOOKING",
        urgency: "info",
        title: `Booking mới hôm nay: ${b.coupleDisplayName}`,
        detail: `${b.hallName} — ${fmtDate(wDate)} | cần xem xét`,
        link: `/bookings/${b.id}`,
        daysUntil: Math.max(days, 0),
      });
    }

    if (b.status === "PENDING") {
      // ── #15 PENDING_STALE — PENDING 8–30 days since creation ───────
      if (daysSinceCreated >= 8 && daysSinceCreated <= 30) {
        items.push({
          key: `stale-${b.id}`,
          type: "PENDING_STALE",
          urgency: "warning",
          title: `Chưa xác nhận ${daysSinceCreated} ngày: ${b.coupleDisplayName}`,
          detail: `Tạo từ ${fmtDate(createdDay)} — ${b.hallName}`,
          link: `/bookings/${b.id}`,
          daysUntil: Math.max(days, 0),
        });
      }

      // ── #24 PENDING_VERY_STALE — PENDING > 30 days since creation ──
      if (daysSinceCreated > 30) {
        items.push({
          key: `very-stale-${b.id}`,
          type: "PENDING_VERY_STALE",
          urgency: "critical",
          title: `Bị bỏ quên ${daysSinceCreated} ngày: ${b.coupleDisplayName}`,
          detail: `Tạo từ ${fmtDate(createdDay)} — xem xét hủy hoặc xác nhận`,
          link: `/bookings/${b.id}`,
          daysUntil: Math.max(days, 0),
        });
      }

      // ── #16 PENDING_EXPIRING — PENDING + wedding within 14 days ────
      if (days >= 1 && days < 14) {
        items.push({
          key: `expiring-${b.id}`,
          type: "PENDING_EXPIRING",
          urgency: days <= 3 ? "critical" : "warning",
          title: `Sắp hết hạn (${days} ngày): ${b.coupleDisplayName}`,
          detail: `Chưa xác nhận — ${b.hallName} | ${fmtDate(wDate)}`,
          link: `/bookings/${b.id}`,
          daysUntil: days,
        });
      }

      // ── #17 PENDING_NO_DEPOSIT — PENDING with no deposit ───────────
      if (b.depositAmount === 0) {
        items.push({
          key: `no-deposit-${b.id}`,
          type: "PENDING_NO_DEPOSIT",
          urgency: days <= 7 ? "warning" : "info",
          title: `Chưa đặt cọc: ${b.coupleDisplayName}`,
          detail: `${b.hallName} — ${fmtDate(wDate)}`,
          link: `/bookings/${b.id}`,
          daysUntil: Math.max(days, 0),
        });
      }
    }

    if (b.status === "CONFIRMED") {
      // ── #23 NO_TABLE_COUNT — CONFIRMED + tableCount = 0 ────────────
      if (b.tableCount === 0) {
        items.push({
          key: `no-table-${b.id}`,
          type: "NO_TABLE_COUNT",
          urgency: days <= 7 ? "warning" : "info",
          title: `Chưa nhập số bàn: ${b.coupleDisplayName}`,
          detail: `${b.hallName} — ${fmtDate(wDate)}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: Math.max(days, 0),
        });
      }

      // ── #25 ZERO_AMOUNT — CONFIRMED + totalAmount = 0 ──────────────
      if (b.totalAmount === 0) {
        items.push({
          key: `zero-amt-${b.id}`,
          type: "ZERO_AMOUNT",
          urgency: days <= 7 ? "warning" : "info",
          title: `Chưa nhập đơn giá: ${b.coupleDisplayName}`,
          detail: `${b.hallName} — ${fmtDate(wDate)}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: Math.max(days, 0),
        });
      }
    }

    // ── #21 COMPLETED_UNPAID / #38 COMPLETED_STALE_UNPAID ───────────
    if (b.status === "COMPLETED" && b.remainingAmount > 0) {
      const daysPast = Math.max(-days, 0);
      if (daysPast <= 7) {
        items.push({
          key: `completed-unpaid-${b.id}`,
          type: "COMPLETED_UNPAID",
          urgency: "warning",
          title: `Hoàn thành nhưng còn nợ: ${b.coupleDisplayName}`,
          detail: `Còn ${formatCurrency(b.remainingAmount)} — ${fmtDate(wDate)}`,
          link: `/bookings/${b.id}`,
          daysUntil: 0,
        });
      } else {
        items.push({
          key: `stale-unpaid-${b.id}`,
          type: "COMPLETED_STALE_UNPAID",
          urgency: "critical",
          title: `Nợ lâu dài (${daysPast}n): ${b.coupleDisplayName}`,
          detail: `Còn ${formatCurrency(b.remainingAmount)} — tiệc ${fmtDate(wDate)}`,
          link: `/bookings/${b.id}`,
          daysUntil: 0,
        });
      }
    }

    // ── #39 DEPOSIT_EXCEEDS — deposit > total (data inconsistency) ──
    if (b.totalAmount > 0 && b.depositAmount > b.totalAmount) {
      items.push({
        key: `deposit-exc-${b.id}`,
        type: "DEPOSIT_EXCEEDS",
        urgency: "warning",
        title: `Tiền cọc vượt tổng: ${b.coupleDisplayName}`,
        detail: `Cọc ${formatCurrency(b.depositAmount)} > Tổng ${formatCurrency(b.totalAmount)}`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: Math.max(days, 0),
      });
    }
  }

  // ── #22 SLOT_FREED — CANCELLED bookings whose wedding date ≥ today ─

  for (const b of bookings) {
    if (b.status !== "CANCELLED") continue;
    const wDate = toDate(b.weddingDate);
    const days = daysFrom(wDate);
    if (days < 0 || days > 30) continue;
    items.push({
      key: `freed-${b.id}`,
      type: "SLOT_FREED",
      urgency: "info",
      title: `Sảnh vừa trống: ${b.hallName}`,
      detail: `${fmtDate(wDate)} ${shiftLabel(b.shift)} — ${b.coupleDisplayName} đã hủy`,
      link: "/bookings/new",
      daysUntil: days,
    });
  }

  // ── #20 SLOT_CONFLICT — 2+ active bookings same hall + date + shift ─

  const slotMap = new Map<string, BookingResponse[]>();
  for (const b of bookings) {
    if (b.status === "CANCELLED") continue;
    const wDate = toDate(b.weddingDate);
    if (daysFrom(wDate) < 0) continue; // ignore past
    const key = `${b.hallId}|${b.weddingDate}|${b.shift}`;
    const arr = slotMap.get(key) ?? [];
    arr.push(b);
    slotMap.set(key, arr);
  }
  for (const [, group] of slotMap) {
    if (group.length < 2) continue;
    const ref = group[0];
    const wDate = toDate(ref.weddingDate);
    const days = daysFrom(wDate);
    items.push({
      key: `conflict-${ref.hallId}-${ref.weddingDate}-${ref.shift}`,
      type: "SLOT_CONFLICT",
      urgency: "critical",
      title: `Xung đột: ${ref.hallName} — ${shiftLabel(ref.shift)} ${fmtDate(wDate)}`,
      detail: `${group.length} booking cùng slot — ${group.map((b) => b.coupleDisplayName).join(", ")}`,
      link: "/bookings/calendar",
      daysUntil: Math.max(days, 0),
    });
  }

  // ── #26 HALL_NO_BOOKING — hall with zero bookings this month ─────

  const hallsWithBooking = new Set(
    bookings
      .filter((b) => {
        if (b.status === "CANCELLED") return false;
        const d = toDate(b.weddingDate);
        return d.getMonth() === currentMonth && d.getFullYear() === currentYear;
      })
      .map((b) => b.hallId)
  );
  for (const h of halls) {
    if (!hallsWithBooking.has(h.id)) {
      items.push({
        key: `hall-empty-${h.id}`,
        type: "HALL_NO_BOOKING",
        urgency: "info",
        title: `Sảnh trống tháng này: ${h.name}`,
        detail: `Chưa có tiệc nào trong tháng ${today.getMonth() + 1}/${currentYear}`,
        link: `/bookings/new`,
        daysUntil: 0,
      });
    }
  }

  // ── Group 3 — allInvoices scan ───────────────────────────────────

  const prevMonth = currentMonth === 0 ? 11 : currentMonth - 1;
  const prevMonthYear = currentMonth === 0 ? currentYear - 1 : currentYear;
  const futurePaidInvoiceIds = new Set(invoices.map((i) => i.id));

  for (const inv of allInvoices) {
    if (inv.status === "PAID") continue;
    const wDate = toDate(inv.weddingDate);
    const days = daysFrom(wDate);
    const couple = `${inv.groomName} & ${inv.brideName}`;

    // ── #30 OVERDUE_INVOICE — past wedding date, still unpaid ──────
    if (days < 0) {
      const daysPast = -days;
      items.push({
        key: `overdue-${inv.id}`,
        type: "OVERDUE_INVOICE",
        urgency: daysPast <= 7 ? "critical" : "warning",
        title: `Hóa đơn trễ hạn (${daysPast}n): ${couple}`,
        detail: `Còn ${formatCurrency(inv.remainingAmount)} — tiệc ${fmtDate(wDate)}`,
        link: `/invoices/${inv.id}`,
        daysUntil: 0,
      });
    }

    // ── #32 PENALTY_UNCOLLECTED — penaltyAmount > 0 ───────────────
    if (inv.penaltyAmount > 0 && !futurePaidInvoiceIds.has(inv.id)) {
      items.push({
        key: `penalty-${inv.id}`,
        type: "PENALTY_UNCOLLECTED",
        urgency: "warning",
        title: `Tiền phạt chưa thu: ${couple}`,
        detail: `Phạt ${formatCurrency(inv.penaltyAmount)} — tiệc ${fmtDate(wDate)}`,
        link: `/invoices/${inv.id}`,
        daysUntil: Math.max(days, 0),
      });
    }

    // ── #36 UNPAID_LAST_MONTH — weddingDate in previous calendar month
    if (wDate.getMonth() === prevMonth && wDate.getFullYear() === prevMonthYear) {
      items.push({
        key: `last-month-${inv.id}`,
        type: "UNPAID_LAST_MONTH",
        urgency: "warning",
        title: `Còn nợ tháng trước: ${couple}`,
        detail: `${formatCurrency(inv.remainingAmount)} — tiệc ${fmtDate(wDate)}`,
        link: `/invoices/${inv.id}`,
        daysUntil: 0,
      });
    }
  }

  // ── #29 CONFIRMED_NO_INVOICE — CONFIRMED booking, no invoice ─────

  const invoicedBookingIds = new Set(allInvoices.map((i) => i.bookingId));
  for (const b of bookings) {
    if (b.status !== "CONFIRMED") continue;
    if (invoicedBookingIds.has(b.id)) continue;
    const wDate = toDate(b.weddingDate);
    const days = daysFrom(wDate);
    items.push({
      key: `no-invoice-${b.id}`,
      type: "CONFIRMED_NO_INVOICE",
      urgency: days <= 7 ? "warning" : "info",
      title: `Chưa lập hóa đơn: ${b.coupleDisplayName}`,
      detail: `${b.hallName} — tiệc ${fmtDate(wDate)}`,
      link: `/bookings/${b.id}`,
      daysUntil: Math.max(days, 0),
    });
  }

  // ── #35 DUPLICATE_CODE — same invoiceCode on ≥ 2 invoices ────────

  const codeCount = new Map<string, number>();
  for (const inv of allInvoices) {
    codeCount.set(inv.invoiceCode, (codeCount.get(inv.invoiceCode) ?? 0) + 1);
  }
  const seenDupCodes = new Set<string>();
  for (const inv of allInvoices) {
    if ((codeCount.get(inv.invoiceCode) ?? 0) < 2) continue;
    if (seenDupCodes.has(inv.invoiceCode)) continue;
    seenDupCodes.add(inv.invoiceCode);
    items.push({
      key: `dup-code-${inv.invoiceCode}`,
      type: "DUPLICATE_CODE",
      urgency: "critical",
      title: `Mã hóa đơn trùng: ${inv.invoiceCode}`,
      detail: `Xuất hiện ${codeCount.get(inv.invoiceCode)} lần — cần kiểm tra`,
      link: `/invoices`,
      daysUntil: 0,
    });
  }

  // ── #37 COLLECTION_WEEK — total remaining due in next 7 days ─────

  const collectionTotal = allInvoices
    .filter((inv) => {
      if (inv.status === "PAID") return false;
      const d = daysFrom(toDate(inv.weddingDate));
      return d >= 0 && d <= 7;
    })
    .reduce((sum, inv) => sum + inv.remainingAmount, 0);
  if (collectionTotal > 0) {
    items.push({
      key: "collection-week",
      type: "COLLECTION_WEEK",
      urgency: "warning",
      title: `Cần thu ${formatCurrency(collectionTotal)} trong 7 ngày tới`,
      detail: `Tổng còn lại từ các tiệc sắp diễn ra`,
      link: "/invoices",
      daysUntil: 0,
    });
  }

  // ── #40 NO_PAYMENTS_MONTH — no payment at all this calendar month ─

  const monthStr = `${currentYear}-${String(currentMonth + 1).padStart(2, "0")}`;
  const hasPaymentThisMonth = allInvoices.some((inv) =>
    inv.payments.some((p) => p.paymentDate.startsWith(monthStr))
  );
  if (!hasPaymentThisMonth && allInvoices.length > 0) {
    items.push({
      key: "no-payments-month",
      type: "NO_PAYMENTS_MONTH",
      urgency: "warning",
      title: `Chưa có khoản thu nào tháng ${currentMonth + 1}/${currentYear}`,
      detail: `Kiểm tra lại các hóa đơn còn nợ`,
      link: "/invoices",
      daysUntil: 0,
    });
  }

  // ── Group 4 — Thực đơn & món ăn ─────────────────────────────────

  const activeFoodIds = new Set(activeFoods.map((f) => f.id));
  const currentMonthNum = today.getMonth() + 1; // 1-indexed
  // Hot season in Vietnam: April–September (months 4–9)
  const isHotSeason = currentMonthNum >= 4 && currentMonthNum <= 9;
  const hotPotKeywords = ["lẩu", "súp", "canh chua nóng", "cháo"];

  // Build: date → foodId → count (for #48 shared food detection)
  const dateFoodCountMap = new Map<string, Map<string, number>>();
  for (const b of bookings) {
    if (b.status === "CANCELLED" || b.status === "COMPLETED") continue;
    const days = daysFrom(toDate(b.weddingDate));
    if (days < 0 || days > 30) continue;
    const bucket = dateFoodCountMap.get(b.weddingDate) ?? new Map<string, number>();
    for (const f of b.foods ?? []) {
      bucket.set(f.foodId, (bucket.get(f.foodId) ?? 0) + 1);
    }
    dateFoodCountMap.set(b.weddingDate, bucket);
  }

  for (const b of bookings) {
    if (b.status === "CANCELLED" || b.status === "COMPLETED") continue;
    const wDate = toDate(b.weddingDate);
    const days = daysFrom(wDate);
    const foods = b.foods ?? [];
    const dateLabel = fmtDate(wDate);

    // ── #42 MENU_EMPTY — CONFIRMED, no foods, > 30 days ──────────
    if (b.status === "CONFIRMED" && days > 30 && foods.length === 0) {
      items.push({
        key: `menu-empty-${b.id}`,
        type: "MENU_EMPTY",
        urgency: "info",
        title: `Chưa lên thực đơn: ${b.coupleDisplayName}`,
        detail: `${b.hallName} — tiệc ${dateLabel} (${days} ngày nữa)`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: days,
      });
    }

    // ── #44 MENU_DELETED_ITEM — food not in active catalog ────────
    if (days >= 0 && foods.length > 0) {
      const deletedFoods = foods.filter((f) => !activeFoodIds.has(f.foodId));
      if (deletedFoods.length > 0) {
        items.push({
          key: `menu-deleted-${b.id}`,
          type: "MENU_DELETED_ITEM",
          urgency: "warning",
          title: `Có món đã xóa khỏi catalog: ${b.coupleDisplayName}`,
          detail: `${deletedFoods.map((f) => f.foodName).join(", ")} — ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: Math.max(days, 0),
        });
      }
    }

    // ── #45 FOOD_ZERO_PRICE — food with unitPrice = 0 ─────────────
    if (days >= 0 && foods.length > 0) {
      const zeroPriceFoods = foods.filter((f) => f.unitPrice === 0);
      if (zeroPriceFoods.length > 0) {
        items.push({
          key: `zero-price-food-${b.id}`,
          type: "FOOD_ZERO_PRICE",
          urgency: "warning",
          title: `Món có giá = 0: ${b.coupleDisplayName}`,
          detail: `${zeroPriceFoods.map((f) => f.foodName).join(", ")} — cần kiểm tra`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: Math.max(days, 0),
        });
      }
    }

    // ── #47 LARGE_PARTY_NO_MENU — > 50 tables, no menu ───────────
    if (b.tableCount > 50 && foods.length === 0 && days >= 0) {
      items.push({
        key: `large-no-menu-${b.id}`,
        type: "LARGE_PARTY_NO_MENU",
        urgency: days <= 14 ? "critical" : "warning",
        title: `Tiệc lớn chưa có thực đơn: ${b.coupleDisplayName}`,
        detail: `${b.tableCount} bàn — ${b.hallName} | ${dateLabel}`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: Math.max(days, 0),
      });
    }

    // ── #48 SHARED_SPECIAL_ITEM — same food in 2+ bookings same day ─
    if (days >= 0 && days <= 30 && foods.length > 0) {
      const dayBucket = dateFoodCountMap.get(b.weddingDate);
      if (dayBucket) {
        const sharedFoods = foods.filter((f) => (dayBucket.get(f.foodId) ?? 0) >= 2);
        if (sharedFoods.length > 0) {
          items.push({
            key: `shared-food-${b.id}`,
            type: "SHARED_SPECIAL_ITEM",
            urgency: "info",
            title: `Món dùng chung trong ngày: ${b.coupleDisplayName}`,
            detail: `${sharedFoods.map((f) => f.foodName).join(", ")} — ${dateLabel}`,
            link: `/bookings/${b.id}`,
            daysUntil: days,
          });
        }
      }
    }

    // ── #50 OFF_SEASON_FOOD — hot-pot / soup in hot season ────────
    if (days >= 0 && foods.length > 0 && isHotSeason) {
      const offSeasonFoods = foods.filter((f) =>
        hotPotKeywords.some((kw) => f.foodName.toLowerCase().includes(kw))
      );
      if (offSeasonFoods.length > 0) {
        items.push({
          key: `off-season-${b.id}`,
          type: "OFF_SEASON_FOOD",
          urgency: "info",
          title: `Món trái mùa: ${b.coupleDisplayName}`,
          detail: `${offSeasonFoods.map((f) => f.foodName).join(", ")} — nóng/lạnh không phù hợp`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: Math.max(days, 0),
        });
      }
    }

    // ── #51 MENU_STALE_EMPTY — created > 3 days, foods still empty ─
    if (foods.length === 0 && days >= 0) {
      const createdDay = new Date(b.createdAt);
      createdDay.setHours(0, 0, 0, 0);
      const daysSinceCreated = Math.round(
        (today.getTime() - createdDay.getTime()) / 86_400_000
      );
      if (daysSinceCreated > 3) {
        items.push({
          key: `stale-empty-${b.id}`,
          type: "MENU_STALE_EMPTY",
          urgency: days <= 7 ? "warning" : "info",
          title: `Menu trống ${daysSinceCreated} ngày: ${b.coupleDisplayName}`,
          detail: `Tạo từ ${fmtDate(createdDay)} — ${b.hallName} | ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }
    }
  }

  // ── Group 5 — Dịch vụ (broader scan) ────────────────────────────

  const activeServiceIds = new Set(activeServices.map((s) => s.id));
  const VIP_THRESHOLD = 50_000_000; // 50M VND

  for (const b of bookings) {
    if (b.status === "CANCELLED" || b.status === "COMPLETED") continue;
    const wDate = toDate(b.weddingDate);
    const days = daysFrom(wDate);
    if (days < 0) continue;
    const services = b.services ?? [];
    const dateLabel = fmtDate(wDate);

    // ── #53 SERVICE_DELETED_ITEM — service not in active catalog ────
    if (services.length > 0) {
      const deletedSvcs = services.filter((s) => !activeServiceIds.has(s.serviceId));
      if (deletedSvcs.length > 0) {
        items.push({
          key: `svc-deleted-${b.id}`,
          type: "SERVICE_DELETED_ITEM",
          urgency: days <= 7 ? "critical" : "warning",
          title: `Có DV đã ngừng cung cấp: ${b.coupleDisplayName}`,
          detail: `${deletedSvcs.map((s) => s.serviceName).join(", ")} — ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }
    }

    // ── #54 VIP_NO_SERVICE — high-value booking, 0 services ─────────
    if (b.totalAmount >= VIP_THRESHOLD && services.length === 0) {
      items.push({
        key: `vip-no-svc-${b.id}`,
        type: "VIP_NO_SERVICE",
        urgency: days <= 14 ? "warning" : "info",
        title: `Tiệc VIP chưa có dịch vụ: ${b.coupleDisplayName}`,
        detail: `Tổng ${formatCurrency(b.totalAmount)} — ${b.hallName} | ${dateLabel}`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: days,
      });
    }
  }

  // ── Group 6 — Nhân viên & phân công ─────────────────────────────

  /** Map staffId → UserResponse */
  const userMap = new Map(users.map((u) => [u.id, u]));

  /** Classify staffType string into canonical category */
  function staffClass(u: UserResponse): string {
    const t = (u.staffType ?? "").toLowerCase();
    if (["phục vụ", "waitstaff", "waiter", "phuc vu"].some((k) => t.includes(k))) return "WAITSTAFF";
    if (["runner", "bưng", "chuyển"].some((k) => t.includes(k))) return "RUNNER";
    if (["lễ tân", "receptionist", "tiếp tân"].some((k) => t.includes(k))) return "RECEPTIONIST";
    if (t === "pg" || t === "pb" || t.startsWith("pg ") || t.startsWith("pb ")) return "PG";
    return "OTHER";
  }

  /** All unique staffIds assigned across a booking's foods + services */
  function bkgStaffIds(b: BookingResponse): string[] {
    return [
      ...(b.foods ?? []).flatMap((f) => f.assignedStaffIds ?? []),
      ...(b.services ?? []).flatMap((s) => s.assignedStaffIds ?? []),
    ];
  }

  // Collect all staff IDs ever assigned (for #65)
  const allEverAssignedIds = new Set(bookings.flatMap(bkgStaffIds));

  // Build staffId|date|shift → bookings map (for #64)
  const staffSlotMap = new Map<string, BookingResponse[]>();
  for (const b of bookings) {
    if (b.status === "CANCELLED" || b.status === "COMPLETED") continue;
    if (daysFrom(toDate(b.weddingDate)) < 0) continue;
    for (const id of new Set(bkgStaffIds(b))) {
      const k = `${id}|${b.weddingDate}|${b.shift}`;
      const arr = staffSlotMap.get(k) ?? [];
      arr.push(b);
      staffSlotMap.set(k, arr);
    }
  }

  // Aggregate: date+shift → total unique assigned staff (for #75)
  const dateShiftStaff = new Map<string, Set<string>>();
  for (const b of bookings) {
    if (b.status !== "CONFIRMED") continue;
    const days = daysFrom(toDate(b.weddingDate));
    if (days < 0 || days > 14) continue;
    const k = `${b.weddingDate}|${b.shift}`;
    const set = dateShiftStaff.get(k) ?? new Set<string>();
    bkgStaffIds(b).forEach((id) => set.add(id));
    dateShiftStaff.set(k, set);
  }

  // Per-booking scan ─────────────────────────────────────────────────
  for (const b of bookings) {
    if (b.status === "CANCELLED" || b.status === "COMPLETED") continue;
    const wDate = toDate(b.weddingDate);
    const days = daysFrom(wDate);
    if (days < 0) continue;
    const dateLabel = fmtDate(wDate);
    const foods = b.foods ?? [];
    const services = b.services ?? [];
    const allItems = [...foods, ...services];
    const staffIds = new Set(bkgStaffIds(b));
    const isWeekend = wDate.getDay() === 0 || wDate.getDay() === 6;

    if (b.status === "CONFIRMED") {
      // ── #58 STAFF_NEEDED — CONFIRMED > 14 days, items unassigned ──
      if (days > 14 && allItems.length > 0) {
        const unassigned = allItems.filter((i) => (i.assignedStaffIds?.length ?? 0) === 0).length;
        if (unassigned > 0) {
          items.push({
            key: `staff-needed-${b.id}`,
            type: "STAFF_NEEDED",
            urgency: "info",
            title: `Chưa phân công nhân viên: ${b.coupleDisplayName}`,
            detail: `${unassigned}/${allItems.length} món/DV chưa có NV — ${dateLabel}`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }

      // Look up staff types for this booking
      const staffByType = new Map<string, number>();
      for (const id of staffIds) {
        const u = userMap.get(id);
        if (!u) continue;
        const cls = staffClass(u);
        staffByType.set(cls, (staffByType.get(cls) ?? 0) + 1);
      }
      const waitstaffCount = staffByType.get("WAITSTAFF") ?? 0;
      const runnerCount = staffByType.get("RUNNER") ?? 0;
      const receptCount = staffByType.get("RECEPTIONIST") ?? 0;
      const pgCount = staffByType.get("PG") ?? 0;

      // ── #59 LOW_WAITSTAFF_RATIO — waitstaff / tables ratio ────────
      if (staffIds.size > 0 && b.tableCount > 0 && waitstaffCount > 0
          && waitstaffCount < Math.ceil(b.tableCount / 3)) {
        items.push({
          key: `low-waitstaff-${b.id}`,
          type: "LOW_WAITSTAFF_RATIO",
          urgency: days <= 7 ? "warning" : "info",
          title: `Thiếu phục vụ bàn: ${b.coupleDisplayName}`,
          detail: `${waitstaffCount} NV phục vụ / ${b.tableCount} bàn — ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #60 LOW_RUNNER_COUNT — < 2 runners ────────────────────────
      if (staffIds.size > 0 && b.tableCount > 10 && runnerCount < 2) {
        items.push({
          key: `low-runner-${b.id}`,
          type: "LOW_RUNNER_COUNT",
          urgency: days <= 7 ? "warning" : "info",
          title: `Thiếu runner: ${b.coupleDisplayName}`,
          detail: `Chỉ ${runnerCount} runner cho ${b.tableCount} bàn — ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #61 LOW_RECEPTIONIST_COUNT — < 2 receptionists ────────────
      if (staffIds.size > 0 && receptCount < 2) {
        items.push({
          key: `low-recept-${b.id}`,
          type: "LOW_RECEPTIONIST_COUNT",
          urgency: days <= 7 ? "warning" : "info",
          title: `Thiếu lễ tân: ${b.coupleDisplayName}`,
          detail: `Chỉ ${receptCount} lễ tân — ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #62 LOW_PG_COUNT — < 2 PG/PB ─────────────────────────────
      if (staffIds.size > 0 && pgCount < 2) {
        items.push({
          key: `low-pg-${b.id}`,
          type: "LOW_PG_COUNT",
          urgency: days <= 7 ? "warning" : "info",
          title: `Thiếu PG/PB: ${b.coupleDisplayName}`,
          detail: `Chỉ ${pgCount} PG/PB — ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #63 / #68 STAFF_OFF_SCHEDULE / ABSENT_URGENT_REASSIGN ─────
      const offStaffNames: string[] = [];
      for (const id of staffIds) {
        const u = userMap.get(id);
        if (!u?.offSchedules) continue;
        if (u.offSchedules.some((o) => o.date === b.weddingDate && o.shift === b.shift)) {
          offStaffNames.push(u.fullName);
        }
      }
      if (offStaffNames.length > 0) {
        const isUrgent = days <= 3;
        items.push({
          key: `off-sched-${b.id}`,
          type: isUrgent ? "ABSENT_URGENT_REASSIGN" : "STAFF_OFF_SCHEDULE",
          urgency: isUrgent ? "critical" : "warning",
          title: isUrgent
            ? `Tái phân công khẩn: ${b.coupleDisplayName}`
            : `NV đăng ký nghỉ ngày tiệc: ${b.coupleDisplayName}`,
          detail: `${offStaffNames.join(", ")} — tiệc ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #69 DANGEROUSLY_LOW_WAITSTAFF — > 20 tables, ≤ 1 waitstaff ─
      if (b.tableCount > 20 && waitstaffCount <= 1 && staffIds.size > 0) {
        items.push({
          key: `danger-waitstaff-${b.id}`,
          type: "DANGEROUSLY_LOW_WAITSTAFF",
          urgency: days <= 7 ? "critical" : "warning",
          title: `Nguy hiểm: ${b.tableCount} bàn chỉ ${waitstaffCount} phục vụ — ${b.coupleDisplayName}`,
          detail: `${b.hallName} — ${dateLabel}`,
          link: `/bookings/${b.id}/edit`,
          daysUntil: days,
        });
      }

      // ── #72 WEEKEND_LEAVE — staff off-schedule on weekend booking ──
      if (isWeekend) {
        const weekendOffNames: string[] = [];
        for (const id of staffIds) {
          const u = userMap.get(id);
          if (!u?.offSchedules) continue;
          if (u.offSchedules.some((o) => o.date === b.weddingDate)) {
            weekendOffNames.push(u.fullName);
          }
        }
        if (weekendOffNames.length > 0) {
          items.push({
            key: `weekend-leave-${b.id}`,
            type: "WEEKEND_LEAVE",
            urgency: "warning",
            title: `NV nghỉ cuối tuần — thiếu nhân lực: ${b.coupleDisplayName}`,
            detail: `${weekendOffNames.join(", ")} nghỉ ngày ${dateLabel}`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }

      // ── #74 UNSUBSTITUTED_LEAVE — sole assignee is off-schedule ───
      const allItemsArr = [...foods, ...services];
      for (const item of allItemsArr) {
        const assignedIds = item.assignedStaffIds ?? [];
        if (assignedIds.length !== 1) continue; // only flag sole-assignee case
        const u = userMap.get(assignedIds[0]);
        if (!u?.offSchedules) continue;
        if (u.offSchedules.some((o) => o.date === b.weddingDate && o.shift === b.shift)) {
          const itemName = "foodName" in item
            ? (item as typeof foods[0]).foodName
            : (item as typeof services[0]).serviceName;
          items.push({
            key: `unsub-leave-${b.id}-${item.id}`,
            type: "UNSUBSTITUTED_LEAVE",
            urgency: days <= 3 ? "critical" : "warning",
            title: `Nghỉ chưa có người thay: ${b.coupleDisplayName}`,
            detail: `${u.fullName} nghỉ — ${itemName} chưa có NV thay thế`,
            link: `/bookings/${b.id}/edit`,
            daysUntil: days,
          });
        }
      }
    }
  }

  // Post-scan aggregates ──────────────────────────────────────────────

  // ── #64 STAFF_DOUBLE_BOOKED ──────────────────────────────────────
  const firedDoubleIds = new Set<string>();
  for (const [key, group] of staffSlotMap) {
    if (group.length < 2) continue;
    const staffId = key.split("|")[0];
    if (firedDoubleIds.has(staffId)) continue;
    firedDoubleIds.add(staffId);
    const u = userMap.get(staffId);
    const ref = group[0];
    const wDate = toDate(ref.weddingDate);
    items.push({
      key: `double-booked-${staffId}-${ref.weddingDate}`,
      type: "STAFF_DOUBLE_BOOKED",
      urgency: "critical",
      title: `NV trùng lịch: ${u?.fullName ?? staffId}`,
      detail: `${group.length} tiệc — ${shiftLabel(ref.shift)} ${fmtDate(wDate)}`,
      link: `/bookings/${ref.id}`,
      daysUntil: daysFrom(wDate),
    });
  }

  // ── #65 NEW_STAFF_UNASSIGNED ─────────────────────────────────────
  for (const u of users) {
    if (!u.isActive || u.role !== "STAFF") continue;
    const createdDay = new Date(u.createdAt);
    createdDay.setHours(0, 0, 0, 0);
    const daysSinceCreated = Math.round((today.getTime() - createdDay.getTime()) / 86_400_000);
    if (daysSinceCreated > 30) continue;
    if (!allEverAssignedIds.has(u.id)) {
      items.push({
        key: `new-unassigned-${u.id}`,
        type: "NEW_STAFF_UNASSIGNED",
        urgency: "info",
        title: `NV mới chưa có lịch: ${u.fullName}`,
        detail: `Kích hoạt ${daysSinceCreated} ngày trước — chưa được phân công tiệc nào`,
        link: `/settings/users`,
        daysUntil: 0,
      });
    }
  }

  // ── #66 STAFF_PROFILE_STALE — profile not updated > 1 year ───────
  for (const u of users) {
    if (!u.isActive || u.role !== "STAFF") continue;
    const updatedDay = new Date(u.updatedAt);
    updatedDay.setHours(0, 0, 0, 0);
    const daysSinceUpdated = Math.round((today.getTime() - updatedDay.getTime()) / 86_400_000);
    if (daysSinceUpdated > 365) {
      items.push({
        key: `stale-profile-${u.id}`,
        type: "STAFF_PROFILE_STALE",
        urgency: "info",
        title: `Hồ sơ cũ chưa cập nhật: ${u.fullName}`,
        detail: `Lần cập nhật cuối: ${Math.round(daysSinceUpdated / 30)} tháng trước`,
        link: `/settings/users`,
        daysUntil: 0,
      });
    }
  }

  // ── #67 ALL_MORNING_ASSIGNED — positive signal ───────────────────
  const morningNear = bookings.filter((b) => {
    if (b.status !== "CONFIRMED" || b.shift !== "MORNING") return false;
    const d = daysFrom(toDate(b.weddingDate));
    return d >= 0 && d <= 7;
  });
  if (morningNear.length > 0) {
    const allFull = morningNear.every((b) => {
      const items2 = [...(b.foods ?? []), ...(b.services ?? [])];
      return items2.length > 0 && items2.every((i) => (i.assignedStaffIds?.length ?? 0) > 0);
    });
    if (allFull) {
      items.push({
        key: "all-morning-assigned",
        type: "ALL_MORNING_ASSIGNED",
        urgency: "info",
        title: `Ca sáng tuần này đủ nhân viên (${morningNear.length} tiệc)`,
        detail: `Tất cả món & dịch vụ đã có người phụ trách — sẵn sàng confirm`,
        link: "/bookings",
        daysUntil: 0,
      });
    }
  }

  // ── #73 LOW_ASSIGNMENT_RATE — overall < 70% this month ───────────
  let totalMonthItems = 0;
  let assignedMonthItems = 0;
  for (const b of bookings) {
    if (b.status !== "CONFIRMED") continue;
    const wDate = toDate(b.weddingDate);
    if (wDate.getMonth() !== currentMonth || wDate.getFullYear() !== currentYear) continue;
    if (daysFrom(wDate) < 0) continue;
    const allI = [...(b.foods ?? []), ...(b.services ?? [])];
    totalMonthItems += allI.length;
    assignedMonthItems += allI.filter((i) => (i.assignedStaffIds?.length ?? 0) > 0).length;
  }
  if (totalMonthItems > 0) {
    const rate = assignedMonthItems / totalMonthItems;
    if (rate < 0.7) {
      items.push({
        key: "low-assignment-rate",
        type: "LOW_ASSIGNMENT_RATE",
        urgency: rate < 0.4 ? "critical" : "warning",
        title: `Tỷ lệ phân công tháng ${currentMonth + 1}: ${Math.round(rate * 100)}%`,
        detail: `${assignedMonthItems}/${totalMonthItems} món/DV có NV — cần bổ sung nhân sự`,
        link: "/bookings",
        daysUntil: 0,
      });
    }
  }

  // ── #75 EVENING_UNDERSTAFFED — evening < 50% of morning same day ─
  const processedDates = new Set<string>();
  for (const [key, staffSet] of dateShiftStaff) {
    const [dateStr, shift] = key.split("|");
    if (shift !== "MORNING") continue;
    if (processedDates.has(dateStr)) continue;
    processedDates.add(dateStr);
    const eveningSet = dateShiftStaff.get(`${dateStr}|EVENING`);
    const morningCount = staffSet.size;
    const eveningCount = eveningSet?.size ?? 0;
    if (morningCount > 0 && eveningCount < morningCount * 0.5) {
      const wDate = toDate(dateStr);
      items.push({
        key: `evening-short-${dateStr}`,
        type: "EVENING_UNDERSTAFFED",
        urgency: "warning",
        title: `Ca tối thiếu NV: ${fmtDate(wDate)}`,
        detail: `Ca tối: ${eveningCount} NV vs ca sáng: ${morningCount} NV — cân nhắc điều phối`,
        link: "/bookings/calendar",
        daysUntil: daysFrom(wDate),
      });
    }
  }

  // ── Group 7 — Sảnh & cơ sở vật chất ─────────────────────────────

  const activeHallIds = new Set(halls.map((h) => h.id));

  // ── #77 HALL_MAINTENANCE_BOOKING — inactive hall, future booking ──
  for (const b of bookings) {
    if (b.status === "CANCELLED") continue;
    const days = daysFrom(toDate(b.weddingDate));
    if (days < 0) continue;
    if (!activeHallIds.has(b.hallId)) {
      items.push({
        key: `hall-maint-${b.id}`,
        type: "HALL_MAINTENANCE_BOOKING",
        urgency: days <= 7 ? "critical" : "warning",
        title: `Sảnh ngừng hoạt động vẫn có tiệc: ${b.hallName}`,
        detail: `${b.coupleDisplayName} — ${fmtDate(toDate(b.weddingDate))} (${days} ngày nữa)`,
        link: `/bookings/${b.id}`,
        daysUntil: days,
      });
    }
  }

  // ── #78 HALL_NO_TABLE_PRICE — CONFIRMED booking with tablePrice = 0
  for (const b of bookings) {
    if (b.status !== "CONFIRMED") continue;
    const days = daysFrom(toDate(b.weddingDate));
    if (days < 0) continue;
    if (b.tablePrice === 0) {
      items.push({
        key: `no-table-price-${b.id}`,
        type: "HALL_NO_TABLE_PRICE",
        urgency: days <= 7 ? "warning" : "info",
        title: `Chưa nhập giá bàn: ${b.coupleDisplayName}`,
        detail: `${b.hallName} — tiệc ${fmtDate(toDate(b.weddingDate))}`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: days,
      });
    }
  }

  // ── #79 HALL_NO_TYPE — hall has no type assigned ──────────────────
  for (const h of halls) {
    if (!h.hallTypeId || h.hallTypeName === "") {
      items.push({
        key: `hall-no-type-${h.id}`,
        type: "HALL_NO_TYPE",
        urgency: "warning",
        title: `Sảnh chưa được gán loại: ${h.name}`,
        detail: `Mỗi booking phải nhập thủ công — cần cập nhật`,
        link: `/catalog/halls/${h.id}`,
        daysUntil: 0,
      });
    }
  }

  // ── #80 HALL_NO_QUALIFIED_STAFF — hall with upcoming bookings, no qualified staff ─
  const hallsWithUpcoming = new Set(
    bookings
      .filter((b) => {
        if (b.status === "CANCELLED") return false;
        return daysFrom(toDate(b.weddingDate)) >= 0;
      })
      .map((b) => b.hallId)
  );
  for (const h of halls) {
    if (!hallsWithUpcoming.has(h.id)) continue;
    if (!h.qualifiedStaffIds || h.qualifiedStaffIds.length === 0) {
      items.push({
        key: `hall-no-staff-${h.id}`,
        type: "HALL_NO_QUALIFIED_STAFF",
        urgency: "warning",
        title: `Sảnh không có NV đủ điều kiện: ${h.name}`,
        detail: `Chưa có nhân viên nào được gán cho sảnh này`,
        link: `/catalog/halls/${h.id}`,
        daysUntil: 0,
      });
    }
  }

  // ── #81 HALL_LONG_IDLE — no non-cancelled bookings in ±30 days ───
  for (const h of halls) {
    const hallBkgs = bookings.filter(
      (b) => b.hallId === h.id && b.status !== "CANCELLED"
    );
    const hasRecent = hallBkgs.some((b) => {
      const d = daysFrom(toDate(b.weddingDate));
      return d >= -30 && d <= 30;
    });
    if (!hasRecent) {
      // Find last booking to determine how long idle
      const lastPast = hallBkgs
        .filter((b) => daysFrom(toDate(b.weddingDate)) < 0)
        .sort((a, b) => b.weddingDate.localeCompare(a.weddingDate))[0];
      const idleDays = lastPast
        ? Math.abs(daysFrom(toDate(lastPast.weddingDate)))
        : 999;
      items.push({
        key: `hall-idle-${h.id}`,
        type: "HALL_LONG_IDLE",
        urgency: idleDays > 60 ? "critical" : "warning",
        title: `Sảnh trống > 30 ngày: ${h.name}`,
        detail: lastPast
          ? `Tiệc gần nhất: ${fmtDate(toDate(lastPast.weddingDate))} (${idleDays} ngày trước)`
          : `Chưa có tiệc nào`,
        link: `/bookings/new`,
        daysUntil: 0,
      });
    }
  }

  // ── #82 HALL_OVER_CAPACITY — totalTables > hallMaxTables ─────────
  for (const b of bookings) {
    if (b.status === "CANCELLED") continue;
    const days = daysFrom(toDate(b.weddingDate));
    if (days < 0) continue;
    if (b.hallMaxTables > 0 && b.totalTables > b.hallMaxTables) {
      items.push({
        key: `over-capacity-${b.id}`,
        type: "HALL_OVER_CAPACITY",
        urgency: days <= 7 ? "critical" : "warning",
        title: `Vượt sức chứa sảnh: ${b.coupleDisplayName}`,
        detail: `${b.totalTables} bàn / tối đa ${b.hallMaxTables} — ${b.hallName} | ${fmtDate(toDate(b.weddingDate))}`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: days,
      });
    }
  }

  // ── Group 8 — Báo cáo & theo dõi kinh doanh ─────────────────────

  const prevMonthStr = `${prevMonthYear}-${String(prevMonth + 1).padStart(2, "0")}`;
  const curMonthStr  = `${currentYear}-${String(currentMonth + 1).padStart(2, "0")}`;
  const nextMonth    = currentMonth === 11 ? 0 : currentMonth + 1;
  const nextMonthYear = currentMonth === 11 ? currentYear + 1 : currentYear;

  // Vietnamese commercial holidays to watch for missed opportunities
  const COMMERCIAL_HOLIDAYS = [
    { month: 2,  day: 14, name: "Valentine (14/2)" },
    { month: 3,  day: 8,  name: "Quốc tế Phụ nữ (8/3)" },
    { month: 12, day: 25, name: "Giáng sinh (25/12)" },
    { month: 12, day: 31, name: "Đêm Tất niên (31/12)" },
  ];

  // ── #83 BOOKING_DECLINE — this month vs last month (–30%) ────────
  const thisMonthBkgCount = bookings.filter((b) => {
    if (b.status === "CANCELLED") return false;
    const d = toDate(b.weddingDate);
    return d.getMonth() === currentMonth && d.getFullYear() === currentYear;
  }).length;
  const lastMonthBkgCount = bookings.filter((b) => {
    if (b.status === "CANCELLED") return false;
    const d = toDate(b.weddingDate);
    return d.getMonth() === prevMonth && d.getFullYear() === prevMonthYear;
  }).length;
  if (lastMonthBkgCount >= 3 && thisMonthBkgCount < lastMonthBkgCount * 0.7) {
    const dropPct = Math.round((1 - thisMonthBkgCount / lastMonthBkgCount) * 100);
    items.push({
      key: "booking-decline",
      type: "BOOKING_DECLINE",
      urgency: dropPct >= 50 ? "critical" : "warning",
      title: `Tiệc tháng này giảm ${dropPct}% so với tháng trước`,
      detail: `Tháng ${currentMonth + 1}: ${thisMonthBkgCount} tiệc vs tháng ${prevMonth + 1}: ${lastMonthBkgCount} tiệc`,
      link: "/reports",
      daysUntil: 0,
    });
  }

  // ── #84 NO_COMPLETED_MID_MONTH — past 15th, no COMPLETED this month
  if (today.getDate() > 15) {
    const completedThisMonth = bookings.filter((b) => {
      if (b.status !== "COMPLETED") return false;
      const d = toDate(b.weddingDate);
      return d.getMonth() === currentMonth && d.getFullYear() === currentYear;
    }).length;
    if (completedThisMonth === 0) {
      items.push({
        key: "no-completed-mid",
        type: "NO_COMPLETED_MID_MONTH",
        urgency: "warning",
        title: `Giữa tháng ${currentMonth + 1} chưa có tiệc hoàn thành`,
        detail: `Kiểm tra các tiệc đã diễn ra và cập nhật trạng thái COMPLETED`,
        link: "/bookings",
        daysUntil: 0,
      });
    }
  }

  // ── #85 REVENUE_BELOW_TARGET — this-month payments < last-month * 50%
  const thisMonthPayments = allInvoices.reduce((sum, inv) => {
    return sum + inv.payments
      .filter((p) => p.paymentDate.startsWith(curMonthStr))
      .reduce((s, p) => s + p.amount, 0);
  }, 0);
  const lastMonthPayments = allInvoices.reduce((sum, inv) => {
    return sum + inv.payments
      .filter((p) => p.paymentDate.startsWith(prevMonthStr))
      .reduce((s, p) => s + p.amount, 0);
  }, 0);
  if (lastMonthPayments > 0 && thisMonthPayments < lastMonthPayments * 0.5) {
    const pct = Math.round((thisMonthPayments / lastMonthPayments) * 100);
    items.push({
      key: "revenue-low",
      type: "REVENUE_BELOW_TARGET",
      urgency: pct < 25 ? "critical" : "warning",
      title: `Doanh thu tháng ${currentMonth + 1} chỉ đạt ${pct}% tháng trước`,
      detail: `${formatCurrency(thisMonthPayments)} / ${formatCurrency(lastMonthPayments)}`,
      link: "/reports",
      daysUntil: 0,
    });
  }

  // ── #86 HIGH_CANCELLATION_RATE — > 10% bookings this month cancelled ─
  const curMonthAll = bookings.filter((b) => {
    const d = toDate(b.weddingDate);
    return d.getMonth() === currentMonth && d.getFullYear() === currentYear;
  });
  if (curMonthAll.length >= 5) {
    const cancelledCount = curMonthAll.filter((b) => b.status === "CANCELLED").length;
    const cancelRate = cancelledCount / curMonthAll.length;
    if (cancelRate > 0.1) {
      items.push({
        key: "high-cancel-rate",
        type: "HIGH_CANCELLATION_RATE",
        urgency: cancelRate > 0.25 ? "critical" : "warning",
        title: `Tỷ lệ hủy tháng ${currentMonth + 1}: ${Math.round(cancelRate * 100)}%`,
        detail: `${cancelledCount}/${curMonthAll.length} tiệc bị hủy — cần tìm nguyên nhân`,
        link: "/bookings",
        daysUntil: 0,
      });
    }
  }

  // ── #87 REPORT_OVERDUE — reminder to export last month's report ───
  if (today.getDate() <= 10) {
    items.push({
      key: "report-reminder",
      type: "REPORT_OVERDUE",
      urgency: "info",
      title: `Nhắc nhở: xuất báo cáo tháng ${prevMonth + 1}/${prevMonthYear}`,
      detail: `Đầu tháng — kiểm tra và lưu báo cáo tháng trước`,
      link: "/reports",
      daysUntil: 0,
    });
  }

  // ── #88 HALL_60_DAY_IDLE — no completed event in past 60 days ────
  for (const h of halls) {
    const hasRecentCompleted = bookings.some((b) => {
      if (b.hallId !== h.id || b.status !== "COMPLETED") return false;
      return daysFrom(toDate(b.weddingDate)) >= -60;
    });
    if (!hasRecentCompleted) {
      const lastCompleted = bookings
        .filter((b) => b.hallId === h.id && b.status === "COMPLETED")
        .sort((a, b) => b.weddingDate.localeCompare(a.weddingDate))[0];
      const idleDays = lastCompleted
        ? Math.abs(daysFrom(toDate(lastCompleted.weddingDate)))
        : 999;
      items.push({
        key: `hall-60-idle-${h.id}`,
        type: "HALL_60_DAY_IDLE",
        urgency: idleDays > 90 ? "critical" : "warning",
        title: `Sảnh kém hiệu quả (${idleDays > 90 ? "> 90" : "> 60"} ngày): ${h.name}`,
        detail: lastCompleted
          ? `Tiệc cuối: ${fmtDate(toDate(lastCompleted.weddingDate))} — ${idleDays} ngày trước`
          : `Chưa có tiệc hoàn thành nào`,
        link: `/bookings/new`,
        daysUntil: 0,
      });
    }
  }

  // ── #89 HOLIDAY_OPPORTUNITY — commercial holiday, no bookings near ─
  for (const h of COMMERCIAL_HOLIDAYS) {
    let holidayDate = new Date(currentYear, h.month - 1, h.day);
    let daysToHoliday = daysFrom(holidayDate);
    if (daysToHoliday < 0) {
      holidayDate = new Date(currentYear + 1, h.month - 1, h.day);
      daysToHoliday = daysFrom(holidayDate);
    }
    if (daysToHoliday < 0 || daysToHoliday > 60) continue;

    const nearBookings = bookings.filter((b) => {
      if (b.status === "CANCELLED") return false;
      const d = daysFrom(toDate(b.weddingDate));
      return Math.abs(d - daysToHoliday) <= 7;
    });
    if (nearBookings.length === 0) {
      items.push({
        key: `holiday-opp-${h.month}-${h.day}`,
        type: "HOLIDAY_OPPORTUNITY",
        urgency: daysToHoliday <= 14 ? "warning" : "info",
        title: `Cơ hội bị bỏ lỡ: ${h.name}`,
        detail: `${daysToHoliday} ngày nữa — chưa có booking nào trong vòng ±7 ngày`,
        link: "/bookings/new",
        daysUntil: daysToHoliday,
      });
    }
  }

  // ── #90 NEXT_MONTH_LOW — next month < 3 confirmed bookings ───────
  const nextMonthConfirmed = bookings.filter((b) => {
    if (b.status !== "CONFIRMED") return false;
    const d = toDate(b.weddingDate);
    return d.getMonth() === nextMonth && d.getFullYear() === nextMonthYear;
  }).length;
  if (nextMonthConfirmed < 3) {
    items.push({
      key: "next-month-low",
      type: "NEXT_MONTH_LOW",
      urgency: nextMonthConfirmed === 0 ? "warning" : "info",
      title: `Tháng ${nextMonth + 1}/${nextMonthYear} chỉ có ${nextMonthConfirmed} tiệc đã xác nhận`,
      detail: `Cần chủ động tìm khách hàng mới`,
      link: "/bookings/new",
      daysUntil: 0,
    });
  }

  // ── Group 9 — Quản trị hệ thống & cài đặt ───────────────────────

  const sixMonthsAgo = new Date(today);
  sixMonthsAgo.setMonth(sixMonthsAgo.getMonth() - 6);

  // ── #91 USER_NO_STAFFTYPE — active STAFF without staffType ────────
  for (const u of users) {
    if (!u.isActive || u.role !== "STAFF") continue;
    if (!u.staffType) {
      items.push({
        key: `no-stafftype-${u.id}`,
        type: "USER_NO_STAFFTYPE",
        urgency: "warning",
        title: `Nhân viên chưa phân loại: ${u.fullName}`,
        detail: `Chưa được gán loại nhân viên (phục vụ / runner / lễ tân...)`,
        link: `/settings/users`,
        daysUntil: 0,
      });
    }
  }

  // ── #92 INACTIVE_STAFF_ASSIGNED — inactive user in upcoming booking ─
  for (const b of bookings) {
    if (b.status === "CANCELLED") continue;
    const days = daysFrom(toDate(b.weddingDate));
    if (days < 0) continue;
    const inactiveNames = bkgStaffIds(b)
      .map((id) => userMap.get(id))
      .filter((u): u is UserResponse => !!u && !u.isActive)
      .map((u) => u.fullName);
    if (inactiveNames.length > 0) {
      items.push({
        key: `inactive-assigned-${b.id}`,
        type: "INACTIVE_STAFF_ASSIGNED",
        urgency: days <= 7 ? "critical" : "warning",
        title: `NV vô hiệu hóa gắn vào tiệc: ${b.coupleDisplayName}`,
        detail: `${inactiveNames.join(", ")} — ${fmtDate(toDate(b.weddingDate))}`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: days,
      });
    }
  }

  // ── #93 PENALTY_NOT_CONFIGURED ────────────────────────────────────
  if (penaltySettings && (!penaltySettings.penaltyEnabled || penaltySettings.penaltyRate === 0)) {
    items.push({
      key: "penalty-not-configured",
      type: "PENALTY_NOT_CONFIGURED",
      urgency: "warning",
      title: penaltySettings.penaltyEnabled
        ? "Mức phạt trễ thanh toán đang = 0%"
        : "Chức năng phạt trễ chưa được bật",
      detail: "Vào Cài đặt → Quy định để cấu hình",
      link: "/settings",
      daysUntil: 0,
    });
  }

  // ── #94 HALL_TYPE_NO_HALLS — hall type with zero halls ────────────
  for (const ht of hallTypes) {
    if (ht.hallCount === 0) {
      items.push({
        key: `halltype-empty-${ht.id}`,
        type: "HALL_TYPE_NO_HALLS",
        urgency: "info",
        title: `Loại sảnh chưa có sảnh: ${ht.name}`,
        detail: `Không có sảnh nào thuộc loại này — có thể xóa hoặc thêm sảnh`,
        link: `/catalog/hall-types`,
        daysUntil: 0,
      });
    }
  }

  // ── #95 PRICE_STALE — food/service not updated > 6 months ─────────
  const staleFoods = activeFoods.filter((f) => new Date(f.updatedAt) < sixMonthsAgo);
  if (staleFoods.length > 0) {
    items.push({
      key: "food-price-stale",
      type: "PRICE_STALE",
      urgency: "info",
      title: `${staleFoods.length} món ăn chưa cập nhật giá > 6 tháng`,
      detail: staleFoods.slice(0, 3).map((f) => f.name).join(", ") + (staleFoods.length > 3 ? "..." : ""),
      link: `/catalog/foods`,
      daysUntil: 0,
    });
  }
  const staleSvcs = activeServices.filter((s) => new Date(s.updatedAt) < sixMonthsAgo);
  if (staleSvcs.length > 0) {
    items.push({
      key: "service-price-stale",
      type: "PRICE_STALE",
      urgency: "info",
      title: `${staleSvcs.length} dịch vụ chưa cập nhật giá > 6 tháng`,
      detail: staleSvcs.slice(0, 3).map((s) => s.name).join(", ") + (staleSvcs.length > 3 ? "..." : ""),
      link: `/catalog/services`,
      daysUntil: 0,
    });
  }

  // ── #96 ANOMALOUS_DATA — negative/invalid values ──────────────────
  for (const b of bookings) {
    if (b.status === "CANCELLED") continue;
    const anomalies: string[] = [];
    if (b.tableCount < 0) anomalies.push("số bàn âm");
    if (b.tablePrice < 0) anomalies.push("giá bàn âm");
    if (b.totalAmount < 0) anomalies.push("tổng tiền âm");
    if (b.depositAmount < 0) anomalies.push("tiền cọc âm");
    if (b.remainingAmount < 0) anomalies.push("còn nợ âm");
    if (anomalies.length > 0) {
      items.push({
        key: `anomaly-bkg-${b.id}`,
        type: "ANOMALOUS_DATA",
        urgency: "critical",
        title: `Dữ liệu lỗi: ${b.coupleDisplayName}`,
        detail: anomalies.join(", ") + ` — ${b.hallName} | ${fmtDate(toDate(b.weddingDate))}`,
        link: `/bookings/${b.id}/edit`,
        daysUntil: Math.max(daysFrom(toDate(b.weddingDate)), 0),
      });
    }
  }
  for (const inv of allInvoices) {
    const anomalies: string[] = [];
    if (inv.totalAmount < 0) anomalies.push("tổng HĐ âm");
    if (inv.penaltyAmount < 0) anomalies.push("tiền phạt âm");
    if (inv.remainingAmount < 0 && inv.status !== "PAID") anomalies.push("còn nợ âm");
    if (anomalies.length > 0) {
      const couple = `${inv.groomName} & ${inv.brideName}`;
      items.push({
        key: `anomaly-inv-${inv.id}`,
        type: "ANOMALOUS_DATA",
        urgency: "critical",
        title: `Hóa đơn lỗi: ${couple}`,
        detail: anomalies.join(", ") + ` — ${inv.invoiceCode}`,
        link: `/invoices/${inv.id}`,
        daysUntil: 0,
      });
    }
  }

  // ── Group 10 — Chăm sóc khách hàng ─────────────────────────────

  // #97 BIRTHDAY_NEAR_WEDDING — notes mention birthday near wedding date
  for (const b of bookings) {
    if (b.status === "CANCELLED") continue;
    const days = daysFrom(toDate(b.weddingDate));
    if (days < 0 || days > 60) continue;
    const notes = (b.notes ?? "").toLowerCase();
    if (notes.includes("sinh nhật") || notes.includes("birthday")) {
      items.push({
        key: `bday-wedding-${b.id}`,
        type: "BIRTHDAY_NEAR_WEDDING",
        urgency: "info",
        title: `Sinh nhật gần ngày cưới: ${b.coupleDisplayName}`,
        detail: `Ngày cưới: ${fmtDate(toDate(b.weddingDate))} | ${b.hallName}`,
        link: `/bookings/${b.id}`,
        daysUntil: days,
      });
    }
  }

  // #98 RETURNING_CUSTOMER — same phone appears in 2+ non-cancelled bookings
  {
    const phoneMap = new Map<string, BookingResponse[]>();
    for (const b of bookings) {
      if (b.status === "CANCELLED") continue;
      if (!b.phone) continue;
      const arr = phoneMap.get(b.phone) ?? [];
      arr.push(b);
      phoneMap.set(b.phone, arr);
    }
    for (const [phone, bList] of phoneMap) {
      if (bList.length < 2) continue;
      const latest = bList.reduce((a, c) =>
        daysFrom(toDate(a.weddingDate)) < daysFrom(toDate(c.weddingDate)) ? a : c
      );
      items.push({
        key: `returning-${phone}`,
        type: "RETURNING_CUSTOMER",
        urgency: "info",
        title: `Khách thân thiết: ${latest.coupleDisplayName}`,
        detail: `SĐT ${phone} — ${bList.length} lần đặt tiệc`,
        link: `/bookings/${latest.id}`,
        daysUntil: Math.max(0, daysFrom(toDate(latest.weddingDate))),
      });
    }
  }

  // #99 RECENT_COMPLETED — COMPLETED booking 0–7 days ago (send thank-you)
  for (const b of bookings) {
    if (b.status !== "COMPLETED") continue;
    const days = daysFrom(toDate(b.weddingDate)); // negative = past
    if (days >= -7 && days <= 0) {
      items.push({
        key: `recent-done-${b.id}`,
        type: "RECENT_COMPLETED",
        urgency: "info",
        title: `Vừa tổ chức: ${b.coupleDisplayName}`,
        detail: `Ngày cưới: ${fmtDate(toDate(b.weddingDate))} | ${b.hallName} — gửi lời cảm ơn`,
        link: `/bookings/${b.id}`,
        daysUntil: 0,
      });
    }
  }

  // #100 DEPOSIT_NO_MENU — PENDING + deposit > 0 + 30 days since created + no foods
  for (const b of bookings) {
    if (b.status !== "PENDING") continue;
    if (b.depositAmount <= 0) continue;
    if ((b.foods ?? []).length > 0) continue;
    const daysSinceCreated = -daysFrom(toDate(b.createdAt.split("T")[0]));
    if (daysSinceCreated <= 30) continue;
    items.push({
      key: `deposit-no-menu-${b.id}`,
      type: "DEPOSIT_NO_MENU",
      urgency: "warning",
      title: `Đã cọc nhưng chưa chọn thực đơn: ${b.coupleDisplayName}`,
      detail: `Đặt cọc ${formatCurrency(b.depositAmount)} — ${daysSinceCreated} ngày chưa có menu | ${b.hallName}`,
      link: `/bookings/${b.id}`,
      daysUntil: Math.max(0, daysFrom(toDate(b.weddingDate))),
    });
  }

  // ── Sort: critical → warning → info, then soonest date ──────────

  const urgencyOrder: Record<Urgency, number> = { critical: 0, warning: 1, info: 2 };
  return items.sort((a, b) => {
    const ud = urgencyOrder[a.urgency] - urgencyOrder[b.urgency];
    return ud !== 0 ? ud : a.daysUntil - b.daysUntil;
  });
}

// ── Stat card ───────────────────────────────────────────────────────

interface StatCardProps {
  title: string;
  value: string;
  subtitle?: string;
  icon: React.ReactNode;
  iconBg: string;
}

function StatCard({ title, value, subtitle, icon, iconBg }: StatCardProps) {
  return (
    <Card>
      <CardContent className="p-5">
        <div className="flex items-start justify-between">
          <div className="min-w-0 flex-1">
            <p className="text-sm text-gray-500">{title}</p>
            <p className="mt-1 text-2xl font-bold text-gray-900">{value}</p>
            {subtitle && (
              <p className="mt-1 text-xs text-gray-400">{subtitle}</p>
            )}
          </div>
          <div
            className={cn(
              "flex h-10 w-10 shrink-0 items-center justify-center rounded-lg",
              iconBg
            )}
          >
            {icon}
          </div>
        </div>
      </CardContent>
    </Card>
  );
}

// ── Status helpers ──────────────────────────────────────────────────

const bookingStatusStyles: Record<BookingStatus, string> = {
  PENDING: "bg-yellow-100 text-yellow-700",
  CONFIRMED: "bg-blue-100 text-blue-700",
  COMPLETED: "bg-green-100 text-green-700",
  CANCELLED: "bg-gray-100 text-gray-500",
};

const invoiceStatusStyles: Record<InvoiceStatus, string> = {
  UNPAID: "bg-red-100 text-red-700",
  PARTIAL: "bg-yellow-100 text-yellow-700",
  PAID: "bg-green-100 text-green-700",
};

// ── Page ────────────────────────────────────────────────────────────

export default function DashboardPage() {
  const { user, hasRole } = useAuth();

  const revenueQuery = useQuery({
    queryKey: ["dashboard", "revenue"],
    queryFn: getCurrentMonthRevenue,
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const bookingsQuery = useQuery({
    queryKey: ["dashboard", "bookings"],
    queryFn: () => searchBookings(undefined, 0, 5),
  });

  const invoicesQuery = useQuery({
    queryKey: ["dashboard", "invoices"],
    queryFn: () => searchInvoices({ status: "UNPAID", page: 0, size: 5 }),
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const hallsQuery = useQuery({
    queryKey: ["dashboard", "halls"],
    queryFn: getActiveHalls,
  });

  // ── To-do queries (next 30 days) ──────────────────────────────────
  const todoBookingsQuery = useQuery({
    queryKey: ["dashboard", "todo-bookings"],
    queryFn: () => searchBookings(undefined, 0, 500),
  });

  const todoUnpaidQuery = useQuery({
    queryKey: ["dashboard", "todo-invoices-unpaid"],
    queryFn: () => searchInvoices({ status: "UNPAID", page: 0, size: 100 }),
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const todoPartialQuery = useQuery({
    queryKey: ["dashboard", "todo-invoices-partial"],
    queryFn: () => searchInvoices({ status: "PARTIAL", page: 0, size: 100 }),
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const todoAllInvoicesQuery = useQuery({
    queryKey: ["dashboard", "todo-invoices-all"],
    queryFn: getAllInvoices,
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const todoActiveFoodsQuery = useQuery({
    queryKey: ["dashboard", "todo-active-foods"],
    queryFn: getActiveFoods,
  });

  const todoActiveServicesQuery = useQuery({
    queryKey: ["dashboard", "todo-active-services"],
    queryFn: getActiveServices,
  });

  const todoUsersQuery = useQuery({
    queryKey: ["dashboard", "todo-users"],
    queryFn: getAllUsers,
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const todoPenaltyQuery = useQuery({
    queryKey: ["dashboard", "todo-penalty"],
    queryFn: getPenaltySettings,
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const todoHallTypesQuery = useQuery({
    queryKey: ["dashboard", "todo-hall-types"],
    queryFn: getActiveHallTypes,
    enabled: hasRole(["ADMIN", "MANAGER"]),
  });

  const todoItems = useMemo(
    () =>
      computeTodoItems(
        todoBookingsQuery.data?.content ?? [],
        [
          ...(todoUnpaidQuery.data?.content ?? []),
          ...(todoPartialQuery.data?.content ?? []),
        ],
        hallsQuery.data ?? [],
        todoAllInvoicesQuery.data ?? [],
        todoActiveFoodsQuery.data ?? [],
        todoActiveServicesQuery.data ?? [],
        todoUsersQuery.data ?? [],
        todoPenaltyQuery.data ?? null,
        todoHallTypesQuery.data ?? [],
      ),
    [
      todoBookingsQuery.data,
      todoUnpaidQuery.data,
      todoPartialQuery.data,
      hallsQuery.data,
      todoAllInvoicesQuery.data,
      todoActiveFoodsQuery.data,
      todoActiveServicesQuery.data,
      todoUsersQuery.data,
      todoPenaltyQuery.data,
      todoHallTypesQuery.data,
    ]
  );

  const revenue = revenueQuery.data;
  const bookings = bookingsQuery.data;
  const unpaidInvoices = invoicesQuery.data;
  const halls = hallsQuery.data;

  const isError =
    bookingsQuery.isError ||
    (hasRole(["ADMIN", "MANAGER"]) && revenueQuery.isError);

  const now = new Date();
  const greeting =
    now.getHours() < 12
      ? "Chào buổi sáng"
      : now.getHours() < 18
        ? "Chào buổi chiều"
        : "Chào buổi tối";

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-2xl font-bold text-gray-900">
          {greeting}, {user?.fullName || user?.username}!
        </h1>
        <p className="mt-1 text-sm text-gray-500">
          Tổng quan hoạt động kinh doanh của bạn.
        </p>
      </div>

      {/* Error banner */}
      {isError && (
        <div className="flex items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0" />
          Không thể tải một số dữ liệu. Vui lòng thử lại sau.
        </div>
      )}

      {/* GoatAI Insights Widget */}
      {hasRole(["ADMIN", "MANAGER"]) && <GoatAIInsightsWidget />}

      {/* Stat cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard
          title="Tiệc trong tháng"
          value={
            revenue ? String(revenue.totalWeddingCount) : bookings ? String(bookings.totalElements) : "--"
          }
          subtitle={revenue?.reportMonthDisplay}
          icon={<CalendarHeart className="h-5 w-5 text-rose-600" />}
          iconBg="bg-rose-50"
        />

        {hasRole(["ADMIN", "MANAGER"]) ? (
          <StatCard
            title="Doanh thu tháng"
            value={revenue ? formatCurrency(revenue.monthlyTotal) : "--"}
            subtitle={
              revenue && revenue.totalWeddingCount > 0
                ? `TB ${formatCurrency(revenue.averageRevenuePerWedding)}/tiệc`
                : undefined
            }
            icon={<TrendingUp className="h-5 w-5 text-emerald-600" />}
            iconBg="bg-emerald-50"
          />
        ) : (
          <StatCard
            title="Tổng đặt tiệc"
            value={bookings ? String(bookings.totalElements) : "--"}
            icon={<TrendingUp className="h-5 w-5 text-emerald-600" />}
            iconBg="bg-emerald-50"
          />
        )}

        <StatCard
          title="Chưa thanh toán"
          value={
            unpaidInvoices ? String(unpaidInvoices.totalElements) : hasRole(["ADMIN", "MANAGER"]) ? "--" : "N/A"
          }
          subtitle={hasRole(["ADMIN", "MANAGER"]) ? "hóa đơn" : undefined}
          icon={<Receipt className="h-5 w-5 text-amber-600" />}
          iconBg="bg-amber-50"
        />

        <StatCard
          title="Sảnh hoạt động"
          value={halls ? String(halls.length) : "--"}
          subtitle="sảnh tiệc"
          icon={<Building2 className="h-5 w-5 text-blue-600" />}
          iconBg="bg-blue-50"
        />
      </div>

      {/* Main content grid */}
      <div className="grid gap-6 lg:grid-cols-2">
        {/* Recent bookings */}
        <Card>
          <CardHeader className="flex flex-row items-center justify-between pb-3">
            <CardTitle className="text-base">Đặt tiệc gần đây</CardTitle>
            <Link href="/bookings">
              <Button variant="ghost" size="sm" className="gap-1 text-xs">
                Xem tất cả <ArrowRight className="h-3.5 w-3.5" />
              </Button>
            </Link>
          </CardHeader>
          <CardContent>
            {bookingsQuery.isLoading ? (
              <SkeletonRows count={4} />
            ) : bookings && bookings.content.length > 0 ? (
              <div className="space-y-3">
                {bookings.content.map((b) => (
                  <Link
                    key={b.id}
                    href={`/bookings/${b.id}`}
                    className="flex items-center justify-between rounded-lg border border-gray-100 px-4 py-3 transition-colors hover:bg-gray-50"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium text-gray-900">
                        {b.coupleDisplayName}
                      </p>
                      <p className="text-xs text-gray-500">
                        {b.hallName} &middot; {b.weddingDateTimeDisplay}
                      </p>
                    </div>
                    <Badge
                      className={cn(
                        "shrink-0 ml-3",
                        bookingStatusStyles[b.status]
                      )}
                    >
                      {b.statusDisplayName}
                    </Badge>
                  </Link>
                ))}
              </div>
            ) : (
              <p className="py-6 text-center text-sm text-gray-400">
                Chưa có đặt tiệc nào.
              </p>
            )}
          </CardContent>
        </Card>

        {/* Unpaid invoices (ADMIN/MANAGER only) */}
        {hasRole(["ADMIN", "MANAGER"]) ? (
          <Card>
            <CardHeader className="flex flex-row items-center justify-between pb-3">
              <CardTitle className="text-base">
                Hóa đơn chưa thanh toán
              </CardTitle>
              <Link href="/invoices">
                <Button variant="ghost" size="sm" className="gap-1 text-xs">
                  Xem tất cả <ArrowRight className="h-3.5 w-3.5" />
                </Button>
              </Link>
            </CardHeader>
            <CardContent>
              {invoicesQuery.isLoading ? (
                <SkeletonRows count={4} />
              ) : unpaidInvoices && unpaidInvoices.content.length > 0 ? (
                <div className="space-y-3">
                  {unpaidInvoices.content.map((inv) => (
                    <Link
                      key={inv.id}
                      href={`/invoices/${inv.id}`}
                      className="flex items-center justify-between rounded-lg border border-gray-100 px-4 py-3 transition-colors hover:bg-gray-50"
                    >
                      <div className="min-w-0">
                        <p className="truncate text-sm font-medium text-gray-900">
                          {inv.invoiceCode}
                        </p>
                        <p className="text-xs text-gray-500">
                          {inv.groomName} &amp; {inv.brideName} &middot;{" "}
                          {formatDate(inv.weddingDate)}
                        </p>
                      </div>
                      <div className="shrink-0 ml-3 text-right">
                        <p className="text-sm font-semibold text-gray-900">
                          {formatCurrency(inv.remainingAmount)}
                        </p>
                        <Badge
                          className={cn(
                            "mt-0.5",
                            invoiceStatusStyles[inv.status]
                          )}
                        >
                          {inv.statusDisplayName}
                        </Badge>
                      </div>
                    </Link>
                  ))}
                </div>
              ) : (
                <p className="py-6 text-center text-sm text-gray-400">
                  Không có hóa đơn nào cần thanh toán.
                </p>
              )}
            </CardContent>
          </Card>
        ) : (
          /* Quick actions for STAFF */
          <Card>
            <CardHeader className="pb-3">
              <CardTitle className="text-base">Thao tác nhanh</CardTitle>
            </CardHeader>
            <CardContent className="grid gap-3 sm:grid-cols-2">
              <Link href="/bookings/new">
                <Button
                  variant="outline"
                  className="w-full justify-start gap-2"
                >
                  <CalendarHeart className="h-4 w-4 text-rose-500" />
                  Tạo đặt tiệc mới
                </Button>
              </Link>
              <Link href="/bookings">
                <Button
                  variant="outline"
                  className="w-full justify-start gap-2"
                >
                  <Receipt className="h-4 w-4 text-amber-500" />
                  Tra cứu đặt tiệc
                </Button>
              </Link>
              <Link href="/halls">
                <Button
                  variant="outline"
                  className="w-full justify-start gap-2"
                >
                  <Building2 className="h-4 w-4 text-blue-500" />
                  Xem danh sách sảnh
                </Button>
              </Link>
              <Link href="/foods">
                <Button
                  variant="outline"
                  className="w-full justify-start gap-2"
                >
                  <TrendingUp className="h-4 w-4 text-emerald-500" />
                  Xem thực đơn
                </Button>
              </Link>
            </CardContent>
          </Card>
        )}
      </div>

      {/* ── To-do list ─────────────────────────────────────────── */}
      <TodoCard
        items={todoItems}
        isLoading={todoBookingsQuery.isLoading}
      />
    </div>
  );
}

// ── To-do card component ─────────────────────────────────────────────

function TodoCard({
  items,
  isLoading,
}: {
  items: TodoItem[];
  isLoading: boolean;
}) {
  const [showAll, setShowAll] = useState(false);
  const displayed = showAll ? items : items.slice(0, 6);
  const criticalCount = items.filter((i) => i.urgency === "critical").length;

  return (
    <Card>
      <CardHeader className="flex flex-row items-center justify-between pb-3">
        <div className="flex items-center gap-2">
          <ClipboardList className="h-4 w-4 text-gray-500" />
          <CardTitle className="text-base">Việc cần làm</CardTitle>
          {criticalCount > 0 && (
            <span className="flex h-5 min-w-5 items-center justify-center rounded-full bg-red-500 px-1.5 text-[10px] font-bold text-white">
              {criticalCount}
            </span>
          )}
        </div>
        {items.length > 6 && (
          <button
            onClick={() => setShowAll((s) => !s)}
            className="text-xs text-gray-500 hover:text-gray-800 hover:underline"
          >
            {showAll ? "Thu gọn" : `Xem thêm ${items.length - 6} việc`}
          </button>
        )}
      </CardHeader>

      <CardContent>
        {isLoading ? (
          <SkeletonRows count={3} />
        ) : items.length === 0 ? (
          <div className="flex flex-col items-center py-8 text-center">
            <CheckCircle2 className="mb-2 h-10 w-10 text-green-400" />
            <p className="text-sm font-medium text-gray-600">
              Không có việc gì cần làm
            </p>
            <p className="text-xs text-gray-400 mt-0.5">
              Mọi tiệc trong 30 ngày tới đều ổn ✓
            </p>
          </div>
        ) : (
          <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
            {displayed.map((item) => {
              const u = URGENCY_STYLE[item.urgency];
              const meta = TODO_TYPE_META[item.type];
              return (
                <Link
                  key={item.key}
                  href={item.link}
                  className={cn(
                    "flex items-start gap-2.5 rounded-lg border border-l-4 border-gray-100 px-3 py-2.5 transition-colors hover:bg-gray-50",
                    u.border
                  )}
                >
                  {/* Colored dot */}
                  <span
                    className={cn(
                      "mt-1 h-2 w-2 shrink-0 rounded-full",
                      u.dot
                    )}
                  />

                  {/* Text */}
                  <div className="min-w-0 flex-1 space-y-0.5">
                    <p className="truncate text-sm font-medium text-gray-900 leading-snug">
                      {item.title}
                    </p>
                    <p className="truncate text-xs text-gray-500">
                      {item.detail}
                    </p>
                    {/* Type label */}
                    <span
                      className={cn(
                        "inline-flex items-center gap-1 text-[10px] font-medium px-1.5 py-0.5 rounded-full",
                        u.badge
                      )}
                    >
                      {meta.icon}
                      {meta.label}
                    </span>
                  </div>

                  {/* Countdown */}
                  <div className="shrink-0 text-right">
                    <span
                      className={cn(
                        "text-[11px] font-bold tabular-nums px-1.5 py-0.5 rounded",
                        u.badge
                      )}
                    >
                      {item.daysUntil === 0 ? "Hôm nay!" : `D-${item.daysUntil}`}
                    </span>
                    <ArrowRight className="h-3 w-3 text-gray-300 mt-1 ml-auto" />
                  </div>
                </Link>
              );
            })}
          </div>
        )}
      </CardContent>
    </Card>
  );
}

// ── Skeleton loader ─────────────────────────────────────────────────

function SkeletonRows({ count }: { count: number }) {
  return (
    <div className="space-y-3">
      {Array.from({ length: count }).map((_, i) => (
        <div
          key={i}
          className="flex items-center justify-between rounded-lg border border-gray-100 px-4 py-3"
        >
          <div className="space-y-2">
            <div className="h-4 w-36 animate-pulse rounded bg-gray-200" />
            <div className="h-3 w-48 animate-pulse rounded bg-gray-100" />
          </div>
          <div className="h-5 w-20 animate-pulse rounded-full bg-gray-200" />
        </div>
      ))}
    </div>
  );
}
