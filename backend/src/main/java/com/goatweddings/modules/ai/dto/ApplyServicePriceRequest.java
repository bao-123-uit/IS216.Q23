package com.goatweddings.modules.ai.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/** Request body for applying an AI-suggested price to a wedding service. */
@Data
public class ApplyServicePriceRequest {
    @NotNull
    private UUID serviceId;

    @NotNull
    @DecimalMin(value = "0.00", inclusive = false, message = "Giá mới phải lớn hơn 0")
    private BigDecimal newPrice;
}
