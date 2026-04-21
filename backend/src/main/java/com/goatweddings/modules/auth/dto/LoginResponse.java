package com.goatweddings.modules.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Response DTO for successful login.
 *
 * <p>Contains JWT tokens and basic user information.</p>
 *
 * <p>Example JSON response:</p>
 * <pre>
 * {
 *   "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
 *   "refreshToken": "eyJhbGciOiJIUzUxMiJ9...",
 *   "tokenType": "Bearer",
 *   "expiresIn": 86400,
 *   "userInfo": {
 *     "id": "550e8400-e29b-41d4-a716-446655440000",
 *     "username": "admin",
 *     "email": "admin@goatweddings.vn",
 *     "fullName": "System Administrator",
 *     "role": "ADMIN",
 *     "tenantId": "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
 *     "tenantName": "GoatWeddings Restaurant"
 *   }
 * }
 * </pre>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LoginResponse {

    /**
     * JWT access token for API authentication.
     * Include in Authorization header: "Bearer {accessToken}"
     */
    private String accessToken;

    /**
     * JWT refresh token for obtaining new access tokens.
     * Use when access token expires.
     */
    private String refreshToken;

    /**
     * Token type (always "Bearer").
     */
    @Builder.Default
    private String tokenType = "Bearer";

    /**
     * Access token expiration time in seconds.
     */
    private Long expiresIn;

    /**
     * Refresh token expiration time in seconds.
     */
    private Long refreshExpiresIn;

    /**
     * Basic user information.
     */
    private UserInfo user;

    // ==================== Nested UserInfo Class ====================

    /**
     * Basic user information included in login response.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class UserInfo {

        /**
         * User's unique identifier.
         */
        private UUID id;

        /**
         * User's username.
         */
        private String username;

        /**
         * User's email address.
         */
        private String email;

        /**
         * User's full name for display.
         */
        private String fullName;

        /**
         * User's role (ADMIN, MANAGER, STAFF).
         */
        private String role;

        /**
         * User's tenant ID.
         */
        private UUID tenantId;

        /**
         * User's tenant name for display.
         */
        private String tenantName;

        /**
         * User's tenant code.
         */
        private String tenantCode;
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a LoginResponse with tokens and user info.
     *
     * @param accessToken  the JWT access token
     * @param refreshToken the JWT refresh token
     * @param expiresIn    access token expiration in seconds
     * @param userInfo     the user information
     * @return LoginResponse instance
     */
    public static LoginResponse of(String accessToken, String refreshToken,
                                   Long expiresIn, UserInfo userInfo) {
        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .user(userInfo)
                .build();
    }

    /**
     * Creates a LoginResponse with all token details.
     *
     * @param accessToken      the JWT access token
     * @param refreshToken     the JWT refresh token
     * @param expiresIn        access token expiration in seconds
     * @param refreshExpiresIn refresh token expiration in seconds
     * @param userInfo         the user information
     * @return LoginResponse instance
     */
    public static LoginResponse of(String accessToken, String refreshToken,
                                   Long expiresIn, Long refreshExpiresIn, UserInfo userInfo) {
        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .refreshExpiresIn(refreshExpiresIn)
                .user(userInfo)
                .build();
    }
}
