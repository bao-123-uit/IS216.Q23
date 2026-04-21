package com.goatweddings.modules.system.tenant.repository;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for {@link Tenant} entity.
 * Provides CRUD operations and custom queries for tenant management.
 *
 * <p>Note: The @SQLRestriction annotation on Tenant entity automatically
 * filters out soft-deleted records (deleted_at IS NULL) for most queries.
 * Use methods with "IncludeDeleted" suffix to bypass this filter.</p>
 *
 * <p>Since Tenant is the root of multi-tenancy, these queries do NOT
 * filter by tenant_id (unlike other repositories).</p>
 *
 * @see Tenant
 */
@Repository
public interface TenantRepository extends JpaRepository<Tenant, UUID>, JpaSpecificationExecutor<Tenant> {

    // ==================== Find by Code ====================

    /**
     * Finds a tenant by its unique code.
     * Excludes soft-deleted tenants.
     *
     * @param code the tenant code (case-sensitive)
     * @return Optional containing the tenant if found
     */
    Optional<Tenant> findByCode(String code);

    /**
     * Finds a tenant by its unique code (case-insensitive).
     * Excludes soft-deleted tenants.
     *
     * @param code the tenant code
     * @return Optional containing the tenant if found
     */
    @Query("SELECT t FROM Tenant t WHERE UPPER(t.code) = UPPER(:code)")
    Optional<Tenant> findByCodeIgnoreCase(@Param("code") String code);

    /**
     * Checks if a tenant with the given code exists.
     * Excludes soft-deleted tenants.
     *
     * @param code the tenant code
     * @return true if tenant exists
     */
    boolean existsByCode(String code);

    /**
     * Checks if a tenant with the given code exists (case-insensitive).
     * Excludes soft-deleted tenants.
     *
     * @param code the tenant code
     * @return true if tenant exists
     */
    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END FROM Tenant t WHERE UPPER(t.code) = UPPER(:code)")
    boolean existsByCodeIgnoreCase(@Param("code") String code);

    // ==================== Find by Email ====================

    /**
     * Finds a tenant by its email address.
     * Excludes soft-deleted tenants.
     *
     * @param email the email address
     * @return Optional containing the tenant if found
     */
    Optional<Tenant> findByEmail(String email);

    /**
     * Finds a tenant by its email address (case-insensitive).
     * Excludes soft-deleted tenants.
     *
     * @param email the email address
     * @return Optional containing the tenant if found
     */
    @Query("SELECT t FROM Tenant t WHERE LOWER(t.email) = LOWER(:email)")
    Optional<Tenant> findByEmailIgnoreCase(@Param("email") String email);

    /**
     * Checks if a tenant with the given email exists.
     * Excludes soft-deleted tenants.
     *
     * @param email the email address
     * @return true if tenant exists
     */
    boolean existsByEmail(String email);

    // ==================== Find by Status ====================

    /**
     * Finds all active tenants.
     * Excludes soft-deleted tenants.
     *
     * @return list of active tenants
     */
    List<Tenant> findByIsActiveTrue();

    /**
     * Finds all active tenants with pagination.
     * Excludes soft-deleted tenants.
     *
     * @param pageable pagination parameters
     * @return page of active tenants
     */
    Page<Tenant> findByIsActiveTrue(Pageable pageable);

    /**
     * Finds all inactive tenants.
     * Excludes soft-deleted tenants.
     *
     * @return list of inactive tenants
     */
    List<Tenant> findByIsActiveFalse();

    /**
     * Finds all inactive tenants with pagination.
     * Excludes soft-deleted tenants.
     *
     * @param pageable pagination parameters
     * @return page of inactive tenants
     */
    Page<Tenant> findByIsActiveFalse(Pageable pageable);

    // ==================== Search Queries ====================

    /**
     * Searches tenants by name containing the search term (case-insensitive).
     * Excludes soft-deleted tenants.
     *
     * @param name the search term
     * @return list of matching tenants
     */
    List<Tenant> findByNameContainingIgnoreCase(String name);

    /**
     * Searches tenants by name or code containing the search term.
     * Excludes soft-deleted tenants.
     *
     * @param searchTerm the search term
     * @param pageable   pagination parameters
     * @return page of matching tenants
     */
    @Query("SELECT t FROM Tenant t WHERE " +
            "LOWER(t.name) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(t.code) LIKE LOWER(CONCAT('%', :searchTerm, '%'))")
    Page<Tenant> searchByNameOrCode(@Param("searchTerm") String searchTerm, Pageable pageable);

    /**
     * Searches active tenants by name, code, or email.
     * Excludes soft-deleted tenants.
     *
     * @param searchTerm the search term
     * @param pageable   pagination parameters
     * @return page of matching active tenants
     */
    @Query("SELECT t FROM Tenant t WHERE t.isActive = true AND (" +
            "LOWER(t.name) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(t.code) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(t.email) LIKE LOWER(CONCAT('%', :searchTerm, '%')))")
    Page<Tenant> searchActiveByKeyword(@Param("searchTerm") String searchTerm, Pageable pageable);

    // ==================== Count Queries ====================

    /**
     * Counts all active tenants.
     * Excludes soft-deleted tenants.
     *
     * @return count of active tenants
     */
    long countByIsActiveTrue();

    /**
     * Counts all inactive tenants.
     * Excludes soft-deleted tenants.
     *
     * @return count of inactive tenants
     */
    long countByIsActiveFalse();

    // ==================== Soft Delete Operations ====================

    /**
     * Soft deletes a tenant by setting deleted_at timestamp.
     * Also deactivates the tenant.
     *
     * @param id        the tenant ID
     * @param deletedAt the deletion timestamp
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE Tenant t SET t.deletedAt = :deletedAt, t.isActive = false WHERE t.id = :id")
    int softDelete(@Param("id") UUID id, @Param("deletedAt") OffsetDateTime deletedAt);

    /**
     * Soft deletes a tenant by ID using current timestamp.
     *
     * @param id the tenant ID
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE Tenant t SET t.deletedAt = CURRENT_TIMESTAMP, t.isActive = false WHERE t.id = :id")
    int softDeleteById(@Param("id") UUID id);

    /**
     * Restores a soft-deleted tenant.
     *
     * @param id the tenant ID
     * @return number of affected rows
     */
    @Modifying
    @Query(value = "UPDATE sys_tenants SET deleted_at = NULL, is_active = true WHERE id = :id", nativeQuery = true)
    int restore(@Param("id") UUID id);

    // ==================== Include Deleted Queries ====================

    /**
     * Finds a tenant by ID including soft-deleted.
     * Bypasses @SQLRestriction filter.
     *
     * @param id the tenant ID
     * @return Optional containing the tenant if found
     */
    @Query(value = "SELECT * FROM sys_tenants WHERE id = :id", nativeQuery = true)
    Optional<Tenant> findByIdIncludeDeleted(@Param("id") UUID id);

    /**
     * Finds a tenant by code including soft-deleted.
     * Bypasses @SQLRestriction filter.
     *
     * @param code the tenant code
     * @return Optional containing the tenant if found
     */
    @Query(value = "SELECT * FROM sys_tenants WHERE code = :code", nativeQuery = true)
    Optional<Tenant> findByCodeIncludeDeleted(@Param("code") String code);

    /**
     * Finds all soft-deleted tenants.
     *
     * @return list of soft-deleted tenants
     */
    @Query(value = "SELECT * FROM sys_tenants WHERE deleted_at IS NOT NULL", nativeQuery = true)
    List<Tenant> findAllDeleted();

    /**
     * Finds all soft-deleted tenants with pagination.
     *
     * @param pageable pagination parameters
     * @return page of soft-deleted tenants
     */
    @Query(value = "SELECT * FROM sys_tenants WHERE deleted_at IS NOT NULL",
            countQuery = "SELECT COUNT(*) FROM sys_tenants WHERE deleted_at IS NOT NULL",
            nativeQuery = true)
    Page<Tenant> findAllDeleted(Pageable pageable);

    // ==================== Bulk Operations ====================

    /**
     * Activates multiple tenants by their IDs.
     *
     * @param ids the list of tenant IDs
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE Tenant t SET t.isActive = true WHERE t.id IN :ids")
    int activateByIds(@Param("ids") List<UUID> ids);

    /**
     * Deactivates multiple tenants by their IDs.
     *
     * @param ids the list of tenant IDs
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE Tenant t SET t.isActive = false WHERE t.id IN :ids")
    int deactivateByIds(@Param("ids") List<UUID> ids);

    // ==================== Validation Queries ====================

    /**
     * Checks if a code is available (not used by any tenant except the given one).
     * Useful for update validation.
     *
     * @param code      the code to check
     * @param excludeId the tenant ID to exclude from check
     * @return true if code is available
     */
    @Query("SELECT CASE WHEN COUNT(t) = 0 THEN true ELSE false END FROM Tenant t " +
            "WHERE UPPER(t.code) = UPPER(:code) AND t.id != :excludeId")
    boolean isCodeAvailable(@Param("code") String code, @Param("excludeId") UUID excludeId);

    /**
     * Checks if an email is available (not used by any tenant except the given one).
     * Useful for update validation.
     *
     * @param email     the email to check
     * @param excludeId the tenant ID to exclude from check
     * @return true if email is available
     */
    @Query("SELECT CASE WHEN COUNT(t) = 0 THEN true ELSE false END FROM Tenant t " +
            "WHERE LOWER(t.email) = LOWER(:email) AND t.id != :excludeId")
    boolean isEmailAvailable(@Param("email") String email, @Param("excludeId") UUID excludeId);

    // ==================== Statistics Queries ====================

    /**
     * Gets tenants created within a date range.
     *
     * @param startDate start of the date range
     * @param endDate   end of the date range
     * @return list of tenants created in the range
     */
    @Query("SELECT t FROM Tenant t WHERE t.createdAt BETWEEN :startDate AND :endDate ORDER BY t.createdAt DESC")
    List<Tenant> findByCreatedAtBetween(
            @Param("startDate") OffsetDateTime startDate,
            @Param("endDate") OffsetDateTime endDate);

    /**
     * Finds recently created tenants.
     *
     * @param pageable pagination parameters (use Sort to order by createdAt DESC)
     * @return page of recently created tenants
     */
    @Query("SELECT t FROM Tenant t ORDER BY t.createdAt DESC")
    Page<Tenant> findRecentlyCreated(Pageable pageable);
}
