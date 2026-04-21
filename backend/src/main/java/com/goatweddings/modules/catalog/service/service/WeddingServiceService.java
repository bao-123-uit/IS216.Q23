package com.goatweddings.modules.catalog.service.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.catalog.service.dto.WeddingServiceRequest;
import com.goatweddings.modules.catalog.service.dto.WeddingServiceResponse;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service interface for WeddingService management (QD2).
 * Provides CRUD operations and business logic for wedding services.
 *
 * <p>All operations are tenant-aware and use the current tenant context.</p>
 * <p>Maximum 20 services per tenant (QD2).</p>
 *
 * @see com.goatweddings.modules.catalog.service.entity.WeddingService
 */
public interface WeddingServiceService {

    // ==================== CRUD Operations ====================

    /**
     * Creates a new wedding service.
     *
     * @param request the service data
     * @return the created service
     * @throws com.goatweddings.common.exception.BadRequestException if max limit reached (20 services)
     * @throws com.goatweddings.common.exception.BadRequestException if code already exists
     */
    WeddingServiceResponse create(WeddingServiceRequest request);

    /**
     * Gets a wedding service by ID.
     *
     * @param id the service ID
     * @return the service
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    WeddingServiceResponse getById(UUID id);

    /**
     * Gets all wedding services with pagination.
     *
     * @param pageable pagination parameters
     * @return paginated list of services
     */
    PagedResponse<WeddingServiceResponse> getAll(Pageable pageable);

    /**
     * Updates an existing wedding service.
     *
     * @param id      the service ID
     * @param request the updated data
     * @return the updated service
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     * @throws com.goatweddings.common.exception.BadRequestException if code already exists
     */
    WeddingServiceResponse update(UUID id, WeddingServiceRequest request);

    /**
     * Deletes a wedding service (soft delete).
     *
     * @param id the service ID
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    void delete(UUID id);

    // ==================== Query Operations ====================

    /**
     * Gets a wedding service by code.
     *
     * @param code the service code
     * @return the service
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    WeddingServiceResponse getByCode(String code);

    /**
     * Gets all active wedding services.
     *
     * @return list of active services
     */
    List<WeddingServiceResponse> getAllActive();

    /**
     * Gets all wedding services (without pagination).
     *
     * @return list of all services
     */
    List<WeddingServiceResponse> getAllList();

    /**
     * Searches wedding services by name (case-insensitive).
     *
     * @param nameSearch the search term
     * @return list of matching services
     */
    List<WeddingServiceResponse> searchByName(String nameSearch);

    /**
     * Checks if a service code exists.
     *
     * @param code the service code
     * @return true if exists
     */
    boolean existsByCode(String code);

    /**
     * Checks if a service code exists (excluding a specific ID).
     * Used for update validation.
     *
     * @param code      the service code
     * @param excludeId the ID to exclude from check
     * @return true if exists
     */
    boolean existsByCodeAndIdNot(String code, UUID excludeId);

    // ==================== Business Operations ====================

    /**
     * Activates a wedding service.
     *
     * @param id the service ID
     * @return the activated service
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    WeddingServiceResponse activate(UUID id);

    /**
     * Deactivates a wedding service.
     *
     * @param id the service ID
     * @return the deactivated service
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    WeddingServiceResponse deactivate(UUID id);

    /**
     * Updates the unit price of a wedding service.
     * Price history is automatically tracked via database trigger.
     *
     * @param id       the service ID
     * @param newPrice the new unit price (must be >= 0)
     * @return the updated service
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     * @throws com.goatweddings.common.exception.BadRequestException if price is negative
     */
    WeddingServiceResponse updateUnitPrice(UUID id, BigDecimal newPrice);

    /**
     * Updates the unit of measurement for a wedding service.
     *
     * @param id   the service ID
     * @param unit the new unit (e.g., "giờ", "người", "bộ", "lần")
     * @return the updated service
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    WeddingServiceResponse updateUnit(UUID id, String unit);

    /**
     * Gets total count of wedding services for current tenant.
     *
     * @return total count
     */
    long getTotalCount();

    /**
     * Checks if tenant can add more wedding services (max 20 per QD2).
     *
     * @return true if under limit
     */
    boolean canAddMore();

    /**
     * Gets the remaining capacity for adding new services.
     *
     * @return number of services that can still be added (max 20 - current count)
     */
    int getRemainingCapacity();

    // ==================== Batch Operations ====================

    /**
     * Gets multiple wedding services by their IDs.
     *
     * @param ids the list of service IDs
     * @return list of services (only found ones)
     */
    List<WeddingServiceResponse> getByIds(List<UUID> ids);

    /**
     * Gets multiple active wedding services by their IDs.
     * Used for booking validation.
     *
     * @param ids the list of service IDs
     * @return list of active services (only found and active ones)
     */
    List<WeddingServiceResponse> getActiveByIds(List<UUID> ids);

    /**
     * Calculates total price for a service with given quantity.
     *
     * @param id       the service ID
     * @param quantity the quantity
     * @return total price (unitPrice * quantity)
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     * @throws com.goatweddings.common.exception.BadRequestException if quantity <= 0
     */
    BigDecimal calculateTotalPrice(UUID id, int quantity);

    Map<String, List<String>> checkDuplicates(List<String> codes, List<String> names, List<String> imagePaths);
}
