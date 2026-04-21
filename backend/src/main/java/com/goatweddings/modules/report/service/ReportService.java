package com.goatweddings.modules.report.service;

import com.goatweddings.modules.report.dto.BookingStatusReport;
import com.goatweddings.modules.report.dto.FinancialReport;
import com.goatweddings.modules.report.dto.HallRevenueReport;
import com.goatweddings.modules.report.dto.MenuServiceReport;
import com.goatweddings.modules.report.dto.MonthlyRevenueReport;

import java.time.YearMonth;

/**
 * Service interface for Report generation (BM5 - Báo cáo doanh thu tháng).
 *
 * <p>Provides methods to generate various business reports including:</p>
 * <ul>
 *   <li>Monthly Revenue Report (BM5) - Revenue grouped by payment date</li>
 *   <li>PDF Export - Generate PDF reports using Java libraries</li>
 * </ul>
 *
 * <p>Business Rules:</p>
 * <ul>
 *   <li>Reports are tenant-isolated (only shows data for current tenant)</li>
 *   <li>Revenue is calculated from completed payments</li>
 *   <li>Daily entries show wedding count, revenue, and percentage of monthly total</li>
 * </ul>
 *
 * <h3>COMMAND INJECTION PREVENTION (OWASP A03:2021)</h3>
 * <p>All report generation operations use <b>pure Java libraries</b> instead of
 * external CLI tools to prevent command injection vulnerabilities:</p>
 * <ul>
 *   <li>PDF generation: Uses Java AWT/Graphics2D (or iText/PDFBox when added) —
 *       <b>NEVER</b> uses {@code Runtime.exec("wkhtmltopdf ...")}</li>
 *   <li>Data processing: Uses JPA/JDBC parameterized queries —
 *       <b>NEVER</b> pipes user input to shell commands</li>
 *   <li>File operations: Uses {@code java.nio.file} API —
 *       <b>NEVER</b> uses {@code Runtime.exec("mv/cp/rm ...")}</li>
 * </ul>
 *
 * <pre>
 * // VULNERABLE — NEVER DO THIS:
 * Runtime.getRuntime().exec("wkhtmltopdf " + userInput + " output.pdf");
 * Runtime.getRuntime().exec("libreoffice --convert-to pdf " + filename);
 *
 * // SAFE — Use Java libraries:
 * byte[] pdf = reportService.exportMonthlyRevenueAsPdf(yearMonth);
 * </pre>
 *
 * @see MonthlyRevenueReport
 */
public interface ReportService {

    // ==================== BM5: Monthly Revenue Report ====================

    /**
     * Generates the Monthly Revenue Report (BM5) for a specific month and year.
     *
     * <p>Report contains:</p>
     * <ul>
     *   <li>Daily revenue entries grouped by payment date</li>
     *   <li>Wedding count per day</li>
     *   <li>Daily revenue amount</li>
     *   <li>Percentage of monthly total</li>
     *   <li>Monthly total and averages</li>
     * </ul>
     *
     * <p>Vietnamese: Lấy báo cáo doanh thu theo tháng (BM5)</p>
     *
     * @param month the month (1-12)
     * @param year  the year (e.g., 2025)
     * @return MonthlyRevenueReport containing daily revenue data
     * @throws IllegalArgumentException if month is not between 1-12
     */
    MonthlyRevenueReport getMonthlyRevenue(int month, int year);

    /**
     * Generates the Monthly Revenue Report (BM5) for a specific YearMonth.
     *
     * <p>Alternative method using YearMonth for type safety.</p>
     *
     * @param yearMonth the year and month to report on
     * @return MonthlyRevenueReport containing daily revenue data
     */
    MonthlyRevenueReport getMonthlyRevenue(YearMonth yearMonth);

    /**
     * Generates the Monthly Revenue Report (BM5) for the current month.
     *
     * <p>Convenience method for generating current month's report.</p>
     *
     * @return MonthlyRevenueReport for the current month
     */
    MonthlyRevenueReport getCurrentMonthRevenue();

    // ==================== Hall Revenue Report ====================

    /**
     * Generates the Hall Revenue Report for a specific month and year.
     *
     * <p>Returns revenue, wedding count, and percentage breakdown per hall.</p>
     *
     * @param month the month (1-12)
     * @param year  the year (e.g., 2026)
     * @return HallRevenueReport containing per-hall data
     */
    HallRevenueReport getHallRevenue(int month, int year);

    // ==================== Menu & Service Report ====================

    /**
     * Generates the Menu & Service usage report for a specific month and year.
     *
     * @param month the month (1-12)
     * @param year  the year
     * @return MenuServiceReport with food and service usage breakdown
     */
    MenuServiceReport getMenuServiceReport(int month, int year);

    // ==================== Booking Status Report ====================

    /**
     * Generates the Booking Status report for a specific month and year.
     *
     * @param month the month (1-12)
     * @param year  the year
     * @return BookingStatusReport with status and shift distribution
     */
    BookingStatusReport getBookingStatusReport(int month, int year);

    // ==================== Financial Report ====================

    /**
     * Generates the Financial tracking report for a specific month and year.
     *
     * @param month the month (1-12)
     * @param year  the year
     * @return FinancialReport with invoice totals, collection status, and payment breakdown
     */
    FinancialReport getFinancialReport(int month, int year);

    // ==================== PDF Export (Command Injection Safe) ====================

    /**
     * Exports the Monthly Revenue Report as a PDF byte array.
     *
     * <p><b>COMMAND INJECTION SAFE:</b> This method generates PDF entirely in-process
     * using Java AWT Graphics2D. No external CLI tools (wkhtmltopdf, LibreOffice,
     * Chromium headless, etc.) are invoked. User-supplied parameters (month, year)
     * are validated and never interpolated into shell commands.</p>
     *
     * <p>PDF layout:</p>
     * <ul>
     *   <li>Header: Report title and month/year</li>
     *   <li>Table: STT | Ngày | Số tiệc cưới | Doanh thu | Tỷ lệ (%)</li>
     *   <li>Footer: Monthly total and average revenue</li>
     * </ul>
     *
     * <p>Vietnamese: Xuất báo cáo doanh thu tháng ra PDF</p>
     *
     * @param month the month (1-12)
     * @param year  the year (e.g., 2025)
     * @return PDF file content as byte array
     * @throws IllegalArgumentException if month is not between 1-12
     */
    byte[] exportMonthlyRevenueAsPdf(int month, int year);

    /**
     * Exports the Monthly Revenue Report as a PDF byte array using YearMonth.
     *
     * <p><b>COMMAND INJECTION SAFE:</b> Uses Java Graphics2D for PDF rendering.
     * No shell commands or external processes are used.</p>
     *
     * @param yearMonth the year and month to export
     * @return PDF file content as byte array
     */
    byte[] exportMonthlyRevenueAsPdf(YearMonth yearMonth);
}
