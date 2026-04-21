package com.goatweddings.modules.system.setting.service;

import com.goatweddings.modules.system.setting.dto.SettingRequest;
import com.goatweddings.modules.system.setting.dto.SettingResponse;
import com.goatweddings.modules.system.setting.entity.SettingDataType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Service interface for Setting management.
 *
 * <p>Provides operations for managing tenant-specific system settings.
 * All operations are scoped to the current tenant context.</p>
 *
 * <p>Common setting keys:</p>
 * <ul>
 *   <li>PENALTY_ENABLED - Enable/disable late payment penalty (QD4)</li>
 *   <li>PENALTY_RATE - Penalty rate per day (default 1%)</li>
 *   <li>MAX_RESERVE_TABLES - Maximum reserve tables allowed</li>
 *   <li>MIN_DEPOSIT_PERCENT - Minimum deposit percentage</li>
 * </ul>
 *
 * @see com.goatweddings.modules.system.setting.entity.Setting
 * @see SettingRequest
 * @see SettingResponse
 */
public interface SettingService {

    // ==================== Get Operations ====================

    /**
     * Gets all settings for the current tenant.
     *
     * @return list of all settings ordered by key
     */
    List<SettingResponse> get();

    /**
     * Gets all settings for a specific tenant.
     *
     * @param tenantId the tenant ID
     * @return list of all settings for the tenant
     */
    List<SettingResponse> get(UUID tenantId);

    /**
     * Gets a setting by its unique key.
     *
     * @param settingKey the setting key (e.g., "PENALTY_RATE")
     * @return the setting response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     */
    SettingResponse getByKey(String settingKey);

    /**
     * Gets a setting by key for a specific tenant.
     *
     * @param tenantId   the tenant ID
     * @param settingKey the setting key
     * @return the setting response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     */
    SettingResponse getByKey(UUID tenantId, String settingKey);

    /**
     * Gets a setting by key, returning Optional if not found.
     *
     * @param settingKey the setting key
     * @return Optional containing the setting if found
     */
    Optional<SettingResponse> findByKey(String settingKey);

    /**
     * Gets a setting by its ID.
     *
     * @param id the setting ID
     * @return the setting response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     */
    SettingResponse getById(UUID id);

    // ==================== Update Operations ====================

    /**
     * Updates an existing setting by key.
     *
     * @param settingKey the setting key
     * @param request    the update request containing new value
     * @return the updated setting response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     * @throws com.goatweddings.common.exception.BadRequestException if value is invalid for data type
     */
    SettingResponse update(String settingKey, SettingRequest request);

    /**
     * Updates an existing setting by ID.
     *
     * @param id      the setting ID
     * @param request the update request
     * @return the updated setting response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     */
    SettingResponse update(UUID id, SettingRequest request);

    /**
     * Updates only the value of an existing setting.
     *
     * @param settingKey the setting key
     * @param value      the new value
     * @return the updated setting response
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     * @throws com.goatweddings.common.exception.BadRequestException if value is invalid
     */
    SettingResponse updateValue(String settingKey, String value);

    /**
     * Updates multiple settings at once (bulk update).
     *
     * @param requests list of setting update requests
     * @return bulk result with success and failed updates
     */
    SettingResponse.BulkResult updateBulk(List<SettingRequest> requests);

    // ==================== Create Operations ====================

    /**
     * Creates a new setting or updates if exists.
     *
     * @param request the setting request
     * @return the created/updated setting response
     */
    SettingResponse createOrUpdate(SettingRequest request);

    /**
     * Creates a new setting.
     *
     * @param request the setting request
     * @return the created setting response
     * @throws com.goatweddings.common.exception.BadRequestException if setting key already exists
     */
    SettingResponse create(SettingRequest request);

    // ==================== Delete Operations ====================

    /**
     * Deletes a setting by key.
     *
     * @param settingKey the setting key
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     */
    void delete(String settingKey);

    /**
     * Deletes a setting by ID.
     *
     * @param id the setting ID
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if setting not found
     */
    void deleteById(UUID id);

    // ==================== Value Retrieval Shortcuts ====================

    /**
     * Gets a setting value as String with default fallback.
     *
     * @param settingKey   the setting key
     * @param defaultValue the default value if not found
     * @return the setting value or default
     */
    String getStringValue(String settingKey, String defaultValue);

    /**
     * Gets a setting value as Integer with default fallback.
     *
     * @param settingKey   the setting key
     * @param defaultValue the default value if not found
     * @return the setting value or default
     */
    Integer getIntegerValue(String settingKey, Integer defaultValue);

    /**
     * Gets a setting value as BigDecimal with default fallback.
     *
     * @param settingKey   the setting key
     * @param defaultValue the default value if not found
     * @return the setting value or default
     */
    BigDecimal getDecimalValue(String settingKey, BigDecimal defaultValue);

    /**
     * Gets a setting value as Boolean with default fallback.
     *
     * @param settingKey   the setting key
     * @param defaultValue the default value if not found
     * @return the setting value or default
     */
    Boolean getBooleanValue(String settingKey, Boolean defaultValue);

    // ==================== Business-Specific Methods ====================

    /**
     * Checks if penalty feature is enabled for current tenant.
     *
     * @return true if penalty is enabled
     */
    boolean isPenaltyEnabled();

    /**
     * Gets the penalty rate for current tenant.
     *
     * @return penalty rate as BigDecimal (e.g., 0.01 for 1%)
     */
    BigDecimal getPenaltyRate();

    /**
     * Gets the maximum reserve tables for current tenant.
     *
     * @return maximum reserve tables count
     */
    Integer getMaxReserveTables();

    /**
     * Gets the minimum deposit percentage for current tenant.
     *
     * @return minimum deposit percentage
     */
    BigDecimal getMinDepositPercent();

    // ==================== Utility Methods ====================

    /**
     * Gets all settings as a key-value map.
     *
     * @return map of setting key to value
     */
    Map<String, String> getAllAsMap();

    /**
     * Gets settings by data type.
     *
     * @param dataType the data type filter
     * @return list of settings with the specified type
     */
    List<SettingResponse> getByDataType(SettingDataType dataType);

    /**
     * Gets settings grouped by category (key prefix).
     *
     * @return list of grouped settings
     */
    List<SettingResponse.Grouped> getGrouped();

    /**
     * Searches settings by keyword in key or description.
     *
     * @param keyword the search keyword
     * @return list of matching settings
     */
    List<SettingResponse> search(String keyword);

    /**
     * Checks if a setting key exists.
     *
     * @param settingKey the setting key
     * @return true if the setting exists
     */
    boolean exists(String settingKey);

    /**
     * Initializes default settings for a new tenant.
     *
     * @param tenantId the tenant ID
     */
    void initializeDefaultSettings(UUID tenantId);
}
