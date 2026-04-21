package com.goatweddings.modules.catalog.food.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.modules.catalog.food.dto.FoodRequest;
import com.goatweddings.modules.catalog.food.dto.FoodResponse;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service interface for Food management (QD2).
 * Provides CRUD operations and business logic for food items.
 *
 * <p>All operations are tenant-aware and use the current tenant context.</p>
 * <p>Maximum 100 food items per tenant (QD2).</p>
 *
 * @see com.goatweddings.modules.catalog.food.entity.Food
 */
public interface FoodService {

    // ==================== CRUD Operations ====================

    /**
     * Creates a new food item.
     *
     * @param request the food data
     * @return the created food
     * @throws com.goatweddings.common.exception.BadRequestException if max limit reached (100 items)
     */
    FoodResponse create(FoodRequest request);

    /**
     * Gets a food item by ID.
     *
     * @param id the food ID
     * @return the food
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    FoodResponse getById(UUID id);

    /**
     * Gets all food items with pagination.
     *
     * @param pageable pagination parameters
     * @return paginated list of food items
     */
    PagedResponse<FoodResponse> getAll(Pageable pageable);

    /**
     * Updates an existing food item.
     *
     * @param id      the food ID
     * @param request the updated data
     * @return the updated food
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    FoodResponse update(UUID id, FoodRequest request);

    /**
     * Deletes a food item (soft delete).
     *
     * @param id the food ID
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    void delete(UUID id);

    // ==================== Query Operations ====================

    /**
     * Gets a food item by code.
     *
     * @param code the food code
     * @return the food
     * @throws com.goatweddings.common.exception.ResourceNotFoundException if not found
     */
    FoodResponse getByCode(String code);

    /**
     * Gets all active food items.
     *
     * @return list of active food items
     */
    List<FoodResponse> getAllActive();

    /**
     * Gets all food items (without pagination).
     *
     * @return list of all food items
     */
    List<FoodResponse> getAllList();

    /**
     * Gets all food items by category.
     *
     * @param category the food category (APPETIZER, MAIN_COURSE, DESSERT, BEVERAGE)
     * @return list of food items
     */
    List<FoodResponse> getByCategory(String category);

    /**
     * Gets all active food items by category.
     *
     * @param category the food category
     * @return list of active food items
     */
    List<FoodResponse> getActiveByCategory(String category);

    /**
     * Searches food items by name (case-insensitive).
     *
     * @param nameSearch the search term
     * @return list of matching food items
     */
    List<FoodResponse> searchByName(String nameSearch);

    /**
     * Checks if a food code exists.
     *
     * @param code the food code
     * @return true if exists
     */
    boolean existsByCode(String code);

    /**
     * Checks if a food code exists (excluding a specific ID).
     * Used for update validation.
     *
     * @param code      the food code
     * @param excludeId the ID to exclude from check
     * @return true if exists
     */
    boolean existsByCodeAndIdNot(String code, UUID excludeId);

    // ==================== Business Operations ====================

    /**
     * Activates a food item.
     *
     * @param id the food ID
     * @return the activated food
     */
    FoodResponse activate(UUID id);

    /**
     * Deactivates a food item.
     *
     * @param id the food ID
     * @return the deactivated food
     */
    FoodResponse deactivate(UUID id);

    /**
     * Updates the unit price of a food item.
     * Price history is automatically tracked.
     *
     * @param id       the food ID
     * @param newPrice the new unit price
     * @return the updated food
     */
    FoodResponse updateUnitPrice(UUID id, BigDecimal newPrice);

    /**
     * Updates the category of a food item.
     *
     * @param id       the food ID
     * @param category the new category
     * @return the updated food
     */
    FoodResponse updateCategory(UUID id, String category);

    /**
     * Counts food items by category.
     *
     * @param category the food category
     * @return number of food items
     */
    long countByCategory(String category);

    /**
     * Gets total count of food items for current tenant.
     *
     * @return total count
     */
    long getTotalCount();

    /**
     * Checks if tenant can add more food items (max 100 per QD2).
     *
     * @return true if under limit
     */
    boolean canAddMore();

    /**
     * Batch-checks which food names and image paths from the given lists already exist in the tenant.
     * Used for pre-validation before bulk import to surface conflicts before any row is created.
     *
     * @param names      list of food names to check (case-insensitive)
     * @param imagePaths list of image paths to check (case-insensitive)
     * @return map with keys "duplicateNames" and "duplicateImagePaths" (lowercase values)
     */
    Map<String, List<String>> checkDuplicates(List<String> codes, List<String> names, List<String> imagePaths);
}
