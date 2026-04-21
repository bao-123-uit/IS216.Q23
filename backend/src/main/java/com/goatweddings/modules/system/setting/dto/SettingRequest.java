package com.goatweddings.modules.system.setting.dto;

import com.goatweddings.modules.system.setting.entity.SettingDataType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for Setting operations.
 *
 * <p>Used for creating and updating system settings.
 * Each setting has a key, value, data type, and optional description.</p>
 *
 * <p>Well-known setting keys:</p>
 * <ul>
 *   <li>PENALTY_ENABLED - Enable/disable late payment penalty</li>
 *   <li>PENALTY_RATE - Penalty rate percentage (default 1%)</li>
 *   <li>MAX_RESERVE_TABLES - Maximum tables that can be reserved</li>
 *   <li>MIN_DEPOSIT_RATE - Minimum deposit rate (default 50%)</li>
 *   <li>PAYMENT_DUE_DAYS - Days after wedding to pay (default 0)</li>
 *   <li>DEFAULT_SHIFT - Default shift (MORNING/EVENING)</li>
 *   <li>CURRENCY - Currency code (default VND)</li>
 *   <li>TIMEZONE - Timezone (default Asia/Ho_Chi_Minh)</li>
 * </ul>
 *
 * <p>Example JSON request:</p>
 * <pre>
 * {
 *   "settingKey": "PENALTY_RATE",
 *   "settingValue": "1.5",
 *   "dataType": "NUMBER",
 *   "description": "Tỷ lệ phạt thanh toán trễ (%)"
 * }
 * </pre>
 *
 * @see SettingDataType
 * @see com.goatweddings.modules.system.setting.entity.Setting
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettingRequest {

    /**
     * Setting key identifier.
     * Must be uppercase with underscores (e.g., PENALTY_RATE).
     * Vietnamese: Mã cài đặt
     */
    @NotBlank(message = "Mã cài đặt không được để trống")
    @Size(min = 2, max = 100, message = "Mã cài đặt phải từ 2-100 ký tự")
    @Pattern(regexp = "^[A-Z][A-Z0-9_]*$",
             message = "Mã cài đặt phải viết hoa, bắt đầu bằng chữ cái, chỉ chứa chữ cái, số và dấu gạch dưới")
    private String settingKey;

    /**
     * Setting value as string.
     * Will be parsed according to dataType.
     * Vietnamese: Giá trị cài đặt
     */
    @NotBlank(message = "Giá trị cài đặt không được để trống")
    @Size(max = 1000, message = "Giá trị cài đặt không được vượt quá 1000 ký tự")
    private String settingValue;

    /**
     * Data type of the setting value.
     * Determines how the value is parsed and validated.
     * Vietnamese: Kiểu dữ liệu
     */
    @NotNull(message = "Kiểu dữ liệu không được để trống")
    private SettingDataType dataType;

    /**
     * Optional description of the setting.
     * Vietnamese: Mô tả cài đặt
     */
    @Size(max = 500, message = "Mô tả không được vượt quá 500 ký tự")
    private String description;

    // ==================== Static Factory Methods ====================

    /**
     * Creates a STRING type setting request.
     *
     * @param key         the setting key
     * @param value       the string value
     * @param description the description
     * @return SettingRequest for string setting
     */
    public static SettingRequest ofString(String key, String value, String description) {
        return SettingRequest.builder()
                .settingKey(normalizeKey(key))
                .settingValue(value)
                .dataType(SettingDataType.STRING)
                .description(description)
                .build();
    }

    /**
     * Creates a NUMBER type setting request.
     *
     * @param key         the setting key
     * @param value       the numeric value
     * @param description the description
     * @return SettingRequest for number setting
     */
    public static SettingRequest ofNumber(String key, Number value, String description) {
        return SettingRequest.builder()
                .settingKey(normalizeKey(key))
                .settingValue(String.valueOf(value))
                .dataType(SettingDataType.NUMBER)
                .description(description)
                .build();
    }

    /**
     * Creates a BOOLEAN type setting request.
     *
     * @param key         the setting key
     * @param value       the boolean value
     * @param description the description
     * @return SettingRequest for boolean setting
     */
    public static SettingRequest ofBoolean(String key, Boolean value, String description) {
        return SettingRequest.builder()
                .settingKey(normalizeKey(key))
                .settingValue(String.valueOf(value))
                .dataType(SettingDataType.BOOLEAN)
                .description(description)
                .build();
    }

    /**
     * Creates a JSON type setting request.
     *
     * @param key         the setting key
     * @param jsonValue   the JSON string value
     * @param description the description
     * @return SettingRequest for JSON setting
     */
    public static SettingRequest ofJson(String key, String jsonValue, String description) {
        return SettingRequest.builder()
                .settingKey(normalizeKey(key))
                .settingValue(jsonValue)
                .dataType(SettingDataType.JSON)
                .description(description)
                .build();
    }

    // ==================== Well-Known Setting Factory Methods ====================

    /**
     * Creates PENALTY_ENABLED setting request.
     *
     * @param enabled whether penalty is enabled
     * @return SettingRequest for penalty enabled
     */
    public static SettingRequest penaltyEnabled(boolean enabled) {
        return ofBoolean("PENALTY_ENABLED", enabled, "Bật/tắt tính năng phạt thanh toán trễ");
    }

    /**
     * Creates PENALTY_RATE setting request.
     *
     * @param rate the penalty rate percentage
     * @return SettingRequest for penalty rate
     */
    public static SettingRequest penaltyRate(double rate) {
        return ofNumber("PENALTY_RATE", rate, "Tỷ lệ phạt thanh toán trễ (%)");
    }

    /**
     * Creates MAX_RESERVE_TABLES setting request.
     *
     * @param maxTables maximum number of tables
     * @return SettingRequest for max reserve tables
     */
    public static SettingRequest maxReserveTables(int maxTables) {
        return ofNumber("MAX_RESERVE_TABLES", maxTables, "Số bàn tối đa có thể đặt trước");
    }

    /**
     * Creates MIN_DEPOSIT_RATE setting request.
     *
     * @param rate the minimum deposit rate percentage
     * @return SettingRequest for min deposit rate
     */
    public static SettingRequest minDepositRate(double rate) {
        return ofNumber("MIN_DEPOSIT_RATE", rate, "Tỷ lệ đặt cọc tối thiểu (%)");
    }

    /**
     * Creates PAYMENT_DUE_DAYS setting request.
     *
     * @param days days after wedding to complete payment
     * @return SettingRequest for payment due days
     */
    public static SettingRequest paymentDueDays(int days) {
        return ofNumber("PAYMENT_DUE_DAYS", days, "Số ngày sau tiệc cưới phải thanh toán");
    }

    /**
     * Creates DEFAULT_SHIFT setting request.
     *
     * @param shift the default shift (MORNING or EVENING)
     * @return SettingRequest for default shift
     */
    public static SettingRequest defaultShift(String shift) {
        return ofString("DEFAULT_SHIFT", shift, "Ca mặc định (MORNING/EVENING)");
    }

    /**
     * Creates CURRENCY setting request.
     *
     * @param currencyCode the currency code (e.g., VND, USD)
     * @return SettingRequest for currency
     */
    public static SettingRequest currency(String currencyCode) {
        return ofString("CURRENCY", currencyCode, "Mã tiền tệ");
    }

    /**
     * Creates TIMEZONE setting request.
     *
     * @param timezone the timezone (e.g., Asia/Ho_Chi_Minh)
     * @return SettingRequest for timezone
     */
    public static SettingRequest timezone(String timezone) {
        return ofString("TIMEZONE", timezone, "Múi giờ");
    }

    // ==================== Validation Methods ====================

    /**
     * Validates that the value matches the declared data type.
     *
     * @return true if value is valid for the data type
     */
    public boolean isValueValid() {
        if (settingValue == null || dataType == null) {
            return false;
        }
        return dataType.isValid(settingValue);
    }

    /**
     * Gets the validation error message if value is invalid.
     *
     * @return error message or null if valid
     */
    public String getValueValidationError() {
        if (settingValue == null) {
            return "Giá trị không được để trống";
        }
        if (dataType == null) {
            return "Kiểu dữ liệu không được để trống";
        }
        if (!dataType.isValid(settingValue)) {
            return switch (dataType) {
                case STRING -> null; // String is always valid
                case NUMBER -> "Giá trị phải là số hợp lệ";
                case BOOLEAN -> "Giá trị phải là true hoặc false";
                case JSON -> "Giá trị phải là JSON hợp lệ";
            };
        }
        return null;
    }

    // ==================== Utility Methods ====================

    /**
     * Normalizes the setting key to uppercase with underscores.
     *
     * @param key the raw key
     * @return normalized key
     */
    public static String normalizeKey(String key) {
        if (key == null) {
            return null;
        }
        return key.trim().toUpperCase().replaceAll("\\s+", "_");
    }

    /**
     * Normalizes this request's key.
     *
     * @return this request with normalized key
     */
    public SettingRequest normalize() {
        if (this.settingKey != null) {
            this.settingKey = normalizeKey(this.settingKey);
        }
        if (this.settingValue != null) {
            this.settingValue = this.settingValue.trim();
        }
        if (this.description != null) {
            this.description = this.description.trim();
        }
        return this;
    }

    /**
     * Gets the parsed value according to data type.
     *
     * @return parsed value or null if invalid
     */
    public Object getParsedValue() {
        if (settingValue == null || dataType == null) {
            return null;
        }
        return dataType.parseValue(settingValue);
    }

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
        if (dataType != SettingDataType.NUMBER) {
            return null;
        }
        try {
            return Integer.parseInt(settingValue);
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
        if (dataType != SettingDataType.NUMBER) {
            return null;
        }
        try {
            return Double.parseDouble(settingValue);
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
        if (dataType != SettingDataType.BOOLEAN) {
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

    // ==================== Nested Class for Bulk Update ====================

    /**
     * Request DTO for bulk setting updates.
     * Used when updating multiple settings at once.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BulkUpdate {

        /**
         * List of settings to update.
         */
        @NotNull(message = "Danh sách cài đặt không được để trống")
        @Size(min = 1, max = 50, message = "Số lượng cài đặt phải từ 1-50")
        private java.util.List<SettingRequest> settings;

        /**
         * Creates a bulk update request.
         *
         * @param settings the settings to update
         * @return BulkUpdate request
         */
        public static BulkUpdate of(java.util.List<SettingRequest> settings) {
            return BulkUpdate.builder()
                    .settings(settings)
                    .build();
        }

        /**
         * Creates a bulk update request from varargs.
         *
         * @param settings the settings to update
         * @return BulkUpdate request
         */
        public static BulkUpdate of(SettingRequest... settings) {
            return BulkUpdate.builder()
                    .settings(java.util.Arrays.asList(settings))
                    .build();
        }
    }

    // ==================== Nested Class for Value-Only Update ====================

    /**
     * Request DTO for updating only the value of an existing setting.
     * Used when the key and data type are already known.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValueUpdate {

        /**
         * The new value for the setting.
         */
        @NotBlank(message = "Giá trị cài đặt không được để trống")
        @Size(max = 1000, message = "Giá trị cài đặt không được vượt quá 1000 ký tự")
        private String settingValue;

        /**
         * Optional new description.
         */
        @Size(max = 500, message = "Mô tả không được vượt quá 500 ký tự")
        private String description;

        /**
         * Creates a value update request.
         *
         * @param value the new value
         * @return ValueUpdate request
         */
        public static ValueUpdate of(String value) {
            return ValueUpdate.builder()
                    .settingValue(value)
                    .build();
        }

        /**
         * Creates a value update request with description.
         *
         * @param value       the new value
         * @param description the new description
         * @return ValueUpdate request
         */
        public static ValueUpdate of(String value, String description) {
            return ValueUpdate.builder()
                    .settingValue(value)
                    .description(description)
                    .build();
        }
    }
}
