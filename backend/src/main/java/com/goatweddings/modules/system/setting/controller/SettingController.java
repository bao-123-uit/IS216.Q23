package com.goatweddings.modules.system.setting.controller;

import com.goatweddings.common.dto.ApiResponse;
import com.goatweddings.modules.system.setting.dto.SettingRequest;
import com.goatweddings.modules.system.setting.dto.SettingResponse;
import com.goatweddings.modules.system.setting.entity.SettingDataType;
import com.goatweddings.modules.system.setting.service.SettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST controller for System Settings management.
 *
 * <p>Provides CRUD operations for tenant-specific system settings:</p>
 * <ul>
 *   <li>GET - List and retrieve settings</li>
 *   <li>POST - Create new settings</li>
 *   <li>PUT - Update existing settings (QD6)</li>
 *   <li>DELETE - Remove settings</li>
 * </ul>
 *
 * <p>Supports business requirements:</p>
 * <ul>
 *   <li>QD4: Penalty settings (PENALTY_ENABLED, PENALTY_RATE)</li>
 *   <li>QD6: Changing regulations/settings</li>
 * </ul>
 *
 * <p>All endpoints require ADMIN role.</p>
 *
 * @see SettingService
 * @see SettingRequest
 * @see SettingResponse
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/settings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Setting Management", description = "APIs for managing system settings (QD4, QD6) - ADMIN only")
public class SettingController {

    private final SettingService settingService;

    // ==================== GET Endpoints ====================

    /**
     * Gets all settings for the current tenant.
     *
     * @return list of all settings
     */
    @GetMapping
    @Operation(
            summary = "Get all settings",
            description = "Retrieves all system settings for the current tenant. " +
                    "Settings are returned ordered by key."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Settings retrieved successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Not authenticated"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Access denied - ADMIN role required"
            )
    })
    public ResponseEntity<ApiResponse<List<SettingResponse>>> getAllSettings() {
        log.debug("Getting all settings");

        List<SettingResponse> settings = settingService.get();

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách cài đặt thành công", settings)
        );
    }

    /**
     * Gets all settings as a key-value map.
     *
     * @return map of setting key to value
     */
    @GetMapping("/map")
    @Operation(
            summary = "Get all settings as map",
            description = "Retrieves all settings as a key-value map. " +
                    "Useful for loading all settings at once."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Settings map retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<Map<String, String>>> getAllSettingsAsMap() {
        log.debug("Getting all settings as map");

        Map<String, String> settings = settingService.getAllAsMap();

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách cài đặt thành công", settings)
        );
    }

    /**
     * Gets settings grouped by category (key prefix).
     *
     * @return list of grouped settings
     */
    @GetMapping("/grouped")
    @Operation(
            summary = "Get settings grouped by category",
            description = "Retrieves settings grouped by their key prefix " +
                    "(e.g., PENALTY, MAX, MIN). Useful for organized display."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Grouped settings retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<List<SettingResponse.Grouped>>> getGroupedSettings() {
        log.debug("Getting grouped settings");

        List<SettingResponse.Grouped> grouped = settingService.getGrouped();

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách cài đặt theo nhóm thành công", grouped)
        );
    }

    /**
     * Gets a setting by its key.
     *
     * @param key the setting key
     * @return the setting details
     */
    @GetMapping("/key/{key}")
    @Operation(
            summary = "Get setting by key",
            description = "Retrieves a specific setting by its unique key. " +
                    "Key lookup is case-insensitive."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting retrieved successfully",
                    content = @Content(schema = @Schema(implementation = SettingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Setting not found"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse>> getSettingByKey(
            @Parameter(description = "Setting key (e.g., PENALTY_RATE)", required = true)
            @PathVariable String key) {

        log.debug("Getting setting by key: {}", key);

        SettingResponse setting = settingService.getByKey(key);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy thông tin cài đặt thành công", setting)
        );
    }

    /**
     * Gets a setting by its ID.
     *
     * @param id the setting UUID
     * @return the setting details
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Get setting by ID",
            description = "Retrieves a specific setting by its UUID."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting retrieved successfully",
                    content = @Content(schema = @Schema(implementation = SettingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Setting not found"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse>> getSettingById(
            @Parameter(description = "Setting UUID", required = true)
            @PathVariable UUID id) {

        log.debug("Getting setting by ID: {}", id);

        SettingResponse setting = settingService.getById(id);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy thông tin cài đặt thành công", setting)
        );
    }

    /**
     * Gets settings by data type.
     *
     * @param dataType the data type filter
     * @return list of settings with the specified type
     */
    @GetMapping("/type/{dataType}")
    @Operation(
            summary = "Get settings by data type",
            description = "Retrieves all settings of a specific data type " +
                    "(STRING, NUMBER, BOOLEAN, JSON)."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Settings retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<List<SettingResponse>>> getSettingsByDataType(
            @Parameter(description = "Data type (STRING, NUMBER, BOOLEAN, JSON)", required = true)
            @PathVariable SettingDataType dataType) {

        log.debug("Getting settings by data type: {}", dataType);

        List<SettingResponse> settings = settingService.getByDataType(dataType);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách cài đặt theo kiểu dữ liệu thành công", settings)
        );
    }

    /**
     * Searches settings by keyword.
     *
     * @param keyword the search keyword
     * @return list of matching settings
     */
    @GetMapping("/search")
    @Operation(
            summary = "Search settings",
            description = "Searches settings by key or description. " +
                    "Returns all settings if keyword is empty."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Search completed successfully"
            )
    })
    public ResponseEntity<ApiResponse<List<SettingResponse>>> searchSettings(
            @Parameter(description = "Search keyword")
            @RequestParam(required = false) String keyword) {

        log.debug("Searching settings with keyword: {}", keyword);

        List<SettingResponse> settings = settingService.search(keyword);

        return ResponseEntity.ok(
                ApiResponse.success("Tìm kiếm cài đặt thành công", settings)
        );
    }

    /**
     * Checks if a setting key exists.
     *
     * @param key the setting key to check
     * @return true if key exists
     */
    @GetMapping("/exists/{key}")
    @Operation(
            summary = "Check if setting key exists",
            description = "Checks if a setting with the given key already exists."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Check completed successfully"
            )
    })
    public ResponseEntity<ApiResponse<Boolean>> checkKeyExists(
            @Parameter(description = "Setting key to check", required = true)
            @PathVariable String key) {

        log.debug("Checking if setting key exists: {}", key);

        boolean exists = settingService.exists(key);

        String message = exists
                ? "Khóa cài đặt đã tồn tại"
                : "Khóa cài đặt khả dụng";

        return ResponseEntity.ok(ApiResponse.success(message, exists));
    }

    // ==================== GET - Business Specific (QD4) ====================

    /**
     * Gets penalty settings (QD4).
     *
     * @return penalty configuration
     */
    @GetMapping("/penalty")
    @Operation(
            summary = "Get penalty settings (QD4)",
            description = "Retrieves penalty-related settings including " +
                    "PENALTY_ENABLED and PENALTY_RATE for late payment calculation."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Penalty settings retrieved successfully"
            )
    })
    public ResponseEntity<ApiResponse<PenaltySettingsResponse>> getPenaltySettings() {
        log.debug("Getting penalty settings (QD4)");

        boolean enabled = settingService.isPenaltyEnabled();
        java.math.BigDecimal rate = settingService.getPenaltyRate();

        PenaltySettingsResponse response = new PenaltySettingsResponse(enabled, rate);

        return ResponseEntity.ok(
                ApiResponse.success("Lấy cài đặt phạt thanh toán trễ thành công", response)
        );
    }

    // ==================== POST Endpoints ====================

    /**
     * Creates a new setting.
     *
     * @param request the setting creation request
     * @return the created setting
     */
    @PostMapping
    @Operation(
            summary = "Create new setting",
            description = "Creates a new system setting. " +
                    "The setting key must be unique within the tenant."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "Setting created successfully",
                    content = @Content(schema = @Schema(implementation = SettingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or duplicate key"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "Access denied - ADMIN role required"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse>> createSetting(
            @Valid @RequestBody SettingRequest request) {

        log.info("Creating new setting with key: {}", request.getSettingKey());

        SettingResponse setting = settingService.create(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.created("Tạo cài đặt thành công", setting)
        );
    }

    /**
     * Creates or updates a setting (upsert).
     *
     * @param request the setting request
     * @return the created/updated setting
     */
    @PostMapping("/upsert")
    @Operation(
            summary = "Create or update setting",
            description = "Creates a new setting or updates an existing one " +
                    "if the key already exists. Useful for initialization."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting created or updated successfully",
                    content = @Content(schema = @Schema(implementation = SettingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse>> createOrUpdateSetting(
            @Valid @RequestBody SettingRequest request) {

        log.info("Creating or updating setting with key: {}", request.getSettingKey());

        SettingResponse setting = settingService.createOrUpdate(request);

        return ResponseEntity.ok(
                ApiResponse.success("Lưu cài đặt thành công", setting)
        );
    }

    // ==================== PUT Endpoints (QD6) ====================

    /**
     * Updates an existing setting by key (QD6).
     *
     * @param key     the setting key
     * @param request the update request
     * @return the updated setting
     */
    @PutMapping("/key/{key}")
    @Operation(
            summary = "Update setting by key (QD6)",
            description = "Updates an existing setting's value and/or description. " +
                    "Implements QD6: Changing regulations/settings."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting updated successfully",
                    content = @Content(schema = @Schema(implementation = SettingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or value type mismatch"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Setting not found"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse>> updateSettingByKey(
            @Parameter(description = "Setting key", required = true)
            @PathVariable String key,
            @Valid @RequestBody SettingRequest request) {

        log.info("Updating setting by key: {} (QD6)", key);

        SettingResponse setting = settingService.update(key, request);

        return ResponseEntity.ok(
                ApiResponse.updated(setting)
        );
    }

    /**
     * Updates an existing setting by ID (QD6).
     *
     * @param id      the setting UUID
     * @param request the update request
     * @return the updated setting
     */
    @PutMapping("/{id}")
    @Operation(
            summary = "Update setting by ID (QD6)",
            description = "Updates an existing setting's value and/or description. " +
                    "Implements QD6: Changing regulations/settings."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting updated successfully",
                    content = @Content(schema = @Schema(implementation = SettingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data or value type mismatch"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Setting not found"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse>> updateSettingById(
            @Parameter(description = "Setting UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody SettingRequest request) {

        log.info("Updating setting by ID: {} (QD6)", id);

        SettingResponse setting = settingService.update(id, request);

        return ResponseEntity.ok(
                ApiResponse.updated(setting)
        );
    }

    /**
     * Updates only the value of a setting (QD6).
     *
     * @param key   the setting key
     * @param value the new value
     * @return the updated setting
     */
    @PutMapping("/key/{key}/value")
    @Operation(
            summary = "Update setting value only (QD6)",
            description = "Updates only the value of an existing setting. " +
                    "The value must be valid for the setting's data type."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting value updated successfully",
                    content = @Content(schema = @Schema(implementation = SettingResponse.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid value for data type"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Setting not found"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse>> updateSettingValue(
            @Parameter(description = "Setting key", required = true)
            @PathVariable String key,
            @Parameter(description = "New value", required = true)
            @RequestParam String value) {

        log.info("Updating value for setting: {} (QD6)", key);

        SettingResponse setting = settingService.updateValue(key, value);

        return ResponseEntity.ok(
                ApiResponse.success("Cập nhật giá trị cài đặt thành công", setting)
        );
    }

    /**
     * Bulk updates multiple settings (QD6).
     *
     * @param request the bulk update request
     * @return bulk result with success and failed updates
     */
    @PutMapping("/bulk")
    @Operation(
            summary = "Bulk update settings (QD6)",
            description = "Updates multiple settings at once. " +
                    "Returns a summary of successful and failed updates."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Bulk update completed",
                    content = @Content(schema = @Schema(implementation = SettingResponse.BulkResult.class))
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data"
            )
    })
    public ResponseEntity<ApiResponse<SettingResponse.BulkResult>> bulkUpdateSettings(
            @Valid @RequestBody SettingRequest.BulkUpdate request) {

        log.info("Bulk updating {} settings (QD6)", request.getSettings().size());

        SettingResponse.BulkResult result = settingService.updateBulk(request.getSettings());

        String message = result.isAllSuccess()
                ? "Cập nhật tất cả cài đặt thành công"
                : String.format("Cập nhật %d/%d cài đặt thành công",
                result.getSuccessCount(), result.getTotal());

        return ResponseEntity.ok(
                ApiResponse.success(message, result)
        );
    }

    // ==================== DELETE Endpoints ====================

    /**
     * Deletes a setting by key.
     *
     * @param key the setting key
     * @return success response
     */
    @DeleteMapping("/key/{key}")
    @Operation(
            summary = "Delete setting by key",
            description = "Permanently deletes a setting. Use with caution."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting deleted successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Setting not found"
            )
    })
    public ResponseEntity<ApiResponse<Void>> deleteSettingByKey(
            @Parameter(description = "Setting key", required = true)
            @PathVariable String key) {

        log.info("Deleting setting by key: {}", key);

        settingService.delete(key);

        return ResponseEntity.ok(
                ApiResponse.deleted()
        );
    }

    /**
     * Deletes a setting by ID.
     *
     * @param id the setting UUID
     * @return success response
     */
    @DeleteMapping("/{id}")
    @Operation(
            summary = "Delete setting by ID",
            description = "Permanently deletes a setting. Use with caution."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Setting deleted successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Setting not found"
            )
    })
    public ResponseEntity<ApiResponse<Void>> deleteSettingById(
            @Parameter(description = "Setting UUID", required = true)
            @PathVariable UUID id) {

        log.info("Deleting setting by ID: {}", id);

        settingService.deleteById(id);

        return ResponseEntity.ok(
                ApiResponse.deleted()
        );
    }

    // ==================== Admin Operations ====================

    /**
     * Initializes default settings for a tenant.
     *
     * @param tenantId the tenant UUID
     * @return success response
     */
    @PostMapping("/initialize/{tenantId}")
    @Operation(
            summary = "Initialize default settings for tenant",
            description = "Creates default settings (PENALTY_ENABLED, PENALTY_RATE, etc.) " +
                    "for a tenant. Skips settings that already exist."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Default settings initialized successfully"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Tenant not found"
            )
    })
    public ResponseEntity<ApiResponse<Void>> initializeDefaultSettings(
            @Parameter(description = "Tenant UUID", required = true)
            @PathVariable UUID tenantId) {

        log.info("Initializing default settings for tenant: {}", tenantId);

        settingService.initializeDefaultSettings(tenantId);

        return ResponseEntity.ok(
                ApiResponse.success("Khởi tạo cài đặt mặc định thành công")
        );
    }

    // ==================== Inner Classes ====================

    /**
     * Response DTO for penalty settings (QD4).
     */
    public record PenaltySettingsResponse(
            boolean penaltyEnabled,
            java.math.BigDecimal penaltyRate
    ) {
    }
}
