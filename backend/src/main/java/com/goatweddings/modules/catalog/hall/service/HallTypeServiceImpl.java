package com.goatweddings.modules.catalog.hall.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.catalog.hall.dto.HallTypeRequest;
import com.goatweddings.modules.catalog.hall.dto.HallTypeResponse;
import com.goatweddings.modules.catalog.hall.entity.HallType;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.catalog.hall.repository.HallTypeRepository;
import com.goatweddings.modules.catalog.pricehistory.entity.PriceHistory;
import com.goatweddings.modules.catalog.pricehistory.repository.PriceHistoryRepository;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementation of HallTypeService.
 * Provides CRUD operations with duplicate code validation and price history tracking.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HallTypeServiceImpl implements HallTypeService {

    private static final String ENTITY_TYPE_HALL_TYPE = "HALL_TYPE";

    private final HallTypeRepository hallTypeRepository;
    private final HallRepository hallRepository;
    private final TenantRepository tenantRepository;
    private final PriceHistoryRepository priceHistoryRepository;

    // ==================== CRUD Operations ====================

    /**
     * Creates a new hall type.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallTypeResponse create(HallTypeRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Creating hall type with code: {} for tenant: {}", request.getCode(), tenantId);

        // Normalize and validate code
        String normalizedCode = normalizeCode(request.getCode());

        // Validate code format (A-E)
        validateCodeFormat(normalizedCode);

        // Validate duplicate code
        validateCodeNotDuplicate(tenantId, normalizedCode, null);

        // Get tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // Create hall type
        HallType hallType = HallType.builder()
                .tenant(tenant)
                .code(normalizedCode)
                .name(request.getName())
                .minTablePrice(request.getMinTablePrice())
                .isActive(true)
                .build();

        HallType saved = hallTypeRepository.save(hallType);
        log.info("Created hall type: {} with ID: {}", saved.getCode(), saved.getId());

        // Record initial price history
        recordPriceHistory(saved, null, saved.getMinTablePrice());

        return HallTypeResponse.fromEntity(saved);
    }

    /**
     * Gets hall type by ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public HallTypeResponse getById(UUID id) {
        UUID tenantId = requireTenantId();
        HallType hallType = findByIdAndTenantOrThrow(id, tenantId);
        return HallTypeResponse.fromEntity(hallType);
    }

    /**
     * Gets all hall types with pagination.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public PagedResponse<HallTypeResponse> getAll(Pageable pageable) {
        UUID tenantId = requireTenantId();

        List<HallType> allHallTypes = hallTypeRepository.findByTenantIdOrderByCodeAsc(tenantId);

        // Manual pagination
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allHallTypes.size());

        List<HallTypeResponse> content = allHallTypes
                .subList(Math.min(start, allHallTypes.size()), Math.min(end, allHallTypes.size()))
                .stream()
                .map(HallTypeResponse::fromEntity)
                .collect(Collectors.toList());

        return PagedResponse.of(content, pageable.getPageNumber(), pageable.getPageSize(), allHallTypes.size());
    }

    /**
     * Updates hall type.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallTypeResponse update(UUID id, HallTypeRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Updating hall type: {} for tenant: {}", id, tenantId);

        HallType hallType = findByIdAndTenantOrThrow(id, tenantId);

        // Normalize and validate code
        String normalizedCode = normalizeCode(request.getCode());
        validateCodeFormat(normalizedCode);

        // Validate duplicate code (excluding current entity)
        validateCodeNotDuplicate(tenantId, normalizedCode, id);

        // Track old price for history
        BigDecimal oldPrice = hallType.getMinTablePrice();
        BigDecimal newPrice = request.getMinTablePrice();

        // Update fields
        hallType.setCode(normalizedCode);
        hallType.setName(request.getName());
        hallType.setMinTablePrice(newPrice);

        HallType saved = hallTypeRepository.save(hallType);
        log.info("Updated hall type: {}", saved.getId());

        // Record price history if price changed
        if (oldPrice.compareTo(newPrice) != 0) {
            recordPriceHistory(saved, oldPrice, newPrice);
            log.info("Price changed for hall type {}: {} -> {}", id, oldPrice, newPrice);
        }

        return HallTypeResponse.fromEntity(saved);
    }

    /**
     * Deletes hall type (soft delete).
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void delete(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deleting hall type: {} for tenant: {}", id, tenantId);

        HallType hallType = findByIdAndTenantOrThrow(id, tenantId);

        // Check if hall type has associated halls
        long hallCount = hallRepository.countByTenantIdAndHallTypeId(tenantId, id);
        if (hallCount > 0) {
            throw new BadRequestException(
                    String.format("Không thể xóa loại sảnh '%s' vì đang có %d sảnh sử dụng",
                            hallType.getName(), hallCount),
                    "HALL_TYPE_IN_USE"
            );
        }

        // Soft delete
        hallType.softDelete();
        hallTypeRepository.save(hallType);
        log.info("Soft deleted hall type: {}", id);
    }

    // ==================== Query Operations ====================

    /**
     * Gets hall type by code.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public HallTypeResponse getByCode(String code) {
        UUID tenantId = requireTenantId();
        String normalizedCode = normalizeCode(code);

        HallType hallType = hallTypeRepository.findByTenantIdAndCode(tenantId, normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("HallType", "code", code));

        return HallTypeResponse.fromEntity(hallType);
    }

    /**
     * Gets all active hall types.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallTypeResponse> getAllActive() {
        UUID tenantId = requireTenantId();

        return hallTypeRepository.findByTenantIdAndIsActiveTrueOrderByCodeAsc(tenantId)
                .stream()
                .map(HallTypeResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets all hall types list.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<HallTypeResponse> getAllList() {
        UUID tenantId = requireTenantId();

        return hallTypeRepository.findByTenantIdOrderByCodeAsc(tenantId)
                .stream()
                .map(HallTypeResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Checks if hall type exists by code.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByCode(String code) {
        UUID tenantId = requireTenantId();
        return hallTypeRepository.existsByTenantIdAndCode(tenantId, normalizeCode(code));
    }

    /**
     * Checks if hall type exists by code excluding given ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByCodeAndIdNot(String code, UUID excludeId) {
        UUID tenantId = requireTenantId();
        return hallTypeRepository.existsByTenantIdAndCodeAndIdNot(tenantId, normalizeCode(code), excludeId);
    }

    // ==================== Business Operations ====================

    /**
     * Activates hall type.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallTypeResponse activate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Activating hall type: {}", id);

        HallType hallType = findByIdAndTenantOrThrow(id, tenantId);
        hallType.activate();

        HallType saved = hallTypeRepository.save(hallType);
        return HallTypeResponse.fromEntity(saved);
    }

    /**
     * Deactivates hall type.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallTypeResponse deactivate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deactivating hall type: {}", id);

        HallType hallType = findByIdAndTenantOrThrow(id, tenantId);
        hallType.deactivate();

        HallType saved = hallTypeRepository.save(hallType);
        return HallTypeResponse.fromEntity(saved);
    }

    /**
     * Updates minimum table price for hall type.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public HallTypeResponse updateMinTablePrice(UUID id, BigDecimal newPrice) {
        UUID tenantId = requireTenantId();
        log.info("Updating min table price for hall type: {} to {}", id, newPrice);

        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Đơn giá bàn tối thiểu phải lớn hơn 0", "INVALID_PRICE");
        }

        HallType hallType = findByIdAndTenantOrThrow(id, tenantId);
        BigDecimal oldPrice = hallType.getMinTablePrice();

        hallType.updateMinTablePrice(newPrice);
        HallType saved = hallTypeRepository.save(hallType);

        // Record price history
        if (oldPrice.compareTo(newPrice) != 0) {
            recordPriceHistory(saved, oldPrice, newPrice);
            log.info("Price history recorded: {} -> {}", oldPrice, newPrice);
        }

        return HallTypeResponse.fromEntity(saved);
    }

    /**
     * Creates default hall types for tenant.
     * ACCESS: ADMIN only - system setup operation.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public List<HallTypeResponse> createDefaultTypes() {
        UUID tenantId = requireTenantId();
        log.info("Creating default hall types for tenant: {}", tenantId);

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        List<HallType> defaultTypes = HallType.createDefaultTypes(tenant);

        List<HallType> savedTypes = defaultTypes.stream()
                .filter(ht -> !hallTypeRepository.existsByTenantIdAndCode(tenantId, ht.getCode()))
                .map(ht -> {
                    HallType saved = hallTypeRepository.save(ht);
                    recordPriceHistory(saved, null, saved.getMinTablePrice());
                    return saved;
                })
                .collect(Collectors.toList());

        log.info("Created {} default hall types", savedTypes.size());

        return savedTypes.stream()
                .map(HallTypeResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Counts halls by hall type.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public long countHallsByType(UUID id) {
        UUID tenantId = requireTenantId();
        return hallRepository.countByTenantIdAndHallTypeId(tenantId, id);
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

    private HallType findByIdAndTenantOrThrow(UUID id, UUID tenantId) {
        return hallTypeRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("HallType", "id", id));
    }

    private String normalizeCode(String code) {
        if (code == null) {
            throw new BadRequestException("Mã loại sảnh không được để trống", "MISSING_CODE");
        }
        return code.toUpperCase().trim();
    }

    private void validateCodeFormat(String code) {
        if (!HallType.isValidCode(code)) {
            throw new BadRequestException(
                    "Mã loại sảnh không hợp lệ: " + code + ". Phải là A, B, C, D hoặc E",
                    "INVALID_HALL_TYPE_CODE"
            );
        }
    }

    private void validateCodeNotDuplicate(UUID tenantId, String code, UUID excludeId) {
        boolean exists;
        if (excludeId == null) {
            exists = hallTypeRepository.existsByTenantIdAndCode(tenantId, code);
        } else {
            exists = hallTypeRepository.existsByTenantIdAndCodeAndIdNot(tenantId, code, excludeId);
        }

        if (exists) {
            throw BadRequestException.duplicate("HallType", "code", code);
        }
    }

    /**
     * Records price history when minTablePrice changes.
     * Ghi lịch sử thay đổi giá vào bảng cat_price_histories.
     */
    private void recordPriceHistory(HallType hallType, BigDecimal oldPrice, BigDecimal newPrice) {
        try {
            PriceHistory history = PriceHistory.builder()
                    .tenantId(hallType.getTenantId())
                    .entityType(ENTITY_TYPE_HALL_TYPE)
                    .entityId(hallType.getId())
                    .oldPrice(oldPrice)
                    .newPrice(newPrice)
                    .changedAt(OffsetDateTime.now())
                    .changedBy(null) // TODO: Get from security context
                    .build();

            priceHistoryRepository.save(history);
            log.debug("Recorded price history for hall type {}: {} -> {}",
                    hallType.getId(), oldPrice, newPrice);
        } catch (Exception e) {
            log.warn("Failed to record price history: {}", e.getMessage());
        }
    }
}
