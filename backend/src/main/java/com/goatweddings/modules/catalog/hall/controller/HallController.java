package com.goatweddings.modules.catalog.hall.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.catalog.hall.dto.*;
import com.goatweddings.modules.catalog.hall.service.HallService;
import com.goatweddings.modules.catalog.hall.service.HallTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST Controller for Hall and HallType management.
 * Implements BM1 (Hall list) and QD1 (Hall types) endpoints.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Halls", description = "Wedding hall management APIs (BM1, QD1)")
public class HallController {

    private final HallService hallService;
    private final HallTypeService hallTypeService;

    // ==================== Hall Endpoints (BM1) ====================

    /**
     * GET /halls - Get all halls with pagination (BM1 list view).
     */
    @GetMapping("/halls")
    @Operation(summary = "Get all halls", description = "BM1: Get paginated list of halls with hall type info")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<PagedResponse<HallResponse>>> getAllHalls(
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {

        log.debug("GET /halls - pageable: {}", pageable);
        PagedResponse<HallResponse> response = hallService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách sảnh thành công", response));
    }

    /**
     * GET /halls/{id} - Get hall by ID.
     */
    @GetMapping("/halls/{id}")
    @Operation(summary = "Get hall by ID", description = "Get a specific hall by its ID")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<HallResponse>> getHallById(
            @Parameter(description = "Hall ID") @PathVariable UUID id) {

        log.debug("GET /halls/{}", id);
        HallResponse response = hallService.getById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin sảnh thành công", response));
    }

    /**
     * POST /halls - Create a new hall.
     */
    @PostMapping("/halls")
    @Operation(summary = "Create hall", description = "Create a new wedding hall")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<HallResponse>> createHall(
            @Valid @RequestBody HallRequest request) {

        log.info("POST /halls - name: {}", request.getName());
        HallResponse response = hallService.create(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo sảnh thành công", response));
    }

    /**
     * PUT /halls/{id} - Update an existing hall.
     */
    @PutMapping("/halls/{id}")
    @Operation(summary = "Update hall", description = "Update an existing wedding hall")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<HallResponse>> updateHall(
            @Parameter(description = "Hall ID") @PathVariable UUID id,
            @Valid @RequestBody HallRequest request) {

        log.info("PUT /halls/{} - name: {}", id, request.getName());
        HallResponse response = hallService.update(id, request);
        return ResponseEntity.ok(ApiResponse.updated(response));
    }

    /**
     * DELETE /halls/{id} - Delete a hall (soft delete).
     */
    @DeleteMapping("/halls/{id}")
    @Operation(summary = "Delete hall", description = "Soft delete a wedding hall")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> deleteHall(
            @Parameter(description = "Hall ID") @PathVariable UUID id) {

        log.info("DELETE /halls/{}", id);
        hallService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa sảnh thành công"));
    }

    /**
     * GET /halls/active - Get all active halls.
     */
    @GetMapping("/halls/active")
    @Operation(summary = "Get active halls", description = "Get all active halls for booking")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<HallResponse>>> getActiveHalls() {

        log.debug("GET /halls/active");
        List<HallResponse> response = hallService.getAllActive();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách sảnh hoạt động thành công", response));
    }

    // ==================== Hall Type Endpoints (QD1) ====================

    /**
     * GET /hall-types - Get all hall types (QD1).
     */
    @GetMapping("/hall-types")
    @Operation(summary = "Get all hall types", description = "QD1: Get list of hall types with min table prices")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<HallTypeResponse>>> getAllHallTypes() {

        log.debug("GET /hall-types");
        List<HallTypeResponse> response = hallTypeService.getAllList();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách loại sảnh thành công", response));
    }

    /**
     * GET /hall-types/active - Get active hall types.
     */
    @GetMapping("/hall-types/active")
    @Operation(summary = "Get active hall types", description = "Get all active hall types for dropdown")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<HallTypeResponse>>> getActiveHallTypes() {

        log.debug("GET /hall-types/active");
        List<HallTypeResponse> response = hallTypeService.getAllActive();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách loại sảnh hoạt động thành công", response));
    }

    /**
     * GET /hall-types/{id} - Get hall type by ID.
     */
    @GetMapping("/hall-types/{id}")
    @Operation(summary = "Get hall type by ID", description = "Get a specific hall type by its ID")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public ResponseEntity<ApiResponse<HallTypeResponse>> getHallTypeById(
            @Parameter(description = "Hall Type ID") @PathVariable UUID id) {

        log.debug("GET /hall-types/{}", id);
        HallTypeResponse response = hallTypeService.getById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin loại sảnh thành công", response));
    }

    /**
     * POST /hall-types - Create a new hall type.
     */
    @PostMapping("/hall-types")
    @Operation(summary = "Create hall type", description = "Create a new hall type (QD1: A-E)")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<HallTypeResponse>> createHallType(
            @Valid @RequestBody HallTypeRequest request) {

        log.info("POST /hall-types - code: {}", request.getCode());
        HallTypeResponse response = hallTypeService.create(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo loại sảnh thành công", response));
    }

    /**
     * PUT /hall-types/{id} - Update an existing hall type.
     */
    @PutMapping("/hall-types/{id}")
    @Operation(summary = "Update hall type", description = "Update an existing hall type")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<HallTypeResponse>> updateHallType(
            @Parameter(description = "Hall Type ID") @PathVariable UUID id,
            @Valid @RequestBody HallTypeRequest request) {

        log.info("PUT /hall-types/{} - code: {}", id, request.getCode());
        HallTypeResponse response = hallTypeService.update(id, request);
        return ResponseEntity.ok(ApiResponse.updated(response));
    }

    /**
     * DELETE /hall-types/{id} - Delete a hall type (soft delete).
     */
    @DeleteMapping("/hall-types/{id}")
    @Operation(summary = "Delete hall type", description = "Soft delete a hall type")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteHallType(
            @Parameter(description = "Hall Type ID") @PathVariable UUID id) {

        log.info("DELETE /hall-types/{}", id);
        hallTypeService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa loại sảnh thành công"));
    }

    /**
     * POST /hall-types/defaults - Create default hall types (A-E).
     */
    @PostMapping("/hall-types/defaults")
    @Operation(summary = "Create default hall types", description = "Create default hall types A-E with standard prices")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<HallTypeResponse>>> createDefaultHallTypes() {

        log.info("POST /hall-types/defaults");
        List<HallTypeResponse> response = hallTypeService.createDefaultTypes();
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo loại sảnh mặc định thành công", response));
    }
}
