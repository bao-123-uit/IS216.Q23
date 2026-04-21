package com.goatweddings.modules.catalog.hall.repository;

import com.goatweddings.modules.catalog.hall.entity.Hall;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Hall entity.
 * Provides data access methods for wedding hall management (BM1).
 *
 * <p>All queries automatically filter out soft-deleted records
 * due to @SQLRestriction on the Hall entity.</p>
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_halls_tenant_type (tenant_id, hall_type_id)</li>
 *   <li>idx_halls_tenant_active (tenant_id, is_active)</li>
 * </ul>
 *
 * @see Hall
 */
@Repository
public interface HallRepository extends JpaRepository<Hall, UUID> {

    // ==================== Find by Tenant ====================

    /**
     * Finds all active halls for a tenant.
     * Uses index: idx_halls_tenant_active
     *
     * @param tenantId the tenant ID
     * @return list of active halls
     */
    List<Hall> findByTenantIdAndIsActiveTrue(UUID tenantId);

    /**
     * Finds all active halls for a tenant ordered by name.
     *
     * @param tenantId the tenant ID
     * @return list of active halls ordered by name
     */
    List<Hall> findByTenantIdAndIsActiveTrueOrderByNameAsc(UUID tenantId);

    /**
     * Finds all halls for a tenant (including inactive).
     *
     * @param tenantId the tenant ID
     * @return list of all halls
     */
    List<Hall> findByTenantId(UUID tenantId);

    /**
     * Finds all halls for a tenant ordered by name.
     *
     * @param tenantId the tenant ID
     * @return list of all halls ordered by name
     */
    List<Hall> findByTenantIdOrderByNameAsc(UUID tenantId);

    // ==================== Find by Hall Type ====================

    /**
     * Finds all halls by tenant and hall type.
     * Uses index: idx_halls_tenant_type
     *
     * @param tenantId   the tenant ID
     * @param hallTypeId the hall type ID
     * @return list of halls
     */
    List<Hall> findByTenantIdAndHallTypeId(UUID tenantId, UUID hallTypeId);

    /**
     * Finds all active halls by tenant and hall type.
     *
     * @param tenantId   the tenant ID
     * @param hallTypeId the hall type ID
     * @return list of active halls
     */
    List<Hall> findByTenantIdAndHallTypeIdAndIsActiveTrue(UUID tenantId, UUID hallTypeId);

    /**
     * Finds all halls by tenant and hall type ordered by name.
     *
     * @param tenantId   the tenant ID
     * @param hallTypeId the hall type ID
     * @return list of halls ordered by name
     */
    List<Hall> findByTenantIdAndHallTypeIdOrderByNameAsc(UUID tenantId, UUID hallTypeId);

    // ==================== Find by Name ====================

    /**
     * Finds a hall by tenant and name.
     * Uses unique constraint: uq_halls_tenant_name
     *
     * @param tenantId the tenant ID
     * @param name     the hall name
     * @return optional hall
     */
    Optional<Hall> findByTenantIdAndName(UUID tenantId, String name);

    /**
     * Finds halls by tenant with name containing search term (case-insensitive).
     *
     * @param tenantId   the tenant ID
     * @param nameSearch the search term
     * @return list of matching halls
     */
    List<Hall> findByTenantIdAndNameContainingIgnoreCase(UUID tenantId, String nameSearch);

    /**
     * Finds active halls by tenant with name containing search term.
     *
     * @param tenantId   the tenant ID
     * @param nameSearch the search term
     * @return list of matching active halls
     */
    List<Hall> findByTenantIdAndNameContainingIgnoreCaseAndIsActiveTrue(UUID tenantId, String nameSearch);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds hall by ID and tenant (for security).
     * Ensures tenant isolation.
     *
     * @param id       the hall ID
     * @param tenantId the tenant ID
     * @return optional hall
     */
    Optional<Hall> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds active hall by ID and tenant.
     *
     * @param id       the hall ID
     * @param tenantId the tenant ID
     * @return optional active hall
     */
    Optional<Hall> findByIdAndTenantIdAndIsActiveTrue(UUID id, UUID tenantId);

    /**
     * Finds all halls by IDs and tenant.
     * Useful for batch operations with tenant isolation.
     *
     * @param ids      the hall IDs
     * @param tenantId the tenant ID
     * @return list of halls
     */
    List<Hall> findByIdInAndTenantId(List<UUID> ids, UUID tenantId);

    // ==================== Existence Checks ====================

    /**
     * Checks if a hall name exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @param name     the hall name
     * @return true if exists
     */
    boolean existsByTenantIdAndName(UUID tenantId, String name);

    /**
     * Checks if a hall name exists for a tenant (excluding a specific ID).
     * Useful for update validation.
     *
     * @param tenantId the tenant ID
     * @param name     the hall name
     * @param id       the ID to exclude
     * @return true if another hall with same name exists
     */
    boolean existsByTenantIdAndNameAndIdNot(UUID tenantId, String name, UUID id);

    /**
     * Checks if any hall exists for a hall type.
     * Useful before deleting a hall type.
     *
     * @param tenantId   the tenant ID
     * @param hallTypeId the hall type ID
     * @return true if halls exist
     */
    boolean existsByTenantIdAndHallTypeId(UUID tenantId, UUID hallTypeId);

    /**
     * Checks if any active hall exists for a tenant.
     *
     * @param tenantId the tenant ID
     * @return true if at least one active hall exists
     */
    boolean existsByTenantIdAndIsActiveTrue(UUID tenantId);

    // ==================== Count Queries ====================

    /**
     * Counts all halls for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of halls
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts active halls for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of active halls
     */
    long countByTenantIdAndIsActiveTrue(UUID tenantId);

    /**
     * Counts halls by tenant and hall type.
     *
     * @param tenantId   the tenant ID
     * @param hallTypeId the hall type ID
     * @return count of halls
     */
    long countByTenantIdAndHallTypeId(UUID tenantId, UUID hallTypeId);

    // ==================== Custom Queries ====================

    /**
     * Finds all halls with their hall type eagerly loaded.
     * Prevents N+1 query problem.
     *
     * @param tenantId the tenant ID
     * @return list of halls with hall types
     */
    @Query("""
            SELECT h FROM Hall h
            JOIN FETCH h.hallType ht
            WHERE h.tenantId = :tenantId
            ORDER BY ht.code ASC, h.name ASC
            """)
    List<Hall> findByTenantIdWithHallType(@Param("tenantId") UUID tenantId);

    /**
     * Finds all active halls with their hall type eagerly loaded.
     *
     * @param tenantId the tenant ID
     * @return list of active halls with hall types
     */
    @Query("""
            SELECT h FROM Hall h
            JOIN FETCH h.hallType ht
            WHERE h.tenantId = :tenantId
              AND h.isActive = true
              AND ht.isActive = true
            ORDER BY ht.code ASC, h.name ASC
            """)
    List<Hall> findActiveWithActiveHallType(@Param("tenantId") UUID tenantId);

    /**
     * Finds halls that can accommodate a minimum number of tables.
     * Useful for booking form filtering.
     *
     * @param tenantId  the tenant ID
     * @param minTables minimum table count required
     * @return list of halls
     */
    @Query("""
            SELECT h FROM Hall h
            JOIN FETCH h.hallType ht
            WHERE h.tenantId = :tenantId
              AND h.isActive = true
              AND ht.isActive = true
              AND h.maxTables >= :minTables
            ORDER BY ht.code ASC, h.name ASC
            """)
    List<Hall> findAvailableForTableCount(
            @Param("tenantId") UUID tenantId,
            @Param("minTables") int minTables);

    /**
     * Finds halls by hall type code.
     * Useful when you have the hall type code but not the ID.
     *
     * @param tenantId     the tenant ID
     * @param hallTypeCode the hall type code (A, B, C, D, E)
     * @return list of halls
     */
    @Query("""
            SELECT h FROM Hall h
            JOIN h.hallType ht
            WHERE h.tenantId = :tenantId
              AND ht.code = :hallTypeCode
            ORDER BY h.name ASC
            """)
    List<Hall> findByTenantIdAndHallTypeCode(
            @Param("tenantId") UUID tenantId,
            @Param("hallTypeCode") String hallTypeCode);

    /**
     * Finds active halls by hall type code.
     *
     * @param tenantId     the tenant ID
     * @param hallTypeCode the hall type code (A, B, C, D, E)
     * @return list of active halls
     */
    @Query("""
            SELECT h FROM Hall h
            JOIN h.hallType ht
            WHERE h.tenantId = :tenantId
              AND ht.code = :hallTypeCode
              AND h.isActive = true
              AND ht.isActive = true
            ORDER BY h.name ASC
            """)
    List<Hall> findActiveByTenantIdAndHallTypeCode(
            @Param("tenantId") UUID tenantId,
            @Param("hallTypeCode") String hallTypeCode);

    /**
     * Gets total table capacity for a tenant.
     * Useful for statistics.
     *
     * @param tenantId the tenant ID
     * @return sum of max tables for all active halls
     */
    @Query("""
            SELECT COALESCE(SUM(h.maxTables), 0) FROM Hall h
            WHERE h.tenantId = :tenantId
              AND h.isActive = true
            """)
    int getTotalTableCapacity(@Param("tenantId") UUID tenantId);
}
