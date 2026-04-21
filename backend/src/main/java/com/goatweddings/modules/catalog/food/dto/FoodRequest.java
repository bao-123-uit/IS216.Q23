package com.goatweddings.modules.catalog.food.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request DTO for creating or updating a Food item.
 * Used in POST/PUT endpoints for food management (QD2).
 *
 * @see com.goatweddings.modules.catalog.food.entity.Food
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FoodRequest {

    /**
     * Food item code.
     * Must be unique within tenant.
     */
    @NotBlank(message = "Mã món ăn không được để trống")
    @Size(max = 50, message = "Mã món ăn không được vượt quá 50 ký tự")
    private String code;

    /**
     * Food item name.
     */
    @NotBlank(message = "Tên món ăn không được để trống")
    @Size(max = 255, message = "Tên món ăn không được vượt quá 255 ký tự")
    private String name;

    /**
     * Unit price of the food item.
     * Must be greater than 0.
     */
    @NotNull(message = "Đơn giá không được để trống")
    @DecimalMin(value = "0.01", message = "Đơn giá phải lớn hơn 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá không hợp lệ")
    private BigDecimal unitPrice;

    /**
     * Food category (QD2).
     * Valid values: APPETIZER, MAIN_COURSE, DESSERT, BEVERAGE
     */
    @NotBlank(message = "Danh mục không được để trống")
    @Pattern(regexp = "^(APPETIZER|MAIN_COURSE|DESSERT|BEVERAGE)$",
            message = "Danh mục phải là APPETIZER, MAIN_COURSE, DESSERT hoặc BEVERAGE")
    private String category;

    /**
     * Path or URL to the food image.
     */
    @Size(max = 500, message = "Đường dẫn hình ảnh không được vượt quá 500 ký tự")
    private String imagePath;

    /**
     * Border color for the food card display.
     */
    @Size(max = 50, message = "Màu viền không được vượt quá 50 ký tự")
    private String borderColor;

    /**
     * Whether the food item is active.
     * Optional - defaults to true on create.
     */
    private Boolean isActive;

    /**
     * List of UUIDs of staff members qualified to prepare this food item.
     * Optional field.
     */
    private UUID[] qualifiedStaffIds;
}
