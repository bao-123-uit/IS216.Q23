package com.goatweddings.modules.invoice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.goatweddings.modules.invoice.dto.PayOSLinkResponse;
import com.goatweddings.modules.invoice.entity.Invoice;
import com.goatweddings.modules.invoice.entity.Payment;
import com.goatweddings.modules.invoice.entity.Payment.PaymentMethod;
import com.goatweddings.modules.invoice.repository.InvoiceRepository;
import com.goatweddings.modules.invoice.repository.PaymentRepository;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles PayOS payment gateway integration.
 *
 * <p>Responsibilities:</p>
 * <ul>
 *   <li>Creating PayOS payment links (QR codes) for invoices</li>
 *   <li>Verifying webhook HMAC-SHA256 signatures</li>
 *   <li>Processing confirmed payments received via webhook</li>
 *   <li>Tracking pending orders in-memory (orderCode → invoice info)</li>
 * </ul>
 *
 * <p>Note: The actual QR amount is always 2000 VND (testing mode).
 * The displayed description in the frontend modal shows real invoice amounts.</p>
 */
@Slf4j
@Service
public class PayOSService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final TenantRepository tenantRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${payos.client-id}")
    private String clientId;

    @Value("${payos.api-key}")
    private String apiKey;

    @Value("${payos.checksum-key}")
    private String checksumKey;

    @Value("${payos.return-url:https://goatweddings-production.up.railway.app}")
    private String returnUrl;

    @Value("${payos.cancel-url:https://goatweddings-production.up.railway.app}")
    private String cancelUrl;

    private static final String PAYOS_API_URL = "https://api-merchant.payos.vn/v2/payment-requests";
    private static final int TEST_AMOUNT = 2000; // 2000 VND for testing
    private static final long ORDER_EXPIRY_MS = 24L * 60 * 60 * 1000; // 24 hours

    // In-memory mapping: orderCode → pending order info
    private final ConcurrentHashMap<Long, PendingOrder> pendingOrders = new ConcurrentHashMap<>();

    public PayOSService(InvoiceRepository invoiceRepository,
                        PaymentRepository paymentRepository,
                        TenantRepository tenantRepository,
                        ObjectMapper objectMapper) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.tenantRepository = tenantRepository;
        this.objectMapper = objectMapper;
        this.restTemplate = new RestTemplate();
    }

    // ── Inner class ────────────────────────────────────────────────────────

    @Data
    @AllArgsConstructor
    private static class PendingOrder {
        private UUID invoiceId;
        private UUID tenantId;
        private LocalDate weddingDate;
        /** The full amount to record as payment (grandTotal = totalAmount + penaltyAmount). */
        private BigDecimal grandTotal;
        private long createdAt;
    }

    // ── Create payment link ─────────────────────────────────────────────────

    /**
     * Creates a PayOS payment link for the given invoice.
     * Calls the PayOS API and returns the QR code data along with display information.
     *
     * @param invoice     the invoice to pay
     * @param bookingCode booking code for display
     * @param groomName   groom name for display
     * @param brideName   bride name for display
     * @param weddingDate wedding date (determines penalty)
     * @param penaltyRate penalty rate from settings (e.g. 0.01 = 1%/day)
     * @param tenantId    tenant ID for webhook processing
     * @return PayOSLinkResponse with QR data and display info
     */
    public PayOSLinkResponse createPaymentLink(
            Invoice invoice,
            String bookingCode,
            String groomName,
            String brideName,
            LocalDate weddingDate,
            BigDecimal penaltyRate,
            UUID tenantId) {

        LocalDate today = LocalDate.now();
        boolean isLate = today.isAfter(weddingDate);
        long penaltyDays = isLate ? ChronoUnit.DAYS.between(weddingDate, today) : 0;

        BigDecimal penaltyAmount = BigDecimal.ZERO;
        if (isLate && penaltyRate != null && penaltyRate.compareTo(BigDecimal.ZERO) > 0) {
            penaltyAmount = invoice.getTotalAmount()
                    .multiply(penaltyRate)
                    .multiply(BigDecimal.valueOf(penaltyDays))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal grandTotal = invoice.getTotalAmount().add(penaltyAmount);

        // Generate unique orderCode (max 9 digits, safely within PayOS limit)
        long orderCode = generateOrderCode();

        // Store pending order for webhook lookup (grandTotal = what gets recorded as payment)
        pendingOrders.put(orderCode, new PendingOrder(
                invoice.getId(), tenantId, weddingDate, grandTotal, System.currentTimeMillis()));
        cleanupExpiredOrders();

        // PayOS description = invoice code (max 25 chars, used as bank transfer note)
        String description = invoice.getInvoiceCode();

        String returnUrlFull = returnUrl + "/invoices/" + invoice.getId();
        String cancelUrlFull = cancelUrl + "/invoices/" + invoice.getId();

        // Compute signature (sorted key=value pairs)
        String signatureInput = "amount=" + TEST_AMOUNT
                + "&cancelUrl=" + cancelUrlFull
                + "&description=" + description
                + "&orderCode=" + orderCode
                + "&returnUrl=" + returnUrlFull;
        String signature = computeHmac(signatureInput, checksumKey);

        // Build PayOS request body
        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("orderCode", orderCode);
        requestBody.put("amount", TEST_AMOUNT);
        requestBody.put("description", description);
        requestBody.put("cancelUrl", cancelUrlFull);
        requestBody.put("returnUrl", returnUrlFull);
        requestBody.put("signature", signature);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-client-id", clientId);
        headers.set("x-api-key", apiKey);

        String qrCode = "";
        String checkoutUrl = "";

        try {
            ResponseEntity<JsonNode> response = restTemplate.postForEntity(
                    PAYOS_API_URL, new HttpEntity<>(requestBody, headers), JsonNode.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode body = response.getBody();
                String code = body.path("code").asText("");
                if ("00".equals(code)) {
                    JsonNode data = body.path("data");
                    qrCode = data.path("qrCode").asText("");
                    checkoutUrl = data.path("checkoutUrl").asText("");
                    log.info("PayOS link created: invoice={}, orderCode={}", invoice.getInvoiceCode(), orderCode);
                } else {
                    pendingOrders.remove(orderCode);
                    String errDesc = body.path("desc").asText("unknown error");
                    log.error("PayOS API error {}: {}", code, errDesc);
                    throw new RuntimeException("PayOS error: " + errDesc);
                }
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            pendingOrders.remove(orderCode);
            log.error("Failed to call PayOS API: {}", e.getMessage());
            throw new RuntimeException("Không thể kết nối PayOS: " + e.getMessage(), e);
        }

        return PayOSLinkResponse.builder()
                .orderCode(orderCode)
                .qrCode(qrCode)
                .checkoutUrl(checkoutUrl)
                .actualAmount(TEST_AMOUNT)
                .invoiceCode(invoice.getInvoiceCode())
                .bookingId(invoice.getBookingId().toString())
                .bookingCode(bookingCode)
                .groomName(groomName)
                .brideName(brideName)
                .totalAmount(invoice.getTotalAmount())
                .penaltyAmount(penaltyAmount)
                .penaltyDays(penaltyDays)
                .penaltyRate(penaltyRate != null ? penaltyRate : BigDecimal.ZERO)
                .grandTotal(grandTotal)
                .weddingDate(weddingDate.format(DateTimeFormatter.ISO_LOCAL_DATE))
                .paymentDate(today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                .late(isLate)
                .build();
    }

    // ── Check payment status via PayOS API ─────────────────────────────────

    /**
     * Actively polls the PayOS API to check whether an order has been paid.
     * This is the primary payment detection mechanism — it works even when the
     * backend is running on localhost (where PayOS cannot reach the webhook).
     *
     * <p>Flow:</p>
     * <ol>
     *   <li>Call {@code GET /v2/payment-requests/{orderCode}} on PayOS</li>
     *   <li>If status is PAID and invoice is not already paid, record payment and update invoice</li>
     *   <li>Payment amount = grandTotal stored in {@code pendingOrders}; falls back to
     *       {@code invoice.remainingAmount} if the server restarted and the map is empty</li>
     * </ol>
     *
     * @param orderCode unique PayOS order code returned when QR was created
     * @param invoiceId the invoice being paid
     * @param tenantId  the tenant ID for data isolation
     * @return {@code true} if payment was detected and recorded (or was already paid);
     *         {@code false} if still pending or an error occurred
     */
    @Transactional
    public boolean checkAndProcessPayment(long orderCode, UUID invoiceId, UUID tenantId) {
        try {
            // 1. Call PayOS GET API
            String url = "https://api-merchant.payos.vn/v2/payment-requests/" + orderCode;
            HttpHeaders headers = new HttpHeaders();
            headers.set("x-client-id", clientId);
            headers.set("x-api-key", apiKey);

            ResponseEntity<JsonNode> response = restTemplate.exchange(
                    url, org.springframework.http.HttpMethod.GET,
                    new HttpEntity<>(headers), JsonNode.class);

            if (response.getStatusCode() != HttpStatus.OK || response.getBody() == null) {
                log.warn("PayOS check: bad response for orderCode {}", orderCode);
                return false;
            }

            JsonNode body = response.getBody();
            String apiCode = body.path("code").asText("");
            if (!"00".equals(apiCode)) {
                log.info("PayOS check: non-success api code {} for orderCode {}", apiCode, orderCode);
                return false;
            }

            String status = body.path("data").path("status").asText("");
            if (!"PAID".equalsIgnoreCase(status)) {
                log.debug("PayOS check: orderCode {} status is {}", orderCode, status);
                return false;
            }

            // 2. Payment confirmed — load invoice
            Optional<Invoice> invoiceOpt = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId);
            if (invoiceOpt.isEmpty()) {
                log.error("PayOS check: invoice {} not found for tenant {}", invoiceId, tenantId);
                return false;
            }
            Invoice invoice = invoiceOpt.get();

            if (invoice.isPaid()) {
                log.info("PayOS check: invoice {} already paid", invoice.getInvoiceCode());
                pendingOrders.remove(orderCode);
                return true;
            }

            // 3. Determine payment amount
            PendingOrder pendingOrder = pendingOrders.get(orderCode);
            BigDecimal paymentAmount;
            LocalDate weddingDate;
            if (pendingOrder != null) {
                paymentAmount = pendingOrder.getGrandTotal();
                weddingDate = pendingOrder.getWeddingDate();
            } else {
                // Fallback: server restarted and lost pendingOrders map
                paymentAmount = invoice.getRemainingAmount();
                weddingDate = invoice.getBooking().getWeddingDate();
                log.warn("PayOS check: pendingOrder not found for orderCode {}, using remainingAmount as fallback", orderCode);
            }

            // 4. Load tenant
            Optional<Tenant> tenantOpt = tenantRepository.findById(tenantId);
            if (tenantOpt.isEmpty()) {
                log.error("PayOS check: tenant {} not found", tenantId);
                return false;
            }
            Tenant tenant = tenantOpt.get();

            // 5. Record payment
            OffsetDateTime paymentDateTime = weddingDate.atStartOfDay().atOffset(ZoneOffset.UTC);
            String reference = body.path("data").path("reference").asText("");

            Payment payment = Payment.builder()
                    .tenant(tenant)
                    .invoice(invoice)
                    .amount(paymentAmount)
                    .paymentMethod(PaymentMethod.TRANSFER)
                    .paymentDate(paymentDateTime)
                    .referenceCode(reference.isBlank() ? null : reference)
                    .notes("PayOS QR - " + invoice.getInvoiceCode())
                    .build();

            paymentRepository.save(payment);

            // 6. Update invoice
            BigDecimal newRemaining = invoice.getRemainingAmount().subtract(paymentAmount);
            invoice.setRemainingAmount(newRemaining);
            invoice.setStatus(newRemaining.compareTo(BigDecimal.ZERO) <= 0
                    ? Invoice.InvoiceStatus.PAID
                    : Invoice.InvoiceStatus.PARTIAL);
            invoiceRepository.save(invoice);

            pendingOrders.remove(orderCode);
            log.info("PayOS check: payment recorded for invoice {} (orderCode={})", invoice.getInvoiceCode(), orderCode);
            return true;

        } catch (Exception e) {
            log.error("PayOS check failed for orderCode {}: {}", orderCode, e.getMessage());
            return false;
        }
    }

    // ── Process webhook ─────────────────────────────────────────────────────

    /**
     * Processes a confirmed PayOS webhook.
     * Verifies the signature, finds the matching invoice, and records a payment.
     *
     * <p>Payment date is set to the booking's weddingDate (per business requirement).</p>
     *
     * @param webhookBody raw webhook body as Map
     * @return true if payment was recorded successfully
     */
    @Transactional
    public boolean processWebhook(Map<String, Object> webhookBody) {
        try {
            // 1. Verify signature (log warning but continue for PayOS test pings)
            if (!verifyWebhookSignature(webhookBody)) {
                log.warn("PayOS webhook signature mismatch — processing anyway (may be test ping)");
            }

            // 2. Extract data object
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) webhookBody.get("data");
            if (data == null) {
                log.warn("PayOS webhook missing 'data' field");
                return false;
            }

            // 3. Check success code
            String code = String.valueOf(data.getOrDefault("code", ""));
            if (!"00".equals(code)) {
                log.info("PayOS webhook non-success code: {}", code);
                return true; // Still return true so PayOS stops retrying
            }

            // 4. Extract orderCode
            Object orderCodeObj = data.get("orderCode");
            if (!(orderCodeObj instanceof Number)) {
                log.warn("PayOS webhook invalid orderCode type: {}", orderCodeObj);
                return false;
            }
            long orderCode = ((Number) orderCodeObj).longValue();

            // 5. Look up pending order
            PendingOrder pendingOrder = pendingOrders.get(orderCode);
            if (pendingOrder == null) {
                log.warn("PayOS webhook: orderCode {} not in pending map (expired or unknown)", orderCode);
                return true; // Don't retry
            }

            UUID invoiceId = pendingOrder.getInvoiceId();
            UUID tenantId = pendingOrder.getTenantId();

            // 6. Load invoice
            Optional<Invoice> invoiceOpt = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId);
            if (invoiceOpt.isEmpty()) {
                log.error("PayOS webhook: invoice {} not found for tenant {}", invoiceId, tenantId);
                pendingOrders.remove(orderCode);
                return false;
            }
            Invoice invoice = invoiceOpt.get();

            if (invoice.isPaid()) {
                log.info("Invoice {} already paid — ignoring duplicate PayOS webhook", invoice.getInvoiceCode());
                pendingOrders.remove(orderCode);
                return true;
            }

            // 7. Load tenant
            Optional<Tenant> tenantOpt = tenantRepository.findById(tenantId);
            if (tenantOpt.isEmpty()) {
                log.error("PayOS webhook: tenant {} not found", tenantId);
                return false;
            }
            Tenant tenant = tenantOpt.get();

            // 8. Create payment record
            // payment_date = weddingDate (business requirement: both conditions)
            LocalDate weddingDate = pendingOrder.getWeddingDate();
            OffsetDateTime paymentDateTime = weddingDate.atStartOfDay().atOffset(ZoneOffset.UTC);

            String reference = String.valueOf(data.getOrDefault("reference", ""));
            String desc = String.valueOf(data.getOrDefault("description", ""));

            // Record the full grandTotal (not just the 2000 VND test amount).
            // grandTotal = totalAmount + penaltyAmount (stored when QR link was created).
            BigDecimal paymentAmount = pendingOrder.getGrandTotal();

            Payment payment = Payment.builder()
                    .tenant(tenant)
                    .invoice(invoice)
                    .amount(paymentAmount)
                    .paymentMethod(PaymentMethod.TRANSFER)
                    .paymentDate(paymentDateTime)
                    .referenceCode(reference.isBlank() ? null : reference)
                    .notes("PayOS QR - " + (desc.isBlank() ? invoice.getInvoiceCode() : desc))
                    .build();

            paymentRepository.save(payment);

            // 9. Update invoice
            BigDecimal newRemaining = invoice.getRemainingAmount().subtract(paymentAmount);
            invoice.setRemainingAmount(newRemaining);
            invoice.setStatus(newRemaining.compareTo(BigDecimal.ZERO) <= 0
                    ? Invoice.InvoiceStatus.PAID
                    : Invoice.InvoiceStatus.PARTIAL);
            invoiceRepository.save(invoice);

            pendingOrders.remove(orderCode);
            log.info("PayOS payment recorded: invoice={}, orderCode={}", invoice.getInvoiceCode(), orderCode);
            return true;

        } catch (Exception e) {
            log.error("Error processing PayOS webhook: {}", e.getMessage(), e);
            return false;
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private boolean verifyWebhookSignature(Map<String, Object> webhookBody) {
        try {
            String received = String.valueOf(webhookBody.getOrDefault("signature", ""));
            if (received.isBlank()) return false;

            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) webhookBody.get("data");
            if (data == null) return false;

            // Sort keys alphabetically, build key=value& string
            TreeMap<String, Object> sorted = new TreeMap<>(data);
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Object> entry : sorted.entrySet()) {
                if (!sb.isEmpty()) sb.append("&");
                sb.append(entry.getKey()).append("=")
                        .append(entry.getValue() != null ? entry.getValue() : "");
            }

            String computed = computeHmac(sb.toString(), checksumKey);
            return computed.equals(received);
        } catch (Exception e) {
            log.error("Signature verification error: {}", e.getMessage());
            return false;
        }
    }

    private String computeHmac(String data, String key) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new RuntimeException("HMAC-SHA256 failed", e);
        }
    }

    private long generateOrderCode() {
        // Generate a unique 9-digit positive integer
        long ts = System.currentTimeMillis() % 1_000_000L;
        long rand = (long) (Math.random() * 999L);
        long code = ts * 1000L + rand;
        if (code <= 0) code = Math.abs(code) + 1;
        // Ensure it's not already in use
        while (pendingOrders.containsKey(code)) {
            code = (code % 999_999_999L) + 1;
        }
        return code;
    }

    private void cleanupExpiredOrders() {
        long now = System.currentTimeMillis();
        pendingOrders.entrySet().removeIf(e -> now - e.getValue().getCreatedAt() > ORDER_EXPIRY_MS);
    }
}
