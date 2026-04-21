package com.goatweddings.modules.catalog.hall.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.catalog.hall.dto.HallRequest;
import com.goatweddings.modules.catalog.hall.dto.HallResponse;
import com.goatweddings.modules.catalog.hall.entity.Hall;
import com.goatweddings.modules.catalog.hall.entity.HallType;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.catalog.hall.repository.HallTypeRepository;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementation of HallService.
 * Provides CRUD operations and BM1 list view for wedding halls.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HallServiceImpl implements HallService {

    private final HallRepository hallRepository;
    private final HallTypeRepository hallTypeRepository;
    private final TenantRepository tenantRepository;

    // ==================== CRUD Operations ====================

    /**
     * Creates a new hall.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallResponse create(HallRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Creating hall: {} for tenant: {}", request.getName(), tenantId);

        // Validate duplicate name
        validateNameNotDuplicate(tenantId, request.getName(), null);

        // Validate hall type exists and is active
        HallType hallType = findHallTypeOrThrow(tenantId, request.getHallTypeId());

        // Get tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // Create hall
        Hall hall = Hall.builder()
                .tenant(tenant)
                .hallType(hallType)
                .name(request.getName().trim())
                .maxTables(request.getMaxTables())
                .description(request.getDescription())
                .imagePath(request.getImagePath())
                .borderColor(request.getBorderColor())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .qualifiedStaffIds(request.getQualifiedStaffIds())
                .rating(request.getRating())
                .build();

        Hall saved = hallRepository.save(hall);
        log.info("Created hall: {} with ID: {}", saved.getName(), saved.getId());

        return HallResponse.fromEntity(saved);
    }

    /**
     * Gets hall by ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public HallResponse getById(UUID id) {
        UUID tenantId = requireTenantId();
        Hall hall = findByIdAndTenantOrThrow(id, tenantId);
        return HallResponse.fromEntity(hall);
    }

    /**
     * Gets all halls with pagination.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public PagedResponse<HallResponse> getAll(Pageable pageable) {
        UUID tenantId = requireTenantId();

        // BM1: Get all halls with hall type info for list view
        List<Hall> allHalls = hallRepository.findByTenantIdWithHallType(tenantId);

        // Manual pagination
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allHalls.size());

        List<HallResponse> content = allHalls
                .subList(Math.min(start, allHalls.size()), Math.min(end, allHalls.size()))
                .stream()
                .map(HallResponse::fromEntity)
                .collect(Collectors.toList());

        return PagedResponse.of(content, pageable.getPageNumber(), pageable.getPageSize(), allHalls.size());
    }

    /**
     * Updates hall.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallResponse update(UUID id, HallRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Updating hall: {} for tenant: {}", id, tenantId);

        Hall hall = findByIdAndTenantOrThrow(id, tenantId);

        // Validate duplicate name (excluding current)
        validateNameNotDuplicate(tenantId, request.getName(), id);

        // Validate hall type if changed
        if (!hall.getHallTypeId().equals(request.getHallTypeId())) {
            HallType hallType = findHallTypeOrThrow(tenantId, request.getHallTypeId());
            hall.setHallType(hallType);
        }

        // Update fields
        hall.setName(request.getName().trim());
        hall.setMaxTables(request.getMaxTables());
        hall.setDescription(request.getDescription());
        hall.setImagePath(request.getImagePath());
        hall.setBorderColor(request.getBorderColor());
        if (request.getIsActive() != null) {
            hall.setIsActive(request.getIsActive());
        }
        hall.setQualifiedStaffIds(request.getQualifiedStaffIds());
        if (request.getRating() != null) {
            hall.setRating(request.getRating());
        }

        Hall saved = hallRepository.save(hall);
        log.info("Updated hall: {}", saved.getId());

        return HallResponse.fromEntity(saved);
    }

    /**
     * Deletes hall (soft delete).
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void delete(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deleting hall: {} for tenant: {}", id, tenantId);

        Hall hall = findByIdAndTenantOrThrow(id, tenantId);

        // TODO: Check if hall has active bookings before deleting
        // long bookingCount = bookingRepository.countActiveByHallId(tenantId, id);
        // if (bookingCount > 0) {
        //     throw new BadRequestException("Không thể xóa sảnh đang có đặt tiệc", "HALL_HAS_BOOKINGS");
        // }

        // Soft delete
        hall.softDelete();
        hallRepository.save(hall);
        log.info("Soft deleted hall: {}", id);
    }

    // ==================== Query Operations ====================

    /**
     * Gets hall by name.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public HallResponse getByName(String name) {
        UUID tenantId = requireTenantId();

        Hall hall = hallRepository.findByTenantIdAndName(tenantId, name.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Hall", "name", name));

        return HallResponse.fromEntity(hall);
    }

    /**
     * Gets all active halls.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallResponse> getAllActive() {
        UUID tenantId = requireTenantId();

        // BM1: Get active halls with hall type for display
        return hallRepository.findActiveWithActiveHallType(tenantId)
                .stream()
                .map(HallResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets all halls list.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallResponse> getAllList() {
        UUID tenantId = requireTenantId();

        // BM1: Get all halls with hall type for list view
        return hallRepository.findByTenantIdWithHallType(tenantId)
                .stream()
                .map(HallResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets halls by hall type.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallResponse> getByHallType(UUID hallTypeId) {
        UUID tenantId = requireTenantId();

        return hallRepository.findByTenantIdAndHallTypeIdOrderByNameAsc(tenantId, hallTypeId)
                .stream()
                .map(HallResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets active halls by hall type.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallResponse> getActiveByHallType(UUID hallTypeId) {
        UUID tenantId = requireTenantId();

        return hallRepository.findByTenantIdAndHallTypeIdAndIsActiveTrue(tenantId, hallTypeId)
                .stream()
                .map(HallResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Searches halls by name.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallResponse> searchByName(String nameSearch) {
        UUID tenantId = requireTenantId();

        return hallRepository.findByTenantIdAndNameContainingIgnoreCase(tenantId, nameSearch.trim())
                .stream()
                .map(HallResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Checks if hall exists by name.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByName(String name) {
        UUID tenantId = requireTenantId();
        return hallRepository.existsByTenantIdAndName(tenantId, name.trim());
    }

    /**
     * Checks if hall exists by name excluding given ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByNameAndIdNot(String name, UUID excludeId) {
        UUID tenantId = requireTenantId();
        return hallRepository.existsByTenantIdAndNameAndIdNot(tenantId, name.trim(), excludeId);
    }

    // ==================== Business Operations ====================

    /**
     * Activates hall.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallResponse activate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Activating hall: {}", id);

        Hall hall = findByIdAndTenantOrThrow(id, tenantId);
        hall.activate();

        Hall saved = hallRepository.save(hall);
        return HallResponse.fromEntity(saved);
    }

    /**
     * Deactivates hall.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallResponse deactivate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deactivating hall: {}", id);

        Hall hall = findByIdAndTenantOrThrow(id, tenantId);
        hall.deactivate();

        Hall saved = hallRepository.save(hall);
        return HallResponse.fromEntity(saved);
    }

    /**
     * Updates hall type for a hall.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallResponse updateHallType(UUID id, UUID hallTypeId) {
        UUID tenantId = requireTenantId();
        log.info("Updating hall type for hall: {} to {}", id, hallTypeId);

        Hall hall = findByIdAndTenantOrThrow(id, tenantId);
        HallType hallType = findHallTypeOrThrow(tenantId, hallTypeId);

        hall.changeHallType(hallType);

        Hall saved = hallRepository.save(hall);
        return HallResponse.fromEntity(saved);
    }

    /**
     * Updates maximum tables for a hall.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallResponse updateMaxTables(UUID id, Integer maxTables) {
        UUID tenantId = requireTenantId();
        log.info("Updating max tables for hall: {} to {}", id, maxTables);

        if (maxTables == null || maxTables < Hall.MIN_TABLES || maxTables > Hall.MAX_TABLES) {
            throw new BadRequestException(
                    String.format("Số bàn tối đa phải từ %d đến %d", Hall.MIN_TABLES, Hall.MAX_TABLES),
                    "INVALID_MAX_TABLES"
            );
        }

        Hall hall = findByIdAndTenantOrThrow(id, tenantId);
        hall.updateMaxTables(maxTables);

        Hall saved = hallRepository.save(hall);
        return HallResponse.fromEntity(saved);
    }

    /**
     * Gets halls by minimum capacity.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallResponse> getByMinCapacity(int minTables) {
        UUID tenantId = requireTenantId();

        return hallRepository.findAvailableForTableCount(tenantId, minTables)
                .stream()
                .map(HallResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Counts halls by hall type.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public long countByHallType(UUID hallTypeId) {
        UUID tenantId = requireTenantId();
        return hallRepository.countByTenantIdAndHallTypeId(tenantId, hallTypeId);
    }

    /**
     * Gets total table capacity.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public int getTotalTableCapacity() {
        UUID tenantId = requireTenantId();
        return hallRepository.getTotalTableCapacity(tenantId);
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

    private Hall findByIdAndTenantOrThrow(UUID id, UUID tenantId) {
        return hallRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Hall", "id", id));
    }

    private HallType findHallTypeOrThrow(UUID tenantId, UUID hallTypeId) {
        HallType hallType = hallTypeRepository.findByIdAndTenantId(hallTypeId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("HallType", "id", hallTypeId));

        if (!hallType.isActiveAndNotDeleted()) {
            throw new BadRequestException("Loại sảnh không còn hoạt động", "HALL_TYPE_INACTIVE");
        }

        return hallType;
    }

    private void validateNameNotDuplicate(UUID tenantId, String name, UUID excludeId) {
        boolean exists;
        if (excludeId == null) {
            exists = hallRepository.existsByTenantIdAndName(tenantId, name.trim());
        } else {
            exists = hallRepository.existsByTenantIdAndNameAndIdNot(tenantId, name.trim(), excludeId);
        }

        if (exists) {
            throw BadRequestException.duplicate("Hall", "name", name);
        }
    }
}
