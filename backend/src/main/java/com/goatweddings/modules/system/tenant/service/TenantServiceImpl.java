package com.goatweddings.modules.system.tenant.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.modules.system.tenant.dto.TenantRequest;
import com.goatweddings.modules.system.tenant.dto.TenantResponse;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Implementation of {@link TenantService}.
 *
 * <p>Provides CRUD operations for tenant management with:</p>
 * <ul>
 *   <li>Code uniqueness validation</li>
 *   <li>Soft delete support</li>
 *   <li>Activation/deactivation</li>
 *   <li>Search and pagination</li>
 * </ul>
 *
 * <p>ACCESS CONTROL: All tenant management operations require ADMIN role
 * as this is system-level configuration.</p>
 *
 * @see TenantService
 * @see TenantRepository
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TenantServiceImpl implements TenantService {

    private final TenantRepository tenantRepository;

    // ==================== Create Operations ====================

    /**
     * Creates a new tenant.
     * ACCESS: ADMIN only - system-level operation.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public TenantResponse create(TenantRequest request) {
        log.debug("Creating tenant with code: {}", request.getCode());

        // Validate request
        validateCreateRequest(request);

        // Normalize and trim fields
        request.normalizeCode().trimFields();

        // Check code uniqueness
        if (tenantRepository.existsByCodeIgnoreCase(request.getCode())) {
            throw BadRequestException.duplicate("Tenant", "code", request.getCode());
        }

        // Check email uniqueness if provided
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            if (tenantRepository.existsByEmail(request.getEmail())) {
                throw BadRequestException.duplicate("Tenant", "email", request.getEmail());
            }
        }

        // Build entity
        Tenant tenant = Tenant.builder()
                .code(request.getCode())
                .name(request.getName())
                .address(request.getAddress())
                .phone(request.getPhone())
                .email(request.getEmail())
                .logoPath(request.getLogoPath())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .build();

        // Save and return
        Tenant savedTenant = tenantRepository.save(tenant);
        log.info("Created tenant with ID: {} and code: {}", savedTenant.getId(), savedTenant.getCode());

        return TenantResponse.from(savedTenant);
    }

    // ==================== Read Operations ====================

    /**
     * Finds a tenant by ID.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public TenantResponse findById(UUID id) {
        log.debug("Finding tenant by ID: {}", id);

        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", id));

        return TenantResponse.from(tenant);
    }

    /**
     * Finds a tenant by code.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public TenantResponse findByCode(String code) {
        log.debug("Finding tenant by code: {}", code);

        if (code == null || code.isBlank()) {
            throw new BadRequestException("Tenant code cannot be empty");
        }

        // Normalize code to uppercase
        String normalizedCode = code.toUpperCase().trim();

        Tenant tenant = tenantRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "code", code));

        return TenantResponse.from(tenant);
    }

    /**
     * Finds all active tenants.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public List<TenantResponse> findAllActive() {
        log.debug("Finding all active tenants");

        List<Tenant> tenants = tenantRepository.findByIsActiveTrue();
        return TenantResponse.from(tenants);
    }

    /**
     * Finds all tenants.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public List<TenantResponse> findAll() {
        log.debug("Finding all tenants");

        List<Tenant> tenants = tenantRepository.findAll();
        return TenantResponse.from(tenants);
    }

    /**
     * Finds all tenants with pagination.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public PagedResponse<TenantResponse> findAll(Pageable pageable) {
        log.debug("Finding all tenants with pagination: {}", pageable);

        Page<Tenant> page = tenantRepository.findAll(pageable);
        return PagedResponse.of(page, TenantResponse::from);
    }

    /**
     * Finds all active tenants with pagination.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public PagedResponse<TenantResponse> findAllActive(Pageable pageable) {
        log.debug("Finding all active tenants with pagination: {}", pageable);

        Page<Tenant> page = tenantRepository.findByIsActiveTrue(pageable);
        return PagedResponse.of(page, TenantResponse::from);
    }

    /**
     * Searches tenants by keyword.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public PagedResponse<TenantResponse> search(String keyword, Pageable pageable) {
        log.debug("Searching tenants with keyword: {}", keyword);

        if (keyword == null || keyword.isBlank()) {
            return findAll(pageable);
        }

        Page<Tenant> page = tenantRepository.searchByNameOrCode(keyword.trim(), pageable);
        return PagedResponse.of(page, TenantResponse::from);
    }

    // ==================== Update Operations ====================

    /**
     * Updates an existing tenant.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public TenantResponse update(UUID id, TenantRequest request) {
        log.debug("Updating tenant with ID: {}", id);

        // Find existing tenant
        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", id));

        // Validate request
        validateUpdateRequest(request);

        // Trim fields
        request.trimFields();

        // Check email uniqueness if changed
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            if (!request.getEmail().equalsIgnoreCase(tenant.getEmail())) {
                if (!tenantRepository.isEmailAvailable(request.getEmail(), id)) {
                    throw BadRequestException.duplicate("Tenant", "email", request.getEmail());
                }
            }
        }

        // Update fields (code is immutable)
        if (request.getName() != null && !request.getName().isBlank()) {
            tenant.setName(request.getName());
        }
        if (request.getAddress() != null) {
            tenant.setAddress(request.getAddress());
        }
        if (request.getPhone() != null) {
            tenant.setPhone(request.getPhone());
        }
        if (request.getEmail() != null) {
            tenant.setEmail(request.getEmail());
        }
        if (request.getLogoPath() != null) {
            tenant.setLogoPath(request.getLogoPath());
        }
        if (request.getIsActive() != null) {
            tenant.setIsActive(request.getIsActive());
        }

        // Save and return
        Tenant updatedTenant = tenantRepository.save(tenant);
        log.info("Updated tenant with ID: {}", updatedTenant.getId());

        return TenantResponse.from(updatedTenant);
    }

    /**
     * Activates a tenant.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public TenantResponse activate(UUID id) {
        log.debug("Activating tenant with ID: {}", id);

        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", id));

        if (Boolean.TRUE.equals(tenant.getIsActive())) {
            log.debug("Tenant {} is already active", id);
            return TenantResponse.from(tenant);
        }

        tenant.activate();
        Tenant updatedTenant = tenantRepository.save(tenant);
        log.info("Activated tenant with ID: {}", id);

        return TenantResponse.from(updatedTenant);
    }

    /**
     * Deactivates a tenant.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public TenantResponse deactivate(UUID id) {
        log.debug("Deactivating tenant with ID: {}", id);

        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", id));

        if (Boolean.FALSE.equals(tenant.getIsActive())) {
            log.debug("Tenant {} is already inactive", id);
            return TenantResponse.from(tenant);
        }

        tenant.deactivate();
        Tenant updatedTenant = tenantRepository.save(tenant);
        log.info("Deactivated tenant with ID: {}", id);

        return TenantResponse.from(updatedTenant);
    }

    // ==================== Delete Operations ====================

    /**
     * Soft deletes a tenant.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(UUID id) {
        log.debug("Soft deleting tenant with ID: {}", id);

        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", id));

        if (tenant.isDeleted()) {
            log.debug("Tenant {} is already deleted", id);
            return;
        }

        tenant.softDelete();
        tenantRepository.save(tenant);
        log.info("Soft deleted tenant with ID: {}", id);
    }

    /**
     * Restores a soft-deleted tenant.
     * ACCESS: ADMIN only.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public TenantResponse restore(UUID id) {
        log.debug("Restoring tenant with ID: {}", id);

        // Use native query to find deleted tenant
        Tenant tenant = tenantRepository.findByIdIncludeDeleted(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", id));

        if (!tenant.isDeleted()) {
            throw new BadRequestException("Tenant is not deleted and cannot be restored");
        }

        // Restore using native query
        int updated = tenantRepository.restore(id);
        if (updated == 0) {
            throw new BadRequestException("Failed to restore tenant");
        }

        log.info("Restored tenant with ID: {}", id);

        // Fetch and return restored tenant
        return findById(id);
    }

    // ==================== Validation Operations ====================

    /**
     * Checks if a tenant exists by code.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public boolean existsByCode(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        return tenantRepository.existsByCodeIgnoreCase(code.toUpperCase().trim());
    }

    /**
     * Checks if a tenant exists by ID.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public boolean existsById(UUID id) {
        if (id == null) {
            return false;
        }
        return tenantRepository.existsById(id);
    }

    /**
     * Checks if a tenant is active.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public boolean isActive(UUID id) {
        if (id == null) {
            return false;
        }

        return tenantRepository.findById(id)
                .map(Tenant::getIsActive)
                .orElse(false);
    }

    /**
     * Checks if a tenant is active by code.
     * ACCESS: ADMIN only.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public boolean isActiveByCode(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }

        return tenantRepository.findByCodeIgnoreCase(code.toUpperCase().trim())
                .map(Tenant::getIsActive)
                .orElse(false);
    }

    // ==================== Private Validation Methods ====================

    /**
     * Validates a create request.
     *
     * @param request the create request
     * @throws BadRequestException if validation fails
     */
    private void validateCreateRequest(TenantRequest request) {
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        if (request.getCode() == null || request.getCode().isBlank()) {
            throw BadRequestException.missingField("code");
        }

        if (request.getName() == null || request.getName().isBlank()) {
            throw BadRequestException.missingField("name");
        }

        // Validate code format
        String code = request.getCode().trim();
        if (!code.matches("^[A-Za-z0-9_]+$")) {
            throw BadRequestException.invalidField("code",
                    "must contain only letters, numbers, and underscores");
        }

        if (code.length() > 50) {
            throw BadRequestException.invalidField("code",
                    "must not exceed 50 characters");
        }
    }

    /**
     * Validates an update request.
     *
     * @param request the update request
     * @throws BadRequestException if validation fails
     */
    private void validateUpdateRequest(TenantRequest request) {
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        // Name is required for update
        if (request.getName() != null && request.getName().isBlank()) {
            throw BadRequestException.invalidField("name", "cannot be empty");
        }
    }
}
