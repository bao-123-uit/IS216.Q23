package com.goatweddings.modules.catalog.hall.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Request DTO for creating or updating a HallType.
 * Used in POST/PUT endpoints for hall type management.
 *
 * @see com.goatweddings.modules.catalog.hall.entity.HallType
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HallTypeRequest {

    /**
     * Hall type code (QD1).
     * Must be one of: A, B, C, D, E.
     */
    @NotBlank(message = "Mã loại sảnh không được để trống")
    @Size(max = 10, message = "Mã loại sảnh không được vượt quá 10 ký tự")
    @Pattern(regexp = "^[A-Ea-e]$", message = "Mã loại sảnh phải là A, B, C, D hoặc E")
    private String code;

    /**
     * Display name of the hall type.
     * Example: "Loại A", "Loại B"
     */
    @NotBlank(message = "Tên loại sảnh không được để trống")
    @Size(max = 100, message = "Tên loại sảnh không được vượt quá 100 ký tự")
    private String name;

    /**
     * Minimum price per table for this hall type (QD1).
     * Must be greater than 0.
     */
    @NotNull(message = "Đơn giá bàn tối thiểu không được để trống")
    @DecimalMin(value = "0.01", message = "Đơn giá bàn tối thiểu phải lớn hơn 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá bàn tối thiểu không hợp lệ")
    private BigDecimal minTablePrice;
}
