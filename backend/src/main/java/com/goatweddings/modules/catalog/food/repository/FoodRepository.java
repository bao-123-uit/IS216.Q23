package com.goatweddings.modules.catalog.food.repository;

import com.goatweddings.modules.catalog.food.entity.Food;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Food entity.
 * Provides data access methods for food catalog management (QD2: 100 items max).
 *
 * <p>All queries automatically filter out soft-deleted records
 * due to @SQLRestriction on the Food entity.</p>
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_foods_tenant_active (tenant_id, is_active)</li>
 *   <li>idx_foods_tenant_category (tenant_id, category)</li>
 * </ul>
 *
 * @see Food
 */
@Repository
public interface FoodRepository extends JpaRepository<Food, UUID> {

    // ==================== Find by Tenant ====================

    /**
     * Finds all active food items for a tenant.
     * Uses index: idx_foods_tenant_active
     *
     * @param tenantId the tenant ID
     * @return list of active foods
     */
    List<Food> findByTenantIdAndIsActiveTrue(UUID tenantId);

    /**
     * Finds all active food items for a tenant ordered by name.
     *
     * @param tenantId the tenant ID
     * @return list of active foods ordered by name
     */
    List<Food> findByTenantIdAndIsActiveTrueOrderByNameAsc(UUID tenantId);

    /**
     * Finds all food items for a tenant (including inactive).
     *
     * @param tenantId the tenant ID
     * @return list of all foods
     */
    List<Food> findByTenantId(UUID tenantId);

    /**
     * Finds all food items for a tenant ordered by category and name.
     *
     * @param tenantId the tenant ID
     * @return list of all foods ordered by category then name
     */
    List<Food> findByTenantIdOrderByCategoryAscNameAsc(UUID tenantId);

    // ==================== Find by Category ====================

    /**
     * Finds all food items by tenant and category.
     * Uses index: idx_foods_tenant_category
     *
     * @param tenantId the tenant ID
     * @param category the food category (APPETIZER, MAIN_COURSE, DESSERT, BEVERAGE)
     * @return list of foods in the category
     */
    List<Food> findByTenantIdAndCategory(UUID tenantId, String category);

    /**
     * Finds all active food items by tenant and category.
     *
     * @param tenantId the tenant ID
     * @param category the food category
     * @return list of active foods in the category
     */
    List<Food> findByTenantIdAndCategoryAndIsActiveTrue(UUID tenantId, String category);

    /**
     * Finds all food items by tenant and category ordered by name.
     *
     * @param tenantId the tenant ID
     * @param category the food category
     * @return list of foods ordered by name
     */
    List<Food> findByTenantIdAndCategoryOrderByNameAsc(UUID tenantId, String category);

    /**
     * Finds all active food items by tenant and category ordered by name.
     *
     * @param tenantId the tenant ID
     * @param category the food category
     * @return list of active foods ordered by name
     */
    List<Food> findByTenantIdAndCategoryAndIsActiveTrueOrderByNameAsc(UUID tenantId, String category);

    /**
     * Finds food items without a category (uncategorized).
     *
     * @param tenantId the tenant ID
     * @return list of uncategorized foods
     */
    List<Food> findByTenantIdAndCategoryIsNull(UUID tenantId);

    // ==================== Find by Code ====================

    /**
     * Finds a food item by tenant and code.
     * Uses unique constraint: uq_foods_tenant_code
     *
     * @param tenantId the tenant ID
     * @param code     the food code
     * @return optional food item
     */
    Optional<Food> findByTenantIdAndCode(UUID tenantId, String code);

    /**
     * Finds an active food item by tenant and code.
     *
     * @param tenantId the tenant ID
     * @param code     the food code
     * @return optional active food item
     */
    Optional<Food> findByTenantIdAndCodeAndIsActiveTrue(UUID tenantId, String code);

    // ==================== Find by Name ====================

    /**
     * Finds food items by tenant with name containing search term (case-insensitive).
     *
     * @param tenantId   the tenant ID
     * @param nameSearch the search term
     * @return list of matching foods
     */
    List<Food> findByTenantIdAndNameContainingIgnoreCase(UUID tenantId, String nameSearch);

    /**
     * Finds active food items by tenant with name containing search term.
     *
     * @param tenantId   the tenant ID
     * @param nameSearch the search term
     * @return list of matching active foods
     */
    List<Food> findByTenantIdAndNameContainingIgnoreCaseAndIsActiveTrue(UUID tenantId, String nameSearch);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds food by ID and tenant (for security).
     * Ensures tenant isolation.
     *
     * @param id       the food ID
     * @param tenantId the tenant ID
     * @return optional food
     */
    Optional<Food> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds active food by ID and tenant.
     *
     * @param id       the food ID
     * @param tenantId the tenant ID
     * @return optional active food
     */
    Optional<Food> findByIdAndTenantIdAndIsActiveTrue(UUID id, UUID tenantId);

    /**
     * Finds all foods by IDs and tenant.
     * Useful for batch operations with tenant isolation.
     *
     * @param ids      the food IDs
     * @param tenantId the tenant ID
     * @return list of foods
     */
    List<Food> findByIdInAndTenantId(List<UUID> ids, UUID tenantId);

    // ==================== Existence Checks ====================

    /**
     * Checks if a food code exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @param code     the food code
     * @return true if exists
     */
    boolean existsByTenantIdAndCode(UUID tenantId, String code);

    /**
     * Checks if a food code exists for a tenant (excluding a specific ID).
     * Useful for update validation.
     *
     * @param tenantId the tenant ID
     * @param code     the food code
     * @param id       the ID to exclude
     * @return true if another food with same code exists
     */
    boolean existsByTenantIdAndCodeAndIdNot(UUID tenantId, String code, UUID id);

    /**
     * Checks if any food exists in a category.
     *
     * @param tenantId the tenant ID
     * @param category the food category
     * @return true if foods exist in category
     */
    boolean existsByTenantIdAndCategory(UUID tenantId, String category);

    /**
     * Checks if any active food exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @return true if at least one active food exists
     */
    boolean existsByTenantIdAndIsActiveTrue(UUID tenantId);

    // ==================== Count Queries ====================

    /**
     * Counts all food items for a tenant.
     * Used to enforce QD2 limit of 100 items.
     *
     * @param tenantId the tenant ID
     * @return count of foods
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts active food items for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of active foods
     */
    long countByTenantIdAndIsActiveTrue(UUID tenantId);

    /**
     * Counts food items by tenant and category.
     *
     * @param tenantId the tenant ID
     * @param category the food category
     * @return count of foods in category
     */
    long countByTenantIdAndCategory(UUID tenantId, String category);

    /**
     * Counts active food items by tenant and category.
     *
     * @param tenantId the tenant ID
     * @param category the food category
     * @return count of active foods in category
     */
    long countByTenantIdAndCategoryAndIsActiveTrue(UUID tenantId, String category);

    // ==================== Custom Queries ====================

    /**
     * Finds all distinct categories for a tenant.
     * Useful for filter dropdowns.
     *
     * @param tenantId the tenant ID
     * @return list of distinct categories
     */
    @Query("""
            SELECT DISTINCT f.category FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.category IS NOT NULL
            ORDER BY f.category ASC
            """)
    List<String> findDistinctCategoriesByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds all distinct categories with active foods.
     *
     * @param tenantId the tenant ID
     * @return list of distinct categories with active foods
     */
    @Query("""
            SELECT DISTINCT f.category FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.category IS NOT NULL
              AND f.isActive = true
            ORDER BY f.category ASC
            """)
    List<String> findDistinctActiveCategoriesByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds foods within a price range.
     * Useful for price-based filtering.
     *
     * @param tenantId the tenant ID
     * @param minPrice minimum price (inclusive)
     * @param maxPrice maximum price (inclusive)
     * @return list of foods in price range
     */
    @Query("""
            SELECT f FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.isActive = true
              AND f.unitPrice BETWEEN :minPrice AND :maxPrice
            ORDER BY f.unitPrice ASC
            """)
    List<Food> findByTenantIdAndPriceRange(
            @Param("tenantId") UUID tenantId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice);

    /**
     * Finds foods grouped by category for menu display.
     * Orders by category then name.
     *
     * @param tenantId the tenant ID
     * @return list of active foods ordered for menu display
     */
    @Query("""
            SELECT f FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.isActive = true
            ORDER BY
              CASE f.category
                WHEN 'APPETIZER' THEN 1
                WHEN 'MAIN_COURSE' THEN 2
                WHEN 'DESSERT' THEN 3
                WHEN 'BEVERAGE' THEN 4
                ELSE 5
              END,
              f.name ASC
            """)
    List<Food> findActiveForMenuDisplay(@Param("tenantId") UUID tenantId);

    /**
     * Searches foods by code or name (case-insensitive).
     * Useful for search functionality.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @return list of matching foods
     */
    @Query("""
            SELECT f FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.isActive = true
              AND (LOWER(f.code) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR LOWER(f.name) LIKE LOWER(CONCAT('%', :searchTerm, '%')))
            ORDER BY f.name ASC
            """)
    List<Food> searchByCodeOrName(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm);

    /**
     * Gets category counts for dashboard statistics.
     *
     * @param tenantId the tenant ID
     * @return list of Object[category, count]
     */
    @Query("""
            SELECT f.category, COUNT(f) FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.isActive = true
            GROUP BY f.category
            ORDER BY f.category ASC
            """)
    List<Object[]> countByCategory(@Param("tenantId") UUID tenantId);

    /**
     * Gets the minimum price among active foods.
     *
     * @param tenantId the tenant ID
     * @return minimum price or null if no foods
     */
    @Query("""
            SELECT MIN(f.unitPrice) FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.isActive = true
            """)
    BigDecimal findMinPriceByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Gets the maximum price among active foods.
     *
     * @param tenantId the tenant ID
     * @return maximum price or null if no foods
     */
    @Query("""
            SELECT MAX(f.unitPrice) FROM Food f
            WHERE f.tenantId = :tenantId
              AND f.isActive = true
            """)
    BigDecimal findMaxPriceByTenantId(@Param("tenantId") UUID tenantId);

    // ==================== Batch Duplicate Checks ====================

    /**
     * Returns which food codes from the given list already exist in the tenant (lowercase).
     * Used for bulk pre-validation before import.
     */
    @Query("SELECT LOWER(f.code) FROM Food f WHERE f.tenantId = :tenantId AND LOWER(f.code) IN :codes")
    List<String> findExistingCodesInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("codes") List<String> codes);

    /**
     * Returns which food names from the given list already exist in the tenant (lowercase).
     * Used for bulk pre-validation before import.
     */
    @Query("SELECT LOWER(f.name) FROM Food f WHERE f.tenantId = :tenantId AND LOWER(f.name) IN :names")
    List<String> findExistingNamesInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("names") List<String> names);

    /**
     * Returns which image paths from the given list already exist in the tenant (lowercase).
     * Used for bulk pre-validation before import.
     */
    @Query("SELECT LOWER(f.imagePath) FROM Food f WHERE f.tenantId = :tenantId AND f.imagePath IS NOT NULL AND LOWER(f.imagePath) IN :imagePaths")
    List<String> findExistingImagePathsInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("imagePaths") List<String> imagePaths);
}
