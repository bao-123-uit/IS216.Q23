package com.goatweddings.modules.catalog.service.repository;

import com.goatweddings.modules.catalog.service.entity.WeddingService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for WeddingService entity.
 * Provides data access methods for service catalog management (QD2: 20 services max).
 *
 * <p>All queries automatically filter out soft-deleted records
 * due to @SQLRestriction on the WeddingService entity.</p>
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_services_tenant_active (tenant_id, is_active)</li>
 * </ul>
 *
 * @see WeddingService
 */
@Repository
public interface WeddingServiceRepository extends JpaRepository<WeddingService, UUID> {

    // ==================== Find by Tenant ====================

    /**
     * Finds all active services for a tenant.
     * Uses index: idx_services_tenant_active
     *
     * @param tenantId the tenant ID
     * @return list of active services
     */
    List<WeddingService> findByTenantIdAndIsActiveTrue(UUID tenantId);

    /**
     * Finds all active services for a tenant ordered by name.
     *
     * @param tenantId the tenant ID
     * @return list of active services ordered by name
     */
    List<WeddingService> findByTenantIdAndIsActiveTrueOrderByNameAsc(UUID tenantId);

    /**
     * Finds all services for a tenant (including inactive).
     *
     * @param tenantId the tenant ID
     * @return list of all services
     */
    List<WeddingService> findByTenantId(UUID tenantId);

    /**
     * Finds all services for a tenant ordered by name.
     *
     * @param tenantId the tenant ID
     * @return list of all services ordered by name
     */
    List<WeddingService> findByTenantIdOrderByNameAsc(UUID tenantId);

    /**
     * Finds all services for a tenant ordered by code.
     *
     * @param tenantId the tenant ID
     * @return list of all services ordered by code
     */
    List<WeddingService> findByTenantIdOrderByCodeAsc(UUID tenantId);

    // ==================== Find by Code ====================

    /**
     * Finds a service by tenant and code.
     * Uses unique constraint: uq_services_tenant_code
     *
     * @param tenantId the tenant ID
     * @param code     the service code
     * @return optional service
     */
    Optional<WeddingService> findByTenantIdAndCode(UUID tenantId, String code);

    /**
     * Finds an active service by tenant and code.
     *
     * @param tenantId the tenant ID
     * @param code     the service code
     * @return optional active service
     */
    Optional<WeddingService> findByTenantIdAndCodeAndIsActiveTrue(UUID tenantId, String code);

    // ==================== Find by Name ====================

    /**
     * Finds services by tenant with name containing search term (case-insensitive).
     *
     * @param tenantId   the tenant ID
     * @param nameSearch the search term
     * @return list of matching services
     */
    List<WeddingService> findByTenantIdAndNameContainingIgnoreCase(UUID tenantId, String nameSearch);

    /**
     * Finds active services by tenant with name containing search term.
     *
     * @param tenantId   the tenant ID
     * @param nameSearch the search term
     * @return list of matching active services
     */
    List<WeddingService> findByTenantIdAndNameContainingIgnoreCaseAndIsActiveTrue(UUID tenantId, String nameSearch);

    // ==================== Find by Unit ====================

    /**
     * Finds services by tenant and unit.
     *
     * @param tenantId the tenant ID
     * @param unit     the unit of measurement
     * @return list of services with the specified unit
     */
    List<WeddingService> findByTenantIdAndUnit(UUID tenantId, String unit);

    /**
     * Finds active services by tenant and unit.
     *
     * @param tenantId the tenant ID
     * @param unit     the unit of measurement
     * @return list of active services with the specified unit
     */
    List<WeddingService> findByTenantIdAndUnitAndIsActiveTrue(UUID tenantId, String unit);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds service by ID and tenant (for security).
     * Ensures tenant isolation.
     *
     * @param id       the service ID
     * @param tenantId the tenant ID
     * @return optional service
     */
    Optional<WeddingService> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds active service by ID and tenant.
     *
     * @param id       the service ID
     * @param tenantId the tenant ID
     * @return optional active service
     */
    Optional<WeddingService> findByIdAndTenantIdAndIsActiveTrue(UUID id, UUID tenantId);

    /**
     * Finds all services by IDs and tenant.
     * Useful for batch operations with tenant isolation.
     *
     * @param ids      the service IDs
     * @param tenantId the tenant ID
     * @return list of services
     */
    List<WeddingService> findByIdInAndTenantId(List<UUID> ids, UUID tenantId);

    // ==================== Existence Checks ====================

    /**
     * Checks if a service code exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @param code     the service code
     * @return true if exists
     */
    boolean existsByTenantIdAndCode(UUID tenantId, String code);

    /**
     * Checks if a service code exists for a tenant (excluding a specific ID).
     * Useful for update validation.
     *
     * @param tenantId the tenant ID
     * @param code     the service code
     * @param id       the ID to exclude
     * @return true if another service with same code exists
     */
    boolean existsByTenantIdAndCodeAndIdNot(UUID tenantId, String code, UUID id);

    /**
     * Checks if any active service exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @return true if at least one active service exists
     */
    boolean existsByTenantIdAndIsActiveTrue(UUID tenantId);

    // ==================== Count Queries ====================

    /**
     * Counts all services for a tenant.
     * Used to enforce QD2 limit of 20 services.
     *
     * @param tenantId the tenant ID
     * @return count of services
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts active services for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of active services
     */
    long countByTenantIdAndIsActiveTrue(UUID tenantId);

    // ==================== Custom Queries ====================

    /**
     * Finds all distinct units for a tenant.
     * Useful for filter dropdowns.
     *
     * @param tenantId the tenant ID
     * @return list of distinct units
     */
    @Query("""
            SELECT DISTINCT s.unit FROM WeddingService s
            WHERE s.tenantId = :tenantId
              AND s.unit IS NOT NULL
            ORDER BY s.unit ASC
            """)
    List<String> findDistinctUnitsByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds services within a price range.
     * Useful for price-based filtering.
     *
     * @param tenantId the tenant ID
     * @param minPrice minimum price (inclusive)
     * @param maxPrice maximum price (inclusive)
     * @return list of services in price range
     */
    @Query("""
            SELECT s FROM WeddingService s
            WHERE s.tenantId = :tenantId
              AND s.isActive = true
              AND s.unitPrice BETWEEN :minPrice AND :maxPrice
            ORDER BY s.unitPrice ASC
            """)
    List<WeddingService> findByTenantIdAndPriceRange(
            @Param("tenantId") UUID tenantId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice);

    /**
     * Searches services by code or name (case-insensitive).
     * Useful for search functionality.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @return list of matching services
     */
    @Query("""
            SELECT s FROM WeddingService s
            WHERE s.tenantId = :tenantId
              AND s.isActive = true
              AND (LOWER(s.code) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR LOWER(s.name) LIKE LOWER(CONCAT('%', :searchTerm, '%')))
            ORDER BY s.name ASC
            """)
    List<WeddingService> searchByCodeOrName(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm);

    /**
     * Gets the minimum price among active services.
     *
     * @param tenantId the tenant ID
     * @return minimum price or null if no services
     */
    @Query("""
            SELECT MIN(s.unitPrice) FROM WeddingService s
            WHERE s.tenantId = :tenantId
              AND s.isActive = true
            """)
    BigDecimal findMinPriceByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Gets the maximum price among active services.
     *
     * @param tenantId the tenant ID
     * @return maximum price or null if no services
     */
    @Query("""
            SELECT MAX(s.unitPrice) FROM WeddingService s
            WHERE s.tenantId = :tenantId
              AND s.isActive = true
            """)
    BigDecimal findMaxPriceByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Gets unit counts for statistics.
     *
     * @param tenantId the tenant ID
     * @return list of Object[unit, count]
     */
    @Query("""
            SELECT s.unit, COUNT(s) FROM WeddingService s
            WHERE s.tenantId = :tenantId
              AND s.isActive = true
              AND s.unit IS NOT NULL
            GROUP BY s.unit
            ORDER BY s.unit ASC
            """)
    List<Object[]> countByUnit(@Param("tenantId") UUID tenantId);

    // ==================== Batch Duplicate Checks ====================

    @Query("SELECT LOWER(s.code) FROM WeddingService s WHERE s.tenantId = :tenantId AND LOWER(s.code) IN :codes")
    List<String> findExistingCodesInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("codes") List<String> codes);

    @Query("SELECT LOWER(s.name) FROM WeddingService s WHERE s.tenantId = :tenantId AND LOWER(s.name) IN :names")
    List<String> findExistingNamesInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("names") List<String> names);

    @Query("SELECT LOWER(s.imagePath) FROM WeddingService s WHERE s.tenantId = :tenantId AND s.imagePath IS NOT NULL AND LOWER(s.imagePath) IN :imagePaths")
    List<String> findExistingImagePathsInTenant(
            @Param("tenantId") UUID tenantId,
            @Param("imagePaths") List<String> imagePaths);
}
