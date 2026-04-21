"use client";

export default function Error({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center gap-4">
      <h2 className="text-xl font-semibold text-gray-900">Đã xảy ra lỗi</h2>
      <p className="text-sm text-gray-500">
        {error.message || "Lỗi không xác định."}
      </p>
      <button
        onClick={reset}
        className="rounded-md bg-rose-600 px-4 py-2 text-sm text-white hover:bg-rose-700"
      >
        Thử lại
      </button>
    </div>
  );
}
