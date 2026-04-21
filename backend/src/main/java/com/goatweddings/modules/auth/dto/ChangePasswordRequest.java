package com.goatweddings.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for changing user password.
 *
 * <p>Requires the current password for verification before allowing change.</p>
 *
 * <p>Password requirements:</p>
 * <ul>
 *   <li>Minimum 8 characters</li>
 *   <li>At least one uppercase letter</li>
 *   <li>At least one lowercase letter</li>
 *   <li>At least one digit</li>
 *   <li>At least one special character (@$!%*?&amp;)</li>
 * </ul>
 *
 * <p>Example JSON request:</p>
 * <pre>
 * {
 *   "oldPassword": "OldPass@123",
 *   "newPassword": "NewPass@456"
 * }
 * </pre>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequest {

    /**
     * Current password for verification.
     */
    @NotBlank(message = "Mật khẩu hiện tại không được để trống")
    private String oldPassword;

    /**
     * New password to set.
     * Must meet password strength requirements.
     */
    @NotBlank(message = "Mật khẩu mới không được để trống")
    @Size(min = 8, max = 100, message = "Mật khẩu mới phải từ 8-100 ký tự")
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$",
            message = "Mật khẩu phải chứa ít nhất 1 chữ hoa, 1 chữ thường, 1 số và 1 ký tự đặc biệt (@$!%*?&)"
    )
    private String newPassword;

    /**
     * Confirms the new password (optional, for UI validation).
     * Should match newPassword.
     */
    private String confirmPassword;

    /**
     * Validates that newPassword and confirmPassword match.
     *
     * @return true if passwords match or confirmPassword is null
     */
    public boolean isPasswordConfirmed() {
        if (confirmPassword == null) {
            return true;
        }
        return newPassword != null && newPassword.equals(confirmPassword);
    }

    /**
     * Validates that new password is different from old password.
     *
     * @return true if passwords are different
     */
    public boolean isNewPasswordDifferent() {
        if (oldPassword == null || newPassword == null) {
            return true;
        }
        return !oldPassword.equals(newPassword);
    }
}
