"use client";

import type { InvoiceResponse } from "@/types";
import { formatCurrency, formatDate } from "@/lib/formatters";

interface Props {
  invoice: InvoiceResponse;
}

export default function InvoicePrintTemplate({ invoice }: Props) {
  const isPaid = invoice.status === "PAID";
  const qrContent = encodeURIComponent(`GOATWEDDINGS:${invoice.invoiceCode}`);
  const qrUrl = `https://api.qrserver.com/v1/create-qr-code/?size=120x120&data=${qrContent}`;

  return (
    <>
      {/* @page rule injected into <head> by React */}
      <style>{`@page { size: A4; margin: 10mm 12mm; }`}</style>

      {/* Hidden on screen, visible on print */}
      <div
        id="print-invoice"
        className="hidden print:block"
        style={{ fontFamily: "'Times New Roman', Georgia, serif", color: "#111827" }}
      >
        {/* ── Outer A4 frame ──────────────────────────────────────── */}
        <div
          style={{
            width: "100%",
            minHeight: "277mm",
            padding: "6mm 8mm",
            boxSizing: "border-box",
            border: "1.5px solid #d1d5db",
            position: "relative",
          }}
        >
          {/* Top decorative band */}
          <div
            style={{
              height: "6px",
              background: "linear-gradient(to right, #f43f5e, #ec4899, #a855f7)",
              borderRadius: "3px",
              marginBottom: "10px",
            }}
          />

          {/* ── HEADER ─────────────────────────────────────────────── */}
          <div style={{ textAlign: "center", marginBottom: "8px" }}>
            <p
              style={{
                fontSize: "10.5pt",
                letterSpacing: "3px",
                color: "#9d174d",
                fontStyle: "italic",
                margin: "0 0 2px",
              }}
            >
              ~ Trân trọng thông báo ~
            </p>
            <p
              style={{
                fontSize: "16pt",
                fontWeight: "bold",
                color: "#be185d",
                letterSpacing: "3px",
                textTransform: "uppercase",
                margin: "0 0 4px",
              }}
            >
              Lễ Thành Hôn
            </p>
            <p
              style={{
                fontSize: "21pt",
                fontWeight: "bold",
                color: "#1f2937",
                margin: "0 0 2px",
              }}
            >
              {invoice.groomName} &amp; {invoice.brideName}
            </p>
            <p style={{ fontSize: "9.5pt", color: "#6b7280", margin: 0 }}>
              {formatDate(invoice.weddingDate)} &mdash; {invoice.shiftDisplayName}{" "}
              &mdash; {invoice.hallName}
            </p>
          </div>

          {/* ── TITLE BOX ──────────────────────────────────────────── */}
          <div
            style={{
              textAlign: "center",
              background: "#fff1f2",
              border: "2px solid #f43f5e",
              borderRadius: "6px",
              padding: "5px 16px",
              marginBottom: "10px",
            }}
          >
            <p
              style={{
                fontSize: "14pt",
                fontWeight: "bold",
                color: "#e11d48",
                letterSpacing: "4px",
                margin: 0,
              }}
            >
              HOÁ ĐƠN THANH TOÁN
            </p>
          </div>

          {/* ── INFO GRID ──────────────────────────────────────────── */}
          <table
            style={{
              width: "100%",
              borderCollapse: "collapse",
              fontSize: "9pt",
              marginBottom: "10px",
              border: "1px solid #e5e7eb",
            }}
          >
            <tbody>
              <InfoRow
                col1Label="Mã hóa đơn"
                col1Value={
                  <span style={{ fontFamily: "monospace" }}>
                    {invoice.invoiceCode}
                  </span>
                }
                col2Label="Mã đặt tiệc"
                col2Value={
                  <span style={{ fontFamily: "monospace" }}>
                    {invoice.bookingCode}
                  </span>
                }
              />
              <InfoRow
                col1Label="Ngày thanh toán"
                col1Value={formatDate(invoice.paymentDate)}
                col2Label="Số điện thoại"
                col2Value={invoice.phone}
              />
              <InfoRow
                col1Label="Số bàn"
                col1Value={
                  invoice.reserveTables > 0
                    ? `${invoice.tableCount} + ${invoice.reserveTables} dự trữ = ${invoice.tableCount + invoice.reserveTables} bàn`
                    : `${invoice.tableCount} bàn`
                }
                col2Label="Đơn giá bàn"
                col2Value={formatCurrency(invoice.tablePrice)}
              />
            </tbody>
          </table>

          {/* ── SERVICES / FOODS TABLE ─────────────────────────────── */}
          <table
            style={{
              width: "100%",
              borderCollapse: "collapse",
              fontSize: "9pt",
              marginBottom: "8px",
              border: "1px solid #d1d5db",
            }}
          >
            <thead>
              <tr style={{ background: "#fda4af", color: "#1f2937" }}>
                {["STT", "Dịch Vụ / Món Ăn", "SL", "Đơn Giá", "Thành Tiền"].map(
                  (h, i) => (
                    <th
                      key={h}
                      style={{
                        padding: "5px 7px",
                        textAlign: i === 0 || i === 2 ? "center" : i >= 3 ? "right" : "left",
                        borderRight: i < 4 ? "1px solid #f9a8d4" : undefined,
                        width: i === 0 ? "8%" : i === 2 ? "10%" : i === 3 ? "20%" : i === 4 ? "22%" : undefined,
                        fontWeight: "bold",
                      }}
                    >
                      {h}
                    </th>
                  )
                )}
              </tr>
            </thead>
            <tbody>
              {invoice.services.map((s, i) => (
                <ServiceFoodRow
                  key={s.serviceId}
                  index={`1.${i + 1}`}
                  name={s.serviceName}
                  quantity={s.quantity}
                  unitPrice={s.unitPrice}
                  amount={s.amount}
                />
              ))}

              {invoice.services.length > 0 && invoice.foods.length > 0 && (
                <tr>
                  <td
                    colSpan={5}
                    style={{ borderBottom: "2px dashed #d1d5db", padding: 0 }}
                  />
                </tr>
              )}

              {invoice.foods.map((f, i) => (
                <ServiceFoodRow
                  key={f.foodId}
                  index={`2.${i + 1}`}
                  name={f.foodName}
                  quantity={f.quantity}
                  unitPrice={f.unitPrice}
                  amount={f.amount}
                />
              ))}

              {invoice.services.length === 0 && invoice.foods.length === 0 && (
                <tr>
                  <td
                    colSpan={5}
                    style={{
                      padding: "14px",
                      textAlign: "center",
                      color: "#9ca3af",
                      fontSize: "8.5pt",
                    }}
                  >
                    Không có dịch vụ hoặc món ăn.
                  </td>
                </tr>
              )}
            </tbody>
          </table>

          {/* ── TOTALS ─────────────────────────────────────────────── */}
          <table
            style={{
              width: "60%",
              marginLeft: "40%",
              borderCollapse: "collapse",
              fontSize: "9pt",
              marginBottom: "12px",
            }}
          >
            <tbody>
              <TotalRow label="Tổng tiền bàn" value={invoice.totalTableAmount} />
              <TotalRow
                label="Tổng tiền dịch vụ"
                value={invoice.totalServiceAmount}
              />
              <TotalRow label="Tổng tiền món ăn" value={invoice.totalFoodAmount} />
              <tr style={{ borderTop: "2px solid #111827", background: "#f9fafb" }}>
                <td
                  style={{ padding: "4px 8px", fontWeight: "bold", fontSize: "10.5pt" }}
                >
                  TỔNG CỘNG
                </td>
                <td
                  style={{
                    padding: "4px 8px",
                    textAlign: "right",
                    fontWeight: "bold",
                    fontSize: "10.5pt",
                  }}
                >
                  {formatCurrency(invoice.totalAmount)}
                </td>
              </tr>
              <tr>
                <td style={{ padding: "3px 8px", color: "#16a34a" }}>
                  (-) Tiền đặt cọc
                </td>
                <td
                  style={{
                    padding: "3px 8px",
                    textAlign: "right",
                    color: "#16a34a",
                  }}
                >
                  &minus; {formatCurrency(invoice.depositAmount)}
                </td>
              </tr>
              {invoice.penaltyAmount > 0 && (
                <tr>
                  <td style={{ padding: "3px 8px", color: "#dc2626" }}>
                    (+) Phạt trễ {invoice.penaltyDays} ngày ({invoice.penaltyRate}
                    %)
                  </td>
                  <td
                    style={{
                      padding: "3px 8px",
                      textAlign: "right",
                      color: "#dc2626",
                    }}
                  >
                    + {formatCurrency(invoice.penaltyAmount)}
                  </td>
                </tr>
              )}
              <tr style={{ borderTop: "2px solid #e11d48" }}>
                <td
                  style={{
                    padding: "4px 8px",
                    fontWeight: "bold",
                    fontSize: "11pt",
                    color: invoice.remainingAmount > 0 ? "#e11d48" : "#16a34a",
                  }}
                >
                  Còn lại
                </td>
                <td
                  style={{
                    padding: "4px 8px",
                    textAlign: "right",
                    fontWeight: "bold",
                    fontSize: "11pt",
                    color: invoice.remainingAmount > 0 ? "#e11d48" : "#16a34a",
                  }}
                >
                  {formatCurrency(invoice.remainingAmount)}
                </td>
              </tr>
            </tbody>
          </table>

          {/* ── BOTTOM: QR + SIGNATURES ───────────────────────────── */}
          <div style={{ display: "flex", gap: "16px", marginBottom: "10px" }}>
            {/* QR code */}
            <div
              style={{ textAlign: "center", width: "130px", flexShrink: 0 }}
            >
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img
                src={qrUrl}
                alt="QR"
                style={{
                  width: "110px",
                  height: "110px",
                  display: "block",
                  margin: "0 auto",
                }}
              />
              <p
                style={{
                  fontSize: "7pt",
                  color: "#6b7280",
                  marginTop: "3px",
                  fontFamily: "monospace",
                }}
              >
                {invoice.invoiceCode}
              </p>
            </div>

            {/* Signature columns */}
            <div
              style={{
                flex: 1,
                display: "flex",
                gap: "12px",
                alignItems: "flex-end",
              }}
            >
              {["Người lập phiếu", "Khách hàng xác nhận"].map((title) => (
                <div key={title} style={{ flex: 1, textAlign: "center" }}>
                  <p
                    style={{
                      fontSize: "9pt",
                      fontWeight: "bold",
                      marginBottom: "36px",
                    }}
                  >
                    {title}
                  </p>
                  <div
                    style={{
                      borderBottom: "1px solid #9ca3af",
                      margin: "0 12px 2px",
                    }}
                  />
                  <p style={{ fontSize: "7.5pt", color: "#6b7280" }}>
                    (Ký và ghi rõ họ tên)
                  </p>
                </div>
              ))}
            </div>
          </div>

          {/* ── "ĐÃ THANH TOÁN" STAMP ──────────────────────────────── */}
          {isPaid && (
            <div
              style={{
                position: "absolute",
                top: "44%",
                right: "12%",
                transform: "rotate(-28deg)",
                border: "4px solid #dc2626",
                borderRadius: "8px",
                padding: "8px 22px",
                color: "#dc2626",
                fontSize: "23pt",
                fontWeight: "bold",
                opacity: 0.55,
                letterSpacing: "3px",
                pointerEvents: "none",
                userSelect: "none",
              }}
            >
              ĐÃ THANH TOÁN
            </div>
          )}

          {/* ── FOOTER BAND ────────────────────────────────────────── */}
          <div
            style={{
              background: "linear-gradient(to right, #f43f5e, #ec4899)",
              color: "white",
              textAlign: "center",
              padding: "6px 8px",
              fontSize: "8pt",
              borderRadius: "3px",
            }}
          >
            <p style={{ margin: "0 0 1px" }}>
              Cảm ơn quý khách đã tin tưởng và sử dụng dịch vụ của chúng tôi!
            </p>
            <p style={{ margin: 0, opacity: 0.9 }}>
              Chúc mừng hạnh phúc đôi uyên ương &hearts;
            </p>
          </div>
        </div>
      </div>
    </>
  );
}

// ── Sub-components ──────────────────────────────────────────────────

function InfoRow({
  col1Label,
  col1Value,
  col2Label,
  col2Value,
}: {
  col1Label: string;
  col1Value: React.ReactNode;
  col2Label: string;
  col2Value: React.ReactNode;
}) {
  const cell: React.CSSProperties = {
    padding: "3px 8px",
    border: "1px solid #e5e7eb",
  };
  return (
    <tr>
      <td style={{ ...cell, color: "#6b7280", width: "20%" }}>{col1Label}:</td>
      <td style={{ ...cell, fontWeight: "bold", width: "30%" }}>{col1Value}</td>
      <td style={{ ...cell, color: "#6b7280", width: "20%" }}>{col2Label}:</td>
      <td style={{ ...cell, fontWeight: "bold", width: "30%" }}>{col2Value}</td>
    </tr>
  );
}

function ServiceFoodRow({
  index,
  name,
  quantity,
  unitPrice,
  amount,
}: {
  index: string;
  name: string;
  quantity: number;
  unitPrice: number;
  amount: number;
}) {
  const cell: React.CSSProperties = {
    padding: "3px 7px",
    borderBottom: "1px solid #e5e7eb",
    borderRight: "1px solid #e5e7eb",
  };
  return (
    <tr>
      <td style={{ ...cell, textAlign: "center", color: "#6b7280" }}>{index}</td>
      <td style={cell}>{name}</td>
      <td style={{ ...cell, textAlign: "center" }}>{quantity}</td>
      <td style={{ ...cell, textAlign: "right" }}>{formatCurrency(unitPrice)}</td>
      <td style={{ ...cell, textAlign: "right", borderRight: "none" }}>
        {formatCurrency(amount)}
      </td>
    </tr>
  );
}

function TotalRow({ label, value }: { label: string; value: number }) {
  return (
    <tr>
      <td style={{ padding: "2px 8px", color: "#6b7280" }}>{label}:</td>
      <td style={{ padding: "2px 8px", textAlign: "right" }}>
        {formatCurrency(value)}
      </td>
    </tr>
  );
}
