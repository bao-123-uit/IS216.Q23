import { Users } from "lucide-react";

export default function StaffReportPage() {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-gray-900">Hiệu suất nhân viên</h1>
        <p className="mt-1 text-sm text-gray-500">
          Thống kê tư vấn, tỷ lệ chuyển đổi và doanh thu quản lý theo từng nhân viên.
        </p>
      </div>

      <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-gray-300 bg-white py-24 text-center">
        <Users className="mb-4 h-12 w-12 text-gray-300" />
        <p className="text-sm font-medium text-gray-500">Chưa có dữ liệu</p>
        <p className="mt-1 text-xs text-gray-400">Báo cáo hiệu suất nhân viên đang được phát triển.</p>
      </div>
    </div>
  );
}
