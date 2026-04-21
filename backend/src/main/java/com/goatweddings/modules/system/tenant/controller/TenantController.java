package com.goatweddings.modules.system.tenant.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.system.tenant.dto.TenantRequest;
import com.goatweddings.modules.system.tenant.dto.TenantResponse;
import com.goatweddings.modules.system.tenant.service.TenantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for Tenant management.
 *
 * <p>Provides CRUD operations for multi-tenant management:</p>
 * <ul>
 *   <li>GET - List and retrieve tenants</li>
 *   <li>POST - Create new tenant</li>
 *   <li>PUT - Update tenant information</li>
 *   <li>DELETE - Soft delete tenant</li>
 * </ul>
 *
 * <p>All endpoints require ADMIN role.</p>
 *
 * @see TenantService
 * @see TenantRequest
 * @see TenantResponse
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/tenants")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Tenant Management", description = "APIs for managing tenants (wedding restaurants) - ADMIN only")
public class TenantController {

    private final TenantService tenantService;

    // ==================== GET Endpoints ====================

    /**
     * Gets all tenants with pagination.
     *
     * @param page      page number (0-indexed)
     * @param size      page size
     * @param sortBy    field to sort by
     * @param sortDir   sort direction (asc/desc)
     * @return paginated list of tenants
     */
    @GetMapping
    @Operation(
            summary = "Get all tenants",
            description = "Retrieves all tenants with pagination support. " +
                    "Returns both active and inactive tenants."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenants retrieved successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Not authenticated"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Access denied - ADMIN role required"
            )
    })
    public ResponseEntity<ApiResponse<PagedResponse<TenantResponse>>> getAllTenants(
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Field to sort by")
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Sort direction (asc/desc)")
            @RequestParam(defaultValue = "desc") String sortDir) {

        log.debug("Getting all tenants - page: {}, size: {}, sortBy: {}, sortDir: {}",
                page, size, sortBy, sortDir);

        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        PagedResponse<TenantResponse> response = tenantService.findAll(pageable);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách tenant thành công", response)
        );
    }

    /**
     * Gets all active tenants.
     *
     * @return list of active tenants
     */
    @GetMapping("/active")
    @Operation(
            summary = "Get all active tenants",
            description = "Retrieves only active tenants. Useful for dropdowns and selections."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Active tenants retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<List<TenantResponse>>> getActiveTenants() {
        log.debug("Getting all active tenants");

        List<TenantResponse> tenants = tenantService.findAllActive();

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách tenant đang hoạt động thành công", tenants)
        );
    }

    /**
     * Gets a tenant by ID.
     *
     * @param id the tenant UUID
     * @return the tenant details
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Get tenant by ID",
            description = "Retrieves a specific tenant by its UUID."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenant retrieved successfully",
                    content = @Content(schema = @Schema(implementation = TenantResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<TenantResponse>> getTenantById(
            @Parameter(description = "Tenant UUID", required = true)
            @PathVariable UUID id) {

        log.debug("Getting tenant by ID: {}", id);

        TenantResponse tenant = tenantService.findById(id);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy thông tin tenant thành công", tenant)
        );
    }

    /**
     * Gets a tenant by code.
     *
     * @param code the tenant code
     * @return the tenant details
     */
    @GetMapping("/code/{code}")
    @Operation(
            summary = "Get tenant by code",
            description = "Retrieves a specific tenant by its unique code. " +
                    "Code lookup is case-insensitive."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenant retrieved successfully",
                    content = @Content(schema = @Schema(implementation = TenantResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<TenantResponse>> getTenantByCode(
            @Parameter(description = "Tenant code (e.g., GOATWEDDING01)", required = true)
            @PathVariable String code) {

        log.debug("Getting tenant by code: {}", code);

        TenantResponse tenant = tenantService.findByCode(code);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy thông tin tenant thành công", tenant)
        );
    }

    /**
     * Searches tenants by keyword.
     *
     * @param keyword   search keyword (matches name or code)
     * @param page      page number
     * @param size      page size
     * @return paginated search results
     */
    @GetMapping("/search")
    @Operation(
            summary = "Search tenants",
            description = "Searches tenants by name or code. " +
                    "Returns paginated results matching the keyword."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Search completed successfully"
            )
    })
    public ResponseEntity<ApiResponse<PagedResponse<TenantResponse>>> searchTenants(
            @Parameter(description = "Search keyword", required = true)
            @RequestParam String keyword,
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size) {

        log.debug("Searching tenants with keyword: {}", keyword);

        Pageable pageable = PageRequest.of(page, size, Sort.by("name").ascending());
        PagedResponse<TenantResponse> response = tenantService.search(keyword, pageable);

        return ResponseEntity.ok(
                ApiResponse.success("Tìm kiếm tenant thành công", response)
        );
    }

    /**
     * Checks if a tenant code exists.
     *
     * @param code the tenant code to check
     * @return true if code exists
     */
    @GetMapping("/exists/code/{code}")
    @Operation(
            summary = "Check if tenant code exists",
            description = "Checks if a tenant with the given code already exists. " +
                    "Useful for validation before creating a new tenant."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Check completed successfully"
            )
    })
    public ResponseEntity<ApiResponse<Boolean>> checkCodeExists(
            @Parameter(description = "Tenant code to check", required = true)
            @PathVariable String code) {

        log.debug("Checking if tenant code exists: {}", code);

        boolean exists = tenantService.existsByCode(code);

        String message = exists
                ? "Mã tenant đã tồn tại"
                : "Mã tenant khả dụng";

        return ResponseEntity.ok(ApiResponse.success(message, exists));
    }

    // ==================== POST Endpoints ====================

    /**
     * Creates a new tenant.
     *
     * @param request the tenant creation request
     * @return the created tenant
     */
    @PostMapping
    @Operation(
            summary = "Create new tenant",
            description = "Creates a new tenant (wedding restaurant). " +
                    "The tenant code must be unique and will be normalized to uppercase."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "Tenant created successfully",
                    content = @Content(schema = @Schema(implementation = TenantResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or duplicate code/email"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Access denied - ADMIN role required"
            )
    })
    public ResponseEntity<ApiResponse<TenantResponse>> createTenant(
            @Valid @RequestBody TenantRequest request) {

        log.info("Creating new tenant with code: {}", request.getCode());

        TenantResponse tenant = tenantService.create(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.created("Tạo tenant thành công", tenant)
        );
    }

    // ==================== PUT Endpoints ====================

    /**
     * Updates an existing tenant.
     *
     * @param id      the tenant UUID
     * @param request the update request
     * @return the updated tenant
     */
    @PutMapping("/{id}")
    @Operation(
            summary = "Update tenant",
            description = "Updates an existing tenant's information. " +
                    "Note: The tenant code cannot be changed after creation."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenant updated successfully",
                    content = @Content(schema = @Schema(implementation = TenantResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or duplicate email"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<TenantResponse>> updateTenant(
            @Parameter(description = "Tenant UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody TenantRequest request) {

        log.info("Updating tenant with ID: {}", id);

        TenantResponse tenant = tenantService.update(id, request);

        return ResponseEntity.ok(
                ApiResponse.updated(tenant)
        );
    }

    /**
     * Activates a tenant.
     *
     * @param id the tenant UUID
     * @return the activated tenant
     */
    @PutMapping("/{id}/activate")
    @Operation(
            summary = "Activate tenant",
            description = "Activates a tenant, allowing users to login and access the system."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenant activated successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<TenantResponse>> activateTenant(
            @Parameter(description = "Tenant UUID", required = true)
            @PathVariable UUID id) {

        log.info("Activating tenant with ID: {}", id);

        TenantResponse tenant = tenantService.activate(id);

        return ResponseEntity.ok(
                ApiResponse.success("Kích hoạt tenant thành công", tenant)
        );
    }

    /**
     * Deactivates a tenant.
     *
     * @param id the tenant UUID
     * @return the deactivated tenant
     */
    @PutMapping("/{id}/deactivate")
    @Operation(
            summary = "Deactivate tenant",
            description = "Deactivates a tenant. Users will not be able to login, " +
                    "but data is preserved."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenant deactivated successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<TenantResponse>> deactivateTenant(
            @Parameter(description = "Tenant UUID", required = true)
            @PathVariable UUID id) {

        log.info("Deactivating tenant with ID: {}", id);

        TenantResponse tenant = tenantService.deactivate(id);

        return ResponseEntity.ok(
                ApiResponse.success("Vô hiệu hóa tenant thành công", tenant)
        );
    }

    /**
     * Restores a soft-deleted tenant.
     *
     * @param id the tenant UUID
     * @return the restored tenant
     */
    @PutMapping("/{id}/restore")
    @Operation(
            summary = "Restore deleted tenant",
            description = "Restores a previously soft-deleted tenant."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenant restored successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Tenant is not deleted"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<TenantResponse>> restoreTenant(
            @Parameter(description = "Tenant UUID", required = true)
            @PathVariable UUID id) {

        log.info("Restoring tenant with ID: {}", id);

        TenantResponse tenant = tenantService.restore(id);

        return ResponseEntity.ok(
                ApiResponse.success("Khôi phục tenant thành công", tenant)
        );
    }

    // ==================== DELETE Endpoints ====================

    /**
     * Soft deletes a tenant.
     *
     * @param id the tenant UUID
     * @return success response
     */
    @DeleteMapping("/{id}")
    @Operation(
            summary = "Delete tenant",
            description = "Soft deletes a tenant. The tenant data is preserved " +
                    "but marked as deleted. Use restore endpoint to recover."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Tenant deleted successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<Void>> deleteTenant(
            @Parameter(description = "Tenant UUID", required = true)
            @PathVariable UUID id) {

        log.info("Deleting tenant with ID: {}", id);

        tenantService.delete(id);

        return ResponseEntity.ok(
                ApiResponse.deleted()
        );
    }
}
