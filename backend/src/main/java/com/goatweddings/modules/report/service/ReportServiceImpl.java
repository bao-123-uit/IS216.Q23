package com.goatweddings.modules.report.service;

import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.report.dto.BookingStatusReport;
import com.goatweddings.modules.report.dto.DailyRevenueRow;
import com.goatweddings.modules.report.dto.FinancialReport;
import com.goatweddings.modules.report.dto.HallRevenueReport;
import com.goatweddings.modules.report.dto.MenuServiceReport;
import com.goatweddings.modules.report.dto.MonthlyRevenueReport;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Implementation of ReportService for BM5 (Báo cáo doanh thu tháng).
 *
 * <p>Uses the database view vw_monthly_revenue_report for efficient querying.</p>
 *
 * <p>View columns:</p>
 * <ul>
 *   <li>tenant_id - UUID of the tenant</li>
 *   <li>report_month - First day of the month</li>
 *   <li>payment_date - Payment date</li>
 *   <li>wedding_count - Number of weddings on that date</li>
 *   <li>daily_revenue - Total revenue for that date</li>
 *   <li>monthly_total - Total revenue for the month</li>
 *   <li>revenue_percentage - Percentage of monthly total</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {

    @PersistenceContext
    private EntityManager entityManager;

    private final TenantRepository tenantRepository;

    // ==================== BM5: Monthly Revenue Report ====================

    /**
     * {@inheritDoc}
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public MonthlyRevenueReport getMonthlyRevenue(int month, int year) {
        // Validate month
        if (month < 1 || month > 12) {
            throw new BadRequestException("Tháng phải từ 1 đến 12");
        }

        YearMonth yearMonth = YearMonth.of(year, month);
        return getMonthlyRevenue(yearMonth);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public MonthlyRevenueReport getMonthlyRevenue(YearMonth yearMonth) {
        UUID tenantId = getCurrentTenantId();

        log.debug("Generating monthly revenue report for tenant: {}, month: {}",
                tenantId, yearMonth);
// Calculate date range for the month
        LocalDate startDate = yearMonth.atDay(1);
        LocalDate endDate = yearMonth.atEndOfMonth();

        // Query from view using native SQL
        String sql = """
            SELECT
                payment_date,
                wedding_count,
                daily_revenue,
                monthly_total,
                revenue_percentage
            FROM vw_monthly_revenue_report
            WHERE tenant_id = :tenantId
              AND payment_date >= :startDate
              AND payment_date <= :endDate
            ORDER BY payment_date
            """;

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        query.setParameter("startDate", startDate);
        query.setParameter("endDate", endDate);

        @SuppressWarnings("unchecked")
        List<Object[]> results = query.getResultList();

        // If no data, return empty report
        if (results.isEmpty()) {
            log.info("No revenue data found for tenant: {}, month: {}", tenantId, yearMonth);
            return MonthlyRevenueReport.empty(yearMonth);
        }

        // Map results to DailyRevenueRow list
        List<DailyRevenueRow> dailyRows = new ArrayList<>();
        BigDecimal monthlyTotal = BigDecimal.ZERO;
        int totalWeddingCount = 0;

        int stt = 1;
        for (Object[] row : results) {
            LocalDate paymentDate = convertToLocalDate(row[0]);
            int weddingCount = ((Number) row[1]).intValue();
            BigDecimal dailyRevenue = convertToBigDecimal(row[2]);
            BigDecimal monthTotal = convertToBigDecimal(row[3]);
            BigDecimal percentage = convertToBigDecimal(row[4]);

            // Update totals (use the monthly_total from view for consistency)
            monthlyTotal = monthTotal;
            totalWeddingCount += weddingCount;

            DailyRevenueRow dailyRow = DailyRevenueRow.builder()
                    .stt(stt++)
                    .date(paymentDate)
                    .dateDisplay(formatDate(paymentDate))
                    .weddingCount(weddingCount)
                    .revenue(dailyRevenue)
                    .percentage(percentage)
                    .build();

            dailyRows.add(dailyRow);
        }

        // Build the report
        MonthlyRevenueReport report = MonthlyRevenueReport.of(
                yearMonth,
                mapToDailyRevenueList(dailyRows),
                monthlyTotal,
                totalWeddingCount
        );

        log.info("Generated monthly revenue report for tenant: {}, month: {}, total: {}, weddings: {}",
                tenantId, yearMonth, monthlyTotal, totalWeddingCount);

        return report;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public MonthlyRevenueReport getCurrentMonthRevenue() {
        return getMonthlyRevenue(YearMonth.now());
    }
// ==================== Alternative: Using JPQL with Invoice Entity ====================

    /**
     * Alternative method using JPQL instead of view.
     * Can be used if view is not available.
     *
     * @param yearMonth the year and month
     * @return MonthlyRevenueReport
     */
    public MonthlyRevenueReport getMonthlyRevenueByJpql(YearMonth yearMonth) {
        UUID tenantId = getCurrentTenantId();

        LocalDate startDate = yearMonth.atDay(1);
        LocalDate endDate = yearMonth.atEndOfMonth();

        // JPQL query to aggregate invoice data
        String jpql = """
            SELECT
                i.paymentDate,
                COUNT(i),
                SUM(i.totalAmount)
            FROM Invoice i
            WHERE i.tenantId = :tenantId
              AND i.status IN ('PARTIAL', 'PAID')
              AND i.paymentDate >= :startDate
              AND i.paymentDate <= :endDate
            GROUP BY i.paymentDate
            ORDER BY i.paymentDate
            """;

        Query query = entityManager.createQuery(jpql);
        query.setParameter("tenantId", tenantId);
        query.setParameter("startDate", startDate);
        query.setParameter("endDate", endDate);

        @SuppressWarnings("unchecked")
        List<Object[]> results = query.getResultList();

        if (results.isEmpty()) {
            return MonthlyRevenueReport.empty(yearMonth);
        }

        // First pass: calculate monthly total
        BigDecimal monthlyTotal = results.stream()
                .map(row -> convertToBigDecimal(row[2]))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Second pass: build daily rows with percentage
        List<DailyRevenueRow> dailyRows = new ArrayList<>();
        int totalWeddingCount = 0;
        int stt = 1;

        for (Object[] row : results) {
            LocalDate paymentDate = (LocalDate) row[0];
            int weddingCount = ((Number) row[1]).intValue();
            BigDecimal dailyRevenue = convertToBigDecimal(row[2]);

            // Calculate percentage
            BigDecimal percentage = BigDecimal.ZERO;
            if (monthlyTotal.compareTo(BigDecimal.ZERO) > 0) {
                percentage = dailyRevenue
                        .multiply(new BigDecimal("100"))
                        .divide(monthlyTotal, 2, RoundingMode.HALF_UP);
            }

            totalWeddingCount += weddingCount;

            DailyRevenueRow dailyRow = DailyRevenueRow.builder()
                    .stt(stt++)
                    .date(paymentDate)
                    .dateDisplay(formatDate(paymentDate))
                    .weddingCount(weddingCount)
                    .revenue(dailyRevenue)
                    .percentage(percentage)
                    .build();

            dailyRows.add(dailyRow);
        }

        return MonthlyRevenueReport.of(
                yearMonth,
                mapToDailyRevenueList(dailyRows),
                monthlyTotal,
totalWeddingCount
        );
    }

    // ==================== PDF Export (Command Injection Safe) ====================

    /**
     * {@inheritDoc}
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public byte[] exportMonthlyRevenueAsPdf(int month, int year) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("Tháng phải từ 1 đến 12");
        }
        return exportMonthlyRevenueAsPdf(YearMonth.of(year, month));
    }

    // ==================== Hall Revenue Report ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallRevenueReport getHallRevenue(int month, int year) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("Tháng phải từ 1 đến 12");
        }

        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        String sql = """
                SELECT
                    h.id                                         AS hall_id,
                    h.name                                       AS hall_name,
                    h.max_tables                                 AS max_tables,
                    COUNT(DISTINCT b.id)                         AS total_weddings,
                    COALESCE(AVG(b.table_count), 0)              AS avg_table_count,
                    COALESCE(SUM(i.total_amount), 0)             AS total_revenue,
                    CASE
                        WHEN COUNT(DISTINCT b.id) > 0
                        THEN COALESCE(SUM(i.total_amount), 0) / COUNT(DISTINCT b.id)
                        ELSE 0
                    END                                          AS avg_revenue
                FROM cat_halls h
                LEFT JOIN bkg_bookings b
                    ON  b.hall_id   = h.id
                    AND b.tenant_id = :tenantId
                    AND b.deleted_at IS NULL
                    AND b.status IN ('CONFIRMED', 'COMPLETED')
                    AND EXTRACT(MONTH FROM b.wedding_date) = :month
                    AND EXTRACT(YEAR  FROM b.wedding_date) = :year
                LEFT JOIN inv_invoices i
                    ON  i.booking_id = b.id
                    AND i.tenant_id  = :tenantId
                    AND i.status IN ('PARTIAL', 'PAID')
                WHERE h.tenant_id  = :tenantId
                  AND h.is_active  = TRUE
                  AND h.deleted_at IS NULL
                GROUP BY h.id, h.name, h.max_tables
                ORDER BY total_revenue DESC, h.name ASC
                """;

        Query query = entityManager.createNativeQuery(sql)
                .setParameter("tenantId", tenantId)
                .setParameter("month", month)
                .setParameter("year", year);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();

        HallRevenueReport report = HallRevenueReport.empty(month, year);

        for (int i = 0; i < rows.size(); i++) {
Object[] row = rows.get(i);

            UUID hallId         = row[0] instanceof UUID u ? u : UUID.fromString(row[0].toString());
            String hallName     = (String) row[1];
            int maxTables       = ((Number) row[2]).intValue();
            int totalWeddings   = ((Number) row[3]).intValue();
            int avgTableCount   = ((Number) row[4]).intValue();
            BigDecimal revenue  = new BigDecimal(row[5].toString());
            BigDecimal avgRev   = new BigDecimal(row[6].toString());

            report.getHalls().add(HallRevenueReport.HallRevenueRow.builder()
                    .stt(i + 1)
                    .hallId(hallId)
                    .hallName(hallName)
                    .maxTables(maxTables)
                    .totalWeddings(totalWeddings)
                    .avgTableCount(avgTableCount)
                    .totalRevenue(revenue)
                    .avgRevenuePerWedding(avgRev.setScale(0, RoundingMode.HALF_UP))
                    .build());
        }

        report.calculatePercents();
        return report;
    }

    /**
     * {@inheritDoc}
     * Uses Java AWT Graphics2D - no external CLI tools (OWASP Command Injection safe).
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public byte[] exportMonthlyRevenueAsPdf(YearMonth yearMonth) {
        MonthlyRevenueReport report = getMonthlyRevenue(yearMonth);

        try (java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream()) {
            // Use Java2D to render a simple PDF-like image as PNG
            int width = 794;  // A4 ~72dpi width
            int height = 1123; // A4 ~72dpi height
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
                    width, height, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = image.createGraphics();

            // Background
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.setColor(java.awt.Color.BLACK);

            int y = 60;
            // Title
            g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 18));
            g.drawString("BAO CAO DOANH THU THANG " + yearMonth.getMonthValue()
                    + "/" + yearMonth.getYear(), 40, y);
            y += 40;

            // Header row
            g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 12));
            g.drawString("STT", 40, y);
            g.drawString("Ngay", 90, y);
            g.drawString("So tiec cuoi", 200, y);
            g.drawString("Doanh thu", 360, y);
            g.drawString("Ty le (%)", 560, y);
            y += 5;
            g.drawLine(40, y, width - 40, y);
            y += 20;

            // Data rows
            g.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 11));
            if (report.getDailyReports() != null) {
                for (MonthlyRevenueReport.DailyRevenue row : report.getDailyReports()) {
g.drawString(String.valueOf(row.getStt()), 40, y);
                    g.drawString(row.getPaymentDateDisplay() != null
                            ? row.getPaymentDateDisplay() : "", 90, y);
                    g.drawString(String.valueOf(row.getWeddingCount()), 200, y);
                    g.drawString(String.format("%,.0f", row.getDailyRevenue()), 360, y);
                    g.drawString(String.format("%.2f%%", row.getRevenuePercent()), 560, y);
                    y += 22;
                    if (y > height - 80) break;
                }
            }

            // Total
            y += 10;
            g.drawLine(40, y, width - 40, y);
            y += 20;
            g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 12));
            g.drawString("Tong doanh thu: " + String.format("%,.0f VND", report.getMonthlyTotal()), 40, y);

            g.dispose();
            javax.imageio.ImageIO.write(image, "png", baos);
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate PDF report: {}", e.getMessage(), e);
            throw new BadRequestException("Khong the tao bao cao PDF");
        }
    }

    // ==================== Menu & Service Report ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public MenuServiceReport getMenuServiceReport(int month, int year) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("Tháng phải từ 1 đến 12");
        }

        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        String foodSql = """
                SELECT
                    f.id,
                    f.name,
                    COALESCE(f.category, ''),
                    f.unit_price,
                    COUNT(DISTINCT bf.booking_id)                 AS order_count,
                    COALESCE(SUM(bf.quantity), 0)                 AS total_quantity,
                    COALESCE(SUM(bf.unit_price * bf.quantity), 0) AS total_revenue
                FROM cat_foods f
                JOIN bkg_booking_foods bf
                    ON  bf.food_id   = f.id
                    AND bf.tenant_id = :tenantId
                JOIN bkg_bookings b
                    ON  b.id         = bf.booking_id
                    AND b.tenant_id  = :tenantId
                    AND b.deleted_at IS NULL
                    AND b.status IN ('CONFIRMED', 'COMPLETED')
                    AND EXTRACT(MONTH FROM b.wedding_date) = :month
                    AND EXTRACT(YEAR  FROM b.wedding_date) = :year
                WHERE f.tenant_id  = :tenantId
                  AND f.deleted_at IS NULL
                GROUP BY f.id, f.name, f.category, f.unit_price
                ORDER BY total_revenue DESC, f.name ASC
                """;

        String serviceSql = """
                SELECT
                    s.id,
                    s.name,
                    COALESCE(s.unit, ''),
                    s.unit_price,
COUNT(DISTINCT bs.booking_id)                 AS order_count,
                    COALESCE(SUM(bs.quantity), 0)                 AS total_quantity,
                    COALESCE(SUM(bs.unit_price * bs.quantity), 0) AS total_revenue
                FROM cat_services s
                JOIN bkg_booking_services bs
                    ON  bs.service_id = s.id
                    AND bs.tenant_id  = :tenantId
                JOIN bkg_bookings b
                    ON  b.id          = bs.booking_id
                    AND b.tenant_id   = :tenantId
                    AND b.deleted_at  IS NULL
                    AND b.status IN ('CONFIRMED', 'COMPLETED')
                    AND EXTRACT(MONTH FROM b.wedding_date) = :month
                    AND EXTRACT(YEAR  FROM b.wedding_date) = :year
                WHERE s.tenant_id  = :tenantId
                  AND s.deleted_at IS NULL
                GROUP BY s.id, s.name, s.unit, s.unit_price
                ORDER BY total_revenue DESC, s.name ASC
                """;

        @SuppressWarnings("unchecked")
        List<Object[]> foodRows = entityManager.createNativeQuery(foodSql)
                .setParameter("tenantId", tenantId)
                .setParameter("month", month)
                .setParameter("year", year)
                .getResultList();

        @SuppressWarnings("unchecked")
        List<Object[]> serviceRows = entityManager.createNativeQuery(serviceSql)
                .setParameter("tenantId", tenantId)
                .setParameter("month", month)
                .setParameter("year", year)
                .getResultList();

        MenuServiceReport report = MenuServiceReport.empty(month, year);

        BigDecimal totalFoodRevenue = BigDecimal.ZERO;
        int totalFoodOrders = 0;
        for (int i = 0; i < foodRows.size(); i++) {
            Object[] row = foodRows.get(i);
            UUID foodId        = row[0] instanceof UUID u ? u : UUID.fromString(row[0].toString());
            String foodName    = (String) row[1];
            String category    = (String) row[2];
            BigDecimal unitPrc = new BigDecimal(row[3].toString());
            int orderCount     = ((Number) row[4]).intValue();
            int totalQty       = ((Number) row[5]).intValue();
            BigDecimal revenue = new BigDecimal(row[6].toString());

            totalFoodRevenue = totalFoodRevenue.add(revenue);
            totalFoodOrders += orderCount;

            report.getFoods().add(MenuServiceReport.FoodRow.builder()
                    .stt(i + 1)
                    .foodId(foodId)
                    .foodName(foodName)
                    .category(category)
                    .unitPrice(unitPrc)
                    .orderCount(orderCount)
                    .totalQuantity(totalQty)
                    .totalRevenue(revenue)
                    .build());
        }
        report.setTotalFoodRevenue(totalFoodRevenue);
        report.setTotalFoodOrderCount(totalFoodOrders);
report.calculateFoodPercents();

        BigDecimal totalServiceRevenue = BigDecimal.ZERO;
        int totalServiceOrders = 0;
        for (int i = 0; i < serviceRows.size(); i++) {
            Object[] row = serviceRows.get(i);
            UUID serviceId     = row[0] instanceof UUID u ? u : UUID.fromString(row[0].toString());
            String svcName     = (String) row[1];
            String unit        = (String) row[2];
            BigDecimal unitPrc = new BigDecimal(row[3].toString());
            int orderCount     = ((Number) row[4]).intValue();
            int totalQty       = ((Number) row[5]).intValue();
            BigDecimal revenue = new BigDecimal(row[6].toString());

            totalServiceRevenue = totalServiceRevenue.add(revenue);
            totalServiceOrders += orderCount;

            report.getServices().add(MenuServiceReport.ServiceRow.builder()
                    .stt(i + 1)
                    .serviceId(serviceId)
                    .serviceName(svcName)
                    .unit(unit)
                    .unitPrice(unitPrc)
                    .orderCount(orderCount)
                    .totalQuantity(totalQty)
                    .totalRevenue(revenue)
                    .build());
        }
        report.setTotalServiceRevenue(totalServiceRevenue);
        report.setTotalServiceOrderCount(totalServiceOrders);
        report.calculateServicePercents();

        return report;
    }

    // ==================== Booking Status Report ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public BookingStatusReport getBookingStatusReport(int month, int year) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("Tháng phải từ 1 đến 12");
        }

        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        String statusSql = """
                SELECT
                    status::TEXT,
                    COUNT(*) AS booking_count
                FROM bkg_bookings
                WHERE tenant_id  = :tenantId
                  AND deleted_at IS NULL
                  AND EXTRACT(MONTH FROM wedding_date) = :month
                  AND EXTRACT(YEAR  FROM wedding_date) = :year
                GROUP BY status
                ORDER BY status
                """;

        String shiftSql = """
                SELECT
                    shift::TEXT,
                    COUNT(*) AS booking_count
                FROM bkg_bookings
                WHERE tenant_id  = :tenantId
                  AND deleted_at IS NULL
                  AND EXTRACT(MONTH FROM wedding_date) = :month
                  AND EXTRACT(YEAR  FROM wedding_date) = :year
                GROUP BY shift
                ORDER BY shift
                """;

        @SuppressWarnings("unchecked")
        List<Object[]> statusRows = entityManager.createNativeQuery(statusSql)
                .setParameter("tenantId", tenantId)
                .setParameter("month", month)
.setParameter("year", year)
                .getResultList();

        @SuppressWarnings("unchecked")
        List<Object[]> shiftRows = entityManager.createNativeQuery(shiftSql)
                .setParameter("tenantId", tenantId)
                .setParameter("month", month)
                .setParameter("year", year)
                .getResultList();

        BookingStatusReport report = BookingStatusReport.empty(month, year);

        int totalBookings = 0;
        for (Object[] row : statusRows) {
            String status = (String) row[0];
            int count     = ((Number) row[1]).intValue();
            totalBookings += count;

            String display = switch (status) {
                case "PENDING"   -> "Chờ xác nhận";
                case "CONFIRMED" -> "Đã xác nhận";
                case "COMPLETED" -> "Hoàn thành";
                case "CANCELLED" -> "Đã hủy";
                default          -> status;
            };

            report.getStatusRows().add(BookingStatusReport.StatusRow.builder()
                    .status(status)
                    .statusDisplay(display)
                    .count(count)
                    .build());

            switch (status) {
                case "PENDING"   -> report.setPendingCount(count);
                case "CONFIRMED" -> report.setConfirmedCount(count);
                case "COMPLETED" -> report.setCompletedCount(count);
                case "CANCELLED" -> report.setCancelledCount(count);
            }
        }
        report.setTotalBookings(totalBookings);

        for (Object[] row : shiftRows) {
            String shift = (String) row[0];
            int count    = ((Number) row[1]).intValue();
            String display = "MORNING".equals(shift) ? "Ca trưa" : "Ca tối";

            report.getShiftRows().add(BookingStatusReport.ShiftRow.builder()
                    .shift(shift)
                    .shiftDisplay(display)
                    .count(count)
                    .build());

            if ("MORNING".equals(shift)) report.setMorningCount(count);
            else report.setEveningCount(count);
        }

        report.calculatePercents();
        return report;
    }

    // ==================== Financial Report ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FinancialReport getFinancialReport(int month, int year) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("Tháng phải từ 1 đến 12");
        }

        UUID tenantId = TenantContext.requireCurrentTenantUUID();

        String invoiceSql = """
                SELECT
                    i.status::TEXT,
                    COUNT(*)                                              AS invoice_count,
                    COALESCE(SUM(i.total_amount), 0)                      AS total_invoiced,
                    COALESCE(SUM(i.total_amount - i.remaining_amount), 0) AS collected,
COALESCE(SUM(i.remaining_amount), 0)                  AS remaining,
                    COALESCE(SUM(i.penalty_amount), 0)                    AS penalty
                FROM inv_invoices i
                JOIN bkg_bookings b
                    ON  b.id         = i.booking_id
                    AND b.tenant_id  = :tenantId
                    AND b.deleted_at IS NULL
                    AND EXTRACT(MONTH FROM b.wedding_date) = :month
                    AND EXTRACT(YEAR  FROM b.wedding_date) = :year
                WHERE i.tenant_id = :tenantId
                GROUP BY i.status
                ORDER BY i.status
                """;

        String paymentSql = """
                SELECT
                    p.payment_method::TEXT,
                    COUNT(*)                    AS payment_count,
                    COALESCE(SUM(p.amount), 0)  AS total_amount
                FROM inv_payments p
                JOIN inv_invoices i
                    ON  i.id        = p.invoice_id
                    AND i.tenant_id = :tenantId
                JOIN bkg_bookings b
                    ON  b.id        = i.booking_id
                    AND b.tenant_id = :tenantId
                    AND b.deleted_at IS NULL
                    AND EXTRACT(MONTH FROM b.wedding_date) = :month
                    AND EXTRACT(YEAR  FROM b.wedding_date) = :year
                WHERE p.tenant_id = :tenantId
                GROUP BY p.payment_method
                ORDER BY total_amount DESC
                """;

        @SuppressWarnings("unchecked")
        List<Object[]> invoiceRows = entityManager.createNativeQuery(invoiceSql)
                .setParameter("tenantId", tenantId)
                .setParameter("month", month)
                .setParameter("year", year)
                .getResultList();

        @SuppressWarnings("unchecked")
        List<Object[]> paymentRows = entityManager.createNativeQuery(paymentSql)
                .setParameter("tenantId", tenantId)
                .setParameter("month", month)
                .setParameter("year", year)
                .getResultList();

        FinancialReport report = FinancialReport.empty(month, year);

        BigDecimal totalInvoiced  = BigDecimal.ZERO;
        BigDecimal totalCollected = BigDecimal.ZERO;
        BigDecimal totalRemaining = BigDecimal.ZERO;
        BigDecimal totalPenalty   = BigDecimal.ZERO;
        int totalCount = 0;

        for (Object[] row : invoiceRows) {
            String status      = (String) row[0];
            int count          = ((Number) row[1]).intValue();
            BigDecimal inv     = new BigDecimal(row[2].toString());
            BigDecimal col     = new BigDecimal(row[3].toString());
            BigDecimal rem     = new BigDecimal(row[4].toString());
            BigDecimal pen     = new BigDecimal(row[5].toString());

            totalInvoiced  = totalInvoiced.add(inv);
            totalCollected = totalCollected.add(col);
totalRemaining = totalRemaining.add(rem);
            totalPenalty   = totalPenalty.add(pen);
            totalCount    += count;

            String display = switch (status) {
                case "UNPAID"  -> "Chưa thanh toán";
                case "PARTIAL" -> "Thanh toán một phần";
                case "PAID"    -> "Đã thanh toán";
                default        -> status;
            };

            report.getInvoiceStatusRows().add(FinancialReport.InvoiceStatusRow.builder()
                    .status(status)
                    .statusDisplay(display)
                    .count(count)
                    .totalAmount(inv)
                    .totalCollected(col)
                    .totalRemaining(rem)
                    .build());

            switch (status) {
                case "PAID"    -> report.setPaidCount(count);
                case "PARTIAL" -> report.setPartialCount(count);
                case "UNPAID"  -> report.setUnpaidCount(count);
            }
        }
        report.setTotalInvoiceCount(totalCount);
        report.setTotalInvoiced(totalInvoiced);
        report.setTotalCollected(totalCollected);
        report.setTotalRemaining(totalRemaining);
        report.setTotalPenalty(totalPenalty);

        for (Object[] row : paymentRows) {
            String method      = (String) row[0];
            int count          = ((Number) row[1]).intValue();
            BigDecimal amount  = new BigDecimal(row[2].toString());

            String display = switch (method) {
                case "CASH"     -> "Tiền mặt";
                case "TRANSFER" -> "Chuyển khoản";
                case "VNPAY"    -> "VNPay";
                default         -> method;
            };

            report.getPaymentMethodRows().add(FinancialReport.PaymentMethodRow.builder()
                    .method(method)
                    .methodDisplay(display)
                    .paymentCount(count)
                    .totalAmount(amount)
                    .build());
        }

        report.calculatePercents();
        return report;
    }

    // ==================== Helper Methods ====================

    /**
     * Gets current tenant ID from TenantContext.
     * Multi-tenant isolation: Ensures all operations are scoped to the authenticated user's tenant.
     *
     * @return the current tenant UUID
     * @throws IllegalStateException if tenant context is not set
     */
    private UUID getCurrentTenantId() {
        return TenantContext.requireCurrentTenantUUID();
    }

    /**
     * Converts Object to LocalDate (handles java.sql.Date).
     */
    private LocalDate convertToLocalDate(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDate) return (LocalDate) value;
        if (value instanceof Date) return ((Date) value).toLocalDate();
        if (value instanceof java.sql.Timestamp) {
            return ((java.sql.Timestamp) value).toLocalDateTime().toLocalDate();
        }
throw new IllegalArgumentException("Cannot convert to LocalDate: " + value.getClass());
    }

    /**
     * Converts Object to BigDecimal.
     */
    private BigDecimal convertToBigDecimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        throw new IllegalArgumentException("Cannot convert to BigDecimal: " + value.getClass());
    }

    /**
     * Formats LocalDate to dd/MM/yyyy.
     */
    private String formatDate(LocalDate date) {
        if (date == null) return "";
        return String.format("%02d/%02d/%d",
                date.getDayOfMonth(), date.getMonthValue(), date.getYear());
    }

    /**
     * Maps DailyRevenueRow list to MonthlyRevenueReport.DailyRevenue list.
     */
    private List<MonthlyRevenueReport.DailyRevenue> mapToDailyRevenueList(List<DailyRevenueRow> rows) {
        List<MonthlyRevenueReport.DailyRevenue> result = new ArrayList<>();

        for (DailyRevenueRow row : rows) {
            MonthlyRevenueReport.DailyRevenue daily = MonthlyRevenueReport.DailyRevenue.builder()
                    .stt(row.getStt())
                    .paymentDate(row.getDate())
                    .paymentDateDisplay(row.getDateDisplay())
                    .weddingCount(row.getWeddingCount())
                    .dailyRevenue(row.getRevenue())
                    .revenuePercent(row.getPercentage())
                    .build();

            result.add(daily);
        }

        return result;
    }
}
