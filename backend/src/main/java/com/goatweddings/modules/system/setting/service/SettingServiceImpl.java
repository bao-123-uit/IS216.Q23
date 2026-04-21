package com.goatweddings.modules.system.setting.service;

import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.system.setting.dto.SettingRequest;
import com.goatweddings.modules.system.setting.dto.SettingResponse;
import com.goatweddings.modules.system.setting.entity.Setting;
import com.goatweddings.modules.system.setting.entity.SettingDataType;
import com.goatweddings.modules.system.setting.repository.SettingRepository;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import com.goatweddings.modules.system.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Implementation of {@link SettingService}.
 *
 * <p>Provides CRUD operations for tenant-specific system settings management.
 * Supports business requirements:</p>
 * <ul>
 *   <li>QD4: Penalty settings (PENALTY_ENABLED, PENALTY_RATE) for late payment calculation</li>
 *   <li>QD6: Changing regulations/settings (update operations)</li>
 * </ul>
 *
 * <p>Default values for well-known settings:</p>
 * <ul>
 *   <li>PENALTY_ENABLED: true</li>
 *   <li>PENALTY_RATE: 0.01 (1% per day)</li>
 *   <li>MAX_RESERVE_TABLES: 10</li>
 *   <li>MIN_DEPOSIT_PERCENT: 50</li>
 * </ul>
 *
 * @see SettingService
 * @see SettingRepository
 * @see Setting
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SettingServiceImpl implements SettingService {

    private final SettingRepository settingRepository;
    private final TenantRepository tenantRepository;

    // ==================== Default Values (QD4, QD6) ====================

    /**
     * Default penalty enabled status (QD4).
     */
    private static final boolean DEFAULT_PENALTY_ENABLED = true;

    /**
     * Default penalty rate per day (QD4): 1% = 0.01
     */
    private static final BigDecimal DEFAULT_PENALTY_RATE = new BigDecimal("0.01");

    /**
     * Default maximum reserve tables.
     */
    private static final int DEFAULT_MAX_RESERVE_TABLES = 10;

    /**
     * Default minimum deposit percentage.
     */
    private static final BigDecimal DEFAULT_MIN_DEPOSIT_PERCENT = new BigDecimal("50");

    /**
     * Default maximum tables per hall.
     */
    private static final int DEFAULT_MAX_TABLES_PER_HALL = 50;

    // ==================== Get Operations ====================

    /**
     * Gets all settings for current tenant.
     * ACCESS: ADMIN, MANAGER - read settings.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<SettingResponse> get() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting all settings for tenant: {}", tenantId);

        List<Setting> settings = settingRepository.findByTenantIdOrderBySettingKey(tenantId);
        return SettingResponse.from(settings);
    }

    /**
     * Gets all settings for specified tenant.
     * ACCESS: ADMIN only - cross-tenant access.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public List<SettingResponse> get(UUID tenantId) {
        log.debug("Getting all settings for tenant: {}", tenantId);

        validateTenantExists(tenantId);
        List<Setting> settings = settingRepository.findByTenantIdOrderBySettingKey(tenantId);
        return SettingResponse.from(settings);
    }

    /**
     * Gets setting by key for current tenant.
     * ACCESS: ADMIN, MANAGER - read settings.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public SettingResponse getByKey(String settingKey) {
        UUID tenantId = getCurrentTenantId();
        return getByKey(tenantId, settingKey);
    }

    /**
     * Gets setting by key for specified tenant.
     * ACCESS: ADMIN only - cross-tenant access.
     */
    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse getByKey(UUID tenantId, String settingKey) {
        log.debug("Getting setting by key: {} for tenant: {}", settingKey, tenantId);

        if (settingKey == null || settingKey.isBlank()) {
            throw new BadRequestException("Setting key cannot be empty");
        }

        String normalizedKey = normalizeKey(settingKey);

        Setting setting = settingRepository.findByTenantIdAndSettingKey(tenantId, normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("Setting", "key", settingKey));

        return SettingResponse.from(setting);
    }

    /**
     * Finds setting by key for current tenant.
     * ACCESS: ADMIN, MANAGER - read settings.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public Optional<SettingResponse> findByKey(String settingKey) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Finding setting by key: {} for tenant: {}", settingKey, tenantId);

        if (settingKey == null || settingKey.isBlank()) {
            return Optional.empty();
        }

        String normalizedKey = normalizeKey(settingKey);

        return settingRepository.findByTenantIdAndSettingKey(tenantId, normalizedKey)
                .map(SettingResponse::from);
    }

    /**
     * Gets setting by ID for current tenant.
     * ACCESS: ADMIN, MANAGER - read settings.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public SettingResponse getById(UUID id) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting setting by ID: {} for tenant: {}", id, tenantId);

        Setting setting = settingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Setting", "id", id));

        return SettingResponse.from(setting);
    }

    // ==================== Update Operations (QD6) ====================

    /**
     * Updates setting by key.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse update(String settingKey, SettingRequest request) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Updating setting: {} for tenant: {}", settingKey, tenantId);

        if (settingKey == null || settingKey.isBlank()) {
            throw new BadRequestException("Setting key cannot be empty");
        }

        String normalizedKey = normalizeKey(settingKey);

        // Find existing setting
        Setting setting = settingRepository.findByTenantIdAndSettingKey(tenantId, normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("Setting", "key", settingKey));

        // Validate request
        validateUpdateRequest(request, setting);

        // Update fields
        if (request.getSettingValue() != null) {
            setting.setSettingValue(request.getSettingValue());
        }
        if (request.getDataType() != null) {
            setting.setDataType(request.getDataType());
        }
        if (request.getDescription() != null) {
            setting.setDescription(request.getDescription());
        }

        // Set who updated
        User currentUser = getCurrentUser();
        if (currentUser != null) {
            setting.setUpdatedBy(currentUser);
        }

        // Save
        Setting updatedSetting = settingRepository.save(setting);
        log.info("Updated setting: {} for tenant: {}", normalizedKey, tenantId);

        return SettingResponse.from(updatedSetting);
    }

    /**
     * Updates setting by ID.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse update(UUID id, SettingRequest request) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Updating setting by ID: {} for tenant: {}", id, tenantId);

        // Find existing setting
        Setting setting = settingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Setting", "id", id));

        // Validate request
        validateUpdateRequest(request, setting);

        // Update fields
        if (request.getSettingValue() != null) {
            setting.setSettingValue(request.getSettingValue());
        }
        if (request.getDataType() != null) {
            setting.setDataType(request.getDataType());
        }
        if (request.getDescription() != null) {
            setting.setDescription(request.getDescription());
        }

        // Set who updated
        User currentUser = getCurrentUser();
        if (currentUser != null) {
            setting.setUpdatedBy(currentUser);
        }

        // Save
        Setting updatedSetting = settingRepository.save(setting);
        log.info("Updated setting ID: {} for tenant: {}", id, tenantId);

        return SettingResponse.from(updatedSetting);
    }

    /**
     * Updates setting value by key.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse updateValue(String settingKey, String value) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Updating value for setting: {} for tenant: {}", settingKey, tenantId);

        if (settingKey == null || settingKey.isBlank()) {
            throw new BadRequestException("Setting key cannot be empty");
        }
        if (value == null) {
            throw new BadRequestException("Setting value cannot be null");
        }

        String normalizedKey = normalizeKey(settingKey);

        // Find existing setting
        Setting setting = settingRepository.findByTenantIdAndSettingKey(tenantId, normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("Setting", "key", settingKey));

        // Validate value matches data type
        if (!setting.getDataType().isValid(value)) {
            throw new BadRequestException(
                    String.format("Value '%s' is not valid for data type %s", value, setting.getDataType()));
        }

        // Update value
        setting.setSettingValue(value);

        // Set who updated
        User currentUser = getCurrentUser();
        if (currentUser != null) {
            setting.setUpdatedBy(currentUser);
        }

        // Save
        Setting updatedSetting = settingRepository.save(setting);
        log.info("Updated value for setting: {} for tenant: {}", normalizedKey, tenantId);

        return SettingResponse.from(updatedSetting);
    }

    /**
     * Bulk updates settings.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse.BulkResult updateBulk(List<SettingRequest> requests) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Bulk updating {} settings for tenant: {}", requests.size(), tenantId);

        List<SettingResponse> successList = new ArrayList<>();
        List<SettingResponse.FailedSetting> failedList = new ArrayList<>();

        for (SettingRequest request : requests) {
            try {
                SettingResponse response = createOrUpdate(request);
                successList.add(response);
            } catch (Exception e) {
                log.warn("Failed to update setting {}: {}", request.getSettingKey(), e.getMessage());
                failedList.add(SettingResponse.FailedSetting.of(
                        request.getSettingKey(),
                        request.getSettingValue(),
                        e.getMessage()
                ));
            }
        }

        log.info("Bulk update completed: {} success, {} failed for tenant: {}",
                successList.size(), failedList.size(), tenantId);

        return SettingResponse.BulkResult.of(successList, failedList);
    }

    // ==================== Create Operations ====================

    /**
     * Creates or updates setting.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse createOrUpdate(SettingRequest request) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Create or update setting: {} for tenant: {}", request.getSettingKey(), tenantId);

        // Validate request
        validateRequest(request);

        String normalizedKey = normalizeKey(request.getSettingKey());

        // Check if exists
        Optional<Setting> existingOpt = settingRepository.findByTenantIdAndSettingKey(tenantId, normalizedKey);

        if (existingOpt.isPresent()) {
            // Update existing
            Setting existing = existingOpt.get();
            existing.setSettingValue(request.getSettingValue());
            existing.setDataType(request.getDataType());
            if (request.getDescription() != null) {
                existing.setDescription(request.getDescription());
            }

            User currentUser = getCurrentUser();
            if (currentUser != null) {
                existing.setUpdatedBy(currentUser);
            }

            Setting updated = settingRepository.save(existing);
            log.info("Updated existing setting: {} for tenant: {}", normalizedKey, tenantId);
            return SettingResponse.from(updated);
        } else {
            // Create new
            return create(request);
        }
    }

    /**
     * Creates new setting.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse create(SettingRequest request) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Creating setting: {} for tenant: {}", request.getSettingKey(), tenantId);

        // Validate request
        validateRequest(request);

        String normalizedKey = normalizeKey(request.getSettingKey());

        // Check for duplicates
        if (settingRepository.existsByTenantIdAndSettingKey(tenantId, normalizedKey)) {
            throw BadRequestException.duplicate("Setting", "key", normalizedKey);
        }

        // Get tenant entity
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // Build setting
        Setting setting = Setting.builder()
                .tenant(tenant)
                .settingKey(normalizedKey)
                .settingValue(request.getSettingValue())
                .dataType(request.getDataType())
                .description(request.getDescription())
                .build();

        // Set who updated
        User currentUser = getCurrentUser();
        if (currentUser != null) {
            setting.setUpdatedBy(currentUser);
        }

        // Save
        Setting savedSetting = settingRepository.save(setting);
        log.info("Created setting: {} for tenant: {}", normalizedKey, tenantId);

        return SettingResponse.from(savedSetting);
    }

    // ==================== Delete Operations ====================

    /**
     * Deletes setting by key.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(String settingKey) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Deleting setting: {} for tenant: {}", settingKey, tenantId);

        if (settingKey == null || settingKey.isBlank()) {
            throw new BadRequestException("Setting key cannot be empty");
        }

        String normalizedKey = normalizeKey(settingKey);

        // Check if exists
        if (!settingRepository.existsByTenantIdAndSettingKey(tenantId, normalizedKey)) {
            throw new ResourceNotFoundException("Setting", "key", settingKey);
        }

        // Delete
        int deleted = settingRepository.deleteByTenantIdAndSettingKey(tenantId, normalizedKey);
        if (deleted > 0) {
            log.info("Deleted setting: {} for tenant: {}", normalizedKey, tenantId);
        }
    }

    /**
     * Deletes setting by ID.
     * ACCESS: ADMIN only - write operations.
     */
    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteById(UUID id) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Deleting setting by ID: {} for tenant: {}", id, tenantId);

        Setting setting = settingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Setting", "id", id));

        settingRepository.delete(setting);
        log.info("Deleted setting ID: {} for tenant: {}", id, tenantId);
    }

    // ==================== Value Retrieval Shortcuts ====================

    @Override
    public String getStringValue(String settingKey, String defaultValue) {
        UUID tenantId = getCurrentTenantId();
        return settingRepository.getStringValue(tenantId, settingKey, defaultValue);
    }

    @Override
    public Integer getIntegerValue(String settingKey, Integer defaultValue) {
        UUID tenantId = getCurrentTenantId();
        return settingRepository.getIntegerValue(tenantId, settingKey, defaultValue);
    }

    @Override
    public BigDecimal getDecimalValue(String settingKey, BigDecimal defaultValue) {
        UUID tenantId = getCurrentTenantId();
        return settingRepository.getNumericValue(tenantId, settingKey, defaultValue);
    }

    @Override
    public Boolean getBooleanValue(String settingKey, Boolean defaultValue) {
        UUID tenantId = getCurrentTenantId();
        return settingRepository.getBooleanValue(tenantId, settingKey, defaultValue != null && defaultValue);
    }

    // ==================== Business-Specific Methods (QD4) ====================

    /**
     * {@inheritDoc}
     *
     * <p>QD4: Checks if penalty feature is enabled for the current tenant.
     * Returns true by default if setting not configured.</p>
     */
    @Override
    public boolean isPenaltyEnabled() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Checking if penalty is enabled for tenant: {}", tenantId);

        return settingRepository.getBooleanValue(tenantId, Setting.KEY_PENALTY_ENABLED, DEFAULT_PENALTY_ENABLED);
    }

    /**
     * {@inheritDoc}
     *
     * <p>QD4: Gets the penalty rate per day for late payment.
     * Default rate is 1% (0.01) if not configured.</p>
     */
    @Override
    public BigDecimal getPenaltyRate() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting penalty rate for tenant: {}", tenantId);

        return settingRepository.getNumericValue(tenantId, Setting.KEY_PENALTY_RATE, DEFAULT_PENALTY_RATE);
    }

    @Override
    public Integer getMaxReserveTables() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting max reserve tables for tenant: {}", tenantId);

        return settingRepository.getIntegerValue(tenantId, Setting.KEY_MAX_RESERVE_TABLES, DEFAULT_MAX_RESERVE_TABLES);
    }

    @Override
    public BigDecimal getMinDepositPercent() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting min deposit percent for tenant: {}", tenantId);

        return settingRepository.getNumericValue(tenantId, Setting.KEY_MIN_DEPOSIT_PERCENT, DEFAULT_MIN_DEPOSIT_PERCENT);
    }

    // ==================== Utility Methods ====================

    @Override
    public Map<String, String> getAllAsMap() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting all settings as map for tenant: {}", tenantId);

        List<Setting> settings = settingRepository.findByTenantId(tenantId);
        return SettingResponse.toMap(settings);
    }

    @Override
    public List<SettingResponse> getByDataType(SettingDataType dataType) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting settings by data type: {} for tenant: {}", dataType, tenantId);

        List<Setting> settings = settingRepository.findByTenantIdAndDataType(tenantId, dataType);
        return SettingResponse.from(settings);
    }

    @Override
    public List<SettingResponse.Grouped> getGrouped() {
        UUID tenantId = getCurrentTenantId();
        log.debug("Getting grouped settings for tenant: {}", tenantId);

        List<SettingResponse> settings = get();
        return SettingResponse.Grouped.groupByPrefix(settings);
    }

    @Override
    public List<SettingResponse> search(String keyword) {
        UUID tenantId = getCurrentTenantId();
        log.debug("Searching settings with keyword: {} for tenant: {}", keyword, tenantId);

        if (keyword == null || keyword.isBlank()) {
            return get();
        }

        List<Setting> settings = settingRepository.searchByKeyword(tenantId, keyword.trim());
        return SettingResponse.from(settings);
    }

    @Override
    public boolean exists(String settingKey) {
        UUID tenantId = getCurrentTenantId();

        if (settingKey == null || settingKey.isBlank()) {
            return false;
        }

        String normalizedKey = normalizeKey(settingKey);
        return settingRepository.existsByTenantIdAndSettingKey(tenantId, normalizedKey);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Initializes default settings for a new tenant including:</p>
     * <ul>
     *   <li>PENALTY_ENABLED (QD4): true</li>
     *   <li>PENALTY_RATE (QD4): 0.01 (1%)</li>
     *   <li>MAX_RESERVE_TABLES: 10</li>
     *   <li>MIN_DEPOSIT_PERCENT: 50</li>
     *   <li>MAX_TABLES_PER_HALL: 50</li>
     * </ul>
     */
    @Override
    @Transactional
    public void initializeDefaultSettings(UUID tenantId) {
        log.info("Initializing default settings for tenant: {}", tenantId);

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // QD4: Penalty settings
        createDefaultSetting(tenant, Setting.KEY_PENALTY_ENABLED, "true",
                SettingDataType.BOOLEAN, "Bật/tắt tính năng phạt thanh toán trễ (QD4)");

        createDefaultSetting(tenant, Setting.KEY_PENALTY_RATE, DEFAULT_PENALTY_RATE.toPlainString(),
                SettingDataType.NUMBER, "Tỷ lệ phạt thanh toán trễ mỗi ngày (QD4). Ví dụ: 0.01 = 1%");

        // Other default settings
        createDefaultSetting(tenant, Setting.KEY_MAX_RESERVE_TABLES, String.valueOf(DEFAULT_MAX_RESERVE_TABLES),
                SettingDataType.NUMBER, "Số bàn dự trữ tối đa");

        createDefaultSetting(tenant, Setting.KEY_MIN_DEPOSIT_PERCENT, DEFAULT_MIN_DEPOSIT_PERCENT.toPlainString(),
                SettingDataType.NUMBER, "Tỷ lệ đặt cọc tối thiểu (%). Ví dụ: 50 = 50%");

        createDefaultSetting(tenant, Setting.KEY_MAX_TABLES_PER_HALL, String.valueOf(DEFAULT_MAX_TABLES_PER_HALL),
                SettingDataType.NUMBER, "Số bàn tối đa mỗi sảnh");

        log.info("Default settings initialized for tenant: {}", tenantId);
    }

    // ==================== Private Helper Methods ====================

    /**
     * Gets the current tenant ID from TenantContext or security context.
     *
     * <p>Multi-tenant isolation: This method ensures all operations are
     * scoped to the authenticated user's tenant.</p>
     *
     * @return the current tenant UUID
     * @throws BadRequestException if tenant context is not available
     */
    private UUID getCurrentTenantId() {
        // First try TenantContext (set by JwtAuthenticationFilter)
        if (TenantContext.hasTenantUUID()) {
            return TenantContext.requireCurrentTenantUUID();
        }

        // Fallback to User from security context
        User user = getCurrentUser();
        if (user != null && user.getTenantId() != null) {
            return user.getTenantId();
        }

        throw new BadRequestException("Tenant context is not available. Please authenticate.");
    }

    /**
     * Gets the current authenticated user.
     *
     * @return the current User or null if not authenticated
     */
    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof User) {
            return (User) principal;
        }

        // For cases where principal is just a username string
        if (principal instanceof String && !"anonymousUser".equals(principal)) {
            log.debug("Principal is a String, not a User object");
        }

        return null;
    }

    /**
     * Validates that a tenant exists.
     *
     * @param tenantId the tenant ID to validate
     * @throws ResourceNotFoundException if tenant not found
     */
    private void validateTenantExists(UUID tenantId) {
        if (!tenantRepository.existsById(tenantId)) {
            throw new ResourceNotFoundException("Tenant", "id", tenantId);
        }
    }

    /**
     * Normalizes a setting key to uppercase.
     *
     * @param key the raw key
     * @return normalized key
     */
    private String normalizeKey(String key) {
        if (key == null) {
            return null;
        }
        return key.toUpperCase().trim().replaceAll("[^A-Z0-9_]", "_");
    }

    /**
     * Validates a setting request.
     *
     * @param request the request to validate
     * @throws BadRequestException if validation fails
     */
    private void validateRequest(SettingRequest request) {
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        if (request.getSettingKey() == null || request.getSettingKey().isBlank()) {
            throw BadRequestException.missingField("settingKey");
        }

        if (request.getSettingValue() == null) {
            throw BadRequestException.missingField("settingValue");
        }

        if (request.getDataType() == null) {
            throw BadRequestException.missingField("dataType");
        }

        // Validate value matches data type
        if (!request.isValueValid()) {
            String error = request.getValueValidationError();
            throw new BadRequestException(error != null ? error : "Invalid value for data type");
        }
    }

    /**
     * Validates an update request against existing setting.
     *
     * @param request the update request
     * @param setting the existing setting
     * @throws BadRequestException if validation fails
     */
    private void validateUpdateRequest(SettingRequest request, Setting setting) {
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        // If value is provided, validate it
        if (request.getSettingValue() != null) {
            SettingDataType typeToValidate = request.getDataType() != null
                    ? request.getDataType()
                    : setting.getDataType();

            if (!typeToValidate.isValid(request.getSettingValue())) {
                throw new BadRequestException(
                        String.format("Value '%s' is not valid for data type %s",
                                request.getSettingValue(), typeToValidate));
            }
        }
    }

    /**
     * Creates a default setting if it doesn't exist.
     *
     * @param tenant      the tenant
     * @param key         the setting key
     * @param value       the default value
     * @param dataType    the data type
     * @param description the description
     */
    private void createDefaultSetting(Tenant tenant, String key, String value,
                                      SettingDataType dataType, String description) {
        if (settingRepository.existsByTenantIdAndSettingKey(tenant.getId(), key)) {
            log.debug("Setting {} already exists for tenant {}, skipping", key, tenant.getId());
            return;
        }

        Setting setting = Setting.builder()
                .tenant(tenant)
                .settingKey(key)
                .settingValue(value)
                .dataType(dataType)
                .description(description)
                .build();

        settingRepository.save(setting);
        log.debug("Created default setting: {} = {} for tenant: {}", key, value, tenant.getId());
    }
}
