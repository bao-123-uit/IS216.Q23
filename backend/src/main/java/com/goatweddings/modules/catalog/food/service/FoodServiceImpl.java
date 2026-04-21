package com.goatweddings.modules.catalog.food.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.catalog.food.dto.FoodRequest;
import com.goatweddings.modules.catalog.food.dto.FoodResponse;
import com.goatweddings.modules.catalog.food.entity.Food;
import com.goatweddings.modules.catalog.food.repository.FoodRepository;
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
 * Implementation of FoodService.
 * Provides CRUD operations with pagination for food items (QD2: max 100 items).
 *
 * <p>All operations are tenant-aware and use the current tenant context.</p>
 *
 * @see Food
 * @see FoodService
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FoodServiceImpl implements FoodService {

    private final FoodRepository foodRepository;
    private final TenantRepository tenantRepository;

    // ==================== CRUD Operations ====================

    /**
     * Creates a new food item.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FoodResponse create(FoodRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Creating food: {} for tenant: {}", request.getCode(), tenantId);

        // Validate max limit (QD2: 100 items per tenant)
        long currentCount = foodRepository.countByTenantId(tenantId);
        if (currentCount >= Food.MAX_FOODS_PER_TENANT) {
            throw new BadRequestException(
                    String.format("Đã đạt giới hạn %d món ăn cho tenant này (QĐ2)", Food.MAX_FOODS_PER_TENANT),
                    "MAX_FOODS_LIMIT_REACHED"
            );
        }

        // Validate duplicate code
        validateCodeNotDuplicate(tenantId, request.getCode(), null);

        // Get tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // Create food
        Food food = Food.builder()
                .tenant(tenant)
                .code(request.getCode().toUpperCase().trim())
                .name(request.getName().trim())
                .unitPrice(request.getUnitPrice())
                .category(request.getCategory() != null ? request.getCategory().toUpperCase().trim() : null)
                .imagePath(request.getImagePath())
                .borderColor(request.getBorderColor())
                .qualifiedStaffIds(request.getQualifiedStaffIds())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .build();

        Food saved = foodRepository.save(food);
        log.info("Created food: {} with ID: {}", saved.getCode(), saved.getId());

        return FoodResponse.fromEntity(saved);
    }

    /**
     * Gets food by ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public FoodResponse getById(UUID id) {
        UUID tenantId = requireTenantId();
        Food food = findByIdAndTenantOrThrow(id, tenantId);
        return FoodResponse.fromEntity(food);
    }

    /**
     * Gets all foods with pagination.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public PagedResponse<FoodResponse> getAll(Pageable pageable) {
        UUID tenantId = requireTenantId();

        // Get all foods for tenant
        List<Food> allFoods = foodRepository.findByTenantIdOrderByCategoryAscNameAsc(tenantId);

        // Manual pagination
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allFoods.size());

        List<FoodResponse> content = allFoods
                .subList(Math.min(start, allFoods.size()), Math.min(end, allFoods.size()))
                .stream()
                .map(FoodResponse::fromEntity)
                .collect(Collectors.toList());

        return PagedResponse.of(content, pageable.getPageNumber(), pageable.getPageSize(), allFoods.size());
    }

    /**
     * Updates food.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FoodResponse update(UUID id, FoodRequest request) {
        UUID tenantId = requireTenantId();
        log.info("Updating food: {} for tenant: {}", id, tenantId);

        Food food = findByIdAndTenantOrThrow(id, tenantId);

        // Validate duplicate code (excluding current)
        validateCodeNotDuplicate(tenantId, request.getCode(), id);

        // Update fields
        food.setCode(request.getCode().toUpperCase().trim());
        food.setName(request.getName().trim());
        food.setUnitPrice(request.getUnitPrice());
        food.setImagePath(request.getImagePath());
        food.setBorderColor(request.getBorderColor());
        food.setQualifiedStaffIds(request.getQualifiedStaffIds());
        if (request.getCategory() != null) {
            food.changeCategory(request.getCategory());
        }
        if (request.getIsActive() != null) {
            food.setIsActive(request.getIsActive());
        }

        Food saved = foodRepository.save(food);
        log.info("Updated food: {}", saved.getId());

        return FoodResponse.fromEntity(saved);
    }

    /**
     * Deletes food (soft delete).
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void delete(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deleting food: {} for tenant: {}", id, tenantId);

        Food food = findByIdAndTenantOrThrow(id, tenantId);

        // TODO: Check if food is used in active bookings before deleting
        // long bookingCount = bookingFoodRepository.countActiveByFoodId(tenantId, id);
        // if (bookingCount > 0) {
        //     throw new BadRequestException("Không thể xóa món ăn đang được sử dụng trong đặt tiệc", "FOOD_IN_USE");
        // }

        // Soft delete
        food.softDelete();
        foodRepository.save(food);
        log.info("Soft deleted food: {}", id);
    }

    // ==================== Query Operations ====================

    /**
     * Gets food by code.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public FoodResponse getByCode(String code) {
        UUID tenantId = requireTenantId();

        Food food = foodRepository.findByTenantIdAndCode(tenantId, code.toUpperCase().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Food", "code", code));

        return FoodResponse.fromEntity(food);
    }

    /**
     * Gets all active foods.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<FoodResponse> getAllActive() {
        UUID tenantId = requireTenantId();

        return foodRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId)
                .stream()
                .map(FoodResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets all foods list.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<FoodResponse> getAllList() {
        UUID tenantId = requireTenantId();

        return foodRepository.findByTenantIdOrderByCategoryAscNameAsc(tenantId)
                .stream()
                .map(FoodResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets foods by category.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<FoodResponse> getByCategory(String category) {
        UUID tenantId = requireTenantId();

        return foodRepository.findByTenantIdAndCategoryOrderByNameAsc(tenantId, category.toUpperCase().trim())
                .stream()
                .map(FoodResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Gets active foods by category.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<FoodResponse> getActiveByCategory(String category) {
        UUID tenantId = requireTenantId();

        return foodRepository.findByTenantIdAndCategoryAndIsActiveTrueOrderByNameAsc(tenantId, category.toUpperCase().trim())
                .stream()
                .map(FoodResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Searches foods by name.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<FoodResponse> searchByName(String nameSearch) {
        UUID tenantId = requireTenantId();

        return foodRepository.findByTenantIdAndNameContainingIgnoreCaseAndIsActiveTrue(tenantId, nameSearch.trim())
                .stream()
                .map(FoodResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Checks if food exists by code.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByCode(String code) {
        UUID tenantId = requireTenantId();
        return foodRepository.existsByTenantIdAndCode(tenantId, code.toUpperCase().trim());
    }

    /**
     * Checks if food exists by code excluding given ID.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean existsByCodeAndIdNot(String code, UUID excludeId) {
        UUID tenantId = requireTenantId();
        return foodRepository.existsByTenantIdAndCodeAndIdNot(tenantId, code.toUpperCase().trim(), excludeId);
    }

    // ==================== Business Operations ====================

    /**
     * Activates food.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FoodResponse activate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Activating food: {}", id);

        Food food = findByIdAndTenantOrThrow(id, tenantId);
        food.activate();

        Food saved = foodRepository.save(food);
        return FoodResponse.fromEntity(saved);
    }

    /**
     * Deactivates food.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FoodResponse deactivate(UUID id) {
        UUID tenantId = requireTenantId();
        log.info("Deactivating food: {}", id);

        Food food = findByIdAndTenantOrThrow(id, tenantId);
        food.deactivate();

        Food saved = foodRepository.save(food);
        return FoodResponse.fromEntity(saved);
    }

    /**
     * Updates unit price for food.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FoodResponse updateUnitPrice(UUID id, BigDecimal newPrice) {
        UUID tenantId = requireTenantId();
        log.info("Updating unit price for food: {} to {}", id, newPrice);

        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Đơn giá phải >= 0", "INVALID_PRICE");
        }

        Food food = findByIdAndTenantOrThrow(id, tenantId);
        food.updateUnitPrice(newPrice);

        // Price history is automatically tracked by database trigger
        Food saved = foodRepository.save(food);
        return FoodResponse.fromEntity(saved);
    }

    /**
     * Updates category for food.
     * ACCESS: ADMIN, MANAGER - catalog management.
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public FoodResponse updateCategory(UUID id, String category) {
        UUID tenantId = requireTenantId();
        log.info("Updating category for food: {} to {}", id, category);

        Food food = findByIdAndTenantOrThrow(id, tenantId);
        food.changeCategory(category);

        Food saved = foodRepository.save(food);
        return FoodResponse.fromEntity(saved);
    }

    /**
     * Counts foods by category.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public long countByCategory(String category) {
        UUID tenantId = requireTenantId();
        return foodRepository.countByTenantIdAndCategory(tenantId, category.toUpperCase().trim());
    }

    /**
     * Gets total food count.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public long getTotalCount() {
        UUID tenantId = requireTenantId();
        return foodRepository.countByTenantId(tenantId);
    }

    /**
     * Checks if more foods can be added.
     * ACCESS: ADMIN, MANAGER, STAFF - read catalog.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean canAddMore() {
        UUID tenantId = requireTenantId();
        long currentCount = foodRepository.countByTenantId(tenantId);
        return currentCount < Food.MAX_FOODS_PER_TENANT;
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

    private Food findByIdAndTenantOrThrow(UUID id, UUID tenantId) {
        return foodRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Food", "id", id));
    }

    private void validateCodeNotDuplicate(UUID tenantId, String code, UUID excludeId) {
        boolean exists;
        String normalizedCode = code.toUpperCase().trim();

        if (excludeId == null) {
            exists = foodRepository.existsByTenantIdAndCode(tenantId, normalizedCode);
        } else {
            exists = foodRepository.existsByTenantIdAndCodeAndIdNot(tenantId, normalizedCode, excludeId);
        }

        if (exists) {
            throw BadRequestException.duplicate("Food", "code", code);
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
                : foodRepository.findExistingCodesInTenant(tenantId, lowerCodes);

        List<String> dupNames = lowerNames.isEmpty()
                ? List.of()
                : foodRepository.findExistingNamesInTenant(tenantId, lowerNames);

        List<String> dupPaths = lowerPaths.isEmpty()
                ? List.of()
                : foodRepository.findExistingImagePathsInTenant(tenantId, lowerPaths);

        return Map.of("duplicateCodes", dupCodes, "duplicateNames", dupNames, "duplicateImagePaths", dupPaths);
    }
}
