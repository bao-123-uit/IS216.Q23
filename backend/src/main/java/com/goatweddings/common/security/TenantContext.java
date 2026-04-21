package com.goatweddings.common.security;

import lombok.extern.slf4j.Slf4j;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Thread-local storage for tenant context in multi-tenant architecture.
 * Stores the current tenant ID for the duration of a request.
 *
 * <p>This class supports UUID-based tenant IDs as used in the database schema.</p>
 *
 * <p>Usage pattern:</p>
 * <pre>
 * try {
 *     TenantContext.setCurrentTenant(tenantId);
 *     // ... perform tenant-scoped operations
 * } finally {
 *     TenantContext.clear();
 * }
 * </pre>
 *
 * <p>This class is typically used by:</p>
 * <ul>
 *   <li>JwtAuthenticationFilter - sets tenant from JWT token</li>
 *   <li>Repository queries - filters data by tenant</li>
 *   <li>Service layer - validates tenant access</li>
 * </ul>
 *
 * <p>Security: All service layer operations should validate tenant access
 * using TenantContext to ensure multi-tenant data isolation.</p>
 */
@Slf4j
public final class TenantContext {

    /**
     * Thread-local storage for UUID tenant ID (primary).
     */
    private static final ThreadLocal<UUID> CURRENT_TENANT_UUID = new ThreadLocal<>();

    /**
     * Thread-local storage for Long tenant ID (legacy support).
     */
    private static final ThreadLocal<Long> CURRENT_TENANT_LONG = new ThreadLocal<>();

    /**
     * Thread-local storage for tenant code.
     */
    private static final ThreadLocal<String> CURRENT_TENANT_CODE = new ThreadLocal<>();

    private TenantContext() {
        throw new IllegalStateException("Utility class - cannot be instantiated");
    }

    // ==================== UUID Tenant ID Operations (Primary) ====================

    /**
     * Sets the current tenant ID (UUID) for this thread.
     *
     * @param tenantId the tenant UUID
     */
    public static void setCurrentTenantUUID(UUID tenantId) {
        log.debug("Setting tenant context (UUID): {}", tenantId);
        CURRENT_TENANT_UUID.set(tenantId);
    }

    /**
     * Gets the current tenant ID as UUID.
     *
     * @return the tenant UUID or null if not set
     */
    public static UUID getCurrentTenantUUID() {
        return CURRENT_TENANT_UUID.get();
    }

    /**
     * Gets the current tenant ID as UUID, throwing exception if not set.
     *
     * @return the tenant UUID
     * @throws IllegalStateException if tenant context is not set
     */
    public static UUID requireCurrentTenantUUID() {
        UUID tenantId = CURRENT_TENANT_UUID.get();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context (UUID) is not set");
        }
        return tenantId;
    }

    /**
     * Checks if UUID tenant context is set.
     *
     * @return true if tenant UUID is present
     */
    public static boolean hasTenantUUID() {
        return CURRENT_TENANT_UUID.get() != null;
    }

    // ==================== Long Tenant ID Operations (Legacy) ====================

    /**
     * Sets the current tenant ID (Long) for this thread.
     * This is kept for backward compatibility.
     *
     * @param tenantId the tenant ID (Long)
     */
    public static void setCurrentTenant(Long tenantId) {
        log.debug("Setting tenant context (Long): {}", tenantId);
        CURRENT_TENANT_LONG.set(tenantId);
    }

    /**
     * Gets the current tenant ID as Long.
     * This is kept for backward compatibility.
     *
     * @return the tenant ID or null if not set
     */
    public static Long getCurrentTenant() {
        return CURRENT_TENANT_LONG.get();
    }

    /**
     * Gets the current tenant ID as Long, throwing exception if not set.
     * This is kept for backward compatibility.
     *
     * @return the tenant ID
     * @throws IllegalStateException if tenant context is not set
     */
    public static Long requireCurrentTenant() {
        Long tenantId = CURRENT_TENANT_LONG.get();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context (Long) is not set");
        }
        return tenantId;
    }

    /**
     * Checks if Long tenant context is set.
     *
     * @return true if tenant ID is present
     */
    public static boolean hasTenant() {
        return CURRENT_TENANT_LONG.get() != null;
    }

    // ==================== Tenant Code Operations ====================

    /**
     * Sets the current tenant code for this thread.
     * Tenant code is a human-readable identifier (e.g., "WEDDING_HCM").
     *
     * @param tenantCode the tenant code
     */
    public static void setCurrentTenantCode(String tenantCode) {
        log.debug("Setting tenant code: {}", tenantCode);
        CURRENT_TENANT_CODE.set(tenantCode);
    }

    /**
     * Gets the current tenant code.
     *
     * @return the tenant code or null if not set
     */
    public static String getCurrentTenantCode() {
        return CURRENT_TENANT_CODE.get();
    }

    // ==================== Context Management ====================

    /**
     * Sets both UUID and Long tenant IDs along with code.
     *
     * @param tenantUUID the tenant UUID
     * @param tenantCode the tenant code
     */
    public static void setTenant(UUID tenantUUID, String tenantCode) {
        setCurrentTenantUUID(tenantUUID);
        setCurrentTenantCode(tenantCode);
    }

    /**
     * Sets tenant context with Long ID (legacy).
     *
     * @param tenantId   the tenant ID (Long)
     * @param tenantCode the tenant code
     */
    public static void setTenant(Long tenantId, String tenantCode) {
        setCurrentTenant(tenantId);
        setCurrentTenantCode(tenantCode);
    }

    /**
     * Clears the tenant context for this thread.
     * Should be called in a finally block to prevent memory leaks.
     */
    public static void clear() {
        log.debug("Clearing tenant context");
        CURRENT_TENANT_UUID.remove();
        CURRENT_TENANT_LONG.remove();
        CURRENT_TENANT_CODE.remove();
    }

    // ==================== Utility Methods ====================

    /**
     * Executes a runnable within a specific tenant context (UUID).
     * Automatically clears the context after execution.
     *
     * @param tenantId the tenant UUID to use
     * @param runnable the code to execute
     */
    public static void executeWithTenant(UUID tenantId, Runnable runnable) {
        UUID previousTenant = getCurrentTenantUUID();
        try {
            setCurrentTenantUUID(tenantId);
            runnable.run();
        } finally {
            if (previousTenant != null) {
                setCurrentTenantUUID(previousTenant);
            } else {
                CURRENT_TENANT_UUID.remove();
            }
        }
    }

    /**
     * Executes a supplier within a specific tenant context (UUID).
     * Automatically clears the context after execution.
     *
     * @param tenantId the tenant UUID to use
     * @param supplier the code to execute
     * @param <T>      the return type
     * @return the result of the supplier
     */
    public static <T> T executeWithTenant(UUID tenantId, Supplier<T> supplier) {
        UUID previousTenant = getCurrentTenantUUID();
        try {
            setCurrentTenantUUID(tenantId);
            return supplier.get();
        } finally {
            if (previousTenant != null) {
                setCurrentTenantUUID(previousTenant);
            } else {
                CURRENT_TENANT_UUID.remove();
            }
        }
    }

    /**
     * Executes a runnable within a specific tenant context (Long - legacy).
     * Automatically clears the context after execution.
     *
     * @param tenantId the tenant ID (Long) to use
     * @param runnable the code to execute
     */
    public static void executeWithTenant(Long tenantId, Runnable runnable) {
        Long previousTenant = getCurrentTenant();
        try {
            setCurrentTenant(tenantId);
            runnable.run();
        } finally {
            if (previousTenant != null) {
                setCurrentTenant(previousTenant);
            } else {
                CURRENT_TENANT_LONG.remove();
            }
        }
    }

    /**
     * Executes a supplier within a specific tenant context (Long - legacy).
     * Automatically clears the context after execution.
     *
     * @param tenantId the tenant ID (Long) to use
     * @param supplier the code to execute
     * @param <T>      the return type
     * @return the result of the supplier
     */
    public static <T> T executeWithTenant(Long tenantId, Supplier<T> supplier) {
        Long previousTenant = getCurrentTenant();
        try {
            setCurrentTenant(tenantId);
            return supplier.get();
        } finally {
            if (previousTenant != null) {
                setCurrentTenant(previousTenant);
            } else {
                CURRENT_TENANT_LONG.remove();
            }
        }
    }

    /**
     * Validates that the given tenant UUID matches the current context.
     *
     * @param tenantId the tenant UUID to validate
     * @return true if matches current tenant
     */
    public static boolean isCurrentTenant(UUID tenantId) {
        UUID current = getCurrentTenantUUID();
        return current != null && current.equals(tenantId);
    }

    /**
     * Validates that the given tenant ID (Long) matches the current context.
     *
     * @param tenantId the tenant ID to validate
     * @return true if matches current tenant
     */
    public static boolean isCurrentTenant(Long tenantId) {
        Long current = getCurrentTenant();
        return current != null && current.equals(tenantId);
    }

    /**
     * Gets a string representation of current tenant context.
     * Useful for logging and debugging.
     *
     * @return context description
     */
    public static String getContextInfo() {
        UUID tenantUUID = getCurrentTenantUUID();
        Long tenantLong = getCurrentTenant();
        String tenantCode = getCurrentTenantCode();

        StringBuilder sb = new StringBuilder("TenantContext[");

        if (tenantUUID != null) {
            sb.append("uuid=").append(tenantUUID);
        } else if (tenantLong != null) {
            sb.append("id=").append(tenantLong);
        } else {
            sb.append("not set");
        }

        if (tenantCode != null) {
            sb.append(", code=").append(tenantCode);
        }

        sb.append("]");
        return sb.toString();
    }
}
