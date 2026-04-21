package com.goatweddings.modules.report.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.modules.report.dto.BookingStatusReport;
import com.goatweddings.modules.report.dto.FinancialReport;
import com.goatweddings.modules.report.dto.HallRevenueReport;
import com.goatweddings.modules.report.dto.MenuServiceReport;
import com.goatweddings.modules.report.dto.MonthlyRevenueReport;
import com.goatweddings.modules.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;

/**
 * REST Controller for Report generation (BM5 - Báo cáo doanh thu tháng).
 *
 * <p>Endpoints:</p>
 * <ul>
 *   <li>GET /api/v1/reports/monthly - Get monthly revenue report</li>
 *   <li>GET /api/v1/reports/monthly/current - Get current month's report</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Report", description = "Report generation APIs (BM5)")
public class ReportController {

    private final ReportService reportService;

    // ==================== GET /reports/halls ====================

    /**
     * Gets the Hall Revenue Report for a specific month and year.
     *
     * <p>Example: GET /api/v1/reports/halls?month=3&year=2026</p>
     */
    @GetMapping("/halls")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get hall revenue report",
            description = "Revenue and wedding count breakdown per hall for the given month")
    public ResponseEntity<ApiResponse<HallRevenueReport>> getHallRevenue(
            @Parameter(description = "Month (1-12)", example = "3")
            @RequestParam int month,

            @Parameter(description = "Year (e.g., 2026)", example = "2026")
            @RequestParam int year) {

        log.info("Generating hall revenue report for month: {}, year: {}", month, year);

        HallRevenueReport report = reportService.getHallRevenue(month, year);

        return ResponseEntity.ok(ApiResponse.success(
                String.format("Báo cáo phân tích sảnh %s", report.getReportMonthDisplay()),
                report
        ));
    }

    // ==================== GET /reports/menu ====================

    @GetMapping("/menu")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get menu and service usage report",
            description = "Foods and services ordered in confirmed/completed weddings for the given month")
    public ResponseEntity<ApiResponse<MenuServiceReport>> getMenuServiceReport(
            @Parameter(description = "Month (1-12)", example = "3") @RequestParam int month,
            @Parameter(description = "Year (e.g., 2026)", example = "2026") @RequestParam int year) {
        log.info("Generating menu/service report for month: {}, year: {}", month, year);
        MenuServiceReport report = reportService.getMenuServiceReport(month, year);
        return ResponseEntity.ok(ApiResponse.success(
                "Bao cao thuc don dich vu " + report.getReportMonthDisplay(), report));
    }

    // ==================== GET /reports/bookings ====================

    @GetMapping("/bookings")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get booking status report",
            description = "Booking count breakdown by status and shift for the given month")
    public ResponseEntity<ApiResponse<BookingStatusReport>> getBookingStatusReport(
            @Parameter(description = "Month (1-12)", example = "3") @RequestParam int month,
            @Parameter(description = "Year (e.g., 2026)", example = "2026") @RequestParam int year) {
        log.info("Generating booking status report for month: {}, year: {}", month, year);
        BookingStatusReport report = reportService.getBookingStatusReport(month, year);
        return ResponseEntity.ok(ApiResponse.success(
                "Bao cao dat tiec " + report.getReportMonthDisplay(), report));
    }

    // ==================== GET /reports/financial ====================

    @GetMapping("/financial")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get financial tracking report",
            description = "Invoice totals, collection status, and payment breakdown for the given month")
    public ResponseEntity<ApiResponse<FinancialReport>> getFinancialReport(
            @Parameter(description = "Month (1-12)", example = "3") @RequestParam int month,
            @Parameter(description = "Year (e.g., 2026)", example = "2026") @RequestParam int year) {
        log.info("Generating financial report for month: {}, year: {}", month, year);
        FinancialReport report = reportService.getFinancialReport(month, year);
        return ResponseEntity.ok(ApiResponse.success(
                "Bao cao tai chinh " + report.getReportMonthDisplay(), report));
    }

        // ==================== GET /reports/monthly ====================

    /**
     * Gets the Monthly Revenue Report (BM5) for a specific month and year.
     *
     * <p>Example: GET /api/v1/reports/monthly?month=1&year=2026</p>
     *
     * @param month the month (1-12)
     * @param year  the year (e.g., 2025, 2026)
     * @return MonthlyRevenueReport containing daily revenue data
     */
    @GetMapping("/monthly")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get monthly revenue report (BM5)",
            description = "Generates monthly revenue report with daily breakdown, wedding count, and percentages")
    public ResponseEntity<ApiResponse<MonthlyRevenueReport>> getMonthlyRevenue(
            @Parameter(description = "Month (1-12)", example = "1")
            @RequestParam int month,

            @Parameter(description = "Year (e.g., 2026)", example = "2026")
            @RequestParam int year) {

        log.info("Generating monthly revenue report for month: {}, year: {}", month, year);

        MonthlyRevenueReport report = reportService.getMonthlyRevenue(month, year);

        return ResponseEntity.ok(ApiResponse.success(
                String.format("Báo cáo doanh thu %s", report.getReportMonthDisplay()),
                report
        ));
    }

    // ==================== GET /reports/monthly/current ====================

    /**
     * Gets the Monthly Revenue Report (BM5) for the current month.
     *
     * <p>Example: GET /api/v1/reports/monthly/current</p>
     *
     * @return MonthlyRevenueReport for current month
     */
    @GetMapping("/monthly/current")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get current month's revenue report",
            description = "Generates revenue report for the current month")
    public ResponseEntity<ApiResponse<MonthlyRevenueReport>> getCurrentMonthRevenue() {

        YearMonth currentMonth = YearMonth.now();
        log.info("Generating current month revenue report: {}", currentMonth);

        MonthlyRevenueReport report = reportService.getCurrentMonthRevenue();

        return ResponseEntity.ok(ApiResponse.success(
                String.format("Báo cáo doanh thu %s", report.getReportMonthDisplay()),
                report
        ));
    }
}
