package com.goatweddings.modules.system.setting.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.goatweddings.modules.system.setting.entity.Setting;
import com.goatweddings.modules.system.setting.entity.SettingDataType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Response DTO for Setting entity.
 *
 * <p>Used for returning setting information in API responses.
 * Contains all fields from the Setting entity plus computed fields.</p>
 *
 * <p>Includes:</p>
 * <ul>
 *   <li>Core setting fields: id, settingKey, settingValue, dataType, description</li>
 *   <li>Tenant info: tenantId, tenantCode, tenantName</li>
 *   <li>Audit info: version, updatedAt, updatedById, updatedByUsername</li>
 *   <li>Parsed value accessors for type-safe value retrieval</li>
 * </ul>
 *
 * <p>Example JSON response:</p>
 * <pre>
 * {
 *   "id": "550e8400-e29b-41d4-a716-446655440000",
 *   "settingKey": "PENALTY_RATE",
 *   "settingValue": "0.01",
 *   "dataType": "NUMBER",
 *   "dataTypeDisplayName": "Số",
 *   "description": "Tỷ lệ phạt thanh toán trễ (%)",
 *   "tenantId": "660e8400-e29b-41d4-a716-446655440001",
 *   "tenantCode": "GOATWEDDING01",
 *   "tenantName": "GoatWeddings Restaurant",
 *   "version": 1,
 *   "updatedAt": "2024-01-20T14:45:00+07:00",
 *   "updatedById": "770e8400-e29b-41d4-a716-446655440002",
 *   "updatedByUsername": "admin"
 * }
 * </pre>
 *
 * @see Setting
 * @see SettingRequest
 * @see SettingDataType
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SettingResponse {

    // ==================== Core Fields ====================

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    /**
     * Setting key identifier.
     * Convention: UPPERCASE_WITH_UNDERSCORES
     */
    private String settingKey;

    /**
     * Setting value stored as string.
     */
    private String settingValue;

    /**
     * Data type of the setting value.
     */
    private SettingDataType dataType;

    /**
     * Data type display name in Vietnamese.
     */
    private String dataTypeDisplayName;

    /**
     * Human-readable description of the setting.
     * Vietnamese: Mô tả cài đặt
     */
    private String description;

    // ==================== Tenant Information ====================

    /**
     * The tenant ID this setting belongs to.
     */
    private UUID tenantId;

    /**
     * The tenant code for display.
     */
    private String tenantCode;

    /**
     * The tenant name for display.
     */
    private String tenantName;

    // ==================== Audit Fields ====================

    /**
     * Version number for optimistic locking.
     */
    private Integer version;

    /**
     * Record last update timestamp.
     */
    private OffsetDateTime updatedAt;

    /**
     * ID of user who last updated this setting.
     */
    private UUID updatedById;

    /**
     * Username of user who last updated this setting.
     */
    private String updatedByUsername;

    /**
     * Full name of user who last updated this setting.
     */
    private String updatedByFullName;

    // ==================== Static Factory Methods ====================

    /**
     * Creates a SettingResponse from a Setting entity.
     * Used for single entity responses (findById, create, update).
     *
     * @param setting the Setting entity
     * @return SettingResponse DTO
     */
    public static SettingResponse from(Setting setting) {
        if (setting == null) {
            return null;
        }

        return SettingResponse.builder()
                .id(setting.getId())
                .settingKey(setting.getSettingKey())
                .settingValue(setting.getSettingValue())
                .dataType(setting.getDataType())
                .dataTypeDisplayName(getDataTypeDisplayName(setting.getDataType()))
                .description(setting.getDescription())
                .tenantId(setting.getTenantId())
                .tenantCode(setting.getTenant() != null ? setting.getTenant().getCode() : null)
                .tenantName(setting.getTenant() != null ? setting.getTenant().getName() : null)
                .version(setting.getVersion())
                .updatedAt(setting.getUpdatedAt())
                .updatedById(setting.getUpdatedById())
                .updatedByUsername(setting.getUpdatedBy() != null ? setting.getUpdatedBy().getUsername() : null)
                .updatedByFullName(setting.getUpdatedBy() != null ? setting.getUpdatedBy().getFullName() : null)
                .build();
    }

    /**
     * Creates a list of SettingResponse from a list of Setting entities.
     * Used for findAll and search operations.
     *
     * @param settings the list of Setting entities
     * @return list of SettingResponse DTOs
     */
    public static List<SettingResponse> from(List<Setting> settings) {
        if (settings == null || settings.isEmpty()) {
            return List.of();
        }

        return settings.stream()
                .map(SettingResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Creates a minimal SettingResponse with only key and value.
     * Used for lightweight responses or configuration loading.
     *
     * @param setting the Setting entity
     * @return SettingResponse with minimal fields
     */
    public static SettingResponse minimal(Setting setting) {
        if (setting == null) {
            return null;
        }

        return SettingResponse.builder()
                .id(setting.getId())
                .settingKey(setting.getSettingKey())
                .settingValue(setting.getSettingValue())
                .dataType(setting.getDataType())
                .build();
    }

    /**
     * Creates a list of minimal SettingResponses.
     *
     * @param settings the list of Setting entities
     * @return list of minimal SettingResponse DTOs
     */
    public static List<SettingResponse> minimalList(List<Setting> settings) {
        if (settings == null || settings.isEmpty()) {
            return List.of();
        }

        return settings.stream()
                .map(SettingResponse::minimal)
                .collect(Collectors.toList());
    }

    /**
     * Creates a map of setting key to value from a list of settings.
     * Useful for loading all settings at once.
     *
     * @param settings the list of Setting entities
     * @return map of settingKey to settingValue
     */
    public static Map<String, String> toMap(List<Setting> settings) {
        if (settings == null || settings.isEmpty()) {
            return Map.of();
        }

        return settings.stream()
                .collect(Collectors.toMap(
                        Setting::getSettingKey,
                        Setting::getSettingValue,
                        (v1, v2) -> v2 // Keep last value if duplicate keys
                ));
    }

    /**
     * Creates a map of setting key to SettingResponse from a list.
     *
     * @param settings the list of Setting entities
     * @return map of settingKey to SettingResponse
     */
    public static Map<String, SettingResponse> toResponseMap(List<Setting> settings) {
        if (settings == null || settings.isEmpty()) {
            return Map.of();
        }

        return settings.stream()
                .map(SettingResponse::from)
                .collect(Collectors.toMap(
                        SettingResponse::getSettingKey,
                        response -> response,
                        (v1, v2) -> v2
                ));
    }

    // ==================== Parsed Value Getters ====================

    /**
     * Gets the value as String.
     *
     * @return string value
     */
    public String getValueAsString() {
        return settingValue;
    }

    /**
     * Gets the value as Integer.
     *
     * @return integer value or null if not a valid number
     */
    public Integer getValueAsInteger() {
        if (dataType != SettingDataType.NUMBER || settingValue == null) {
            return null;
        }
        try {
            return Integer.parseInt(settingValue);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Gets the value as Long.
     *
     * @return long value or null if not a valid number
     */
    public Long getValueAsLong() {
        if (dataType != SettingDataType.NUMBER || settingValue == null) {
            return null;
        }
        try {
            return Long.parseLong(settingValue);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Gets the value as Double.
     *
     * @return double value or null if not a valid number
     */
    public Double getValueAsDouble() {
        if (dataType != SettingDataType.NUMBER || settingValue == null) {
            return null;
        }
        try {
            return Double.parseDouble(settingValue);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Gets the value as BigDecimal.
     *
     * @return BigDecimal value or null if not a valid number
     */
    public BigDecimal getValueAsBigDecimal() {
        if (dataType != SettingDataType.NUMBER || settingValue == null) {
            return null;
        }
        try {
            return new BigDecimal(settingValue);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Gets the value as Boolean.
     *
     * @return boolean value or null if not a valid boolean
     */
    public Boolean getValueAsBoolean() {
        if (dataType != SettingDataType.BOOLEAN || settingValue == null) {
            return null;
        }
        if ("true".equalsIgnoreCase(settingValue)) {
            return true;
        }
        if ("false".equalsIgnoreCase(settingValue)) {
            return false;
        }
        return null;
    }

    /**
     * Gets the parsed value according to data type.
     *
     * @return parsed value (String, Number, Boolean, or JSON string)
     */
    public Object getParsedValue() {
        if (settingValue == null || dataType == null) {
            return null;
        }
        return dataType.parseValue(settingValue);
    }

    // ==================== Utility Methods ====================

    /**
     * Checks if this is a boolean setting.
     *
     * @return true if dataType is BOOLEAN
     */
    public boolean isBooleanSetting() {
        return SettingDataType.BOOLEAN.equals(dataType);
    }

    /**
     * Checks if this is a number setting.
     *
     * @return true if dataType is NUMBER
     */
    public boolean isNumberSetting() {
        return SettingDataType.NUMBER.equals(dataType);
    }

    /**
     * Checks if this is a string setting.
     *
     * @return true if dataType is STRING
     */
    public boolean isStringSetting() {
        return SettingDataType.STRING.equals(dataType);
    }

    /**
     * Checks if this is a JSON setting.
     *
     * @return true if dataType is JSON
     */
    public boolean isJsonSetting() {
        return SettingDataType.JSON.equals(dataType);
    }

    /**
     * Checks if the setting is a well-known system setting.
     *
     * @return true if settingKey is a known system key
     */
    public boolean isSystemSetting() {
        if (settingKey == null) {
            return false;
        }
        return settingKey.equals(Setting.KEY_PENALTY_ENABLED)
                || settingKey.equals(Setting.KEY_PENALTY_RATE)
                || settingKey.equals(Setting.KEY_MAX_RESERVE_TABLES)
                || settingKey.equals(Setting.KEY_MAX_TABLES_PER_HALL)
                || settingKey.equals(Setting.KEY_MIN_DEPOSIT_PERCENT);
    }

    /**
     * Gets a formatted display string.
     *
     * @return "key = value" format
     */
    public String getDisplayString() {
        return settingKey + " = " + settingValue;
    }

    /**
     * Converts to Summary DTO.
     *
     * @return Summary DTO
     */
    public Summary toSummary() {
        return Summary.builder()
                .id(id)
                .settingKey(settingKey)
                .settingValue(settingValue)
                .dataType(dataType)
                .description(description)
                .build();
    }

    // ==================== Nested Summary Class ====================

    /**
     * Lightweight summary DTO for setting references.
     * Used for lists and dropdowns.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Summary {

        private UUID id;
        private String settingKey;
        private String settingValue;
        private SettingDataType dataType;
        private String description;

        /**
         * Creates a Summary from a Setting entity.
         *
         * @param setting the Setting entity
         * @return Summary DTO
         */
        public static Summary from(Setting setting) {
            if (setting == null) {
                return null;
            }

            return Summary.builder()
                    .id(setting.getId())
                    .settingKey(setting.getSettingKey())
                    .settingValue(setting.getSettingValue())
                    .dataType(setting.getDataType())
                    .description(setting.getDescription())
                    .build();
        }

        /**
         * Creates a list of Summaries from Setting entities.
         *
         * @param settings the list of Setting entities
         * @return list of Summary DTOs
         */
        public static List<Summary> from(List<Setting> settings) {
            if (settings == null || settings.isEmpty()) {
                return List.of();
            }

            return settings.stream()
                    .map(Summary::from)
                    .collect(Collectors.toList());
        }

        /**
         * Gets formatted display name.
         *
         * @return settingKey with description if available
         */
        public String getDisplayName() {
            if (description != null && !description.isBlank()) {
                return settingKey + " - " + description;
            }
            return settingKey;
        }
    }

    // ==================== Nested Class for Grouped Response ====================

    /**
     * Response DTO for grouped settings by category/prefix.
     * Used when displaying settings organized by category.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Grouped {

        /**
         * Category/group name (e.g., "PENALTY", "BOOKING", "SYSTEM").
         */
        private String category;

        /**
         * Display name for the category in Vietnamese.
         */
        private String categoryDisplayName;

        /**
         * Settings in this category.
         */
        private List<SettingResponse> settings;

        /**
         * Number of settings in this category.
         */
        private Integer count;

        /**
         * Creates a grouped response.
         *
         * @param category            the category name
         * @param categoryDisplayName the display name
         * @param settings            the settings in this category
         * @return Grouped response
         */
        public static Grouped of(String category, String categoryDisplayName, List<SettingResponse> settings) {
            return Grouped.builder()
                    .category(category)
                    .categoryDisplayName(categoryDisplayName)
                    .settings(settings)
                    .count(settings != null ? settings.size() : 0)
                    .build();
        }

        /**
         * Groups settings by their key prefix (before first underscore).
         *
         * @param settings the list of settings
         * @return list of grouped settings
         */
        public static List<Grouped> groupByPrefix(List<SettingResponse> settings) {
            if (settings == null || settings.isEmpty()) {
                return List.of();
            }

            return settings.stream()
                    .collect(Collectors.groupingBy(s -> {
                        String key = s.getSettingKey();
                        int idx = key.indexOf('_');
                        return idx > 0 ? key.substring(0, idx) : key;
                    }))
                    .entrySet().stream()
                    .map(e -> Grouped.of(e.getKey(), getCategoryDisplayName(e.getKey()), e.getValue()))
                    .sorted((a, b) -> a.getCategory().compareTo(b.getCategory()))
                    .collect(Collectors.toList());
        }

        /**
         * Gets Vietnamese display name for a category.
         *
         * @param category the category code
         * @return Vietnamese display name
         */
        private static String getCategoryDisplayName(String category) {
            return switch (category) {
                case "PENALTY" -> "Phạt thanh toán";
                case "MAX" -> "Giới hạn";
                case "MIN" -> "Tối thiểu";
                case "DEFAULT" -> "Mặc định";
                case "PAYMENT" -> "Thanh toán";
                case "BOOKING" -> "Đặt tiệc";
                case "SYSTEM" -> "Hệ thống";
                default -> category;
            };
        }
    }

    // ==================== Nested Class for Bulk Response ====================

    /**
     * Response DTO for bulk setting operations.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class BulkResult {

        /**
         * Successfully updated settings.
         */
        private List<SettingResponse> success;

        /**
         * Failed setting updates with error messages.
         */
        private List<FailedSetting> failed;

        /**
         * Total settings processed.
         */
        private Integer total;

        /**
         * Number of successful updates.
         */
        private Integer successCount;

        /**
         * Number of failed updates.
         */
        private Integer failedCount;

        /**
         * Creates a bulk result.
         *
         * @param success successful updates
         * @param failed  failed updates
         * @return BulkResult
         */
        public static BulkResult of(List<SettingResponse> success, List<FailedSetting> failed) {
            int successCount = success != null ? success.size() : 0;
            int failedCount = failed != null ? failed.size() : 0;

            return BulkResult.builder()
                    .success(success)
                    .failed(failed)
                    .total(successCount + failedCount)
                    .successCount(successCount)
                    .failedCount(failedCount)
                    .build();
        }

        /**
         * Checks if all updates were successful.
         *
         * @return true if no failures
         */
        public boolean isAllSuccess() {
            return failedCount == null || failedCount == 0;
        }
    }

    /**
     * Details of a failed setting update.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class FailedSetting {

        /**
         * The setting key that failed.
         */
        private String settingKey;

        /**
         * The attempted value.
         */
        private String settingValue;

        /**
         * Error message explaining the failure.
         */
        private String errorMessage;

        /**
         * Creates a failed setting result.
         *
         * @param key     the setting key
         * @param value   the attempted value
         * @param message the error message
         * @return FailedSetting
         */
        public static FailedSetting of(String key, String value, String message) {
            return FailedSetting.builder()
                    .settingKey(key)
                    .settingValue(value)
                    .errorMessage(message)
                    .build();
        }
    }

    // ==================== Private Helper Methods ====================

    /**
     * Gets Vietnamese display name for a data type.
     *
     * @param dataType the data type
     * @return Vietnamese display name
     */
    private static String getDataTypeDisplayName(SettingDataType dataType) {
        if (dataType == null) {
            return null;
        }

        return switch (dataType) {
            case STRING -> "Chuỗi";
            case NUMBER -> "Số";
            case BOOLEAN -> "Đúng/Sai";
            case JSON -> "JSON";
        };
    }
}
