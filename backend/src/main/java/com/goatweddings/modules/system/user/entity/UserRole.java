package com.goatweddings.modules.system.user.entity;

/**
 * Enum representing user roles in the system.
 * Maps to PostgreSQL ENUM type: user_role_enum
 *
 * <p>Role hierarchy (highest to lowest privileges):</p>
 * <ol>
 *   <li>ADMIN - Full system access, user management, settings</li>
 *   <li>MANAGER - Bookings, invoices, reports, catalog management</li>
 *   <li>STAFF - Create/view bookings, create invoices</li>
 * </ol>
 *
 * @see User
 */
public enum UserRole {

    /**
     * Administrator role with full system access.
     * Permissions:
     * <ul>
     *   <li>User management (create, edit, delete users)</li>
     *   <li>System settings configuration (QD6)</li>
     *   <li>All MANAGER and STAFF permissions</li>
     * </ul>
     */
    ADMIN,

    /**
     * Manager role with operational access.
     * Permissions:
     * <ul>
     *   <li>Manage bookings (create, edit, approve, cancel)</li>
     *   <li>Manage invoices and payments</li>
     *   <li>View and generate reports (BM5)</li>
     *   <li>Manage catalog (halls, foods, services)</li>
     *   <li>All STAFF permissions</li>
     * </ul>
     */
    MANAGER,

    /**
     * Staff role with basic operational access.
     * Permissions:
     * <ul>
     *   <li>Create and view bookings (BM2)</li>
     *   <li>Search bookings (BM3)</li>
     *   <li>Create invoices (BM4)</li>
     *   <li>View catalog items</li>
     * </ul>
     */
    STAFF;

    /**
     * Checks if this role has admin privileges.
     *
     * @return true if this is ADMIN role
     */
    public boolean isAdmin() {
        return this == ADMIN;
    }

    /**
     * Checks if this role has manager-level privileges or higher.
     *
     * @return true if this is ADMIN or MANAGER role
     */
    public boolean isManagerOrHigher() {
        return this == ADMIN || this == MANAGER;
    }

    /**
     * Checks if this role has at least staff-level privileges.
     *
     * @return true for all roles (ADMIN, MANAGER, STAFF)
     */
    public boolean isStaffOrHigher() {
        return true;
    }

    /**
     * Gets the Spring Security role name with ROLE_ prefix.
     *
     * @return role name prefixed with "ROLE_"
     */
    public String toSpringSecurityRole() {
        return "ROLE_" + this.name();
    }
}
