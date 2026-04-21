package com.goatweddings.modules.booking.repository;

import com.goatweddings.modules.booking.entity.BookingService;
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
 * Repository for BookingService entity.
 * Provides data access methods for booking service items (junction table).
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_booking_services_tenant_booking (tenant_id, booking_id)</li>
 * </ul>
 *
 * @see BookingService
 */
@Repository
public interface BookingServiceRepository extends JpaRepository<BookingService, UUID> {

    // ==================== Find by Booking ====================

    /**
     * Finds all service items for a booking.
     * Uses index: idx_booking_services_tenant_booking
     *
     * @param bookingId the booking ID
     * @return list of booking services
     */
    List<BookingService> findByBookingId(UUID bookingId);

    /**
     * Finds all service items for a booking with tenant isolation.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return list of booking services
     */
    List<BookingService> findByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Finds all service items for a booking ordered by service name.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return list of booking services ordered by service name
     */
    @Query("""
            SELECT bs FROM BookingService bs
            JOIN FETCH bs.weddingService ws
            WHERE bs.tenantId = :tenantId
              AND bs.bookingId = :bookingId
            ORDER BY ws.name ASC
            """)
    List<BookingService> findByTenantIdAndBookingIdWithService(
            @Param("tenantId") UUID tenantId,
            @Param("bookingId") UUID bookingId);

    // ==================== Find by Service ====================

    /**
     * Finds all bookings that include a specific service.
     *
     * @param tenantId  the tenant ID
     * @param serviceId the wedding service ID
     * @return list of booking services
     */
    List<BookingService> findByTenantIdAndServiceId(UUID tenantId, UUID serviceId);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds booking service by ID and tenant (for security).
     *
     * @param id       the booking service ID
     * @param tenantId the tenant ID
     * @return optional booking service
     */
    Optional<BookingService> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds booking service by booking ID and service ID.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @param serviceId the wedding service ID
     * @return optional booking service
     */
    Optional<BookingService> findByTenantIdAndBookingIdAndServiceId(
            UUID tenantId, UUID bookingId, UUID serviceId);

    // ==================== Delete Operations ====================

    /**
     * Deletes all service items for a booking.
     *
     * @param bookingId the booking ID
     */
    @Modifying
    void deleteByBookingId(UUID bookingId);

    /**
     * Deletes all service items for a booking with tenant isolation.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     */
    @Modifying
    void deleteByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Deletes a specific service item from a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @param serviceId the wedding service ID
     */
    @Modifying
    void deleteByTenantIdAndBookingIdAndServiceId(UUID tenantId, UUID bookingId, UUID serviceId);

    // ==================== Existence Checks ====================

    /**
     * Checks if a service item exists in a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @param serviceId the wedding service ID
     * @return true if exists
     */
    boolean existsByTenantIdAndBookingIdAndServiceId(UUID tenantId, UUID bookingId, UUID serviceId);

    /**
     * Checks if any service items exist for a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return true if booking has services
     */
    boolean existsByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Checks if a service is used in any booking.
     * Useful before deleting a service.
     *
     * @param tenantId  the tenant ID
     * @param serviceId the wedding service ID
     * @return true if service is used
     */
    boolean existsByTenantIdAndServiceId(UUID tenantId, UUID serviceId);

    // ==================== Count Queries ====================

    /**
     * Counts service items for a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return count of services in booking
     */
    long countByTenantIdAndBookingId(UUID tenantId, UUID bookingId);

    /**
     * Counts bookings that include a specific service.
     *
     * @param tenantId  the tenant ID
     * @param serviceId the wedding service ID
     * @return count of bookings with this service
     */
    long countByTenantIdAndServiceId(UUID tenantId, UUID serviceId);

    // ==================== Aggregation Queries ====================

    /**
     * Calculates total service amount for a booking.
     * Sum of (unitPrice * quantity) for all services.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return total service amount or null if no services
     */
    @Query("""
            SELECT SUM(bs.unitPrice * bs.quantity)
            FROM BookingService bs
            WHERE bs.tenantId = :tenantId
              AND bs.bookingId = :bookingId
            """)
    BigDecimal calculateTotalServiceAmount(
            @Param("tenantId") UUID tenantId,
            @Param("bookingId") UUID bookingId);

    /**
     * Calculates total quantity of all service items for a booking.
     *
     * @param tenantId  the tenant ID
     * @param bookingId the booking ID
     * @return total quantity
     */
    @Query("""
            SELECT COALESCE(SUM(bs.quantity), 0)
            FROM BookingService bs
            WHERE bs.tenantId = :tenantId
              AND bs.bookingId = :bookingId
            """)
    int calculateTotalQuantity(
            @Param("tenantId") UUID tenantId,
            @Param("bookingId") UUID bookingId);

    // ==================== Batch Operations ====================

    /**
     * Finds all booking services by booking IDs.
     * Useful for loading services for multiple bookings.
     *
     * @param tenantId   the tenant ID
     * @param bookingIds the booking IDs
     * @return list of booking services
     */
    List<BookingService> findByTenantIdAndBookingIdIn(UUID tenantId, List<UUID> bookingIds);

    /**
     * Deletes all service items for multiple bookings.
     *
     * @param tenantId   the tenant ID
     * @param bookingIds the booking IDs
     */
    @Modifying
    void deleteByTenantIdAndBookingIdIn(UUID tenantId, List<UUID> bookingIds);

    // ==================== Statistics Queries ====================

    /**
     * Gets service usage statistics (how many times each service is ordered).
     *
     * @param tenantId the tenant ID
     * @return list of Object[serviceId, serviceName, totalQuantity, orderCount]
     */
    @Query("""
            SELECT bs.serviceId, ws.name, SUM(bs.quantity), COUNT(bs)
            FROM BookingService bs
            JOIN bs.weddingService ws
            WHERE bs.tenantId = :tenantId
            GROUP BY bs.serviceId, ws.name
            ORDER BY SUM(bs.quantity) DESC
            """)
    List<Object[]> getServiceUsageStatistics(@Param("tenantId") UUID tenantId);

    /**
     * Gets top N most ordered services.
     *
     * @param tenantId the tenant ID
     * @param limit    max results
     * @return list of Object[serviceId, serviceName, totalQuantity]
     */
    @Query("""
            SELECT bs.serviceId, ws.name, SUM(bs.quantity) as totalQty
            FROM BookingService bs
            JOIN bs.weddingService ws
            WHERE bs.tenantId = :tenantId
            GROUP BY bs.serviceId, ws.name
            ORDER BY totalQty DESC
            LIMIT :limit
            """)
    List<Object[]> getTopOrderedServices(
            @Param("tenantId") UUID tenantId,
            @Param("limit") int limit);

    /**
     * Gets total revenue by service.
     *
     * @param tenantId the tenant ID
     * @return list of Object[serviceId, serviceName, totalRevenue]
     */
    @Query("""
            SELECT bs.serviceId, ws.name, SUM(bs.unitPrice * bs.quantity) as revenue
            FROM BookingService bs
            JOIN bs.weddingService ws
            WHERE bs.tenantId = :tenantId
            GROUP BY bs.serviceId, ws.name
            ORDER BY revenue DESC
            """)
    List<Object[]> getRevenueByService(@Param("tenantId") UUID tenantId);
}
