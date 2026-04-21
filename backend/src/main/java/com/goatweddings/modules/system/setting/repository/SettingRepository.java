package com.goatweddings.modules.system.setting.repository;

import com.goatweddings.modules.system.setting.entity.Setting;
import com.goatweddings.modules.system.setting.entity.SettingDataType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for {@link Setting} entity.
 * Provides CRUD operations and custom queries for system settings management.
 *
 * <p>All queries are tenant-scoped for multi-tenant isolation.
 * Settings are key-value pairs that control system behavior per tenant.</p>
 *
 * <p>Utilizes database index: idx_settings_tenant</p>
 *
 * <p>Common setting keys (defined in Setting class):</p>
 * <ul>
 *   <li>PENALTY_ENABLED - Enable/disable late payment penalty (QD4)</li>
 *   <li>PENALTY_RATE - Penalty rate per day (default 1%)</li>
 *   <li>MAX_RESERVE_TABLES - Maximum reserve tables allowed</li>
 * </ul>
 *
 * @see Setting
 * @see SettingDataType
 */
@Repository
public interface SettingRepository extends JpaRepository<Setting, UUID> {

    // ==================== Find by Key ====================

    /**
     * Finds a setting by its key within a specific tenant.
     * Primary method for retrieving settings.
     *
     * @param tenantId   the tenant ID
     * @param settingKey the setting key (case-sensitive)
     * @return Optional containing the setting if found
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey = :settingKey")
    Optional<Setting> findByTenantIdAndSettingKey(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey);

    /**
     * Finds a setting by its key (case-insensitive) within a tenant.
     *
     * @param tenantId   the tenant ID
     * @param settingKey the setting key
     * @return Optional containing the setting if found
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND UPPER(s.settingKey) = UPPER(:settingKey)")
    Optional<Setting> findByTenantIdAndSettingKeyIgnoreCase(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey);

    /**
     * Checks if a setting exists for a tenant.
     *
     * @param tenantId   the tenant ID
     * @param settingKey the setting key
     * @return true if setting exists
     */
    @Query("SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END FROM Setting s " +
            "WHERE s.tenantId = :tenantId AND UPPER(s.settingKey) = UPPER(:settingKey)")
    boolean existsByTenantIdAndSettingKey(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey);

    // ==================== Tenant-Scoped Queries ====================

    /**
     * Finds all settings for a specific tenant.
     *
     * @param tenantId the tenant ID
     * @return list of all settings for the tenant
     */
    List<Setting> findByTenantId(UUID tenantId);

    /**
     * Finds all settings for a tenant ordered by key.
     *
     * @param tenantId the tenant ID
     * @return list of settings ordered alphabetically by key
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId ORDER BY s.settingKey ASC")
    List<Setting> findByTenantIdOrderBySettingKey(@Param("tenantId") UUID tenantId);

    /**
     * Finds a setting by ID within a specific tenant.
     * Ensures setting belongs to the correct tenant.
     *
     * @param id       the setting ID
     * @param tenantId the tenant ID
     * @return Optional containing the setting if found in that tenant
     */
    @Query("SELECT s FROM Setting s WHERE s.id = :id AND s.tenantId = :tenantId")
    Optional<Setting> findByIdAndTenantId(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    // ==================== Find by Data Type ====================

    /**
     * Finds all settings of a specific data type for a tenant.
     *
     * @param tenantId the tenant ID
     * @param dataType the data type
     * @return list of settings with the specified data type
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND s.dataType = :dataType")
    List<Setting> findByTenantIdAndDataType(
            @Param("tenantId") UUID tenantId,
            @Param("dataType") SettingDataType dataType);

    /**
     * Finds all boolean settings for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of boolean settings
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND s.dataType = 'BOOLEAN'")
    List<Setting> findBooleanSettingsByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds all number settings for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of number settings
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND s.dataType = 'NUMBER'")
    List<Setting> findNumberSettingsByTenantId(@Param("tenantId") UUID tenantId);

    // ==================== Search Queries ====================

    /**
     * Searches settings by key pattern within a tenant.
     *
     * @param tenantId  the tenant ID
     * @param keyPrefix the key prefix to search for
     * @return list of matching settings
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND " +
            "UPPER(s.settingKey) LIKE UPPER(CONCAT(:keyPrefix, '%'))")
    List<Setting> findByTenantIdAndSettingKeyStartingWith(
            @Param("tenantId") UUID tenantId,
            @Param("keyPrefix") String keyPrefix);

    /**
     * Searches settings by key containing a term.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @return list of matching settings
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND " +
            "UPPER(s.settingKey) LIKE UPPER(CONCAT('%', :searchTerm, '%'))")
    List<Setting> findByTenantIdAndSettingKeyContaining(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm);

    /**
     * Searches settings by key or description.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @return list of matching settings
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND (" +
            "UPPER(s.settingKey) LIKE UPPER(CONCAT('%', :searchTerm, '%')) OR " +
            "LOWER(s.description) LIKE LOWER(CONCAT('%', :searchTerm, '%')))")
    List<Setting> searchByKeyword(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm);

    // ==================== Find Multiple Settings ====================

    /**
     * Finds multiple settings by their keys.
     *
     * @param tenantId    the tenant ID
     * @param settingKeys the list of setting keys
     * @return list of matching settings
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey IN :settingKeys")
    List<Setting> findByTenantIdAndSettingKeyIn(
            @Param("tenantId") UUID tenantId,
            @Param("settingKeys") List<String> settingKeys);

    // ==================== Value Retrieval Shortcuts ====================

    /**
     * Gets the raw value of a setting.
     *
     * @param tenantId   the tenant ID
     * @param settingKey the setting key
     * @return Optional containing the value if found
     */
    @Query("SELECT s.settingValue FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey = :settingKey")
    Optional<String> findValueByTenantIdAndSettingKey(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey);

    // ==================== Update Operations ====================

    /**
     * Updates the value of a setting.
     *
     * @param tenantId     the tenant ID
     * @param settingKey   the setting key
     * @param settingValue the new value
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE Setting s SET s.settingValue = :settingValue, s.updatedAt = CURRENT_TIMESTAMP " +
            "WHERE s.tenantId = :tenantId AND s.settingKey = :settingKey")
    int updateValue(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey,
            @Param("settingValue") String settingValue);

    /**
     * Updates the value and tracks who made the change.
     *
     * @param tenantId     the tenant ID
     * @param settingKey   the setting key
     * @param settingValue the new value
     * @param updatedById  the user ID who made the change
     * @return number of affected rows
     */
    @Modifying
    @Query("UPDATE Setting s SET s.settingValue = :settingValue, s.updatedAt = CURRENT_TIMESTAMP, " +
            "s.updatedBy.id = :updatedById WHERE s.tenantId = :tenantId AND s.settingKey = :settingKey")
    int updateValueWithAudit(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey,
            @Param("settingValue") String settingValue,
            @Param("updatedById") UUID updatedById);

    // ==================== Delete Operations ====================

    /**
     * Deletes a setting by key within a tenant.
     *
     * @param tenantId   the tenant ID
     * @param settingKey the setting key
     * @return number of deleted rows
     */
    @Modifying
    @Query("DELETE FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey = :settingKey")
    int deleteByTenantIdAndSettingKey(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey);

    /**
     * Deletes all settings for a tenant.
     * Use with caution - typically for tenant deletion.
     *
     * @param tenantId the tenant ID
     * @return number of deleted rows
     */
    @Modifying
    @Query("DELETE FROM Setting s WHERE s.tenantId = :tenantId")
    int deleteAllByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Deletes multiple settings by keys.
     *
     * @param tenantId    the tenant ID
     * @param settingKeys the list of setting keys to delete
     * @return number of deleted rows
     */
    @Modifying
    @Query("DELETE FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey IN :settingKeys")
    int deleteByTenantIdAndSettingKeyIn(
            @Param("tenantId") UUID tenantId,
            @Param("settingKeys") List<String> settingKeys);

    // ==================== Count Queries ====================

    /**
     * Counts all settings for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of settings
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts settings by data type for a tenant.
     *
     * @param tenantId the tenant ID
     * @param dataType the data type
     * @return count of settings with the data type
     */
    @Query("SELECT COUNT(s) FROM Setting s WHERE s.tenantId = :tenantId AND s.dataType = :dataType")
    long countByTenantIdAndDataType(
            @Param("tenantId") UUID tenantId,
            @Param("dataType") SettingDataType dataType);

    // ==================== Business-Specific Queries ====================

    /**
     * Gets the penalty enabled setting for a tenant.
     * Returns the raw boolean string value.
     *
     * @param tenantId the tenant ID
     * @return Optional containing "true" or "false"
     */
    @Query("SELECT s.settingValue FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey = 'PENALTY_ENABLED'")
    Optional<String> findPenaltyEnabled(@Param("tenantId") UUID tenantId);

    /**
     * Gets the penalty rate setting for a tenant.
     * Returns the raw numeric string value.
     *
     * @param tenantId the tenant ID
     * @return Optional containing the penalty rate as string
     */
    @Query("SELECT s.settingValue FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey = 'PENALTY_RATE'")
    Optional<String> findPenaltyRate(@Param("tenantId") UUID tenantId);

    /**
     * Gets the max reserve tables setting for a tenant.
     *
     * @param tenantId the tenant ID
     * @return Optional containing the max reserve tables as string
     */
    @Query("SELECT s.settingValue FROM Setting s WHERE s.tenantId = :tenantId AND s.settingKey = 'MAX_RESERVE_TABLES'")
    Optional<String> findMaxReserveTables(@Param("tenantId") UUID tenantId);

    /**
     * Finds all penalty-related settings for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of penalty settings
     */
    @Query("SELECT s FROM Setting s WHERE s.tenantId = :tenantId AND " +
            "s.settingKey LIKE 'PENALTY%' ORDER BY s.settingKey")
    List<Setting> findPenaltySettings(@Param("tenantId") UUID tenantId);

    // ==================== Default Value Helpers ====================

    /**
     * Gets a setting value or returns a default if not found.
     * Note: This is a native query workaround; prefer service-layer default handling.
     *
     * @param tenantId     the tenant ID
     * @param settingKey   the setting key
     * @param defaultValue the default value to return if not found
     * @return the setting value or default
     */
    @Query(value = "SELECT COALESCE(" +
            "(SELECT setting_value FROM sys_settings WHERE tenant_id = :tenantId AND setting_key = :settingKey), " +
            ":defaultValue)", nativeQuery = true)
    String findValueOrDefault(
            @Param("tenantId") UUID tenantId,
            @Param("settingKey") String settingKey,
            @Param("defaultValue") String defaultValue);

    /**
     * Gets a boolean setting value with default.
     *
     * @param tenantId     the tenant ID
     * @param settingKey   the setting key
     * @param defaultValue the default boolean value
     * @return the boolean value
     */
    default boolean getBooleanValue(UUID tenantId, String settingKey, boolean defaultValue) {
        return findValueByTenantIdAndSettingKey(tenantId, settingKey)
                .map(value -> {
                    String normalized = value.trim().toLowerCase();
                    return "true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized);
                })
                .orElse(defaultValue);
    }

    /**
     * Gets a numeric setting value with default.
     *
     * @param tenantId     the tenant ID
     * @param settingKey   the setting key
     * @param defaultValue the default numeric value
     * @return the numeric value as BigDecimal
     */
    default BigDecimal getNumericValue(UUID tenantId, String settingKey, BigDecimal defaultValue) {
        return findValueByTenantIdAndSettingKey(tenantId, settingKey)
                .map(value -> {
                    try {
                        return new BigDecimal(value.trim());
                    } catch (NumberFormatException e) {
                        return defaultValue;
                    }
                })
                .orElse(defaultValue);
    }

    /**
     * Gets an integer setting value with default.
     *
     * @param tenantId     the tenant ID
     * @param settingKey   the setting key
     * @param defaultValue the default integer value
     * @return the integer value
     */
    default Integer getIntegerValue(UUID tenantId, String settingKey, Integer defaultValue) {
        return findValueByTenantIdAndSettingKey(tenantId, settingKey)
                .map(value -> {
                    try {
                        return Integer.parseInt(value.trim());
                    } catch (NumberFormatException e) {
                        return defaultValue;
                    }
                })
                .orElse(defaultValue);
    }

    /**
     * Gets a string setting value with default.
     *
     * @param tenantId     the tenant ID
     * @param settingKey   the setting key
     * @param defaultValue the default string value
     * @return the string value
     */
    default String getStringValue(UUID tenantId, String settingKey, String defaultValue) {
        return findValueByTenantIdAndSettingKey(tenantId, settingKey)
                .orElse(defaultValue);
    }
}
