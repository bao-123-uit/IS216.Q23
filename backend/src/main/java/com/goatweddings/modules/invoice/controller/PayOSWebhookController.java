package com.goatweddings.modules.invoice.controller;

import com.goatweddings.modules.invoice.service.PayOSService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Receives payment confirmation webhooks from PayOS.
 *
 * <p>Endpoint: {@code POST /api/v1/hooks/payos-payment}</p>
 *
 * <p>This endpoint is PUBLIC (no JWT required). PayOS calls it after a
 * successful QR bank transfer. The handler verifies the HMAC-SHA256 signature,
 * looks up the matching invoice via the in-memory orderCode map, and records a
 * payment in {@code inv_payments}.</p>
 *
 * <p>PayOS requires the response to be {@code {"code":"00","desc":"success"}}
 * with HTTP 200, otherwise it will retry the webhook.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/hooks")
@RequiredArgsConstructor
public class PayOSWebhookController {

    private final PayOSService payOSService;

    /**
     * Handles PayOS payment confirmation webhook.
     *
     * @param body raw webhook body sent by PayOS
     * @return always HTTP 200 with PayOS success response to stop retries
     */
    @PostMapping("/payos-payment")
    public ResponseEntity<Map<String, String>> handlePayOSWebhook(
            @RequestBody Map<String, Object> body) {

        log.info("Received PayOS webhook");

        try {
            boolean processed = payOSService.processWebhook(body);
            if (processed) {
                log.info("PayOS webhook processed successfully");
            } else {
                log.warn("PayOS webhook processed with issues (see logs above)");
            }
        } catch (Exception e) {
            log.error("Unexpected error processing PayOS webhook: {}", e.getMessage(), e);
        }

        // Always return 200 + PayOS success response to prevent retries
        return ResponseEntity.ok(Map.of("code", "00", "desc", "success"));
    }
}
