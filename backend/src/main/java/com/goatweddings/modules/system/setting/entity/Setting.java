package com.goatweddings.modules.system.setting.entity;

import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Setting entity for tenant-specific system configurations.
 * Maps to table: sys_settings
 *
 * <p>Settings are key-value pairs that control system behavior per tenant.
 * Examples include penalty rates (QD4), maximum reserve tables, etc.</p>
 *
 * <p>Common setting keys:</p>
 * <ul>
 *   <li>PENALTY_ENABLED - Boolean: Enable/disable late payment penalty</li>
 *   <li>PENALTY_RATE - Number: Penalty rate per day (default 0.01 = 1%)</li>
 *   <li>MAX_RESERVE_TABLES - Number: Maximum reserve tables allowed</li>
 *   <li>MAX_TABLES_PER_HALL - Number: Maximum tables per hall</li>
 * </ul>
 *
 * <p>Implements optimistic locking via version field.</p>
 *
 * @see Tenant
 * @see SettingDataType
 * @see <a href="goatweddings_schema.sql">Database Schema - sys_settings</a>
 */
@Entity
@Table(name = "sys_settings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_settings_tenant_key", columnNames = {"tenant_id", "setting_key"})
        },
        indexes = {
                @Index(name = "idx_settings_tenant", columnList = "tenant_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Setting {

    // ==================== Well-known Setting Keys ====================

    /**
     * Setting key for enabling/disabling late payment penalty (QD4).
     */
    public static final String KEY_PENALTY_ENABLED = "PENALTY_ENABLED";

    /**
     * Setting key for penalty rate per day (QD4).
     * Default: 0.01 (1% per day)
     */
    public static final String KEY_PENALTY_RATE = "PENALTY_RATE";

    /**
     * Setting key for maximum reserve tables.
     */
    public static final String KEY_MAX_RESERVE_TABLES = "MAX_RESERVE_TABLES";

    /**
     * Setting key for maximum tables per hall.
     */
    public static final String KEY_MAX_TABLES_PER_HALL = "MAX_TABLES_PER_HALL";

    /**
     * Setting key for minimum deposit percentage.
     */
    public static final String KEY_MIN_DEPOSIT_PERCENT = "MIN_DEPOSIT_PERCENT";

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     * Generated automatically by PostgreSQL gen_random_uuid().
     */
    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    // ==================== Tenant Relationship ====================

    /**
     * The tenant this setting belongs to.
     * Required - each setting is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_settings_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Setting Data ====================

    /**
     * Unique key identifying the setting within the tenant.
     * Convention: UPPERCASE_WITH_UNDERSCORES
     */
    @NotBlank(message = "Setting key khong duoc de trong")
    @Size(max = 100, message = "Setting key khong duoc vuot qua 100 ky tu")
    @Column(name = "setting_key", nullable = false, length = 100)
    private String settingKey;

    /**
     * The setting value stored as text.
     * Actual type depends on dataType field.
     */
    @NotBlank(message = "Setting value khong duoc de trong")
    @Column(name = "setting_value", nullable = false, columnDefinition = "TEXT")
    private String settingValue;

    /**
     * The data type of the setting value.
     * Used for validation and type conversion.
     */
    @NotNull(message = "Data type khong duoc de trong")
    @Enumerated(EnumType.STRING)
    @Column(name = "data_type", nullable = false, length = 20)
    @Builder.Default
    private SettingDataType dataType = SettingDataType.STRING;

    /**
     * Human-readable description of the setting.
     * Vietnamese: Mo ta cau hinh
     */
    @Size(max = 500, message = "Mo ta khong duoc vuot qua 500 ky tu")
    @Column(name = "description", length = 500)
    private String description;

    // ==================== Optimistic Locking ====================

    /**
     * Version number for optimistic locking.
     * Automatically incremented on each update.
     */
    @Version
    @Builder.Default
    @Column(name = "version", nullable = false)
    private Integer version = 1;

    // ==================== Audit Fields ====================

    /**
     * Record last update timestamp.
     * Automatically updated by Hibernate and database trigger.
     */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /**
     * User who last updated this setting.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by",
            foreignKey = @ForeignKey(name = "fk_settings_updated_by"))
    private User updatedBy;

    /**
     * Direct access to updatedBy user ID.
     */
    @Column(name = "updated_by", insertable = false, updatable = false)
    private UUID updatedById;

    // ==================== Value Accessors ====================

    /**
     * Gets the setting value as a String.
     *
     * @return the raw string value
     */
    public String getValueAsString() {
        return settingValue;
    }

    /**
     * Gets the setting value as an Integer.
     *
     * @return the integer value, or null if not a number
     * @throws IllegalStateException if dataType is not NUMBER
     */
    public Integer getValueAsInteger() {
        validateDataType(SettingDataType.NUMBER);
        return dataType.asInteger(settingValue);
    }

    /**
     * Gets the setting value as a Long.
     *
     * @return the long value, or null if not a number
     * @throws IllegalStateException if dataType is not NUMBER
     */
    public Long getValueAsLong() {
        validateDataType(SettingDataType.NUMBER);
        return dataType.asLong(settingValue);
    }

    /**
     * Gets the setting value as a BigDecimal.
     *
     * @return the decimal value, or null if not a number
     * @throws IllegalStateException if dataType is not NUMBER
     */
    public BigDecimal getValueAsBigDecimal() {
        validateDataType(SettingDataType.NUMBER);
        return dataType.asBigDecimal(settingValue);
    }

    /**
     * Gets the setting value as a Boolean.
     *
     * @return the boolean value, or null if not a boolean
     * @throws IllegalStateException if dataType is not BOOLEAN
     */
    public Boolean getValueAsBoolean() {
        validateDataType(SettingDataType.BOOLEAN);
        return dataType.asBoolean(settingValue);
    }

    /**
     * Gets the setting value as a Double.
     *
     * @return the double value, or null if not a number
     * @throws IllegalStateException if dataType is not NUMBER
     */
    public Double getValueAsDouble() {
        validateDataType(SettingDataType.NUMBER);
        BigDecimal bd = dataType.asBigDecimal(settingValue);
        return bd != null ? bd.doubleValue() : null;
    }

    /**
     * Validates that the current dataType matches the expected type.
     *
     * @param expected the expected data type
     * @throws IllegalStateException if types don't match
     */
    private void validateDataType(SettingDataType expected) {
        if (dataType != expected) {
            throw new IllegalStateException(
                    "Setting '" + settingKey + "' has data type " + dataType +
                            ", expected " + expected);
        }
    }

    // ==================== Value Setters ====================

    /**
     * Sets the value as a String.
     *
     * @param value the string value
     */
    public void setValueFromString(String value) {
        this.settingValue = value;
        this.dataType = SettingDataType.STRING;
    }

    /**
     * Sets the value as a Number.
     *
     * @param value the numeric value
     */
    public void setValueFromNumber(Number value) {
        this.settingValue = value != null ? value.toString() : null;
        this.dataType = SettingDataType.NUMBER;
    }

    /**
     * Sets the value as a Boolean.
     *
     * @param value the boolean value
     */
    public void setValueFromBoolean(Boolean value) {
        this.settingValue = value != null ? value.toString() : null;
        this.dataType = SettingDataType.BOOLEAN;
    }

    /**
     * Sets the value as JSON.
     *
     * @param jsonValue the JSON string value
     */
    public void setValueFromJson(String jsonValue) {
        if (!SettingDataType.JSON.isValid(jsonValue)) {
            throw new IllegalArgumentException("Invalid JSON value: " + jsonValue);
        }
        this.settingValue = jsonValue;
        this.dataType = SettingDataType.JSON;
    }

    // ==================== Business Methods ====================

    /**
     * Checks if the current value is valid for the declared data type.
     *
     * @return true if the value is valid
     */
    public boolean isValueValid() {
        return dataType != null && dataType.isValid(settingValue);
    }

    /**
     * Gets a formatted display string for this setting.
     *
     * @return "key = value (type)" format
     */
    public String getDisplayString() {
        return settingKey + " = " + settingValue + " (" + dataType + ")";
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Validates and normalizes before persist.
     */
    @PrePersist
    protected void onCreate() {
        normalizeKey();
        validateValue();
        initializeDefaults();
    }

    /**
     * Validates and normalizes before update.
     */
    @PreUpdate
    protected void onUpdate() {
        normalizeKey();
        validateValue();
    }

    /**
     * Normalizes setting key to uppercase.
     */
    private void normalizeKey() {
        if (settingKey != null) {
            settingKey = settingKey.toUpperCase().trim()
                    .replaceAll("[^A-Z0-9_]", "_");
        }
    }

    /**
     * Validates that the value matches the declared data type.
     */
    private void validateValue() {
        if (dataType != null && settingValue != null && !dataType.isValid(settingValue)) {
            throw new IllegalStateException(
                    "Setting value '" + settingValue + "' is not valid for type " + dataType);
        }
    }

    /**
     * Initializes default values.
     */
    private void initializeDefaults() {
        if (dataType == null) {
            dataType = SettingDataType.STRING;
        }
        if (version == null) {
            version = 1;
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new boolean setting.
     *
     * @param tenant      the tenant
     * @param key         the setting key
     * @param value       the boolean value
     * @param description optional description
     * @return new Setting instance
     */
    public static Setting ofBoolean(Tenant tenant, String key, boolean value, String description) {
        return Setting.builder()
                .tenant(tenant)
                .settingKey(key)
                .settingValue(String.valueOf(value))
                .dataType(SettingDataType.BOOLEAN)
                .description(description)
                .build();
    }

    /**
     * Creates a new number setting.
     *
     * @param tenant      the tenant
     * @param key         the setting key
     * @param value       the numeric value
     * @param description optional description
     * @return new Setting instance
     */
    public static Setting ofNumber(Tenant tenant, String key, Number value, String description) {
        return Setting.builder()
                .tenant(tenant)
                .settingKey(key)
                .settingValue(value.toString())
                .dataType(SettingDataType.NUMBER)
                .description(description)
                .build();
    }

    /**
     * Creates a new string setting.
     *
     * @param tenant      the tenant
     * @param key         the setting key
     * @param value       the string value
     * @param description optional description
     * @return new Setting instance
     */
    public static Setting ofString(Tenant tenant, String key, String value, String description) {
        return Setting.builder()
                .tenant(tenant)
                .settingKey(key)
                .settingValue(value)
                .dataType(SettingDataType.STRING)
                .description(description)
                .build();
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Setting setting)) return false;
        return id != null && id.equals(setting.id);
    }

    /**
     * HashCode based on class (consistent with JPA proxy).
     */
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Setting{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", settingKey='" + settingKey + '\'' +
                ", settingValue='" + settingValue + '\'' +
                ", dataType=" + dataType +
                ", version=" + version +
                '}';
    }
}
