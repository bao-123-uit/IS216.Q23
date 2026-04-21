package com.goatweddings.modules.ai.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

/**
 * Request body for syncing a single invoice to correct values.
 */
@Data
public class SyncInvoiceRequest {

    @NotNull(message = "invoiceId is required")
    private UUID invoiceId;
}
