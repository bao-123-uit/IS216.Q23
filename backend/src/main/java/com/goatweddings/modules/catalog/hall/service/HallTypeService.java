package com.goatweddings.modules.catalog.hall.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.catalog.hall.dto.HallTypeRequest;
import com.goatweddings.modules.catalog.hall.dto.HallTypeResponse;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Service interface for HallType management.
 * Provides CRUD operations and business logic for hall types.
 *
 * <p>All operations are tenant-aware and use the current tenant context.</p>
 *
 * @see com.goatweddings.modules.catalog.hall.entity.HallType
 */
public interface HallTypeService {

    // ==================== CRUD Operations ====================

    /**
     * Creates a new hall type.
     *
     * @param request the hall type data
     * @return the created hall type
     */
    HallTypeResponse create(HallTypeRequest request);

    /**
     * Gets a hall type by ID.
     *
     * @param id the hall type ID
     * @return the hall type
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    HallTypeResponse getById(UUID id);

    /**
     * Gets all hall types with pagination.
     *
     * @param pageable pagination parameters
     * @return paginated list of hall types
     */
    PagedResponse<HallTypeResponse> getAll(Pageable pageable);

    /**
     * Updates an existing hall type.
     *
     * @param id      the hall type ID
     * @param request the updated data
     * @return the updated hall type
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    HallTypeResponse update(UUID id, HallTypeRequest request);

    /**
     * Deletes a hall type (soft delete).
     *
     * @param id the hall type ID
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     * @throws com.goatweddings.common.exception.BusinessException if hall type has associated halls
     */
    void delete(UUID id);

    // ==================== Query Operations ====================

    /**
     * Gets a hall type by code.
     *
     * @param code the hall type code (A, B, C, D, E)
     * @return the hall type
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    HallTypeResponse getByCode(String code);

    /**
     * Gets all active hall types.
     *
     * @return list of active hall types
     */
    List<HallTypeResponse> getAllActive();

    /**
     * Gets all hall types (without pagination).
     *
     * @return list of all hall types
     */
    List<HallTypeResponse> getAllList();

    /**
     * Checks if a hall type code exists.
     *
     * @param code the hall type code
     * @return true if exists
     */
    boolean existsByCode(String code);

    /**
     * Checks if a hall type code exists (excluding a specific ID).
     * Used for update validation.
     *
     * @param code      the hall type code
     * @param excludeId the ID to exclude from check
     * @return true if exists
     */
    boolean existsByCodeAndIdNot(String code, UUID excludeId);

    // ==================== Business Operations ====================

    /**
     * Activates a hall type.
     *
     * @param id the hall type ID
     * @return the activated hall type
     */
    HallTypeResponse activate(UUID id);

    /**
     * Deactivates a hall type.
     *
     * @param id the hall type ID
     * @return the deactivated hall type
     */
    HallTypeResponse deactivate(UUID id);

    /**
     * Updates the minimum table price for a hall type.
     * Price history is automatically tracked by database trigger.
     *
     * @param id       the hall type ID
     * @param newPrice the new minimum price
     * @return the updated hall type
     */
    HallTypeResponse updateMinTablePrice(UUID id, BigDecimal newPrice);

    /**
     * Creates default hall types for current tenant (QD1).
     * Creates types A, B, C, D, E with default prices.
     *
     * @return list of created hall types
     */
    List<HallTypeResponse> createDefaultTypes();

    /**
     * Counts halls using a specific hall type.
     *
     * @param id the hall type ID
     * @return number of halls
     */
    long countHallsByType(UUID id);
}
