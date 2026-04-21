package com.goatweddings.modules.catalog.pricehistory.repository;

import com.goatweddings.modules.catalog.pricehistory.entity.PriceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for PriceHistory entity.
 * Provides data access methods for price change history tracking.
 *
 * <p>Price history is automatically recorded via database triggers when
 * prices change on HALL_TYPE, FOOD, or SERVICE entities.</p>
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_price_histories_tenant_entity (tenant_id, entity_type, entity_id)</li>
 *   <li>idx_price_histories_tenant_date (tenant_id, changed_at DESC)</li>
 * </ul>
 *
 * @see PriceHistory
 */
@Repository
public interface PriceHistoryRepository extends JpaRepository<PriceHistory, UUID> {

    // ==================== Find by Entity ====================

    /**
     * Finds all price history records for a specific entity.
     * Uses index: idx_price_histories_tenant_entity
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type (HALL_TYPE, FOOD, SERVICE)
     * @param entityId   the entity ID
     * @return list of price history records
     */
    List<PriceHistory> findByTenantIdAndEntityTypeAndEntityId(UUID tenantId, String entityType, UUID entityId);

    /**
     * Finds all price history records for a specific entity ordered by date descending.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param entityId   the entity ID
     * @return list of price history records ordered by changed_at DESC
     */
    List<PriceHistory> findByTenantIdAndEntityTypeAndEntityIdOrderByChangedAtDesc(
            UUID tenantId, String entityType, UUID entityId);

    /**
     * Finds the most recent price change for a specific entity.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param entityId   the entity ID
     * @return optional latest price history record
     */
    Optional<PriceHistory> findFirstByTenantIdAndEntityTypeAndEntityIdOrderByChangedAtDesc(
            UUID tenantId, String entityType, UUID entityId);

    // ==================== Find by Entity Type ====================

    /**
     * Finds all price history records for an entity type.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type (HALL_TYPE, FOOD, SERVICE)
     * @return list of price history records
     */
    List<PriceHistory> findByTenantIdAndEntityType(UUID tenantId, String entityType);

    /**
     * Finds all price history records for an entity type ordered by date descending.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @return list of price history records ordered by changed_at DESC
     */
    List<PriceHistory> findByTenantIdAndEntityTypeOrderByChangedAtDesc(UUID tenantId, String entityType);

    // ==================== Find by Tenant ====================

    /**
     * Finds all price history records for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of all price history records
     */
    List<PriceHistory> findByTenantId(UUID tenantId);

    /**
     * Finds all price history records for a tenant ordered by date descending.
     * Uses index: idx_price_histories_tenant_date
     *
     * @param tenantId the tenant ID
     * @return list of price history records ordered by changed_at DESC
     */
    List<PriceHistory> findByTenantIdOrderByChangedAtDesc(UUID tenantId);

    // ==================== Find by Date Range ====================

    /**
     * Finds price history records within a date range.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date (inclusive)
     * @param endDate   end date (inclusive)
     * @return list of price history records
     */
    List<PriceHistory> findByTenantIdAndChangedAtBetween(
            UUID tenantId, OffsetDateTime startDate, OffsetDateTime endDate);

    /**
     * Finds price history records for an entity type within a date range.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param startDate  start date (inclusive)
     * @param endDate    end date (inclusive)
     * @return list of price history records
     */
    List<PriceHistory> findByTenantIdAndEntityTypeAndChangedAtBetween(
            UUID tenantId, String entityType, OffsetDateTime startDate, OffsetDateTime endDate);

    /**
     * Finds price history records for a specific entity within a date range.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param entityId   the entity ID
     * @param startDate  start date (inclusive)
     * @param endDate    end date (inclusive)
     * @return list of price history records
     */
    List<PriceHistory> findByTenantIdAndEntityTypeAndEntityIdAndChangedAtBetween(
            UUID tenantId, String entityType, UUID entityId,
            OffsetDateTime startDate, OffsetDateTime endDate);

    // ==================== Find by Changed By ====================

    /**
     * Finds price history records changed by a specific user.
     *
     * @param tenantId  the tenant ID
     * @param changedBy the user ID who made the change
     * @return list of price history records
     */
    List<PriceHistory> findByTenantIdAndChangedBy(UUID tenantId, UUID changedBy);

    /**
     * Finds price history records changed by a specific user ordered by date descending.
     *
     * @param tenantId  the tenant ID
     * @param changedBy the user ID who made the change
     * @return list of price history records ordered by changed_at DESC
     */
    List<PriceHistory> findByTenantIdAndChangedByOrderByChangedAtDesc(UUID tenantId, UUID changedBy);

    // ==================== Count Queries ====================

    /**
     * Counts all price history records for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of records
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts price history records for an entity type.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @return count of records
     */
    long countByTenantIdAndEntityType(UUID tenantId, String entityType);

    /**
     * Counts price history records for a specific entity.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param entityId   the entity ID
     * @return count of records
     */
    long countByTenantIdAndEntityTypeAndEntityId(UUID tenantId, String entityType, UUID entityId);

    // ==================== Existence Checks ====================

    /**
     * Checks if any price history exists for a specific entity.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param entityId   the entity ID
     * @return true if history exists
     */
    boolean existsByTenantIdAndEntityTypeAndEntityId(UUID tenantId, String entityType, UUID entityId);

    // ==================== Custom Queries ====================

    /**
     * Finds the latest N price changes for a tenant.
     *
     * @param tenantId the tenant ID
     * @param limit    maximum number of records to return
     * @return list of recent price history records
     */
    @Query("""
            SELECT ph FROM PriceHistory ph
            WHERE ph.tenantId = :tenantId
            ORDER BY ph.changedAt DESC
            LIMIT :limit
            """)
    List<PriceHistory> findRecentChanges(
            @Param("tenantId") UUID tenantId,
            @Param("limit") int limit);

    /**
     * Finds the latest N price changes for an entity type.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param limit      maximum number of records to return
     * @return list of recent price history records
     */
    @Query("""
            SELECT ph FROM PriceHistory ph
            WHERE ph.tenantId = :tenantId
              AND ph.entityType = :entityType
            ORDER BY ph.changedAt DESC
            LIMIT :limit
            """)
    List<PriceHistory> findRecentChangesByEntityType(
            @Param("tenantId") UUID tenantId,
            @Param("entityType") String entityType,
            @Param("limit") int limit);

    /**
     * Gets price change counts grouped by entity type.
     * Useful for dashboard statistics.
     *
     * @param tenantId the tenant ID
     * @return list of Object[entityType, count]
     */
    @Query("""
            SELECT ph.entityType, COUNT(ph) FROM PriceHistory ph
            WHERE ph.tenantId = :tenantId
            GROUP BY ph.entityType
            ORDER BY ph.entityType ASC
            """)
    List<Object[]> countByEntityType(@Param("tenantId") UUID tenantId);

    /**
     * Gets price change counts grouped by month.
     * Useful for trend analysis.
     *
     * @param tenantId the tenant ID
     * @return list of Object[year, month, count]
     */
    @Query("""
            SELECT EXTRACT(YEAR FROM ph.changedAt), EXTRACT(MONTH FROM ph.changedAt), COUNT(ph)
            FROM PriceHistory ph
            WHERE ph.tenantId = :tenantId
            GROUP BY EXTRACT(YEAR FROM ph.changedAt), EXTRACT(MONTH FROM ph.changedAt)
            ORDER BY EXTRACT(YEAR FROM ph.changedAt) DESC, EXTRACT(MONTH FROM ph.changedAt) DESC
            """)
    List<Object[]> countByMonth(@Param("tenantId") UUID tenantId);

    /**
     * Deletes all price history for a specific entity.
     * Use with caution - typically for data cleanup.
     *
     * @param tenantId   the tenant ID
     * @param entityType the entity type
     * @param entityId   the entity ID
     */
    void deleteByTenantIdAndEntityTypeAndEntityId(UUID tenantId, String entityType, UUID entityId);
}
