package com.goatweddings.modules.catalog.pricehistory.entity;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * PriceHistory entity for tracking price changes on catalog entities.
 * Maps to table: cat_price_histories
 *
 * <p>Records are created automatically via database trigger or programmatically
 * when prices change on HALL_TYPE, FOOD, or SERVICE entities.</p>
 *
 * <p>Available indexes:</p>
 * <ul>
 *   <li>idx_price_histories_tenant_entity (tenant_id, entity_type, entity_id)</li>
 *   <li>idx_price_histories_tenant_date (tenant_id, changed_at DESC)</li>
 * </ul>
 */
@Entity
@Table(name = "cat_price_histories",
        indexes = {
                @Index(name = "idx_price_histories_tenant_entity", columnList = "tenant_id, entity_type, entity_id"),
                @Index(name = "idx_price_histories_tenant_date", columnList = "tenant_id, changed_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriceHistory {

    public static final String ENTITY_TYPE_HALL_TYPE = "HALL_TYPE";
    public static final String ENTITY_TYPE_FOOD = "FOOD";
    public static final String ENTITY_TYPE_SERVICE = "SERVICE";

    // ==================== Primary Key ====================

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    // ==================== Tenant Relationship ====================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_price_histories_tenant"))
    private Tenant tenant;

    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Entity Reference ====================

    /**
     * Type of entity whose price changed. One of: HALL_TYPE, FOOD, SERVICE.
     */
    @Column(name = "entity_type", nullable = false, length = 50)
    private String entityType;

    /**
     * ID of the entity whose price changed.
     */
    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    // ==================== Price Data ====================

    /**
     * Previous price before the change. Null if this is the first price set.
     */
    @Column(name = "old_price", precision = 15, scale = 2)
    private BigDecimal oldPrice;

    /**
     * New price after the change.
     */
    @Column(name = "new_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal newPrice;

    // ==================== Audit Fields ====================

    /**
     * Timestamp when the price was changed.
     */
    @CreationTimestamp
    @Column(name = "changed_at", nullable = false, updatable = false)
    private OffsetDateTime changedAt;

    /**
     * ID of the user who made the change. Null if changed by system/trigger.
     */
    @Column(name = "changed_by")
    private UUID changedBy;

    /**
     * Optional reason/note for the price change.
     */
    @Column(name = "reason", length = 500)
    private String reason;
}
