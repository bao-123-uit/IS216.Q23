package com.goatweddings.modules.system.tenant.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for creating or updating a Tenant.
 *
 * <p>Used for tenant registration and profile updates.</p>
 *
 * <p>Example JSON request for creating a tenant:</p>
 * <pre>
 * {
 *   "code": "GOATWEDDING01",
 *   "name": "Nhà hàng Tiệc cưới GoatWeddings",
 *   "address": "123 Nguyễn Văn Linh, Quận 7, TP.HCM",
 *   "phone": "0901234567",
 *   "email": "contact@goatweddings.vn"
 * }
 * </pre>
 *
 * @see com.goatweddings.modules.system.tenant.entity.Tenant
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantRequest {

    /**
     * Unique tenant code.
     * Used for identification and URL subdomain.
     * Must be alphanumeric with underscores, max 50 chars.
     *
     * <p>Only required for create operations.</p>
     * <p>Example: "GOATWEDDING01", "WEDDING_PALACE"</p>
     */
    @Size(max = 50, message = "Mã tenant không được vượt quá 50 ký tự")
    @Pattern(
            regexp = "^[A-Z0-9_]+$",
            message = "Mã tenant chỉ chứa chữ in hoa, số và dấu gạch dưới"
    )
    private String code;

    /**
     * Display name of the tenant/organization.
     * Vietnamese: Tên nhà hàng tiệc cưới
     *
     * <p>Required field for both create and update.</p>
     */
    @NotBlank(message = "Tên nhà hàng không được để trống")
    @Size(max = 255, message = "Tên nhà hàng không được vượt quá 255 ký tự")
    private String name;

    /**
     * Business address.
     * Vietnamese: Địa chỉ
     *
     * <p>Optional field. Can be null or empty.</p>
     */
    @Size(max = 1000, message = "Địa chỉ không được vượt quá 1000 ký tự")
    private String address;

    /**
     * Contact phone number.
     * Vietnamese: Số điện thoại
     *
     * <p>Format: 9-15 digits, optional + prefix</p>
     * <p>Examples: "0901234567", "+84901234567"</p>
     */
    @Size(max = 20, message = "Số điện thoại không được vượt quá 20 ký tự")
    @Pattern(
            regexp = "^$|^\\+?[0-9]{9,15}$",
            message = "Số điện thoại không hợp lệ (9-15 chữ số, có thể bắt đầu bằng +)"
    )
    private String phone;

    /**
     * Contact email address.
     * Vietnamese: Email liên hệ
     *
     * <p>Must be a valid email format if provided.</p>
     */
    @Email(message = "Email không hợp lệ")
    @Size(max = 255, message = "Email không được vượt quá 255 ký tự")
    private String email;

    /**
     * Logo file path or URL.
     * Vietnamese: Đường dẫn logo
     *
     * <p>Optional. Usually set via separate file upload endpoint.</p>
     */
    @Size(max = 500, message = "Đường dẫn logo không được vượt quá 500 ký tự")
    private String logoPath;

    /**
     * Whether the tenant is active.
     * Defaults to true if not specified.
     *
     * <p>Only ADMIN can set this field.</p>
     */
    private Boolean isActive;

    // ==================== Static Factory Methods ====================

    /**
     * Creates a minimal request for creating a new tenant.
     *
     * @param code the unique tenant code
     * @param name the tenant display name
     * @return TenantRequest with required fields
     */
    public static TenantRequest create(String code, String name) {
        return TenantRequest.builder()
                .code(code)
                .name(name)
                .isActive(true)
                .build();
    }

    /**
     * Creates a request with full contact information.
     *
     * @param code    the unique tenant code
     * @param name    the tenant display name
     * @param address the business address
     * @param phone   the contact phone
     * @param email   the contact email
     * @return TenantRequest with all fields
     */
    public static TenantRequest create(String code, String name, String address,
                                       String phone, String email) {
        return TenantRequest.builder()
                .code(code)
                .name(name)
                .address(address)
                .phone(phone)
                .email(email)
                .isActive(true)
                .build();
    }

    /**
     * Creates a request for updating tenant info (without code).
     *
     * @param name    the tenant display name
     * @param address the business address
     * @param phone   the contact phone
     * @param email   the contact email
     * @return TenantRequest for update
     */
    public static TenantRequest update(String name, String address,
                                       String phone, String email) {
        return TenantRequest.builder()
                .name(name)
                .address(address)
                .phone(phone)
                .email(email)
                .build();
    }

    // ==================== Utility Methods ====================

    /**
     * Normalizes the code to uppercase.
     * Should be called before saving.
     *
     * @return this instance for chaining
     */
    public TenantRequest normalizeCode() {
        if (code != null) {
            code = code.toUpperCase().replaceAll("[^A-Z0-9_]", "_");
        }
        return this;
    }

    /**
     * Trims all string fields.
     *
     * @return this instance for chaining
     */
    public TenantRequest trimFields() {
        if (code != null) code = code.trim();
        if (name != null) name = name.trim();
        if (address != null) address = address.trim();
        if (phone != null) phone = phone.trim().replaceAll("\\s+", "");
        if (email != null) email = email.trim().toLowerCase();
        return this;
    }

    /**
     * Checks if this is a valid create request.
     * Code is required for create operations.
     *
     * @return true if valid for create
     */
    public boolean isValidForCreate() {
        return code != null && !code.isBlank()
                && name != null && !name.isBlank();
    }

    /**
     * Checks if this is a valid update request.
     * Name is required for update operations.
     *
     * @return true if valid for update
     */
    public boolean isValidForUpdate() {
        return name != null && !name.isBlank();
    }

    /**
     * Checks if any contact information is provided.
     *
     * @return true if address, phone, or email is present
     */
    public boolean hasContactInfo() {
        return (address != null && !address.isBlank())
                || (phone != null && !phone.isBlank())
                || (email != null && !email.isBlank());
    }
}
