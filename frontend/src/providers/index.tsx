"use client";

import QueryProvider from "./query-provider";
import AuthProvider from "./auth-provider";
import ToastProvider from "./toast-provider";

export default function Providers({ children }: { children: React.ReactNode }) {
  return (
    <QueryProvider>
      <AuthProvider>
        {children}
      </AuthProvider>
      <ToastProvider />
    </QueryProvider>
  );
}
