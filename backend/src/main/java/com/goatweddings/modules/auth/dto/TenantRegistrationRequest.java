package com.goatweddings.modules.auth.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * Request DTO for registering a new tenant (wedding venue company)
 * along with its first ADMIN user in a single atomic transaction.
 *
 * <p>Two logical sections:</p>
 * <ol>
 *   <li>Company information — creates a new {@code sys_tenants} record.</li>
 *   <li>Admin account — creates the first {@code sys_users} record with role ADMIN.</li>
 * </ol>
 */
@Data
public class TenantRegistrationRequest {

    // ── Section 1: Company information ───────────────────────────────────────

    /**
     * Display name of the wedding venue / catering company.
     * Must be unique across all tenants.
     */
    @NotBlank(message = "Tên công ty không được để trống")
    @Size(max = 255, message = "Tên công ty không được vượt quá 255 ký tự")
    private String tenantName;

    /** Business address (optional but recommended). */
    @Size(max = 500, message = "Địa chỉ không được vượt quá 500 ký tự")
    private String tenantAddress;

    /** Contact phone number of the company. */
    @Size(max = 20, message = "Số điện thoại không được vượt quá 20 ký tự")
    private String tenantPhone;

    // ── Section 2: Admin account ──────────────────────────────────────────────

    /** Full name of the administrator. */
    @NotBlank(message = "Họ và tên không được để trống")
    @Size(max = 255, message = "Họ và tên không được vượt quá 255 ký tự")
    private String adminFullName;

    /**
     * Username for the admin account.
     * Must be 3–50 alphanumeric characters (underscores allowed).
     */
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Size(min = 3, max = 50, message = "Tên đăng nhập phải từ 3–50 ký tự")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,50}$",
             message = "Tên đăng nhập chỉ chứa chữ cái, số và dấu gạch dưới")
    private String adminUsername;

    /** Email address for the admin account. */
    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    @Size(max = 255, message = "Email không được vượt quá 255 ký tự")
    private String adminEmail;

    /** Plain-text password — will be BCrypt-hashed before storage. */
    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 8, max = 100, message = "Mật khẩu phải từ 8–100 ký tự")
    private String adminPassword;

    /** Must match {@link #adminPassword}. Validated in service layer. */
    @NotBlank(message = "Xác nhận mật khẩu không được để trống")
    private String adminConfirmPassword;
}
