package com.goatweddings.modules.catalog.service.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request DTO for creating or updating a WeddingService.
 * Used in POST/PUT endpoints for service management (QD2).
 *
 * <p>Maximum 20 services per tenant (QD2).</p>
 *
 * @see com.goatweddings.modules.catalog.service.entity.WeddingService
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WeddingServiceRequest {

    /**
     * Service code.
     * Must be unique within tenant.
     * Example: "SVC001", "PHOTO01", "MC001"
     */
    @NotBlank(message = "Mã dịch vụ không được để trống")
    @Size(max = 50, message = "Mã dịch vụ không được vượt quá 50 ký tự")
    private String code;

    /**
     * Service name.
     * Descriptive name of the service.
     * Example: "Chụp ảnh cưới", "Ban nhạc sống", "Trang trí hoa"
     */
    @NotBlank(message = "Tên dịch vụ không được để trống")
    @Size(max = 255, message = "Tên dịch vụ không được vượt quá 255 ký tự")
    private String name;

    /**
     * Unit price of the service.
     * Price per unit (hour, person, set, etc.).
     * Must be greater than or equal to 0.
     */
    @NotNull(message = "Đơn giá không được để trống")
    @DecimalMin(value = "0", message = "Đơn giá phải lớn hơn hoặc bằng 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá không hợp lệ")
    private BigDecimal unitPrice;

    /**
     * Unit of measurement for the service.
     * Examples: "giờ" (hour), "người" (person), "bộ" (set), "lần" (time)
     * Optional field.
     */
    @Size(max = 50, message = "Đơn vị tính không được vượt quá 50 ký tự")
    private String unit;

    /**
     * Description of the service.
     * Optional field.
     */
    private String description;

    /**
     * Path or URL to the service image.
     * Optional field.
     */
    @Size(max = 500, message = "Đường dẫn hình ảnh không được vượt quá 500 ký tự")
    private String imagePath;

    /**
     * CSS color value for the image border frame.
     * Optional field. Example: "#ff0000", "rose", "blue".
     */
    @Size(max = 50, message = "Màu viền không được vượt quá 50 ký tự")
    private String borderColor;

    /**
     * Whether the service is active.
     * Optional - defaults to true on create.
     */
    private Boolean isActive;

    /**
     * List of UUIDs of staff members qualified to perform this service.
     * Optional field.
     */
    private UUID[] qualifiedStaffIds;
}
