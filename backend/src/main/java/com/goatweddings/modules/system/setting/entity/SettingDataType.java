package com.goatweddings.modules.system.setting.entity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

/**
 * Enum representing the data type of a setting value.
 * Maps to PostgreSQL constraint: chk_settings_data_type
 *
 * <p>Each data type provides methods to parse and validate setting values.</p>
 *
 * @see Setting
 */
public enum SettingDataType {

    /**
     * String data type.
     * Values are stored and retrieved as-is.
     */
    STRING {
        @Override
        public Object parseValue(String value) {
            return value;
        }

        @Override
        public boolean isValid(String value) {
            return value != null;
        }
    },

    /**
     * Numeric data type.
     * Values are parsed as BigDecimal for precision.
     * Supports integers, decimals, and scientific notation.
     */
    NUMBER {
        @Override
        public Object parseValue(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return new BigDecimal(value.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid number format: " + value);
            }
        }

        @Override
        public boolean isValid(String value) {
            if (value == null || value.isBlank()) {
                return false;
            }
            try {
                new BigDecimal(value.trim());
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }
    },

    /**
     * Boolean data type.
     * Accepts: "true", "false", "1", "0", "yes", "no" (case-insensitive).
     */
    BOOLEAN {
        @Override
        public Object parseValue(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            String normalized = value.trim().toLowerCase();
            return switch (normalized) {
                case "true", "1", "yes" -> true;
                case "false", "0", "no" -> false;
                default -> throw new IllegalArgumentException("Invalid boolean format: " + value);
            };
        }

        @Override
        public boolean isValid(String value) {
            if (value == null || value.isBlank()) {
                return false;
            }
            String normalized = value.trim().toLowerCase();
            return switch (normalized) {
                case "true", "false", "1", "0", "yes", "no" -> true;
                default -> false;
            };
        }
    },

    /**
     * JSON data type.
     * Values are validated and parsed as JSON objects or arrays.
     */
    JSON {
        private static final ObjectMapper objectMapper = new ObjectMapper();

        @Override
        public Object parseValue(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return objectMapper.readTree(value.trim());
            } catch (JsonProcessingException e) {
                throw new IllegalArgumentException("Invalid JSON format: " + e.getMessage());
            }
        }

        @Override
        public boolean isValid(String value) {
            if (value == null || value.isBlank()) {
                return false;
            }
            try {
                objectMapper.readTree(value.trim());
                return true;
            } catch (JsonProcessingException e) {
                return false;
            }
        }
    };

    /**
     * Parses the string value according to this data type.
     *
     * @param value the string value to parse
     * @return the parsed value (String, BigDecimal, Boolean, or JsonNode)
     * @throws IllegalArgumentException if the value cannot be parsed
     */
    public abstract Object parseValue(String value);

    /**
     * Validates if the string value is valid for this data type.
     *
     * @param value the string value to validate
     * @return true if the value is valid for this data type
     */
    public abstract boolean isValid(String value);

    /**
     * Gets the value as a String.
     *
     * @param value the setting value
     * @return the value as String
     */
    public String asString(String value) {
        return value;
    }

    /**
     * Gets the value as an Integer.
     *
     * @param value the setting value
     * @return the value as Integer, or null if not a number
     */
    public Integer asInteger(String value) {
        if (this == NUMBER && isValid(value)) {
            return new BigDecimal(value.trim()).intValue();
        }
        return null;
    }

    /**
     * Gets the value as a Long.
     *
     * @param value the setting value
     * @return the value as Long, or null if not a number
     */
    public Long asLong(String value) {
        if (this == NUMBER && isValid(value)) {
            return new BigDecimal(value.trim()).longValue();
        }
        return null;
    }

    /**
     * Gets the value as a BigDecimal.
     *
     * @param value the setting value
     * @return the value as BigDecimal, or null if not a number
     */
    public BigDecimal asBigDecimal(String value) {
        if (this == NUMBER && isValid(value)) {
            return new BigDecimal(value.trim());
        }
        return null;
    }

    /**
     * Gets the value as a Boolean.
     *
     * @param value the setting value
     * @return the value as Boolean, or null if not a boolean
     */
    public Boolean asBoolean(String value) {
        if (this == BOOLEAN && isValid(value)) {
            return (Boolean) parseValue(value);
        }
        return null;
    }

    /**
     * Gets the value as a JsonNode.
     *
     * @param value the setting value
     * @return the value as JsonNode, or null if not valid JSON
     */
    public JsonNode asJson(String value) {
        if (this == JSON && isValid(value)) {
            return (JsonNode) parseValue(value);
        }
        return null;
    }
}
