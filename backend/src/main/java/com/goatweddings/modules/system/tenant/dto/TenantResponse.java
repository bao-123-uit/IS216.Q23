package com.goatweddings.modules.system.tenant.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Response DTO for Tenant entity.
 *
 * <p>Used for returning tenant information in API responses.
 * Supports CRUD operations and various query results.</p>
 *
 * <p>Example JSON response:</p>
 * <pre>
 * {
 *   "id": "550e8400-e29b-41d4-a716-446655440000",
 *   "code": "GOATWEDDING01",
 *   "name": "Nhà hàng Tiệc cưới GoatWeddings",
 *   "address": "123 Nguyễn Văn Linh, Quận 7, TP.HCM",
 *   "phone": "0901234567",
 *   "email": "contact@goatweddings.vn",
 *   "logoPath": "/uploads/logos/goatwedding01.png",
 *   "isActive": true,
 *   "createdAt": "2024-01-15T10:30:00+07:00",
 *   "updatedAt": "2024-01-20T14:45:00+07:00"
 * }
 * </pre>
 *
 * @see Tenant
 * @see TenantRequest
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TenantResponse {

    /**
     * Unique identifier (UUID).
     */
    private UUID id;

    /**
     * Unique tenant code.
     * Example: "GOATWEDDING01"
     */
    private String code;

    /**
     * Display name of the tenant.
     * Vietnamese: Tên nhà hàng tiệc cưới
     */
    private String name;

    /**
     * Business address.
     * Vietnamese: Địa chỉ
     */
    private String address;

    /**
     * Contact phone number.
     * Vietnamese: Số điện thoại
     */
    private String phone;

    /**
     * Contact email address.
     * Vietnamese: Email liên hệ
     */
    private String email;

    /**
     * Logo file path or URL.
     * Vietnamese: Đường dẫn logo
     */
    private String logoPath;

    /**
     * Whether the tenant is active.
     * Vietnamese: Trạng thái hoạt động
     */
    private Boolean isActive;

    /**
     * Record creation timestamp.
     */
    private OffsetDateTime createdAt;

    /**
     * Record last update timestamp.
     */
    private OffsetDateTime updatedAt;

    // ==================== Static Factory Methods (CRUD Support) ====================

    /**
     * Creates a TenantResponse from a Tenant entity.
     * Used for single entity responses (findById, findByCode, create, update).
     *
     * @param tenant the Tenant entity
     * @return TenantResponse DTO
     */
    public static TenantResponse from(Tenant tenant) {
        if (tenant == null) {
            return null;
        }

        return TenantResponse.builder()
                .id(tenant.getId())
                .code(tenant.getCode())
                .name(tenant.getName())
                .address(tenant.getAddress())
                .phone(tenant.getPhone())
                .email(tenant.getEmail())
                .logoPath(tenant.getLogoPath())
                .isActive(tenant.getIsActive())
                .createdAt(tenant.getCreatedAt())
                .updatedAt(tenant.getUpdatedAt())
                .build();
    }

    /**
     * Creates a list of TenantResponse from a list of Tenant entities.
     * Used for findAll and search operations.
     *
     * @param tenants the list of Tenant entities
     * @return list of TenantResponse DTOs
     */
    public static List<TenantResponse> from(List<Tenant> tenants) {
        if (tenants == null || tenants.isEmpty()) {
            return List.of();
        }

        return tenants.stream()
                .map(TenantResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Creates a minimal TenantResponse with only essential fields.
     * Used for dropdown lists, autocomplete, and references.
     *
     * @param tenant the Tenant entity
     * @return TenantResponse with minimal fields
     */
    public static TenantResponse minimal(Tenant tenant) {
        if (tenant == null) {
            return null;
        }

        return TenantResponse.builder()
                .id(tenant.getId())
                .code(tenant.getCode())
                .name(tenant.getName())
                .isActive(tenant.getIsActive())
                .build();
    }

    /**
     * Creates a list of minimal TenantResponses.
     *
     * @param tenants the list of Tenant entities
     * @return list of minimal TenantResponse DTOs
     */
    public static List<TenantResponse> minimalList(List<Tenant> tenants) {
        if (tenants == null || tenants.isEmpty()) {
            return List.of();
        }

        return tenants.stream()
                .map(TenantResponse::minimal)
                .collect(Collectors.toList());
    }

    /**
     * Creates a TenantResponse with contact info only.
     * Used for public-facing displays.
     *
     * @param tenant the Tenant entity
     * @return TenantResponse with contact fields
     */
    public static TenantResponse contactInfo(Tenant tenant) {
        if (tenant == null) {
            return null;
        }

        return TenantResponse.builder()
                .id(tenant.getId())
                .code(tenant.getCode())
                .name(tenant.getName())
                .address(tenant.getAddress())
                .phone(tenant.getPhone())
                .email(tenant.getEmail())
                .logoPath(tenant.getLogoPath())
                .build();
    }

    // ==================== Nested Summary Class ====================

    /**
     * Lightweight summary DTO for tenant references.
     * Used when embedding tenant info in other responses.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Summary {

        private UUID id;
        private String code;
        private String name;
        private Boolean isActive;

        /**
         * Creates a Summary from a Tenant entity.
         *
         * @param tenant the Tenant entity
         * @return Summary DTO
         */
        public static Summary from(Tenant tenant) {
            if (tenant == null) {
                return null;
            }

            return Summary.builder()
                    .id(tenant.getId())
                    .code(tenant.getCode())
                    .name(tenant.getName())
                    .isActive(tenant.getIsActive())
                    .build();
        }

        /**
         * Creates a list of Summaries from Tenant entities.
         *
         * @param tenants the list of Tenant entities
         * @return list of Summary DTOs
         */
        public static List<Summary> from(List<Tenant> tenants) {
            if (tenants == null || tenants.isEmpty()) {
                return List.of();
            }

            return tenants.stream()
                    .map(Summary::from)
                    .collect(Collectors.toList());
        }

        /**
         * Gets formatted display name.
         *
         * @return "name (code)" format
         */
        public String getDisplayName() {
            return name + " (" + code + ")";
        }
    }

    // ==================== Utility Methods ====================

    /**
     * Gets formatted display name with code.
     *
     * @return "name (code)" format
     */
    public String getDisplayName() {
        return name + " (" + code + ")";
    }

    /**
     * Checks if tenant is active.
     *
     * @return true if active
     */
    public boolean isActive() {
        return Boolean.TRUE.equals(isActive);
    }

    /**
     * Checks if tenant has contact information.
     *
     * @return true if any contact info present
     */
    public boolean hasContactInfo() {
        return (address != null && !address.isBlank())
                || (phone != null && !phone.isBlank())
                || (email != null && !email.isBlank());
    }

    /**
     * Checks if tenant has a logo.
     *
     * @return true if logoPath is set
     */
    public boolean hasLogo() {
        return logoPath != null && !logoPath.isBlank();
    }

    /**
     * Converts this response to a Summary.
     *
     * @return Summary DTO
     */
    public Summary toSummary() {
        return Summary.builder()
                .id(id)
                .code(code)
                .name(name)
                .isActive(isActive)
                .build();
    }
}
