"use client";

import {
  useState,
  useRef,
  useEffect,
  useCallback,
  type KeyboardEvent,
} from "react";
import { useMutation } from "@tanstack/react-query";
import Link from "next/link";
import {
  X,
  Minus,
  Trash2,
  RefreshCw,
  Send,
  Bot,
  Star,
  Sparkles,
  ChevronRight,
  ChevronLeft,
  Printer,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { formatCurrency } from "@/lib/formatters";
import { sendGoatAIChat } from "@/lib/api/ai";
import type {
  AIChatMessage,
  AIChatContext,
  AISuggestionCard,
  FoodResponse,
  WeddingServiceResponse,
  HallResponse,
} from "@/types";

// ── Types ──────────────────────────────────────────────────────────────

export interface GoatAISidebarProps {
  isOpen: boolean;
  onClose: () => void;
  context: AIChatContext;
  foods: FoodResponse[];
  services: WeddingServiceResponse[];
  halls: HallResponse[];
  onAddFood: (food: FoodResponse) => void;
  onAddService: (service: WeddingServiceResponse) => void;
  onSelectHall: (hallId: string) => void;
}

// ── Constants ──────────────────────────────────────────────────────────

const DEFAULT_WIDTH = 380;
const MIN_WIDTH = 300;
const MAX_WIDTH = 600;

const WELCOME_MESSAGE: AIChatMessage = {
  role: "assistant",
  content:
    "Xin chào! Tôi là **GoatAI**, trợ lý tư vấn đặt tiệc cưới.\n\nTôi có thể giúp bạn:\n- Gợi ý **sảnh tiệc** phù hợp\n- Tư vấn **thực đơn** theo ngân sách\n- Đề xuất **dịch vụ** thêm\n- Kiểm tra **ngày trống** và cảnh báo rủi ro\n\nHãy hỏi tôi bất cứ điều gì!",
  timestamp: new Date().toISOString(),
};

// ── Helpers ────────────────────────────────────────────────────────────

function formatTime(iso: string): string {
  return new Date(iso).toLocaleTimeString("vi-VN", {
    hour: "2-digit",
    minute: "2-digit",
  });
}

function formatDateLabel(iso: string): string {
  const d = new Date(iso);
  const today = new Date();
  if (d.toDateString() === today.toDateString()) return "Hôm nay";
  return d.toLocaleDateString("vi-VN");
}

/** Simple markdown → HTML: bold, italic, bullet lines */
function renderMarkdown(text: string): string {
  return text
    .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
    .replace(/\*(.+?)\*/g, "<em>$1</em>")
    .replace(/^- (.+)$/gm, "<li>$1</li>")
    .replace(/(<li>.*<\/li>)/gs, "<ul class='list-disc pl-4 space-y-0.5'>$1</ul>")
    .replace(/\n/g, "<br/>");
}

/** Detect if an AI message looks like a contract draft */
function isContractMessage(content: string): boolean {
  const keywords = ["hợp đồng", "Tên chú rể", "Tên cô dâu", "Ngày cưới", "Tổng tiền", "Đặt cọc"];
  return keywords.filter((k) => content.includes(k)).length >= 2;
}

/** Open a new window with formatted contract HTML and trigger print dialog */
function printContract(content: string) {
  const html = renderMarkdown(content);
  const now = new Date().toLocaleDateString("vi-VN");
  const w = window.open("", "_blank");
  if (!w) return;
  w.document.write(`<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8"/>
  <title>Hợp đồng tiệc cưới - GoatWeddings</title>
  <style>
    * { box-sizing: border-box; }
    body {
      font-family: "Times New Roman", serif;
      margin: 0;
      padding: 40px 60px;
      color: #111;
      font-size: 14px;
      line-height: 1.8;
    }
    .header { text-align: center; margin-bottom: 28px; }
    .header h1 { font-size: 22px; font-weight: bold; text-transform: uppercase; letter-spacing: 2px; margin: 0; }
    .header .subtitle { font-size: 13px; color: #555; margin-top: 4px; }
    .divider { border: none; border-top: 2px solid #111; margin: 16px 0; }
    .content ul { padding-left: 24px; }
    .content li { margin: 3px 0; }
    .content strong { font-weight: bold; }
    .content em { font-style: italic; }
    .footer {
      margin-top: 60px;
      display: flex;
      justify-content: space-between;
      text-align: center;
    }
    .footer .sig { min-width: 200px; }
    .footer .sig .name { margin-top: 64px; font-weight: bold; border-top: 1px solid #555; padding-top: 4px; }
    .date { text-align: right; font-style: italic; font-size: 13px; margin-bottom: 8px; }
    @media print {
      body { padding: 20mm 25mm; }
      @page { margin: 20mm 25mm; }
    }
  </style>
</head>
<body>
  <div class="header">
    <h1>GoatWeddings</h1>
    <div class="subtitle">Nhà hàng tiệc cưới cao cấp</div>
  </div>
  <hr class="divider"/>
  <div class="date">Ngày in: ${now}</div>
  <div class="content">${html}</div>
  <div class="footer">
    <div class="sig">
      <div>Đại diện nhà hàng</div>
      <div class="name">(Ký, ghi rõ họ tên)</div>
    </div>
    <div class="sig">
      <div>Khách hàng</div>
      <div class="name">(Ký, ghi rõ họ tên)</div>
    </div>
  </div>
</body>
</html>`);
  w.document.close();
  w.focus();
  setTimeout(() => { w.print(); }, 400);
}

// ── Card Carousel ──────────────────────────────────────────────────────

function CardCarousel({
  cards,
  foods,
  services,
  halls,
  onAddFood,
  onAddService,
  onSelectHall,
}: {
  cards: AISuggestionCard[];
  foods: FoodResponse[];
  services: WeddingServiceResponse[];
  halls: HallResponse[];
  onAddFood: (f: FoodResponse) => void;
  onAddService: (s: WeddingServiceResponse) => void;
  onSelectHall: (id: string) => void;
}) {
  const [idx, setIdx] = useState(0);
  if (!cards.length) return null;

  const card = cards[idx];
  const canPrev = idx > 0;
  const canNext = idx < cards.length - 1;

  function handleAction(c: AISuggestionCard) {
    if (c.type === "FOOD") {
      const food = foods.find((f) => f.id === c.id);
      if (food) onAddFood(food);
    } else if (c.type === "SERVICE") {
      const svc = services.find((s) => s.id === c.id);
      if (svc) onAddService(svc);
    } else if (c.type === "HALL") {
      onSelectHall(c.id);
    }
  }

  const typeColors: Record<string, string> = {
    FOOD: "bg-amber-50 border-amber-200",
    SERVICE: "bg-blue-50 border-blue-200",
    HALL: "bg-emerald-50 border-emerald-200",
  };
  const typeLabels: Record<string, string> = {
    FOOD: "Món ăn",
    SERVICE: "Dịch vụ",
    HALL: "Sảnh tiệc",
  };
  const typeBadge: Record<string, string> = {
    FOOD: "bg-amber-100 text-amber-700",
    SERVICE: "bg-blue-100 text-blue-700",
    HALL: "bg-emerald-100 text-emerald-700",
  };

  return (
    <div className="mt-2 space-y-1.5">
      {/* Nav header */}
      {cards.length > 1 && (
        <div className="flex items-center justify-between px-0.5">
          <span className="text-[10px] text-gray-400">
            {idx + 1} / {cards.length} gợi ý
          </span>
          <div className="flex gap-1">
            <button
              disabled={!canPrev}
              onClick={() => setIdx((i) => i - 1)}
              className={cn(
                "rounded p-0.5 transition-colors",
                canPrev
                  ? "text-gray-600 hover:bg-gray-100"
                  : "text-gray-300 cursor-not-allowed"
              )}
            >
              <ChevronLeft className="h-3.5 w-3.5" />
            </button>
            <button
              disabled={!canNext}
              onClick={() => setIdx((i) => i + 1)}
              className={cn(
                "rounded p-0.5 transition-colors",
                canNext
                  ? "text-gray-600 hover:bg-gray-100"
                  : "text-gray-300 cursor-not-allowed"
              )}
            >
              <ChevronRight className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      )}

      {/* Card */}
      <div
        className={cn(
          "rounded-xl border p-3 shadow-sm transition-all",
          typeColors[card.type] ?? "bg-gray-50 border-gray-200"
        )}
      >
        {/* Top row: type badge + rating */}
        <div className="mb-1.5 flex items-center justify-between">
          <span
            className={cn(
              "rounded-full px-2 py-0.5 text-[10px] font-semibold",
              typeBadge[card.type] ?? "bg-gray-100 text-gray-600"
            )}
          >
            {typeLabels[card.type] ?? card.type}
          </span>
          {card.rating != null && (
            <div className="flex items-center gap-0.5">
              <Star className="h-3 w-3 fill-amber-400 text-amber-400" />
              <span className="text-[10px] text-gray-600">
                {card.rating.toFixed(1)}
              </span>
            </div>
          )}
        </div>

        {/* Name + price */}
        <p className="text-sm font-semibold text-gray-900 leading-tight">
          {card.name}
        </p>
        {card.price != null && (
          <p className="mt-0.5 text-xs font-medium text-gray-600">
            {formatCurrency(card.price)}
          </p>
        )}

        {/* Description */}
        {card.description && (
          <p className="mt-1 text-[11px] text-gray-600 leading-snug line-clamp-2">
            {card.description}
          </p>
        )}

        {/* Reason */}
        {card.reason && (
          <p className="mt-1 text-[11px] italic text-gray-500 leading-snug line-clamp-2">
            {card.reason}
          </p>
        )}

        {/* Action button */}
        <button
          onClick={() => handleAction(card)}
          className="mt-2.5 w-full rounded-lg bg-white py-1.5 text-xs font-semibold text-gray-800 shadow-sm border border-gray-200 hover:bg-gray-50 transition-colors"
        >
          {card.actionLabel ?? "Chọn"}
        </button>
      </div>

      {/* Dot indicators */}
      {cards.length > 1 && (
        <div className="flex justify-center gap-1 pt-0.5">
          {cards.map((_, i) => (
            <button
              key={i}
              onClick={() => setIdx(i)}
              className={cn(
                "h-1.5 rounded-full transition-all",
                i === idx ? "w-4 bg-violet-500" : "w-1.5 bg-gray-300"
              )}
            />
          ))}
        </div>
      )}
    </div>
  );
}

// ── Message bubble ─────────────────────────────────────────────────────

function MessageBubble({
  msg,
  foods,
  services,
  halls,
  onAddFood,
  onAddService,
  onSelectHall,
}: {
  msg: AIChatMessage;
  foods: FoodResponse[];
  services: WeddingServiceResponse[];
  halls: HallResponse[];
  onAddFood: (f: FoodResponse) => void;
  onAddService: (s: WeddingServiceResponse) => void;
  onSelectHall: (id: string) => void;
}) {
  const isBot = msg.role === "assistant";

  return (
    <div className={cn("flex gap-2", isBot ? "justify-start" : "justify-end")}>
      {/* Bot avatar */}
      {isBot && (
        <div className="h-6 w-6 shrink-0 rounded-full bg-violet-600 flex items-center justify-center mt-0.5">
          <Bot className="h-3.5 w-3.5 text-white" />
        </div>
      )}

      <div className={cn("max-w-[85%]", isBot ? "" : "")}>
        {/* Bubble */}
        <div
          className={cn(
            "rounded-2xl px-3 py-2 text-sm leading-relaxed",
            isBot
              ? "rounded-tl-sm bg-blue-600 text-white"
              : "rounded-tr-sm bg-amber-400 text-gray-900"
          )}
        >
          {isBot ? (
            <div
              className="prose-invert text-white text-sm [&_ul]:list-disc [&_ul]:pl-4 [&_li]:my-0.5"
              dangerouslySetInnerHTML={{ __html: renderMarkdown(msg.content) }}
            />
          ) : (
            <span>{msg.content}</span>
          )}
        </div>

        {/* Cards */}
        {isBot && msg.cards && msg.cards.length > 0 && (
          <CardCarousel
            cards={msg.cards}
            foods={foods}
            services={services}
            halls={halls}
            onAddFood={onAddFood}
            onAddService={onAddService}
            onSelectHall={onSelectHall}
          />
        )}

        {/* Timestamp + print button */}
        <div className={cn("mt-0.5 flex items-center gap-2", isBot ? "justify-start pl-1" : "justify-end pr-1")}>
          <p className="text-[10px] text-gray-400">{formatTime(msg.timestamp)}</p>
          {isBot && isContractMessage(msg.content) && (
            <button
              onClick={() => printContract(msg.content)}
              title="In hợp đồng (PDF)"
              className="flex items-center gap-1 rounded-full border border-violet-200 bg-violet-50 px-2 py-0.5 text-[10px] text-violet-700 hover:bg-violet-100 transition-colors"
            >
              <Printer className="h-3 w-3" />
              In PDF
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

// ── Main sidebar ───────────────────────────────────────────────────────

export default function GoatAISidebar({
  isOpen,
  onClose,
  context,
  foods,
  services,
  halls,
  onAddFood,
  onAddService,
  onSelectHall,
}: GoatAISidebarProps) {
  const [messages, setMessages] = useState<AIChatMessage[]>([WELCOME_MESSAGE]);
  const [input, setInput] = useState("");
  const [minimized, setMinimized] = useState(false);
  const [width, setWidth] = useState(DEFAULT_WIDTH);
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const resizeRef = useRef<{ startX: number; startW: number } | null>(null);

  // Build conversation history for API (no system messages, no cards)
  const conversationHistory = messages.map((m) => ({
    role: m.role,
    content: m.content,
  }));

  const chatMutation = useMutation({
    mutationFn: sendGoatAIChat,
    onSuccess: (data) => {
      setMessages((prev) => [
        ...prev,
        {
          role: "assistant",
          content: data.message,
          cards: data.cards,
          timestamp: new Date().toISOString(),
        },
      ]);
    },
    onError: () => {
      setMessages((prev) => [
        ...prev,
        {
          role: "assistant",
          content: "Xin lỗi, đã xảy ra lỗi khi kết nối AI. Vui lòng thử lại.",
          timestamp: new Date().toISOString(),
        },
      ]);
    },
  });

  // Auto-scroll to bottom when messages change
  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, chatMutation.isPending]);

  // Focus input when sidebar opens
  useEffect(() => {
    if (isOpen && !minimized) {
      setTimeout(() => inputRef.current?.focus(), 300);
    }
  }, [isOpen, minimized]);

  // ── Resize (drag left edge) ──────────────────────────────────────────

  const onResizeMouseDown = useCallback((e: React.MouseEvent) => {
    e.preventDefault();
    resizeRef.current = { startX: e.clientX, startW: width };

    function onMouseMove(ev: MouseEvent) {
      if (!resizeRef.current) return;
      const delta = resizeRef.current.startX - ev.clientX;
      const newW = Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, resizeRef.current.startW + delta));
      setWidth(newW);
    }
    function onMouseUp() {
      resizeRef.current = null;
      document.removeEventListener("mousemove", onMouseMove);
      document.removeEventListener("mouseup", onMouseUp);
    }
    document.addEventListener("mousemove", onMouseMove);
    document.addEventListener("mouseup", onMouseUp);
  }, [width]);

  // ── Send message ──────────────────────────────────────────────────────

  function sendMessage() {
    const text = input.trim();
    if (!text || chatMutation.isPending) return;

    const userMsg: AIChatMessage = {
      role: "user",
      content: text,
      timestamp: new Date().toISOString(),
    };
    setMessages((prev) => [...prev, userMsg]);
    setInput("");

    chatMutation.mutate({
      messages: [...conversationHistory, { role: "user", content: text }],
      context,
    });
  }

  function handleKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      sendMessage();
    }
  }

  function clearChat() {
    setMessages([WELCOME_MESSAGE]);
  }

  function newQuestion() {
    setInput("");
    inputRef.current?.focus();
  }

  // ── Date separator helper ─────────────────────────────────────────────

  function getDateSeparators() {
    const seen = new Set<string>();
    return messages.map((m) => {
      const label = formatDateLabel(m.timestamp);
      if (!seen.has(label)) {
        seen.add(label);
        return label;
      }
      return null;
    });
  }
  const dateSeparators = getDateSeparators();

  if (!isOpen) return null;

  return (
    <>
      {/* Mobile: full-screen overlay backdrop */}
      <div
        className="fixed inset-0 z-40 bg-black/40 md:hidden"
        onClick={onClose}
      />

      {/* Sidebar panel */}
      <div
        style={{ width: minimized ? 56 : width }}
        className={cn(
          "fixed right-0 top-0 z-50 flex h-full flex-col bg-white shadow-2xl border-l border-gray-200",
          "transition-transform duration-300 ease-in-out",
          // Mobile: full-screen, slide up
          "max-md:!w-full max-md:!h-full max-md:top-0 max-md:right-0",
          isOpen ? "translate-x-0" : "translate-x-full"
        )}
      >
        {/* Drag handle (resize) — desktop only */}
        {!minimized && (
          <div
            onMouseDown={onResizeMouseDown}
            className="absolute left-0 top-0 h-full w-1.5 cursor-col-resize bg-transparent hover:bg-violet-200 transition-colors hidden md:block"
          />
        )}

        {/* ── Header ─────────────────────────────────────────────────── */}
        <div className="flex shrink-0 items-center gap-2 border-b border-gray-100 bg-violet-600 px-3 py-2.5">
          {/* Avatar */}
          <div className="h-8 w-8 shrink-0 rounded-full bg-white/20 flex items-center justify-center">
            <Sparkles className="h-4 w-4 text-white" />
          </div>

          {!minimized && (
            <>
              <div className="flex-1 min-w-0">
                <p className="text-sm font-bold text-white">GoatAI</p>
                <p className="text-[10px] text-violet-200 leading-tight">
                  Trợ lý tư vấn đặt tiệc
                </p>
              </div>

              {/* Controls */}
              <div className="flex items-center gap-1">
                <button
                  title="Trả lời câu hỏi khác"
                  onClick={newQuestion}
                  className="rounded p-1 text-violet-200 hover:bg-white/10 hover:text-white transition-colors"
                >
                  <RefreshCw className="h-3.5 w-3.5" />
                </button>
                <button
                  title="Xóa đoạn chat"
                  onClick={clearChat}
                  className="rounded p-1 text-violet-200 hover:bg-white/10 hover:text-white transition-colors"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
                <button
                  title="Thu nhỏ"
                  onClick={() => setMinimized(true)}
                  className="rounded p-1 text-violet-200 hover:bg-white/10 hover:text-white transition-colors hidden md:block"
                >
                  <Minus className="h-3.5 w-3.5" />
                </button>
                <button
                  title="Đóng"
                  onClick={onClose}
                  className="rounded p-1 text-violet-200 hover:bg-white/10 hover:text-white transition-colors"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            </>
          )}

          {/* Minimized: only expand button */}
          {minimized && (
            <button
              onClick={() => setMinimized(false)}
              className="rounded p-1 text-violet-200 hover:bg-white/10"
            >
              <ChevronLeft className="h-3.5 w-3.5" />
            </button>
          )}
        </div>

        {minimized ? null : (
          <>
            {/* ── Message area ────────────────────────────────────────── */}
            <div className="flex-1 overflow-y-auto bg-gray-50/60 px-3 py-3 space-y-3">
              {messages.map((msg, i) => (
                <div key={i}>
                  {/* Date separator */}
                  {dateSeparators[i] && (
                    <div className="flex items-center gap-2 my-2">
                      <div className="flex-1 h-px bg-gray-200" />
                      <span className="text-[10px] text-gray-400 px-1">
                        {dateSeparators[i]}
                      </span>
                      <div className="flex-1 h-px bg-gray-200" />
                    </div>
                  )}
                  <MessageBubble
                    msg={msg}
                    foods={foods}
                    services={services}
                    halls={halls}
                    onAddFood={onAddFood}
                    onAddService={onAddService}
                    onSelectHall={onSelectHall}
                  />
                </div>
              ))}

              {/* Typing indicator */}
              {chatMutation.isPending && (
                <div className="flex items-center gap-2">
                  <div className="h-6 w-6 shrink-0 rounded-full bg-violet-600 flex items-center justify-center">
                    <Bot className="h-3.5 w-3.5 text-white" />
                  </div>
                  <div className="rounded-2xl rounded-tl-sm bg-blue-600 px-3 py-2">
                    <div className="flex gap-1 items-center h-4">
                      <span className="h-1.5 w-1.5 rounded-full bg-white/70 animate-bounce [animation-delay:0ms]" />
                      <span className="h-1.5 w-1.5 rounded-full bg-white/70 animate-bounce [animation-delay:150ms]" />
                      <span className="h-1.5 w-1.5 rounded-full bg-white/70 animate-bounce [animation-delay:300ms]" />
                    </div>
                  </div>
                </div>
              )}

              <div ref={messagesEndRef} />
            </div>

            {/* ── Input area ───────────────────────────────────────────── */}
            <div className="shrink-0 border-t border-gray-200 bg-white px-3 py-2.5 safe-area-bottom">
              {/* Quick prompts */}
              <div className="mb-2 flex gap-1.5 overflow-x-auto pb-1 scrollbar-hide">
                {[
                  "Gợi ý sảnh",
                  "Tư vấn thực đơn",
                  "Dịch vụ upsell",
                  "Soạn hợp đồng",
                ].map((q) => (
                  <button
                    key={q}
                    onClick={() => setInput(q)}
                    className="shrink-0 rounded-full border border-violet-200 bg-violet-50 px-2.5 py-1 text-[11px] text-violet-700 hover:bg-violet-100 transition-colors"
                  >
                    {q}
                  </button>
                ))}
              </div>

              <div className="flex items-end gap-2">
                <textarea
                  ref={inputRef}
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  onKeyDown={handleKeyDown}
                  placeholder="Nhập câu hỏi... (Enter để gửi)"
                  rows={1}
                  className={cn(
                    "flex-1 resize-none rounded-xl border border-gray-300 bg-gray-50 px-3 py-2",
                    "text-base md:text-sm leading-snug focus:outline-none focus:ring-2 focus:ring-violet-400",
                    "max-h-28 overflow-y-auto"
                  )}
                  style={{ fontSize: "16px" }} // prevents iOS zoom
                />
                <button
                  onClick={sendMessage}
                  disabled={!input.trim() || chatMutation.isPending}
                  className={cn(
                    "mb-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl transition-colors",
                    input.trim() && !chatMutation.isPending
                      ? "bg-violet-600 text-white hover:bg-violet-700"
                      : "bg-gray-200 text-gray-400 cursor-not-allowed"
                  )}
                >
                  <Send className="h-4 w-4" />
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </>
  );
}
