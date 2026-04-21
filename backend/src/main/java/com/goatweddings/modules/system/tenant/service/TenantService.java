package com.goatweddings.modules.system.tenant.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.system.tenant.dto.TenantRequest;
import com.goatweddings.modules.system.tenant.dto.TenantResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * Service interface for Tenant management operations.
 *
 * <p>Provides CRUD operations for multi-tenant management:</p>
 * <ul>
 *   <li>Create new tenant (wedding restaurant)</li>
 *   <li>Read tenant by ID or code</li>
 *   <li>Update tenant information</li>
 *   <li>Delete tenant (soft delete)</li>
 *   <li>List and search tenants</li>
 * </ul>
 *
 * <p>Business rules:</p>
 * <ul>
 *   <li>Tenant code must be unique</li>
 *   <li>Code is normalized to uppercase</li>
 *   <li>Deletion is soft delete (sets deleted_at)</li>
 *   <li>Inactive tenants cannot login</li>
 * </ul>
 *
 * @see TenantRequest
 * @see TenantResponse
 * @see com.goatweddings.modules.system.tenant.entity.Tenant
 */
public interface TenantService {

    // ==================== Create Operations ====================

    /**
     * Creates a new tenant.
     *
     * <p>Creation flow:</p>
     * <ol>
     *   <li>Validate request data</li>
     *   <li>Check code uniqueness</li>
     *   <li>Normalize code to uppercase</li>
     *   <li>Save tenant entity</li>
     * </ol>
     *
     * @param request the tenant creation request
     * @return TenantResponse with created tenant data
     * @throws com.goatweddings.common.exception.BadRequestException if code already exists
     * @throws com.goatweddings.common.exception.BadRequestException if validation fails
     */
    TenantResponse create(TenantRequest request);

    // ==================== Read Operations ====================

    /**
     * Finds a tenant by its unique ID.
     *
     * @param id the tenant UUID
     * @return TenantResponse with tenant data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     */
    TenantResponse findById(UUID id);

    /**
     * Finds a tenant by its unique code.
     *
     * <p>Code lookup is case-insensitive (normalized to uppercase).</p>
     *
     * @param code the tenant code (e.g., "GOATWEDDING01")
     * @return TenantResponse with tenant data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     */
    TenantResponse findByCode(String code);

    /**
     * Gets all active tenants.
     *
     * @return list of active TenantResponse DTOs
     */
    List<TenantResponse> findAllActive();

    /**
     * Gets all tenants (including inactive).
     *
     * @return list of all TenantResponse DTOs
     */
    List<TenantResponse> findAll();

    /**
     * Gets tenants with pagination.
     *
     * @param pageable pagination parameters
     * @return PagedResponse with tenant data
     */
    PagedResponse<TenantResponse> findAll(Pageable pageable);

    /**
     * Gets active tenants with pagination.
     *
     * @param pageable pagination parameters
     * @return PagedResponse with active tenant data
     */
    PagedResponse<TenantResponse> findAllActive(Pageable pageable);

    /**
     * Searches tenants by name or code.
     *
     * @param keyword  search keyword (matches name or code)
     * @param pageable pagination parameters
     * @return PagedResponse with matching tenants
     */
    PagedResponse<TenantResponse> search(String keyword, Pageable pageable);

    // ==================== Update Operations ====================

    /**
     * Updates an existing tenant.
     *
     * <p>Update rules:</p>
     * <ul>
     *   <li>Code cannot be changed after creation</li>
     *   <li>Only provided fields are updated</li>
     *   <li>updatedAt is automatically set</li>
     * </ul>
     *
     * @param id      the tenant UUID
     * @param request the update request
     * @return TenantResponse with updated tenant data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     * @throws com.goatweddings.common.exception.BadRequestException if validation fails
     */
    TenantResponse update(UUID id, TenantRequest request);

    /**
     * Activates a tenant.
     *
     * @param id the tenant UUID
     * @return TenantResponse with updated status
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     */
    TenantResponse activate(UUID id);

    /**
     * Deactivates a tenant.
     *
     * <p>Deactivated tenants cannot login but data is preserved.</p>
     *
     * @param id the tenant UUID
     * @return TenantResponse with updated status
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     */
    TenantResponse deactivate(UUID id);

    // ==================== Delete Operations ====================

    /**
     * Soft deletes a tenant.
     *
     * <p>Soft delete:</p>
     * <ul>
     *   <li>Sets deleted_at timestamp</li>
     *   <li>Deactivates the tenant</li>
     *   <li>Data is preserved for audit</li>
     * </ul>
     *
     * @param id the tenant UUID
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     */
    void delete(UUID id);

    /**
     * Restores a soft-deleted tenant.
     *
     * @param id the tenant UUID
     * @return TenantResponse with restored tenant data
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if tenant not found
     * @throws com.goatweddings.common.exception.BadRequestException if tenant is not deleted
     */
    TenantResponse restore(UUID id);

    // ==================== Validation Operations ====================

    /**
     * Checks if a tenant code already exists.
     *
     * @param code the tenant code to check
     * @return true if code exists
     */
    boolean existsByCode(String code);

    /**
     * Checks if a tenant exists by ID.
     *
     * @param id the tenant UUID
     * @return true if tenant exists
     */
    boolean existsById(UUID id);

    /**
     * Checks if a tenant is active.
     *
     * @param id the tenant UUID
     * @return true if tenant exists and is active
     */
    boolean isActive(UUID id);

    /**
     * Checks if a tenant code is active.
     *
     * @param code the tenant code
     * @return true if tenant exists and is active
     */
    boolean isActiveByCode(String code);
}
