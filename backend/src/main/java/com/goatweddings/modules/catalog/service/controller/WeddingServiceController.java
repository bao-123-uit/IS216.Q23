package com.goatweddings.modules.catalog.service.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.catalog.service.dto.WeddingServiceRequest;
import com.goatweddings.modules.catalog.service.dto.WeddingServiceResponse;
import com.goatweddings.modules.catalog.service.service.WeddingServiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST Controller for WeddingService management.
 * Implements QD2 (Service catalog) endpoints with CRUD operations.
 *
 * <p>Maximum 20 services per tenant (QD2).</p>
 *
 * <p>Examples of services:</p>
 * <ul>
 *   <li>Chụp ảnh cưới (Photography)</li>
 *   <li>Ban nhạc sống (Live band)</li>
 *   <li>Trang trí hoa (Flower decoration)</li>
 *   <li>MC dẫn chương trình (MC service)</li>
 *   <li>Thuê xe hoa (Car rental)</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/services")
@RequiredArgsConstructor
@Tag(name = "Wedding Services", description = "Wedding service catalog management APIs (QD2)")
public class WeddingServiceController {

    private final WeddingServiceService weddingServiceService;

    // ==================== CRUD Endpoints ====================

    /**
     * GET /services - Get all services with pagination.
     */
    @GetMapping
    @Operation(summary = "Get all services", description = "QD2: Get paginated list of wedding services")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<PagedResponse<WeddingServiceResponse>>> getAllServices(
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {

        log.debug("GET /services - pageable: {}", pageable);
        PagedResponse<WeddingServiceResponse> response = weddingServiceService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách dịch vụ thành công", response));
    }

    /**
     * GET /services/{id} - Get service by ID.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get service by ID", description = "Get a specific wedding service by its ID")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> getServiceById(
            @Parameter(description = "Service ID") @PathVariable UUID id) {

        log.debug("GET /services/{}", id);
        WeddingServiceResponse response = weddingServiceService.getById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin dịch vụ thành công", response));
    }

    /**
     * POST /services - Create a new service.
     */
    @PostMapping
    @Operation(summary = "Create service", description = "Create a new wedding service (max 20 per tenant)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> createService(
            @Valid @RequestBody WeddingServiceRequest request) {

        log.info("POST /services - code: {}, name: {}", request.getCode(), request.getName());
        WeddingServiceResponse response = weddingServiceService.create(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo dịch vụ thành công", response));
    }

    /**
     * PUT /services/{id} - Update an existing service.
     */
    @PutMapping("/{id}")
    @Operation(summary = "Update service", description = "Update an existing wedding service")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> updateService(
            @Parameter(description = "Service ID") @PathVariable UUID id,
            @Valid @RequestBody WeddingServiceRequest request) {

        log.info("PUT /services/{} - code: {}, name: {}", id, request.getCode(), request.getName());
        WeddingServiceResponse response = weddingServiceService.update(id, request);
        return ResponseEntity.ok(ApiResponse.updated(response));
    }

    /**
     * DELETE /services/{id} - Delete a service (soft delete).
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete service", description = "Soft delete a wedding service")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> deleteService(
            @Parameter(description = "Service ID") @PathVariable UUID id) {

        log.info("DELETE /services/{}", id);
        weddingServiceService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa dịch vụ thành công"));
    }

    // ==================== Query Endpoints ====================

    /**
     * GET /services/list - Get all services without pagination.
     */
    @GetMapping("/list")
    @Operation(summary = "Get all services list", description = "Get all wedding services without pagination")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<WeddingServiceResponse>>> getAllServicesList() {

        log.debug("GET /services/list");
        List<WeddingServiceResponse> response = weddingServiceService.getAllList();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách dịch vụ thành công", response));
    }

    /**
     * GET /services/active - Get all active services.
     */
    @GetMapping("/active")
    @Operation(summary = "Get active services", description = "Get all active wedding services for booking")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<WeddingServiceResponse>>> getActiveServices() {

        log.debug("GET /services/active");
        List<WeddingServiceResponse> response = weddingServiceService.getAllActive();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách dịch vụ hoạt động thành công", response));
    }

    /**
     * GET /services/code/{code} - Get service by code.
     */
    @GetMapping("/code/{code}")
    @Operation(summary = "Get service by code", description = "Get a specific wedding service by its code")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> getServiceByCode(
            @Parameter(description = "Service code") @PathVariable String code) {

        log.debug("GET /services/code/{}", code);
        WeddingServiceResponse response = weddingServiceService.getByCode(code);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin dịch vụ thành công", response));
    }

    /**
     * GET /services/search - Search services by name.
     */
    @GetMapping("/search")
    @Operation(summary = "Search services by name", description = "Search wedding services by name (case-insensitive)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<WeddingServiceResponse>>> searchServicesByName(
            @Parameter(description = "Search term") @RequestParam String name) {

        log.debug("GET /services/search?name={}", name);
        List<WeddingServiceResponse> response = weddingServiceService.searchByName(name);
        return ResponseEntity.ok(ApiResponse.success("Tìm kiếm dịch vụ thành công", response));
    }

    /**
     * GET /services/check-code - Check if service code exists.
     */
    @GetMapping("/check-code")
    @Operation(summary = "Check if code exists", description = "Check if a service code already exists")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<Boolean>> checkCodeExists(
            @Parameter(description = "Service code") @RequestParam String code,
            @Parameter(description = "Exclude ID (for updates)") @RequestParam(required = false) UUID excludeId) {

        log.debug("GET /services/check-code?code={}&excludeId={}", code, excludeId);
        boolean exists = excludeId != null
                ? weddingServiceService.existsByCodeAndIdNot(code, excludeId)
                : weddingServiceService.existsByCode(code);
        return ResponseEntity.ok(ApiResponse.success("Kiểm tra mã dịch vụ thành công", exists));
    }

    /**
     * GET /services/count - Get total count of services.
     */
    @GetMapping("/count")
    @Operation(summary = "Get total count", description = "Get total count of wedding services for current tenant")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<Long>> getTotalCount() {

        log.debug("GET /services/count");
        long count = weddingServiceService.getTotalCount();
        return ResponseEntity.ok(ApiResponse.success("Lấy số lượng dịch vụ thành công", count));
    }

    /**
     * GET /services/can-add - Check if more services can be added (max 20).
     */
    @GetMapping("/can-add")
    @Operation(summary = "Check if can add more", description = "Check if tenant can add more wedding services (max 20 per QD2)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Boolean>> canAddMore() {

        log.debug("GET /services/can-add");
        boolean canAdd = weddingServiceService.canAddMore();
        return ResponseEntity.ok(ApiResponse.success("Kiểm tra giới hạn dịch vụ thành công", canAdd));
    }

    /**
     * GET /services/remaining-capacity - Get remaining capacity.
     */
    @GetMapping("/remaining-capacity")
    @Operation(summary = "Get remaining capacity", description = "Get number of services that can still be added")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Integer>> getRemainingCapacity() {

        log.debug("GET /services/remaining-capacity");
        int remaining = weddingServiceService.getRemainingCapacity();
        return ResponseEntity.ok(ApiResponse.success("Lấy số lượng dịch vụ còn có thể thêm thành công", remaining));
    }

    // ==================== Business Operation Endpoints ====================

    /**
     * PATCH /services/{id}/activate - Activate a service.
     */
    @PatchMapping("/{id}/activate")
    @Operation(summary = "Activate service", description = "Activate a wedding service")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> activateService(
            @Parameter(description = "Service ID") @PathVariable UUID id) {

        log.info("PATCH /services/{}/activate", id);
        WeddingServiceResponse response = weddingServiceService.activate(id);
        return ResponseEntity.ok(ApiResponse.success("Kích hoạt dịch vụ thành công", response));
    }

    /**
     * PATCH /services/{id}/deactivate - Deactivate a service.
     */
    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate service", description = "Deactivate a wedding service")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> deactivateService(
            @Parameter(description = "Service ID") @PathVariable UUID id) {

        log.info("PATCH /services/{}/deactivate", id);
        WeddingServiceResponse response = weddingServiceService.deactivate(id);
        return ResponseEntity.ok(ApiResponse.success("Vô hiệu hóa dịch vụ thành công", response));
    }

    /**
     * PATCH /services/{id}/price - Update service unit price.
     */
    @PatchMapping("/{id}/price")
    @Operation(summary = "Update service price", description = "Update the unit price of a wedding service (price history is auto-tracked)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> updateServicePrice(
            @Parameter(description = "Service ID") @PathVariable UUID id,
            @Parameter(description = "New unit price")
            @RequestParam @NotNull @DecimalMin(value = "0", message = "Đơn giá phải >= 0") BigDecimal price) {

        log.info("PATCH /services/{}/price - newPrice: {}", id, price);
        WeddingServiceResponse response = weddingServiceService.updateUnitPrice(id, price);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật đơn giá dịch vụ thành công", response));
    }

    /**
     * PATCH /services/{id}/unit - Update service unit.
     */
    @PatchMapping("/{id}/unit")
    @Operation(summary = "Update service unit", description = "Update the unit of measurement for a wedding service")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<WeddingServiceResponse>> updateServiceUnit(
            @Parameter(description = "Service ID") @PathVariable UUID id,
            @Parameter(description = "New unit (e.g., giờ, người, bộ, lần)")
            @RequestParam(required = false) String unit) {

        log.info("PATCH /services/{}/unit - newUnit: {}", id, unit);
        WeddingServiceResponse response = weddingServiceService.updateUnit(id, unit);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật đơn vị dịch vụ thành công", response));
    }

    // ==================== Batch Endpoints ====================

    /**
     * POST /services/by-ids - Get multiple services by IDs.
     */
    @PostMapping("/by-ids")
    @Operation(summary = "Get services by IDs", description = "Get multiple wedding services by their IDs")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<WeddingServiceResponse>>> getServicesByIds(
            @Parameter(description = "List of service IDs") @RequestBody List<UUID> ids) {

        log.debug("POST /services/by-ids - count: {}", ids.size());
        List<WeddingServiceResponse> response = weddingServiceService.getByIds(ids);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách dịch vụ thành công", response));
    }

    /**
     * POST /services/active-by-ids - Get multiple active services by IDs.
     */
    @PostMapping("/active-by-ids")
    @Operation(summary = "Get active services by IDs", description = "Get multiple active wedding services by their IDs (for booking)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<WeddingServiceResponse>>> getActiveServicesByIds(
            @Parameter(description = "List of service IDs") @RequestBody List<UUID> ids) {

        log.debug("POST /services/active-by-ids - count: {}", ids.size());
        List<WeddingServiceResponse> response = weddingServiceService.getActiveByIds(ids);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách dịch vụ hoạt động thành công", response));
    }

    /**
     * GET /services/{id}/calculate-price - Calculate total price for a service.
     */
    @GetMapping("/{id}/calculate-price")
    @Operation(summary = "Calculate total price", description = "Calculate total price for a service with given quantity")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<BigDecimal>> calculateTotalPrice(
            @Parameter(description = "Service ID") @PathVariable UUID id,
            @Parameter(description = "Quantity") @RequestParam @Min(1) int quantity) {

        log.debug("GET /services/{}/calculate-price?quantity={}", id, quantity);
        BigDecimal totalPrice = weddingServiceService.calculateTotalPrice(id, quantity);
        return ResponseEntity.ok(ApiResponse.success("Tính tổng giá dịch vụ thành công", totalPrice));
    }

    @PostMapping("/check-duplicates")
    @Operation(summary = "Check service duplicates", description = "Batch-check service codes, names and image paths for duplicates before bulk import")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, List<String>>>> checkDuplicates(
            @RequestBody Map<String, List<String>> request) {

        List<String> codes = request.getOrDefault("codes", List.of());
        List<String> names = request.getOrDefault("names", List.of());
        List<String> imagePaths = request.getOrDefault("imagePaths", List.of());
        Map<String, List<String>> result = weddingServiceService.checkDuplicates(codes, names, imagePaths);
        return ResponseEntity.ok(ApiResponse.success("OK", result));
    }
}
