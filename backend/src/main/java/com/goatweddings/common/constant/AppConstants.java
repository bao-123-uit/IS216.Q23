package com.goatweddings.common.constant;

/**
 * Application-wide constants for GoatWeddings.
 * Contains all constant values used across the application.
 */
public final class AppConstants {

    private AppConstants() {
        throw new IllegalStateException("Constants class - cannot be instantiated");
    }

    // ==================== API Constants ====================

    public static final String API_BASE_PATH = "/api";
    public static final String API_VERSION = "v1";
    public static final String API_V1_PATH = API_BASE_PATH + "/" + API_VERSION;

    // ==================== Pagination Defaults ====================

    public static final String DEFAULT_PAGE_NUMBER = "0";
    public static final String DEFAULT_PAGE_SIZE = "10";
    public static final int MAX_PAGE_SIZE = 100;
    public static final String DEFAULT_SORT_BY = "id";
    public static final String DEFAULT_SORT_DIRECTION = "asc";

    // ==================== JWT Constants ====================

    public static final String JWT_HEADER = "Authorization";
    public static final String JWT_PREFIX = "Bearer ";
    public static final String JWT_CLAIM_ROLES = "roles";
    public static final String JWT_CLAIM_TENANT_ID = "tenantId";
    public static final String JWT_CLAIM_USER_ID = "userId";

    // ==================== Role Constants ====================

    public static final String ROLE_PREFIX = "ROLE_";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MANAGER = "MANAGER";
    public static final String ROLE_STAFF = "STAFF";

    // Spring Security role names (with prefix)
    public static final String AUTHORITY_ADMIN = ROLE_PREFIX + ROLE_ADMIN;
    public static final String AUTHORITY_MANAGER = ROLE_PREFIX + ROLE_MANAGER;
    public static final String AUTHORITY_STAFF = ROLE_PREFIX + ROLE_STAFF;

    // ==================== Booking Status Constants ====================

    public static final String BOOKING_STATUS_PENDING = "PENDING";
    public static final String BOOKING_STATUS_CONFIRMED = "CONFIRMED";
    public static final String BOOKING_STATUS_CANCELLED = "CANCELLED";
    public static final String BOOKING_STATUS_COMPLETED = "COMPLETED";

    // ==================== Invoice Status Constants ====================

    public static final String INVOICE_STATUS_DRAFT = "DRAFT";
    public static final String INVOICE_STATUS_PENDING = "PENDING";
    public static final String INVOICE_STATUS_PAID = "PAID";
    public static final String INVOICE_STATUS_PARTIALLY_PAID = "PARTIALLY_PAID";
    public static final String INVOICE_STATUS_OVERDUE = "OVERDUE";
    public static final String INVOICE_STATUS_CANCELLED = "CANCELLED";

    // ==================== Payment Method Constants ====================

    public static final String PAYMENT_METHOD_CASH = "CASH";
    public static final String PAYMENT_METHOD_BANK_TRANSFER = "BANK_TRANSFER";
    public static final String PAYMENT_METHOD_CREDIT_CARD = "CREDIT_CARD";
    public static final String PAYMENT_METHOD_MOMO = "MOMO";
    public static final String PAYMENT_METHOD_VNPAY = "VNPAY";

    // ==================== File Upload Constants ====================

    public static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5MB
    public static final long MAX_REQUEST_SIZE = 10 * 1024 * 1024; // 10MB
    public static final String[] ALLOWED_IMAGE_EXTENSIONS = {"jpg", "jpeg", "png", "gif"};
    public static final String[] ALLOWED_DOCUMENT_EXTENSIONS = {"pdf", "docx", "xlsx"};
    public static final String UPLOAD_DIR = "uploads";

    // ==================== Date/Time Format Constants ====================

    public static final String DATE_FORMAT = "yyyy-MM-dd";
    public static final String TIME_FORMAT = "HH:mm:ss";
    public static final String DATETIME_FORMAT = "yyyy-MM-dd HH:mm:ss";
    public static final String DATETIME_ISO_FORMAT = "yyyy-MM-dd'T'HH:mm:ss";
    public static final String TIMEZONE_DEFAULT = "Asia/Ho_Chi_Minh";

    // ==================== Validation Constants ====================

    public static final int USERNAME_MIN_LENGTH = 3;
    public static final int USERNAME_MAX_LENGTH = 50;
    public static final int PASSWORD_MIN_LENGTH = 8;
    public static final int PASSWORD_MAX_LENGTH = 100;
    public static final int NAME_MAX_LENGTH = 100;
    public static final int PHONE_MAX_LENGTH = 15;
    public static final int EMAIL_MAX_LENGTH = 100;
    public static final int ADDRESS_MAX_LENGTH = 500;
    public static final int DESCRIPTION_MAX_LENGTH = 2000;

    // ==================== Security Constants ====================

    public static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    public static final long ACCOUNT_LOCK_DURATION_MINUTES = 30;
    public static final int BCRYPT_STRENGTH = 12;

    // ==================== Wedding Hall Constants ====================

    public static final int MIN_HALL_CAPACITY = 10;
    public static final int MAX_HALL_CAPACITY = 2000;
    public static final int MIN_TABLE_COUNT = 1;
    public static final int MAX_TABLE_COUNT = 200;

    // ==================== Business Rules Constants ====================

    public static final double DEPOSIT_PERCENTAGE = 0.3; // 30% deposit required
    public static final double LATE_PAYMENT_PENALTY_PERCENTAGE = 0.05; // 5% penalty
    public static final int BOOKING_CANCELLATION_DAYS_BEFORE = 7; // Minimum days before event to cancel
    public static final int INVOICE_DUE_DAYS = 30; // Days until invoice is due

    // ==================== Cache Constants ====================

    public static final String CACHE_HALLS = "halls";
    public static final String CACHE_TENANTS = "tenants";
    public static final String CACHE_USERS = "users";
    public static final long CACHE_TTL_SECONDS = 3600; // 1 hour

    // ==================== Audit Constants ====================

    public static final String AUDIT_ACTION_CREATE = "CREATE";
    public static final String AUDIT_ACTION_UPDATE = "UPDATE";
    public static final String AUDIT_ACTION_DELETE = "DELETE";
    public static final String AUDIT_ACTION_LOGIN = "LOGIN";
    public static final String AUDIT_ACTION_LOGOUT = "LOGOUT";

    // ==================== Error Codes ====================

    public static final String ERROR_CODE_VALIDATION = "VALIDATION_ERROR";
    public static final String ERROR_CODE_NOT_FOUND = "RESOURCE_NOT_FOUND";
    public static final String ERROR_CODE_UNAUTHORIZED = "UNAUTHORIZED";
    public static final String ERROR_CODE_FORBIDDEN = "FORBIDDEN";
    public static final String ERROR_CODE_CONFLICT = "CONFLICT";
    public static final String ERROR_CODE_INTERNAL = "INTERNAL_ERROR";

    // ==================== Regex Patterns ====================

    public static final String REGEX_PHONE_VN = "^(0|\\+84)(3|5|7|8|9)[0-9]{8}$";
    public static final String REGEX_EMAIL = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$";
    public static final String REGEX_USERNAME = "^[a-zA-Z0-9_]{3,50}$";
    public static final String REGEX_SAFE_FILENAME = "^[a-zA-Z0-9_.-]+$";
}
