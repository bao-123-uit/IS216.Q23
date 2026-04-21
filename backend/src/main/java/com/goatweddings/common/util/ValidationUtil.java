package com.goatweddings.common.util;

import com.goatweddings.common.constant.AppConstants;
import com.goatweddings.common.exception.BadRequestException;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Utility class for common validation operations.
 */
public final class ValidationUtil {

    private ValidationUtil() {
        throw new IllegalStateException("Utility class - cannot be instantiated");
    }

    // Compiled Regex Patterns
    private static final Pattern PHONE_VN_PATTERN = Pattern.compile(AppConstants.REGEX_PHONE_VN);
    private static final Pattern EMAIL_PATTERN = Pattern.compile(AppConstants.REGEX_EMAIL);
    private static final Pattern USERNAME_PATTERN = Pattern.compile(AppConstants.REGEX_USERNAME);
    private static final Pattern SAFE_FILENAME_PATTERN = Pattern.compile(AppConstants.REGEX_SAFE_FILENAME);

    // String Validations
    public static boolean isEmpty(String str) {
        return str == null || str.isEmpty();
    }

    public static boolean isBlank(String str) {
        return str == null || str.trim().isEmpty();
    }

    public static boolean isNotEmpty(String str) {
        return str != null && !str.isEmpty();
    }

    public static boolean isNotBlank(String str) {
        return str != null && !str.trim().isEmpty();
    }

    public static boolean isLengthValid(String str, int minLength, int maxLength) {
        if (str == null) return minLength == 0;
        int length = str.length();
        return length >= minLength && length <= maxLength;
    }

    public static void requireNotBlank(String str, String fieldName) {
        if (isBlank(str)) {
            throw BadRequestException.missingField(fieldName);
        }
    }

    public static void requireLength(String str, String fieldName, int minLength, int maxLength) {
        if (str != null && !isLengthValid(str, minLength, maxLength)) {
            throw BadRequestException.invalidField(fieldName,
                    String.format("length must be between %d and %d characters", minLength, maxLength));
        }
    }

    // Phone Validations (Vietnam)
    public static boolean isValidPhoneVN(String phone) {
        if (isBlank(phone)) return false;
        return PHONE_VN_PATTERN.matcher(phone.trim()).matches();
    }

    public static void requireValidPhoneVN(String phone, String fieldName) {
        if (isNotBlank(phone) && !isValidPhoneVN(phone)) {
            throw BadRequestException.invalidField(fieldName,
                    "must be a valid Vietnamese phone number (e.g., 0901234567 or +84901234567)");
        }
    }

    public static String normalizePhoneVN(String phone) {
        if (isBlank(phone)) return null;
        String cleaned = phone.trim().replaceAll("[\\s-.]", "");
        if (cleaned.startsWith("+84")) {
            cleaned = "0" + cleaned.substring(3);
        }
        return isValidPhoneVN(cleaned) ? cleaned : null;
    }

    // Email Validations
    public static boolean isValidEmail(String email) {
        if (isBlank(email)) return false;
        return EMAIL_PATTERN.matcher(email.trim().toLowerCase()).matches();
    }

    public static void requireValidEmail(String email, String fieldName) {
        if (isNotBlank(email) && !isValidEmail(email)) {
            throw BadRequestException.invalidField(fieldName, "must be a valid email address");
        }
    }

    public static String normalizeEmail(String email) {
        return isBlank(email) ? null : email.trim().toLowerCase();
    }

    // Username Validations
    public static boolean isValidUsername(String username) {
        if (isBlank(username)) return false;
        return USERNAME_PATTERN.matcher(username.trim()).matches();
    }

    public static void requireValidUsername(String username, String fieldName) {
        if (!isValidUsername(username)) {
            throw BadRequestException.invalidField(fieldName,
                    "must be 3-50 characters, containing only letters, numbers, and underscores");
        }
    }

    // Password Validations
    public static boolean isValidPassword(String password) {
        if (isBlank(password)) return false;
        if (password.length() < AppConstants.PASSWORD_MIN_LENGTH ||
            password.length() > AppConstants.PASSWORD_MAX_LENGTH) {
            return false;
        }
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasSpecial = password.chars().anyMatch(ch -> "!@#$%^&*()_+-=[]{}|;:,.<>?".indexOf(ch) >= 0);
        return hasUpper && hasLower && hasDigit && hasSpecial;
    }

    public static void requireValidPassword(String password, String fieldName) {
        if (!isValidPassword(password)) {
            throw BadRequestException.invalidField(fieldName,
                    "must be 8-100 characters with at least one uppercase, lowercase, digit, and special character");
        }
    }

    // Date Validations
    public static boolean isFutureDate(LocalDate date) {
        return date != null && date.isAfter(LocalDate.now());
    }

    public static boolean isPastDate(LocalDate date) {
        return date != null && date.isBefore(LocalDate.now());
    }

    public static boolean isTodayOrFuture(LocalDate date) {
        return date != null && !date.isBefore(LocalDate.now());
    }

    public static boolean isValidDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) return false;
        return !startDate.isAfter(endDate);
    }

    public static void requireFutureDate(LocalDate date, String fieldName) {
        if (date != null && !isFutureDate(date)) {
            throw BadRequestException.dateInPast(fieldName);
        }
    }

    public static void requireValidDateRange(LocalDate startDate, LocalDate endDate) {
        if (!isValidDateRange(startDate, endDate)) {
            throw BadRequestException.invalidDateRange();
        }
    }

    public static boolean isWithinDays(LocalDate date, int days) {
        if (date == null) return false;
        LocalDate maxDate = LocalDate.now().plusDays(days);
        return !date.isAfter(maxDate);
    }

    // Number Validations
    public static boolean isPositive(Number number) {
        return number != null && number.doubleValue() > 0;
    }

    public static boolean isNonNegative(Number number) {
        return number != null && number.doubleValue() >= 0;
    }

    public static boolean isInRange(Number number, double min, double max) {
        if (number == null) return false;
        double value = number.doubleValue();
        return value >= min && value <= max;
    }

    public static void requirePositive(Number number, String fieldName) {
        if (!isPositive(number)) {
            throw BadRequestException.invalidField(fieldName, "must be a positive number");
        }
    }

    public static void requireInRange(Number number, String fieldName, double min, double max) {
        if (!isInRange(number, min, max)) {
            throw BadRequestException.invalidField(fieldName,
                    String.format("must be between %.2f and %.2f", min, max));
        }
    }

    // Collection Validations
    public static boolean isEmpty(Collection<?> collection) {
        return collection == null || collection.isEmpty();
    }

    public static boolean isNotEmpty(Collection<?> collection) {
        return collection != null && !collection.isEmpty();
    }

    public static boolean isEmpty(Map<?, ?> map) {
        return map == null || map.isEmpty();
    }

    public static void requireNotEmpty(Collection<?> collection, String fieldName) {
        if (isEmpty(collection)) {
            throw BadRequestException.invalidField(fieldName, "must not be empty");
        }
    }

    // File Validations
    public static boolean isSafeFilename(String filename) {
        if (isBlank(filename)) return false;
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return false;
        }
        return SAFE_FILENAME_PATTERN.matcher(filename).matches();
    }

    public static String getFileExtension(String filename) {
        if (isBlank(filename)) return "";
        int lastDot = filename.lastIndexOf('.');
        return lastDot > 0 ? filename.substring(lastDot + 1).toLowerCase() : "";
    }

    public static boolean isAllowedExtension(String filename, String[] allowedExtensions) {
        String ext = getFileExtension(filename);
        if (ext.isEmpty()) return false;
        for (String allowed : allowedExtensions) {
            if (ext.equalsIgnoreCase(allowed)) return true;
        }
        return false;
    }

    // Object Validations
    public static void requireNotNull(Object object, String fieldName) {
        if (object == null) {
            throw BadRequestException.missingField(fieldName);
        }
    }
}
