import type { Metadata } from "next";

export const siteConfig = {
  name: "GoatWeddings",
  description:
    "Hệ thống quản lý tiệc cưới chuyên nghiệp - Quản lý sảnh, đặt tiệc, hóa đơn và báo cáo doanh thu.",
  url: "https://goatweddings.com",
  ogImage: "/og-image.png",
  locale: "vi_VN",
  keywords: [
    "quản lý tiệc cưới",
    "đặt tiệc cưới",
    "wedding management",
    "quản lý sảnh tiệc",
    "hóa đơn tiệc cưới",
    "GoatWeddings",
  ],
} as const;

export const defaultMetadata: Metadata = {
  title: {
    default: siteConfig.name,
    template: `%s | ${siteConfig.name}`,
  },
  description: siteConfig.description,
  keywords: [...siteConfig.keywords],
  authors: [{ name: "GoatWeddings Team" }],
  openGraph: {
    type: "website",
    locale: siteConfig.locale,
    url: siteConfig.url,
    siteName: siteConfig.name,
    title: siteConfig.name,
    description: siteConfig.description,
    images: [
      {
        url: siteConfig.ogImage,
        width: 1200,
        height: 630,
        alt: siteConfig.name,
      },
    ],
  },
  robots: {
    index: true,
    follow: true,
    googleBot: {
      index: true,
      follow: true,
      "max-image-preview": "large",
      "max-snippet": -1,
      "max-video-preview": -1,
    },
  },
  icons: {
    icon: "/favicon.ico",
    apple: "/apple-touch-icon.png",
  },
};
