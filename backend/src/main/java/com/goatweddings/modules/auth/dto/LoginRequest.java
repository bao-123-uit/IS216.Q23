package com.goatweddings.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for user login.
 *
 * <p>Supports login via username or email - the backend will check both.</p>
 *
 * <p>Example JSON request:</p>
 * <pre>
 * {
 *   "username": "admin",
 *   "password": "Admin@123"
 * }
 * </pre>
 *
 * <p>Or with email:</p>
 * <pre>
 * {
 *   "username": "admin@goatweddings.vn",
 *   "password": "Admin@123"
 * }
 * </pre>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {

    /**
     * Username or email address for authentication.
     * Can be either the username or the email - backend will check both.
     */
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Size(max = 255, message = "Tên đăng nhập không được vượt quá 255 ký tự")
    private String username;

    /**
     * User's password in plain text.
     * Will be validated against BCrypt hash stored in database.
     */
    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 6, max = 100, message = "Mật khẩu phải từ 6-100 ký tự")
    private String password;
}
