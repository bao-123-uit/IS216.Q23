import type { MetadataRoute } from "next";

const BASE_URL = process.env.NEXT_PUBLIC_APP_URL || "http://localhost:3000";

export default function sitemap(): MetadataRoute.Sitemap {
  const now = new Date();

  // Public / auth pages
  const staticRoutes: MetadataRoute.Sitemap = [
    {
      url: BASE_URL,
      lastModified: now,
      changeFrequency: "monthly",
      priority: 1,
    },
    {
      url: `${BASE_URL}/login`,
      lastModified: now,
      changeFrequency: "monthly",
      priority: 0.5,
    },
  ];

  // Dashboard pages (crawlable for SEO preview — auth still required)
  const dashboardRoutes = [
    { path: "/dashboard", priority: 0.9, freq: "daily" as const },
    { path: "/halls", priority: 0.8, freq: "weekly" as const },
    { path: "/foods", priority: 0.8, freq: "weekly" as const },
    { path: "/services", priority: 0.8, freq: "weekly" as const },
    { path: "/bookings", priority: 0.9, freq: "daily" as const },
    { path: "/invoices", priority: 0.9, freq: "daily" as const },
    { path: "/reports", priority: 0.7, freq: "monthly" as const },
    { path: "/users", priority: 0.5, freq: "monthly" as const },
    { path: "/settings/hall-types", priority: 0.5, freq: "monthly" as const },
    { path: "/settings/regulations", priority: 0.5, freq: "monthly" as const },
  ];

  const appRoutes: MetadataRoute.Sitemap = dashboardRoutes.map((route) => ({
    url: `${BASE_URL}${route.path}`,
    lastModified: now,
    changeFrequency: route.freq,
    priority: route.priority,
  }));

  return [...staticRoutes, ...appRoutes];
}
