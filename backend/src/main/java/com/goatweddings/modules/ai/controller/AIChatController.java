package com.goatweddings.modules.ai.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.modules.ai.dto.AIChatRequest;
import com.goatweddings.modules.ai.dto.AIChatResponse;
import com.goatweddings.modules.ai.dto.ApplyPriceSuggestionRequest;
import com.goatweddings.modules.ai.dto.ApplyServicePriceRequest;
import com.goatweddings.modules.ai.dto.DashboardInsightResponse;
import com.goatweddings.modules.ai.dto.FoodInsightsResponse;
import com.goatweddings.modules.ai.dto.HallInsightsResponse;
import com.goatweddings.modules.ai.dto.InvoiceAnomalyReport;
import com.goatweddings.modules.ai.dto.ReportInsightResponse;
import com.goatweddings.modules.ai.dto.ServiceInsightsResponse;
import com.goatweddings.modules.ai.dto.ApplyScheduleRequest;
import com.goatweddings.modules.ai.dto.GuestPredictionDto;
import com.goatweddings.modules.ai.dto.StaffScheduleOptimizationDto;
import com.goatweddings.modules.ai.dto.SyncInvoiceRequest;
import com.goatweddings.modules.ai.service.AIChatService;
import com.goatweddings.modules.ai.service.DashboardInsightService;
import com.goatweddings.modules.ai.service.FoodInsightService;
import com.goatweddings.modules.ai.service.HallInsightService;
import com.goatweddings.modules.ai.service.InvoiceAnomalyService;
import com.goatweddings.modules.ai.service.ReportInsightService;
import com.goatweddings.modules.ai.service.ServiceInsightService;
import com.goatweddings.modules.ai.service.StaffScheduleService;

import java.time.LocalDate;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for GoatAI chat.
 * Provides the conversational AI endpoint used by the frontend sidebar.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@Tag(name = "GoatAI", description = "AI-powered booking assistant")
public class AIChatController {

    private final AIChatService aiChatService;
    private final DashboardInsightService dashboardInsightService;
    private final HallInsightService hallInsightService;
    private final FoodInsightService foodInsightService;
    private final ServiceInsightService serviceInsightService;
    private final InvoiceAnomalyService invoiceAnomalyService;
    private final ReportInsightService reportInsightService;
    private final StaffScheduleService staffScheduleService;

    /**
     * Process a GoatAI chat message.
     *
     * <p>Accepts the full conversation history plus optional booking context.
     * Returns the AI reply and optional suggestion cards.</p>
     *
     * @param request chat messages + booking context
     * @return AI response with message and optional entity suggestion cards
     */
    @PostMapping("/chat")
    @Operation(summary = "GoatAI chat", description = "Send a message to GoatAI and get a reply with optional suggestion cards")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<AIChatResponse>> chat(
            @Valid @RequestBody AIChatRequest request) {
        log.debug("GoatAI chat request: {} messages", request.getMessages().size());
        AIChatResponse response = aiChatService.chat(request);
        return ResponseEntity.ok(ApiResponse.success("OK", response));
    }

    /**
     * Get GoatAI dashboard insights: heatmap + staffing/capacity alerts for next 30 days.
     */
    @GetMapping("/insights")
    @Operation(summary = "GoatAI dashboard insights", description = "Returns heatmap data and alert cards for the next 30 days")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<DashboardInsightResponse>> getInsights() {
        DashboardInsightResponse response = dashboardInsightService.getInsights();
        return ResponseEntity.ok(ApiResponse.success("OK", response));
    }

    /**
     * Get GoatAI hall performance insights for the last 3 months.
     */
    @GetMapping("/hall-insights")
    @Operation(summary = "GoatAI hall insights", description = "Hall performance analysis: occupancy, revenue, trends, AI suggestions")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<HallInsightsResponse>> getHallInsights() {
        return ResponseEntity.ok(ApiResponse.success("OK", hallInsightService.getHallInsights()));
    }

    /**
     * Get GoatAI food analytics: sentiment, dynamic pricing, and menu trends.
     */
    @GetMapping("/food-insights")
    @Operation(summary = "GoatAI food insights",
               description = "Sentiment analysis, dynamic price suggestions, and menu trend analysis for the last 3 months")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<FoodInsightsResponse>> getFoodInsights() {
        return ResponseEntity.ok(ApiResponse.success("OK", foodInsightService.getFoodInsights()));
    }

    /**
     * Apply an AI-suggested price to a food item.
     * Updates cat_foods.unit_price and creates a cat_price_histories record.
     */
    @PatchMapping("/food-insights/apply-price")
    @Operation(summary = "Apply AI food price suggestion",
               description = "Updates the food's unit price and records the change in price history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> applyFoodPriceSuggestion(
            @Valid @RequestBody ApplyPriceSuggestionRequest request) {
        foodInsightService.applyPriceSuggestion(request.getFoodId(), request.getNewPrice());
        return ResponseEntity.ok(ApiResponse.success("Đã áp dụng giá mới thành công", null));
    }

    /**
     * Get GoatAI service analytics: sentiment and dynamic pricing.
     */
    @GetMapping("/service-insights")
    @Operation(summary = "GoatAI service insights",
               description = "Sentiment analysis and dynamic price suggestions for wedding services")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ServiceInsightsResponse>> getServiceInsights() {
        return ResponseEntity.ok(ApiResponse.success("OK", serviceInsightService.getServiceInsights()));
    }

    /**
     * Apply an AI-suggested price to a wedding service.
     * Updates cat_services.unit_price and creates a cat_price_histories record.
     */
    @PatchMapping("/service-insights/apply-price")
    @Operation(summary = "Apply AI service price suggestion",
               description = "Updates the service's unit price and records the change in price history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> applyServicePriceSuggestion(
            @Valid @RequestBody ApplyServicePriceRequest request) {
        serviceInsightService.applyPriceSuggestion(request.getServiceId(), request.getNewPrice());
        return ResponseEntity.ok(ApiResponse.success("Đã áp dụng giá dịch vụ mới thành công", null));
    }

    /**
     * Get GoatAI invoice anomaly report: detects mismatches in amounts, deposits,
     * overpayments and penalty errors across all invoices for this tenant.
     */
    @GetMapping("/invoice-anomalies")
    @Operation(summary = "GoatAI invoice anomaly report",
               description = "Scans all invoices for amount mismatches, deposit errors, overpayments and penalty errors")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<InvoiceAnomalyReport>> getInvoiceAnomalies() {
        return ResponseEntity.ok(ApiResponse.success("OK", invoiceAnomalyService.getAnomalyReport()));
    }

    /**
     * Sync a single invoice — re-computes all amount fields from source data
     * (booking_foods, booking_services, booking deposit) and persists the correction.
     */
    @PatchMapping("/invoice-anomalies/sync")
    @Operation(summary = "Sync invoice to correct values",
               description = "Re-computes food, service, total, penalty and deposit amounts from source booking data")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> syncInvoice(
            @Valid @RequestBody SyncInvoiceRequest request) {
        invoiceAnomalyService.syncInvoice(request.getInvoiceId());
        return ResponseEntity.ok(ApiResponse.success("Đã đồng bộ số liệu hóa đơn thành công", null));
    }

    // ── Staff Schedule Optimisation ───────────────────────────────────────────

    /**
     * GoatAI staff schedule optimisation.
     * Analyses bookings in the given date window and suggests optimal staff assignments.
     *
     * @param startDate ISO date, e.g. 2026-04-01
     * @param endDate   ISO date, e.g. 2026-04-30
     */
    @GetMapping("/staff-schedule")
    @Operation(summary = "GoatAI staff schedule optimisation",
               description = "Returns AI-suggested staff assignments for all bookings in the date range")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<StaffScheduleOptimizationDto>> getStaffSchedule(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        StaffScheduleOptimizationDto result = staffScheduleService.optimizeSchedule(
                LocalDate.parse(startDate), LocalDate.parse(endDate));
        return ResponseEntity.ok(ApiResponse.success("OK", result));
    }

    /**
     * GoatAI guest attendance prediction.
     * Estimates real guest counts for each upcoming booking based on reserve-table history.
     *
     * @param startDate ISO date, e.g. 2026-04-01
     * @param endDate   ISO date, e.g. 2026-04-30
     */
    @GetMapping("/guest-prediction")
    @Operation(summary = "GoatAI guest attendance prediction",
               description = "Predicts actual guest count and recommends food portions and staff per booking")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<GuestPredictionDto>>> getGuestPrediction(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        List<GuestPredictionDto> result = staffScheduleService.predictGuestAttendance(
                LocalDate.parse(startDate), LocalDate.parse(endDate));
        return ResponseEntity.ok(ApiResponse.success("OK", result));
    }

    /**
     * Persist the manager-approved staff schedule.
     * Updates bkg_bookings.hall_assigned_staff_ids and bkg_booking_foods.assigned_staff_ids.
     */
    @PostMapping("/staff-schedule/apply")
    @Operation(summary = "Apply approved staff schedule",
               description = "Saves the finalised staff assignments to bookings and booking foods")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> applyStaffSchedule(
            @Valid @RequestBody ApplyScheduleRequest request) {
        staffScheduleService.applySchedule(request);
        return ResponseEntity.ok(ApiResponse.success("Đã lưu lịch phân công thành công", null));
    }

    /**
     * GoatAI smart report: revenue forecast, narrative summary, marketing strategies
     * for the selected month/year.
     *
     * @param month 1–12
     * @param year  e.g. 2026
     */
    @GetMapping("/report-insights")
    @Operation(summary = "GoatAI smart report",
               description = "Revenue forecast (linear regression), Vietnamese text summary, and seasonal marketing strategies")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ReportInsightResponse>> getReportInsights(
            @RequestParam int month,
            @RequestParam int year) {
        return ResponseEntity.ok(ApiResponse.success("OK",
                reportInsightService.getReportInsight(month, year)));
    }
}
