package com.goatweddings.modules.catalog.hall.repository;

import com.goatweddings.modules.catalog.hall.entity.HallType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for HallType entity.
 * Provides data access methods for hall type management (QD1).
 *
 * <p>All queries automatically filter out soft-deleted records
 * due to @SQLRestriction on the HallType entity.</p>
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_hall_types_tenant_active (tenant_id, is_active)</li>
 * </ul>
 *
 * @see HallType
 */
@Repository
public interface HallTypeRepository extends JpaRepository<HallType, UUID> {

    // ==================== Find by Tenant ====================

    /**
     * Finds all active hall types for a tenant.
     * Uses index: idx_hall_types_tenant_active
     *
     * @param tenantId the tenant ID
     * @return list of active hall types ordered by code
     */
    List<HallType> findByTenantIdAndIsActiveTrueOrderByCodeAsc(UUID tenantId);

    /**
     * Finds all active hall types for a tenant.
     * Alias without ordering for flexibility.
     *
     * @param tenantId the tenant ID
     * @return list of active hall types
     */
    List<HallType> findByTenantIdAndIsActiveTrue(UUID tenantId);

    /**
     * Finds all hall types for a tenant (including inactive).
     *
     * @param tenantId the tenant ID
     * @return list of all hall types ordered by code
     */
    List<HallType> findByTenantIdOrderByCodeAsc(UUID tenantId);

    /**
     * Finds all hall types for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of all hall types
     */
    List<HallType> findByTenantId(UUID tenantId);

    // ==================== Find by Code ====================

    /**
     * Finds a hall type by tenant and code.
     * Uses unique constraint: uq_hall_types_tenant_code
     *
     * @param tenantId the tenant ID
     * @param code     the hall type code (A, B, C, D, E)
     * @return optional hall type
     */
    Optional<HallType> findByTenantIdAndCode(UUID tenantId, String code);

    /**
     * Finds an active hall type by tenant and code.
     *
     * @param tenantId the tenant ID
     * @param code     the hall type code (A, B, C, D, E)
     * @return optional active hall type
     */
    Optional<HallType> findByTenantIdAndCodeAndIsActiveTrue(UUID tenantId, String code);

    // ==================== Existence Checks ====================

    /**
     * Checks if a hall type code exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @param code     the hall type code
     * @return true if exists
     */
    boolean existsByTenantIdAndCode(UUID tenantId, String code);

    /**
     * Checks if a hall type code exists for a tenant (excluding a specific ID).
     * Useful for update validation.
     *
     * @param tenantId the tenant ID
     * @param code     the hall type code
     * @param id       the ID to exclude
     * @return true if another hall type with same code exists
     */
    boolean existsByTenantIdAndCodeAndIdNot(UUID tenantId, String code, UUID id);

    /**
     * Checks if any active hall type exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @return true if at least one active hall type exists
     */
    boolean existsByTenantIdAndIsActiveTrue(UUID tenantId);

    // ==================== Count Queries ====================

    /**
     * Counts all hall types for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of hall types
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts active hall types for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of active hall types
     */
    long countByTenantIdAndIsActiveTrue(UUID tenantId);

    // ==================== Custom Queries ====================

    /**
     * Finds hall types with their hall counts.
     * Useful for admin dashboard.
     *
     * @param tenantId the tenant ID
     * @return list of hall types with hall counts
     */
    @Query("""
            SELECT ht FROM HallType ht
            LEFT JOIN FETCH ht.halls h
            WHERE ht.tenantId = :tenantId
            ORDER BY ht.code ASC
            """)
    List<HallType> findByTenantIdWithHalls(@Param("tenantId") UUID tenantId);

    /**
     * Finds active hall types that have at least one active hall.
     * Useful for booking form dropdowns.
     *
     * @param tenantId the tenant ID
     * @return list of hall types with active halls
     */
    @Query("""
            SELECT DISTINCT ht FROM HallType ht
            JOIN ht.halls h
            WHERE ht.tenantId = :tenantId
              AND ht.isActive = true
              AND h.isActive = true
            ORDER BY ht.code ASC
            """)
    List<HallType> findActiveWithActiveHalls(@Param("tenantId") UUID tenantId);

    /**
     * Finds hall type by ID and tenant (for security).
     * Ensures tenant isolation.
     *
     * @param id       the hall type ID
     * @param tenantId the tenant ID
     * @return optional hall type
     */
    Optional<HallType> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds all hall types by IDs and tenant.
     * Useful for batch operations with tenant isolation.
     *
     * @param ids      the hall type IDs
     * @param tenantId the tenant ID
     * @return list of hall types
     */
    List<HallType> findByIdInAndTenantId(List<UUID> ids, UUID tenantId);
}
