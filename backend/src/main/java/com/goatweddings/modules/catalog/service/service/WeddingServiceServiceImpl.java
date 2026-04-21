package com.goatweddings.modules.catalog.service.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.catalog.service.dto.WeddingServiceRequest;
import com.goatweddings.modules.catalog.service.dto.WeddingServiceResponse;
import com.goatweddings.modules.catalog.service.entity.WeddingService;
import com.goatweddings.modules.catalog.service.repository.WeddingServiceRepository;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementation of WeddingServiceService.
 * Provides CRUD operations with pagination for wedding services (QD2: max 20 services).
 *
 * <p>All operations are tenant-aware and use the current tenant context.</p>
 *
 * @see WeddingService
 * @see WeddingServiceService
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WeddingServiceServiceImpl implements WeddingServiceService {

    private final WeddingServiceRepository serviceRepository;
    private final TenantRepository tenantRepository;

    // ==================== CRUD Operations ====================

    /**
     * Creates a new wedding service.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public WeddingServiceResponse create(WeddingServiceRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Creating wedding service: {} for tenant: {}", request.getCode(), tenantId);

        // Validate max limit (QD2: 20 services per tenant)
        long currentCount = serviceRepository.countByTenantId(tenantId);
        if (currentCount >= WeddingService.MAX_SERVICES_PER_TENANT) {
            throw new BadRequestException(
                    String.format("Đã đạt giới hạn %d dịch vụ cho tenant này (QĐ2)", WeddingService.MAX_SERVICES_PER_TENANT),
                    "MAX_SERVICES_LIMIT_REACHED"
            );
        }

        // Validate duplicate code
        validateCodeNotDuplicate(tenantId, request.getCode(), null);

        // Get tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // Create service
        WeddingService service = WeddingService.builder()
                .tenant(tenant)
                .code(request.getCode().toUpperCase().trim())
                .name(request.getName().trim())
                .unitPrice(request.getUnitPrice())
                .unit(request.getUnit() != null ? request.getUnit().trim() : null)
                .description(request.getDescription())
                .imagePath(request.getImagePath())
                .borderColor(request.getBorderColor())
                .qualifiedStaffIds(request.getQualifiedStaffIds())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .build();

        WeddingService saved = serviceRepository.save(service);
        log.info("Created wedding service: {} with ID: {}", saved.getCode(), saved.getId());

        return WeddingServiceResponse.fromEntity(saved);
    }

    /**
     * Gets wedding service by ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public WeddingServiceResponse getById(UUID id) {
        UUID tenantId = requireTenantId();
        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);
        return WeddingServiceResponse.fromEntity(service);
    }

    /**
     * Gets all wedding services with pagination.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public PagedResponse<WeddingServiceResponse> getAll(Pageable pageable) {
        UUID tenantId = requireTenantId();

        // Get all services for tenant
        List<WeddingService> allServices = serviceRepository.findByTenantIdOrderByNameAsc(tenantId);

        // Manual pagination
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allServices.size());

        List<WeddingServiceResponse> content = allServices
                .subList(Math.min(start, allServices.size()), Math.min(end, allServices.size()))
                .stream()
                .map(WeddingServiceResponse::fromEntity)
                .collect(Collectors.toList());

        return PagedResponse.of(content, pageable.getPageNumber(), pageable.getPageSize(), allServices.size());
    }

    /**
     * Updates wedding service.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public WeddingServiceResponse update(UUID id, WeddingServiceRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Updating wedding service: {} for tenant: {}", id, tenantId);

        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);

        // Validate duplicate code (excluding current)
        validateCodeNotDuplicate(tenantId, request.getCode(), id);

        // Update fields
        service.setCode(request.getCode().toUpperCase().trim());
        service.setName(request.getName().trim());
        service.setUnitPrice(request.getUnitPrice());
        service.setUnit(request.getUnit() != null ? request.getUnit().trim() : null);
        service.setDescription(request.getDescription());
        service.setImagePath(request.getImagePath());
        service.setBorderColor(request.getBorderColor());
        service.setQualifiedStaffIds(request.getQualifiedStaffIds());
        if (request.getIsActive() != null) {
            service.setIsActive(request.getIsActive());
        }

        WeddingService saved = serviceRepository.save(service);
        log.info("Updated wedding service: {}", saved.getId());

        return WeddingServiceResponse.fromEntity(saved);
    }

    /**
     * Deletes wedding service (soft delete).
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void delete(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deleting wedding service: {} for tenant: {}", id, tenantId);

        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);

        // Soft delete
        service.softDelete();
        serviceRepository.save(service);
        log.info("Soft deleted wedding service: {}", id);
    }

    // ==================== Query Operations ====================

    /**
     * Gets wedding service by code.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public WeddingServiceResponse getByCode(String code) {
        UUID tenantId = requireTenantId();

        WeddingService service = serviceRepository.findByTenantIdAndCode(tenantId, code.toUpperCase().trim())
                .orElseThrow(() -> new ResourceNotFoundException("WeddingService", "code", code));

        return WeddingServiceResponse.fromEntity(service);
    }

    /**
     * Gets all active wedding services.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<WeddingServiceResponse> getAllActive() {
        UUID tenantId = requireTenantId();

        return serviceRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId)
                .stream()
                .map(WeddingServiceResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets all wedding services list.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<WeddingServiceResponse> getAllList() {
        UUID tenantId = requireTenantId();

        return serviceRepository.findByTenantIdOrderByNameAsc(tenantId)
                .stream()
                .map(WeddingServiceResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Searches wedding services by name.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<WeddingServiceResponse> searchByName(String nameSearch) {
        UUID tenantId = requireTenantId();

        return serviceRepository.findByTenantIdAndNameContainingIgnoreCaseAndIsActiveTrue(tenantId, nameSearch.trim())
                .stream()
                .map(WeddingServiceResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Checks if wedding service exists by code.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByCode(String code) {
        UUID tenantId = requireTenantId();
        return serviceRepository.existsByTenantIdAndCode(tenantId, code.toUpperCase().trim());
    }

    /**
     * Checks if wedding service exists by code excluding given ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByCodeAndIdNot(String code, UUID excludeId) {
        UUID tenantId = requireTenantId();
        return serviceRepository.existsByTenantIdAndCodeAndIdNot(tenantId, code.toUpperCase().trim(), excludeId);
    }

    // ==================== Business Operations ====================

    /**
     * Activates wedding service.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public WeddingServiceResponse activate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Activating wedding service: {}", id);

        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);
        service.activate();

        WeddingService saved = serviceRepository.save(service);
        return WeddingServiceResponse.fromEntity(saved);
    }

    /**
     * Deactivates wedding service.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public WeddingServiceResponse deactivate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deactivating wedding service: {}", id);

        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);
        service.deactivate();

        WeddingService saved = serviceRepository.save(service);
        return WeddingServiceResponse.fromEntity(saved);
    }

    /**
     * Updates unit price for wedding service.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public WeddingServiceResponse updateUnitPrice(UUID id, BigDecimal newPrice) {
        UUID tenantId = requireTenantId();
        log.info("Updating unit price for wedding service: {} to {}", id, newPrice);

        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Đơn giá phải >= 0", "INVALID_PRICE");
        }

        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);
        service.updateUnitPrice(newPrice);

        // Price history is automatically tracked by database trigger
        WeddingService saved = serviceRepository.save(service);
        return WeddingServiceResponse.fromEntity(saved);
    }

    /**
     * Updates unit for wedding service.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public WeddingServiceResponse updateUnit(UUID id, String unit) {
        UUID tenantId = requireTenantId();
        log.info("Updating unit for wedding service: {} to {}", id, unit);

        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);
        service.setUnit(unit != null ? unit.trim() : null);

        WeddingService saved = serviceRepository.save(service);
        return WeddingServiceResponse.fromEntity(saved);
    }

    /**
     * Gets total wedding service count.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public long getTotalCount() {
        UUID tenantId = requireTenantId();
        return serviceRepository.countByTenantId(tenantId);
    }

    /**
     * Checks if more wedding services can be added.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean canAddMore() {
        UUID tenantId = requireTenantId();
        long currentCount = serviceRepository.countByTenantId(tenantId);
        return currentCount < WeddingService.MAX_SERVICES_PER_TENANT;
    }

    /**
     * Gets remaining capacity for wedding services.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public int getRemainingCapacity() {
        UUID tenantId = requireTenantId();
        long currentCount = serviceRepository.countByTenantId(tenantId);
        return Math.max(0, WeddingService.MAX_SERVICES_PER_TENANT - (int) currentCount);
    }

    // ==================== Batch Operations ====================

    /**
     * Gets wedding services by IDs.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<WeddingServiceResponse> getByIds(List<UUID> ids) {
        UUID tenantId = requireTenantId();

        return serviceRepository.findByIdInAndTenantId(ids, tenantId)
                .stream()
                .map(WeddingServiceResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets active wedding services by IDs.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<WeddingServiceResponse> getActiveByIds(List<UUID> ids) {
        UUID tenantId = requireTenantId();

        return serviceRepository.findByIdInAndTenantId(ids, tenantId)
                .stream()
                .filter(WeddingService::isAvailable)
                .map(WeddingServiceResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Calculates total price for wedding service.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public BigDecimal calculateTotalPrice(UUID id, int quantity) {
        if (quantity <= 0) {
            throw new BadRequestException("Số lượng phải > 0", "INVALID_QUANTITY");
        }

        UUID tenantId = requireTenantId();
        WeddingService service = findByIdAndTenantOrThrow(id, tenantId);

        return service.calculateTotalPrice(quantity);
    }

    // ==================== Private Helper Methods ====================

    /**
     * Gets the current tenant ID from TenantContext.
     * Multi-tenant isolation: Ensures all operations are scoped to the authenticated user's tenant.
     *
     * @return the current tenant UUID
     * @throws IllegalStateException if tenant context is not set
     */
    private UUID requireTenantId() {
        return TenantContext.requireCurrentTenantUUID();
    }

    private WeddingService findByIdAndTenantOrThrow(UUID id, UUID tenantId) {
        return serviceRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("WeddingService", "id", id));
    }

    private void validateCodeNotDuplicate(UUID tenantId, String code, UUID excludeId) {
        boolean exists;
        String normalizedCode = code.toUpperCase().trim();

        if (excludeId == null) {
            exists = serviceRepository.existsByTenantIdAndCode(tenantId, normalizedCode);
        } else {
            exists = serviceRepository.existsByTenantIdAndCodeAndIdNot(tenantId, normalizedCode, excludeId);
        }

        if (exists) {
            throw BadRequestException.duplicate("WeddingService", "code", code);
        }
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public Map<String, List<String>> checkDuplicates(List<String> codes, List<String> names, List<String> imagePaths) {
        UUID tenantId = requireTenantId();

        List<String> lowerCodes = codes.stream()
                .filter(c -> c != null && !c.isBlank())
                .map(String::toLowerCase)
                .collect(Collectors.toList());

        List<String> lowerNames = names.stream()
                .filter(n -> n != null && !n.isBlank())
                .map(String::toLowerCase)
                .collect(Collectors.toList());

        List<String> lowerPaths = imagePaths.stream()
                .filter(p -> p != null && !p.isBlank())
                .map(String::toLowerCase)
                .collect(Collectors.toList());

        List<String> dupCodes = lowerCodes.isEmpty()
                ? List.of()
                : serviceRepository.findExistingCodesInTenant(tenantId, lowerCodes);

        List<String> dupNames = lowerNames.isEmpty()
                ? List.of()
                : serviceRepository.findExistingNamesInTenant(tenantId, lowerNames);

        List<String> dupPaths = lowerPaths.isEmpty()
                ? List.of()
                : serviceRepository.findExistingImagePathsInTenant(tenantId, lowerPaths);

        return Map.of("duplicateCodes", dupCodes, "duplicateNames", dupNames, "duplicateImagePaths", dupPaths);
    }
}
