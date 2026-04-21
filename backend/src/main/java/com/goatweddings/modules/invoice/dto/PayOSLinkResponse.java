package com.goatweddings.modules.invoice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Response DTO returned to the frontend when a PayOS QR payment link is created.
 *
 * <p>Contains both the raw PayOS data (qrCode, checkoutUrl, orderCode) and
 * enriched display information so the modal can render the transfer description.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayOSLinkResponse {

    // ── PayOS data ──────────────────────────────────────────────────────────

    /** Unique order code used by PayOS (stored in in-memory map for webhook lookup). */
    private long orderCode;

    /** Raw QR code string from PayOS — encode with a QR library to display. */
    private String qrCode;

    /** PayOS hosted checkout URL (alternative to showing raw QR). */
    private String checkoutUrl;

    /** Actual amount charged by PayOS (always 1000 VND for testing). */
    private int actualAmount;

    // ── Display information for the modal ──────────────────────────────────

    private String invoiceCode;
    private String bookingId;
    private String bookingCode;
    private String groomName;
    private String brideName;

    /** Invoice base total (before penalty). */
    private BigDecimal totalAmount;

    /** Calculated penalty amount (0 if payment is on time). */
    private BigDecimal penaltyAmount;

    /** Number of overdue days (0 if on time). */
    private long penaltyDays;

    /** Penalty rate used (e.g. 0.01 = 1%/day). */
    private BigDecimal penaltyRate;

    /** Total the customer actually owes = totalAmount + penaltyAmount. */
    private BigDecimal grandTotal;

    /** Wedding date (YYYY-MM-DD). */
    private String weddingDate;

    /** Today's date — the moment this link was created (YYYY-MM-DD). */
    private String paymentDate;

    /** true when payment is made after the wedding date. */
    private boolean late;
}
