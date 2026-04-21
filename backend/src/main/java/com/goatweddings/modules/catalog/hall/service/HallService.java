package com.goatweddings.modules.catalog.hall.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.catalog.hall.dto.HallRequest;
import com.goatweddings.modules.catalog.hall.dto.HallResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * Service interface for Hall management (BM1).
 * Provides CRUD operations and business logic for wedding halls.
 *
 * <p>All operations are tenant-aware and use the current tenant context.</p>
 *
 * @see com.goatweddings.modules.catalog.hall.entity.Hall
 */
public interface HallService {

    // ==================== CRUD Operations ====================

    /**
     * Creates a new hall.
     *
     * @param request the hall data
     * @return the created hall
     */
    HallResponse create(HallRequest request);

    /**
     * Gets a hall by ID.
     *
     * @param id the hall ID
     * @return the hall
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    HallResponse getById(UUID id);

    /**
     * Gets all halls with pagination.
     *
     * @param pageable pagination parameters
     * @return paginated list of halls
     */
    PagedResponse<HallResponse> getAll(Pageable pageable);

    /**
     * Updates an existing hall.
     *
     * @param id      the hall ID
     * @param request the updated data
     * @return the updated hall
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    HallResponse update(UUID id, HallRequest request);

    /**
     * Deletes a hall (soft delete).
     *
     * @param id the hall ID
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     * @throws com.goatweddings.common.exception.BadRequestException if hall has active bookings
     */
    void delete(UUID id);

    // ==================== Query Operations ====================

    /**
     * Gets a hall by name.
     *
     * @param name the hall name
     * @return the hall
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    HallResponse getByName(String name);

    /**
     * Gets all active halls.
     *
     * @return list of active halls
     */
    List<HallResponse> getAllActive();

    /**
     * Gets all halls (without pagination).
     *
     * @return list of all halls
     */
    List<HallResponse> getAllList();

    /**
     * Gets all halls by hall type.
     *
     * @param hallTypeId the hall type ID
     * @return list of halls
     */
    List<HallResponse> getByHallType(UUID hallTypeId);

    /**
     * Gets all active halls by hall type.
     *
     * @param hallTypeId the hall type ID
     * @return list of active halls
     */
    List<HallResponse> getActiveByHallType(UUID hallTypeId);

    /**
     * Searches halls by name (case-insensitive).
     *
     * @param nameSearch the search term
     * @return list of matching halls
     */
    List<HallResponse> searchByName(String nameSearch);

    /**
     * Checks if a hall name exists.
     *
     * @param name the hall name
     * @return true if exists
     */
    boolean existsByName(String name);

    /**
     * Checks if a hall name exists (excluding a specific ID).
     * Used for update validation.
     *
     * @param name      the hall name
     * @param excludeId the ID to exclude from check
     * @return true if exists
     */
    boolean existsByNameAndIdNot(String name, UUID excludeId);

    // ==================== Business Operations ====================

    /**
     * Activates a hall.
     *
     * @param id the hall ID
     * @return the activated hall
     */
    HallResponse activate(UUID id);

    /**
     * Deactivates a hall.
     *
     * @param id the hall ID
     * @return the deactivated hall
     */
    HallResponse deactivate(UUID id);

    /**
     * Updates the hall type for a hall.
     *
     * @param id         the hall ID
     * @param hallTypeId the new hall type ID
     * @return the updated hall
     */
    HallResponse updateHallType(UUID id, UUID hallTypeId);

    /**
     * Updates the maximum tables for a hall.
     *
     * @param id        the hall ID
     * @param maxTables the new max tables (1-500)
     * @return the updated hall
     */
    HallResponse updateMaxTables(UUID id, Integer maxTables);

    /**
     * Gets halls that can accommodate a minimum number of tables.
     *
     * @param minTables minimum table count required
     * @return list of halls
     */
    List<HallResponse> getByMinCapacity(int minTables);

    /**
     * Counts halls by hall type.
     *
     * @param hallTypeId the hall type ID
     * @return number of halls
     */
    long countByHallType(UUID hallTypeId);

    /**
     * Gets total table capacity for all active halls.
     *
     * @return sum of maxTables for all active halls
     */
    int getTotalTableCapacity();
}
