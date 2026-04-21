import type { Metadata } from "next";
import Link from "next/link";
import { siteConfig } from "@/config/site";

export const metadata: Metadata = {
  title: {
    default: `Đăng nhập | ${siteConfig.name}`,
    template: `%s | ${siteConfig.name}`,
  },
  description: "Đăng nhập vào hệ thống quản lý tiệc cưới GoatWeddings",
};

export default function AuthLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <div className="flex min-h-screen">
      {/* Left panel - Branding */}
      <div className="hidden lg:flex lg:w-1/2 flex-col justify-between bg-gradient-to-br from-rose-600 to-pink-700 p-10 text-white">
        <div>
          <Link href="/" className="text-2xl font-bold tracking-tight">
            {siteConfig.name}
          </Link>
        </div>

        <div className="space-y-6">
          <div className="rounded-2xl overflow-hidden shadow-2xl w-full">
            <video
              src="https://res.cloudinary.com/ddaryoz5b/video/upload/v1775496452/T%E1%BA%A1o_Video_Chuy%E1%BB%83n_%C4%90%E1%BB%99ng_T%E1%BB%89_L%E1%BB%87__auyecq.mp4"
              autoPlay
              loop
              muted
              playsInline
              className="w-full h-auto object-cover"
            />
          </div>
          <div>
            <h1 className="text-4xl font-bold leading-tight">
              Hệ thống Quản lý
              <br />
              Tiệc Cưới
            </h1>
            <p className="mt-3 text-lg text-white/80 max-w-md">
              Quản lý sảnh tiệc, đặt tiệc, hóa đơn và báo cáo doanh thu một
              cách chuyên nghiệp và hiệu quả.
            </p>
          </div>
        </div>

        <p className="text-sm text-white/60">
          &copy; {new Date().getFullYear()} {siteConfig.name}. All rights
          reserved.
        </p>
      </div>

      {/* Right panel - Auth form */}
      <div className="flex w-full lg:w-1/2 flex-col items-center justify-center px-6 py-12">
        <div className="lg:hidden mb-8 text-center">
          <Link
            href="/"
            className="text-2xl font-bold tracking-tight text-rose-600"
          >
            {siteConfig.name}
          </Link>
          <p className="mt-1 text-sm text-gray-500">
            Hệ thống Quản lý Tiệc Cưới
          </p>
        </div>

        <div className="w-full max-w-md">{children}</div>
      </div>
    </div>
  );
}
