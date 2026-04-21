package com.goatweddings.modules.catalog.food.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.catalog.food.dto.FoodRequest;
import com.goatweddings.modules.catalog.food.dto.FoodResponse;
import com.goatweddings.modules.catalog.food.service.FoodService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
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
 * REST Controller for Food management.
 * Implements QD2 (Food catalog) endpoints with CRUD operations.
 *
 * <p>Food categories (QD2):</p>
 * <ul>
 *   <li>APPETIZER - Khai vị</li>
 *   <li>MAIN_COURSE - Món chính</li>
 *   <li>DESSERT - Tráng miệng</li>
 *   <li>BEVERAGE - Đồ uống</li>
 * </ul>
 *
 * <p>Maximum 100 food items per tenant (QD2).</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/foods")
@RequiredArgsConstructor
@Tag(name = "Foods", description = "Food catalog management APIs (QD2)")
public class FoodController {

    private final FoodService foodService;

    // ==================== CRUD Endpoints ====================

    /**
     * GET /foods - Get all foods with pagination.
     */
    @GetMapping
    @Operation(summary = "Get all foods", description = "QD2: Get paginated list of food items")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<PagedResponse<FoodResponse>>> getAllFoods(
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {

        log.debug("GET /foods - pageable: {}", pageable);
        PagedResponse<FoodResponse> response = foodService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách món ăn thành công", response));
    }

    /**
     * GET /foods/{id} - Get food by ID.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get food by ID", description = "Get a specific food item by its ID")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<FoodResponse>> getFoodById(
            @Parameter(description = "Food ID") @PathVariable UUID id) {

        log.debug("GET /foods/{}", id);
        FoodResponse response = foodService.getById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin món ăn thành công", response));
    }

    /**
     * POST /foods - Create a new food item.
     */
    @PostMapping
    @Operation(summary = "Create food", description = "Create a new food item (max 100 per tenant)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<FoodResponse>> createFood(
            @Valid @RequestBody FoodRequest request) {

        log.info("POST /foods - code: {}, name: {}", request.getCode(), request.getName());
        FoodResponse response = foodService.create(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo món ăn thành công", response));
    }

    /**
     * PUT /foods/{id} - Update an existing food item.
     */
    @PutMapping("/{id}")
    @Operation(summary = "Update food", description = "Update an existing food item")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<FoodResponse>> updateFood(
            @Parameter(description = "Food ID") @PathVariable UUID id,
            @Valid @RequestBody FoodRequest request) {

        log.info("PUT /foods/{} - code: {}, name: {}", id, request.getCode(), request.getName());
        FoodResponse response = foodService.update(id, request);
        return ResponseEntity.ok(ApiResponse.updated(response));
    }

    /**
     * DELETE /foods/{id} - Delete a food item (soft delete).
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete food", description = "Soft delete a food item")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> deleteFood(
            @Parameter(description = "Food ID") @PathVariable UUID id) {

        log.info("DELETE /foods/{}", id);
        foodService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa món ăn thành công"));
    }

    // ==================== Query Endpoints ====================

    /**
     * GET /foods/list - Get all foods without pagination.
     */
    @GetMapping("/list")
    @Operation(summary = "Get all foods list", description = "Get all food items without pagination")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<FoodResponse>>> getAllFoodsList() {

        log.debug("GET /foods/list");
        List<FoodResponse> response = foodService.getAllList();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách món ăn thành công", response));
    }

    /**
     * GET /foods/active - Get all active foods.
     */
    @GetMapping("/active")
    @Operation(summary = "Get active foods", description = "Get all active food items for booking")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<FoodResponse>>> getActiveFoods() {

        log.debug("GET /foods/active");
        List<FoodResponse> response = foodService.getAllActive();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách món ăn hoạt động thành công", response));
    }

    /**
     * GET /foods/code/{code} - Get food by code.
     */
    @GetMapping("/code/{code}")
    @Operation(summary = "Get food by code", description = "Get a specific food item by its code")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<FoodResponse>> getFoodByCode(
            @Parameter(description = "Food code") @PathVariable String code) {

        log.debug("GET /foods/code/{}", code);
        FoodResponse response = foodService.getByCode(code);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin món ăn thành công", response));
    }

    /**
     * GET /foods/category/{category} - Get foods by category.
     */
    @GetMapping("/category/{category}")
    @Operation(summary = "Get foods by category", description = "Get all food items by category (APPETIZER, MAIN_COURSE, DESSERT, BEVERAGE)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<FoodResponse>>> getFoodsByCategory(
            @Parameter(description = "Food category") @PathVariable String category) {

        log.debug("GET /foods/category/{}", category);
        List<FoodResponse> response = foodService.getByCategory(category.toUpperCase());
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách món ăn theo danh mục thành công", response));
    }

    /**
     * GET /foods/category/{category}/active - Get active foods by category.
     */
    @GetMapping("/category/{category}/active")
    @Operation(summary = "Get active foods by category", description = "Get all active food items by category")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<FoodResponse>>> getActiveFoodsByCategory(
            @Parameter(description = "Food category") @PathVariable String category) {

        log.debug("GET /foods/category/{}/active", category);
        List<FoodResponse> response = foodService.getActiveByCategory(category.toUpperCase());
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách món ăn hoạt động theo danh mục thành công", response));
    }

    /**
     * GET /foods/search - Search foods by name.
     */
    @GetMapping("/search")
    @Operation(summary = "Search foods by name", description = "Search food items by name (case-insensitive)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<FoodResponse>>> searchFoodsByName(
            @Parameter(description = "Search term") @RequestParam String name) {

        log.debug("GET /foods/search?name={}", name);
        List<FoodResponse> response = foodService.searchByName(name);
        return ResponseEntity.ok(ApiResponse.success("Tìm kiếm món ăn thành công", response));
    }

    /**
     * GET /foods/check-code - Check if food code exists.
     */
    @GetMapping("/check-code")
    @Operation(summary = "Check if code exists", description = "Check if a food code already exists")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<Boolean>> checkCodeExists(
            @Parameter(description = "Food code") @RequestParam String code,
            @Parameter(description = "Exclude ID (for updates)") @RequestParam(required = false) UUID excludeId) {

        log.debug("GET /foods/check-code?code={}&excludeId={}", code, excludeId);
        boolean exists = excludeId != null
                ? foodService.existsByCodeAndIdNot(code, excludeId)
                : foodService.existsByCode(code);
        return ResponseEntity.ok(ApiResponse.success("Kiểm tra mã món ăn thành công", exists));
    }

    /**
     * GET /foods/count - Get total count of foods.
     */
    @GetMapping("/count")
    @Operation(summary = "Get total count", description = "Get total count of food items for current tenant")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<Long>> getTotalCount() {

        log.debug("GET /foods/count");
        long count = foodService.getTotalCount();
        return ResponseEntity.ok(ApiResponse.success("Lấy số lượng món ăn thành công", count));
    }

    /**
     * GET /foods/can-add - Check if more foods can be added (max 100).
     */
    @GetMapping("/can-add")
    @Operation(summary = "Check if can add more", description = "Check if tenant can add more food items (max 100 per QD2)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Boolean>> canAddMore() {

        log.debug("GET /foods/can-add");
        boolean canAdd = foodService.canAddMore();
        return ResponseEntity.ok(ApiResponse.success("Kiểm tra giới hạn món ăn thành công", canAdd));
    }

    // ==================== Business Operation Endpoints ====================

    /**
     * PATCH /foods/{id}/activate - Activate a food item.
     */
    @PatchMapping("/{id}/activate")
    @Operation(summary = "Activate food", description = "Activate a food item")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<FoodResponse>> activateFood(
            @Parameter(description = "Food ID") @PathVariable UUID id) {

        log.info("PATCH /foods/{}/activate", id);
        FoodResponse response = foodService.activate(id);
        return ResponseEntity.ok(ApiResponse.success("Kích hoạt món ăn thành công", response));
    }

    /**
     * PATCH /foods/{id}/deactivate - Deactivate a food item.
     */
    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Deactivate food", description = "Deactivate a food item")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<FoodResponse>> deactivateFood(
            @Parameter(description = "Food ID") @PathVariable UUID id) {

        log.info("PATCH /foods/{}/deactivate", id);
        FoodResponse response = foodService.deactivate(id);
        return ResponseEntity.ok(ApiResponse.success("Vô hiệu hóa món ăn thành công", response));
    }

    /**
     * PATCH /foods/{id}/price - Update food unit price.
     */
    @PatchMapping("/{id}/price")
    @Operation(summary = "Update food price", description = "Update the unit price of a food item (price history is auto-tracked)")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<FoodResponse>> updateFoodPrice(
            @Parameter(description = "Food ID") @PathVariable UUID id,
            @Parameter(description = "New unit price")
            @RequestParam @NotNull @DecimalMin(value = "0.01", message = "Đơn giá phải lớn hơn 0") BigDecimal price) {

        log.info("PATCH /foods/{}/price - newPrice: {}", id, price);
        FoodResponse response = foodService.updateUnitPrice(id, price);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật đơn giá món ăn thành công", response));
    }

    /**
     * PATCH /foods/{id}/category - Update food category.
     */
    @PatchMapping("/{id}/category")
    @Operation(summary = "Update food category", description = "Update the category of a food item")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<FoodResponse>> updateFoodCategory(
            @Parameter(description = "Food ID") @PathVariable UUID id,
            @Parameter(description = "New category (APPETIZER, MAIN_COURSE, DESSERT, BEVERAGE)")
            @RequestParam String category) {

        log.info("PATCH /foods/{}/category - newCategory: {}", id, category);
        FoodResponse response = foodService.updateCategory(id, category.toUpperCase());
        return ResponseEntity.ok(ApiResponse.success("Cập nhật danh mục món ăn thành công", response));
    }

    /**
     * POST /foods/check-duplicates - Batch duplicate check before xlsx import.
     */
    @PostMapping("/check-duplicates")
    @Operation(summary = "Check food duplicates", description = "Batch-check food names and image paths for duplicates before bulk import")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, List<String>>>> checkDuplicates(
            @RequestBody Map<String, List<String>> request) {

        List<String> codes = request.getOrDefault("codes", List.of());
        List<String> names = request.getOrDefault("names", List.of());
        List<String> imagePaths = request.getOrDefault("imagePaths", List.of());
        Map<String, List<String>> result = foodService.checkDuplicates(codes, names, imagePaths);
        return ResponseEntity.ok(ApiResponse.success("OK", result));
    }
}
