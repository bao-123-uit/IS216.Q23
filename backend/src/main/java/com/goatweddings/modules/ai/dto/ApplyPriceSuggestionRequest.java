package com.goatweddings.modules.ai.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/** Request body for applying an AI-suggested price to a food item. */
@Data
public class ApplyPriceSuggestionRequest {
    @NotNull
    private UUID foodId;

    @NotNull
    @DecimalMin(value = "0.01", message = "Giá mới phải lớn hơn 0")
    private BigDecimal newPrice;
}
