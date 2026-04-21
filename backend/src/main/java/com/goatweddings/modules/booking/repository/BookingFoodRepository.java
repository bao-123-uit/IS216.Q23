package com.goatweddings.modules.booking.repository;

import com.goatweddings.modules.booking.entity.BookingFood;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for BookingFood entity.
 * Provides data access methods for booking food items (junction table).
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_booking_foods_tenant_booking (tenant_id, booking_id)</li>
 * </ul>
 *
 * @see BookingFood
 */
@Repository
public interface BookingFoodRepository extends JpaRepository<BookingFood, UUID> {

    // ==================== Find by Booking ====================

    /**
     * Finds all food items for a booking.
     * Uses index: idx_booking_foods_tenant_booking
     *
     * @param bookingId the booking ID
     * @return list of booking foods
     */
    List<BookingFood> findByBookingId(UUID bookingId);

    /**
     * Finds all food items for a booking with tenant isolation.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return list of booking foods
     */
    List<BookingFood> findByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Finds all food items for a booking ordered by food name.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return list of booking foods ordered by food name
     */
    @Query("""
            SELECT bf FROM BookingFood bf
            JOIN FETCH bf.food f
            WHERE bf.tenantId = :tenantId
              AND bf.bookingId = :bookingId
            ORDER BY f.category ASC, f.name ASC
            """)
    List<BookingFood> findByTenantIdAndBookingIdWithFood(
            @Param("tenantId") UUID tenantId,
            @Param("bookingId") UUID bookingId);

    // ==================== Find by Food ====================

    /**
     * Finds all bookings that include a specific food item.
     *
     * @param tenantId the tenant ID
     * @param foodId   the food ID
     * @return list of booking foods
     */
    List<BookingFood> findByTenantIdAndFoodId(UUID tenantId, UUID foodId);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds booking food by ID and tenant (for security).
     *
     * @param id       the booking food ID
     * @param tenantId the tenant ID
     * @return optional booking food
     */
    Optional<BookingFood> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds booking food by booking ID and food ID.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @param foodId    the food ID
     * @return optional booking food
     */
    Optional<BookingFood> findByTenantIdAndBookingIdAndFoodId(
            UUID tenantId, UUID bookingId, UUID foodId);

    // ==================== Delete Operations ====================

    /**
     * Deletes all food items for a booking.
     *
     * @param bookingId the booking ID
     */
    @Modifying
    void deleteByBookingId(UUID bookingId);

    /**
     * Deletes all food items for a booking with tenant isolation.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     */
    @Modifying
    void deleteByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Deletes a specific food item from a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @param foodId    the food ID
     */
    @Modifying
    void deleteByTenantIdAndBookingIdAndFoodId(UUID tenantId, UUID bookingId, UUID foodId);

    // ==================== Existence Checks ====================

    /**
     * Checks if a food item exists in a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @param foodId    the food ID
     * @return true if exists
     */
    boolean existsByTenantIdAndBookingIdAndFoodId(UUID tenantId, UUID bookingId, UUID foodId);

    /**
     * Checks if any food items exist for a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return true if booking has foods
     */
    boolean existsByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Checks if a food is used in any booking.
     * Useful before deleting a food item.
     *
     * @param tenantId the tenant ID
     * @param foodId   the food ID
     * @return true if food is used
     */
    boolean existsByTenantIdAndFoodId(UUID tenantId, UUID foodId);

    // ==================== Count Queries ====================

    /**
     * Counts food items for a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return count of foods in booking
     */
    long countByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Counts bookings that include a specific food.
     *
     * @param tenantId the tenant ID
     * @param foodId   the food ID
     * @return count of bookings with this food
     */
    long countByTenantIdAndFoodId(UUID tenantId, UUID foodId);

    // ==================== Aggregation Queries ====================

    /**
     * Calculates total food amount for a booking.
     * Sum of (unitPrice * quantity) for all foods.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return total food amount or null if no foods
     */
    @Query("""
            SELECT SUM(bf.unitPrice * bf.quantity)
            FROM BookingFood bf
            WHERE bf.tenantId = :tenantId
              AND bf.bookingId = :bookingId
            """)
    BigDecimal calculateTotalFoodAmount(
            @Param("tenantId") UUID tenantId,
            @Param("bookingId") UUID bookingId);

    /**
     * Calculates total quantity of all food items for a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return total quantity
     */
    @Query("""
            SELECT COALESCE(SUM(bf.quantity), 0)
            FROM BookingFood bf
            WHERE bf.tenantId = :tenantId
              AND bf.bookingId = :bookingId
            """)
    int calculateTotalQuantity(
            @Param("tenantId") UUID tenantId,
            @Param("bookingId") UUID bookingId);

    // ==================== Batch Operations ====================

    /**
     * Finds all booking foods by booking IDs.
     * Useful for loading foods for multiple bookings.
     *
     * @param tenantId   the tenant ID
     * @param bookingIds the booking IDs
     * @return list of booking foods
     */
    List<BookingFood> findByTenantIdAndBookingIdIn(UUID tenantId, List<UUID> bookingIds);

    /**
     * Deletes all food items for multiple bookings.
     *
     * @param tenantId   the tenant ID
     * @param bookingIds the booking IDs
     */
    @Modifying
    void deleteByTenantIdAndBookingIdIn(UUID tenantId, List<UUID> bookingIds);

    // ==================== Staff Assignment Queries ====================

    /**
     * Finds all bookings (from foods OR services) where the staff is assigned.
     * Used for rendering the work calendar on the staff detail page.
     * Returns Object[]: [id::text, code, groom_name, bride_name, wedding_date::text, shift::text]
     *
     * @param tenantId tenant ID as string
     * @param staffId  staff user ID as string
     * @return list of Object[] rows
     */
    @Query(value = """
            SELECT DISTINCT b.id::text        AS id,
                            b.code            AS code,
                            b.groom_name      AS groom_name,
                            b.bride_name      AS bride_name,
                            b.wedding_date::text AS wedding_date,
                            b.shift::text     AS shift
            FROM bkg_booking_foods bf
            JOIN bkg_bookings b ON b.id = bf.booking_id
            WHERE bf.tenant_id = CAST(:tenantId AS uuid)
              AND CAST(:staffId AS uuid) = ANY(bf.assigned_staff_ids)
            UNION
            SELECT DISTINCT b.id::text,
                            b.code,
                            b.groom_name,
                            b.bride_name,
                            b.wedding_date::text,
                            b.shift::text
            FROM bkg_booking_services bs
            JOIN bkg_bookings b ON b.id = bs.booking_id
            WHERE bs.tenant_id = CAST(:tenantId AS uuid)
              AND CAST(:staffId AS uuid) = ANY(bs.assigned_staff_ids)
            ORDER BY wedding_date
            """, nativeQuery = true)
    List<Object[]> findAssignedBookingsByStaff(
            @Param("tenantId") String tenantId,
            @Param("staffId") String staffId);

    // ==================== Statistics Queries ====================

    /**
     * Gets food usage statistics (how many times each food is ordered).
     *
     * @param tenantId the tenant ID
     * @return list of Object[foodId, foodName, totalQuantity, orderCount]
     */
    @Query("""
            SELECT bf.foodId, f.name, SUM(bf.quantity), COUNT(bf)
            FROM BookingFood bf
            JOIN bf.food f
            WHERE bf.tenantId = :tenantId
            GROUP BY bf.foodId, f.name
            ORDER BY SUM(bf.quantity) DESC
            """)
    List<Object[]> getFoodUsageStatistics(@Param("tenantId") UUID tenantId);

    /**
     * Gets top N most ordered foods.
     *
     * @param tenantId the tenant ID
     * @param limit    max results
     * @return list of Object[foodId, foodName, totalQuantity]
     */
    @Query("""
            SELECT bf.foodId, f.name, SUM(bf.quantity) as totalQty
            FROM BookingFood bf
            JOIN bf.food f
            WHERE bf.tenantId = :tenantId
            GROUP BY bf.foodId, f.name
            ORDER BY totalQty DESC
            LIMIT :limit
            """)
    List<Object[]> getTopOrderedFoods(
            @Param("tenantId") UUID tenantId,
            @Param("limit") int limit);
}
