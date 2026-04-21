package com.goatweddings.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for refreshing access token.
 *
 * <p>Used when the access token has expired but the refresh token is still valid.</p>
 *
 * <p>Example JSON request:</p>
 * <pre>
 * {
 *   "refreshToken": "eyJhbGciOiJIUzUxMiJ9..."
 * }
 * </pre>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefreshTokenRequest {

    /**
     * The refresh token obtained from login response.
     * Must be a valid, non-expired refresh token.
     */
    @NotBlank(message = "Refresh token không được để trống")
    private String refreshToken;
}
