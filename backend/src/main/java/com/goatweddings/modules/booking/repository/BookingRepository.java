package com.goatweddings.modules.booking.repository;

import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.Booking.BookingStatus;
import com.goatweddings.modules.booking.entity.Booking.Shift;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Booking entity.
 * Provides data access methods for wedding booking management (BM2).
 *
 * <p>All queries automatically filter out soft-deleted records
 * due to @SQLRestriction on the Booking entity.</p>
 *
 * <p>Available indexes for optimization:</p>
 * <ul>
 *   <li>idx_bookings_tenant_date (tenant_id, wedding_date)</li>
 *   <li>idx_bookings_tenant_status (tenant_id, status)</li>
 *   <li>idx_bookings_tenant_hall (tenant_id, hall_id)</li>
 *   <li>idx_bookings_search (tenant_id, groom_name, bride_name, phone)</li>
 * </ul>
 *
 * @see Booking
 */
@Repository
public interface BookingRepository extends JpaRepository<Booking, UUID> {

    // ==================== Duplicate Check (QD2) ====================

    /**
     * Finds booking by hall, date and shift - for duplicate checking.
     * UNIQUE constraint: (tenant_id, hall_id, wedding_date, shift)
     * Uses this to check if a slot is already booked.
     *
     * @param tenantId    the tenant ID
     * @param hallId      the hall ID
     * @param weddingDate the wedding date
     * @param shift       the shift (MORNING/EVENING)
     * @return optional booking if exists
     */
    Optional<Booking> findByTenantIdAndHallIdAndWeddingDateAndShift(
            UUID tenantId, UUID hallId, LocalDate weddingDate, Shift shift);

    /**
     * Checks if a booking exists for the given hall, date and shift.
     * Used for duplicate validation (QD2).
     *
     * @param tenantId    the tenant ID
     * @param hallId      the hall ID
     * @param weddingDate the wedding date
     * @param shift       the shift
     * @return true if slot is already booked
     */
    boolean existsByTenantIdAndHallIdAndWeddingDateAndShift(
            UUID tenantId, UUID hallId, LocalDate weddingDate, Shift shift);

    /**
     * Checks if a booking exists (excluding a specific ID).
     * Used for update validation.
     *
     * @param tenantId    the tenant ID
     * @param hallId      the hall ID
     * @param weddingDate the wedding date
     * @param shift       the shift
     * @param excludeId   the booking ID to exclude
     * @return true if another booking exists for the slot
     */
    boolean existsByTenantIdAndHallIdAndWeddingDateAndShiftAndIdNot(
            UUID tenantId, UUID hallId, LocalDate weddingDate, Shift shift, UUID excludeId);

    // ==================== Find by Status ====================

    /**
     * Finds all bookings by status.
     * Uses index: idx_bookings_tenant_status
     *
     * @param tenantId the tenant ID
     * @param status   the booking status
     * @return list of bookings
     */
    List<Booking> findByTenantIdAndStatus(UUID tenantId, BookingStatus status);

    /**
     * Finds all bookings by status ordered by wedding date.
     *
     * @param tenantId the tenant ID
     * @param status   the booking status
     * @return list of bookings ordered by date
     */
    List<Booking> findByTenantIdAndStatusOrderByWeddingDateAsc(UUID tenantId, BookingStatus status);

    /**
     * Finds all bookings by status with pagination.
     *
     * @param tenantId the tenant ID
     * @param status   the booking status
     * @param pageable pagination info
     * @return page of bookings
     */
    Page<Booking> findByTenantIdAndStatus(UUID tenantId, BookingStatus status, Pageable pageable);

    /**
     * Finds all bookings by multiple statuses.
     *
     * @param tenantId the tenant ID
     * @param statuses list of statuses
     * @return list of bookings
     */
    List<Booking> findByTenantIdAndStatusIn(UUID tenantId, List<BookingStatus> statuses);

    // ==================== Search by Customer Info ====================

    /**
     * Searches bookings by groom name (case-insensitive).
     * Uses index: idx_bookings_search
     *
     * @param tenantId  the tenant ID
     * @param groomName the groom name search term
     * @return list of matching bookings
     */
    List<Booking> findByTenantIdAndGroomNameContainingIgnoreCase(UUID tenantId, String groomName);

    /**
     * Searches bookings by bride name (case-insensitive).
     *
     * @param tenantId  the tenant ID
     * @param brideName the bride name search term
     * @return list of matching bookings
     */
    List<Booking> findByTenantIdAndBrideNameContainingIgnoreCase(UUID tenantId, String brideName);

    /**
     * Searches bookings by phone number.
     *
     * @param tenantId the tenant ID
     * @param phone    the phone number search term
     * @return list of matching bookings
     */
    List<Booking> findByTenantIdAndPhoneContaining(UUID tenantId, String phone);

    /**
     * Searches bookings by groom name, bride name, or phone (OR condition).
     * Comprehensive search for BM3 (Tra cứu tiệc cưới).
     *
     * @param tenantId   the tenant ID
     * @param groomName  groom name search term
     * @param brideName  bride name search term
     * @param phone      phone search term
     * @return list of matching bookings
     */
    @Query("""
            SELECT b FROM Booking b
            WHERE b.tenantId = :tenantId
              AND (LOWER(b.groomName) LIKE LOWER(CONCAT('%', :groomName, '%'))
                   OR LOWER(b.brideName) LIKE LOWER(CONCAT('%', :brideName, '%'))
                   OR b.phone LIKE CONCAT('%', :phone, '%'))
            ORDER BY b.weddingDate DESC
            """)
    List<Booking> searchByGroomOrBrideOrPhone(
            @Param("tenantId") UUID tenantId,
            @Param("groomName") String groomName,
            @Param("brideName") String brideName,
            @Param("phone") String phone);

    /**
     * Searches bookings by a single search term across groom, bride, phone.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @return list of matching bookings
     */
    @Query("""
            SELECT b FROM Booking b
            WHERE b.tenantId = :tenantId
              AND (LOWER(b.groomName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR LOWER(b.brideName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR b.phone LIKE CONCAT('%', :searchTerm, '%')
                   OR LOWER(b.code) LIKE LOWER(CONCAT('%', :searchTerm, '%')))
            ORDER BY b.weddingDate DESC
            """)
    List<Booking> searchByKeyword(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm);

    /**
     * Searches bookings with pagination.
     *
     * @param tenantId   the tenant ID
     * @param searchTerm the search term
     * @param pageable   pagination info
     * @return page of matching bookings
     */
    @Query("""
            SELECT b FROM Booking b
            WHERE b.tenantId = :tenantId
              AND (LOWER(b.groomName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR LOWER(b.brideName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR b.phone LIKE CONCAT('%', :searchTerm, '%')
                   OR LOWER(b.code) LIKE LOWER(CONCAT('%', :searchTerm, '%')))
            """)
    Page<Booking> searchByKeyword(
            @Param("tenantId") UUID tenantId,
            @Param("searchTerm") String searchTerm,
            Pageable pageable);

    // ==================== Find by Date ====================

    /**
     * Finds all bookings for a specific date.
     * Uses index: idx_bookings_tenant_date
     *
     * @param tenantId    the tenant ID
     * @param weddingDate the wedding date
     * @return list of bookings
     */
    List<Booking> findByTenantIdAndWeddingDate(UUID tenantId, LocalDate weddingDate);

    /**
     * Finds all bookings within a date range.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date (inclusive)
     * @param endDate   end date (inclusive)
     * @return list of bookings
     */
    List<Booking> findByTenantIdAndWeddingDateBetween(
            UUID tenantId, LocalDate startDate, LocalDate endDate);

    /**
     * Finds all bookings within a date range with pagination.
     *
     * @param tenantId  the tenant ID
     * @param startDate start date
     * @param endDate   end date
     * @param pageable  pagination info
     * @return page of bookings
     */
    Page<Booking> findByTenantIdAndWeddingDateBetween(
            UUID tenantId, LocalDate startDate, LocalDate endDate, Pageable pageable);

    /**
     * Finds all upcoming bookings (future dates).
     *
     * @param tenantId the tenant ID
     * @param fromDate from date (usually today)
     * @return list of upcoming bookings
     */
    List<Booking> findByTenantIdAndWeddingDateGreaterThanEqualOrderByWeddingDateAsc(
            UUID tenantId, LocalDate fromDate);

    /**
     * Finds all past bookings.
     *
     * @param tenantId the tenant ID
     * @param toDate   to date (usually today)
     * @return list of past bookings
     */
    List<Booking> findByTenantIdAndWeddingDateLessThanOrderByWeddingDateDesc(
            UUID tenantId, LocalDate toDate);

    // ==================== Find by Hall ====================

    /**
     * Finds all bookings for a specific hall.
     * Uses index: idx_bookings_tenant_hall
     *
     * @param tenantId the tenant ID
     * @param hallId   the hall ID
     * @return list of bookings
     */
    List<Booking> findByTenantIdAndHallId(UUID tenantId, UUID hallId);

    /**
     * Finds all bookings for a hall within a date range.
     *
     * @param tenantId  the tenant ID
     * @param hallId    the hall ID
     * @param startDate start date
     * @param endDate   end date
     * @return list of bookings
     */
    List<Booking> findByTenantIdAndHallIdAndWeddingDateBetween(
            UUID tenantId, UUID hallId, LocalDate startDate, LocalDate endDate);

    /**
     * Checks if a hall has any bookings.
     * Useful before deleting a hall.
     *
     * @param tenantId the tenant ID
     * @param hallId   the hall ID
     * @return true if hall has bookings
     */
    boolean existsByTenantIdAndHallId(UUID tenantId, UUID hallId);

    // ==================== Find by ID with Tenant ====================

    /**
     * Finds booking by ID and tenant (for security).
     *
     * @param id       the booking ID
     * @param tenantId the tenant ID
     * @return optional booking
     */
    Optional<Booking> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds booking by code and tenant.
     *
     * @param tenantId the tenant ID
     * @param code     the booking code
     * @return optional booking
     */
    Optional<Booking> findByTenantIdAndCode(UUID tenantId, String code);

    // ==================== Find All with Tenant ====================

    /**
     * Finds all bookings for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of bookings
     */
    List<Booking> findByTenantId(UUID tenantId);

    /**
     * Finds all bookings for a tenant ordered by wedding date descending.
     *
     * @param tenantId the tenant ID
     * @return list of bookings
     */
    List<Booking> findByTenantIdOrderByWeddingDateDesc(UUID tenantId);

    /**
     * Finds all bookings for a tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination info
     * @return page of bookings
     */
    Page<Booking> findByTenantId(UUID tenantId, Pageable pageable);

    // ==================== Count Queries ====================

    /**
     * Counts all bookings for a tenant.
     *
     * @param tenantId the tenant ID
     * @return total count
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts bookings by status.
     *
     * @param tenantId the tenant ID
     * @param status   the booking status
     * @return count
     */
    long countByTenantIdAndStatus(UUID tenantId, BookingStatus status);

    /**
     * Counts bookings for a date.
     *
     * @param tenantId    the tenant ID
     * @param weddingDate the wedding date
     * @return count
     */
    long countByTenantIdAndWeddingDate(UUID tenantId, LocalDate weddingDate);

    /**
     * Counts bookings for a hall.
     *
     * @param tenantId the tenant ID
     * @param hallId   the hall ID
     * @return count
     */
    long countByTenantIdAndHallId(UUID tenantId, UUID hallId);

    // ==================== Advanced Search (BM3) ====================

    /**
     * Advanced search with multiple filters for BM3 (Tra cứu tiệc cưới).
     *
     * @param tenantId    the tenant ID
     * @param weddingDate optional wedding date filter
     * @param searchTerm  optional search term for groom/bride/phone
     * @return list of matching bookings
     */
    @Query("""
            SELECT b FROM Booking b
            WHERE b.tenantId = :tenantId
              AND (:weddingDate IS NULL OR b.weddingDate = :weddingDate)
              AND (:searchTerm IS NULL OR :searchTerm = ''
                   OR LOWER(b.groomName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR LOWER(b.brideName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR b.phone LIKE CONCAT('%', :searchTerm, '%'))
            ORDER BY b.weddingDate DESC
            """)
    List<Booking> advancedSearch(
            @Param("tenantId") UUID tenantId,
            @Param("weddingDate") LocalDate weddingDate,
            @Param("searchTerm") String searchTerm);

    /**
     * Full advanced search with all filters.
     *
     * @param tenantId    the tenant ID
     * @param hallId      optional hall filter
     * @param status      optional status filter
     * @param startDate   optional start date filter
     * @param endDate     optional end date filter
     * @param searchTerm  optional search term
     * @param pageable    pagination info
     * @return page of matching bookings
     */
    @Query("""
            SELECT b FROM Booking b
            WHERE b.tenantId = :tenantId
              AND (:hallId IS NULL OR b.hallId = :hallId)
              AND (:status IS NULL OR b.status = :status)
              AND (:startDate IS NULL OR b.weddingDate >= :startDate)
              AND (:endDate IS NULL OR b.weddingDate <= :endDate)
              AND (:searchTerm IS NULL OR :searchTerm = ''
                   OR LOWER(b.groomName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR LOWER(b.brideName) LIKE LOWER(CONCAT('%', :searchTerm, '%'))
                   OR b.phone LIKE CONCAT('%', :searchTerm, '%')
                   OR LOWER(b.code) LIKE LOWER(CONCAT('%', :searchTerm, '%')))
            """)
    Page<Booking> fullAdvancedSearch(
            @Param("tenantId") UUID tenantId,
            @Param("hallId") UUID hallId,
            @Param("status") BookingStatus status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("searchTerm") String searchTerm,
            Pageable pageable);

    // ==================== Statistics ====================

    /**
     * Gets booking count by status for dashboard.
     *
     * @param tenantId the tenant ID
     * @return list of Object[status, count]
     */
    @Query("""
            SELECT b.status, COUNT(b)
            FROM Booking b
            WHERE b.tenantId = :tenantId
            GROUP BY b.status
            """)
    List<Object[]> countByStatusGrouped(@Param("tenantId") UUID tenantId);

    /**
     * Gets monthly booking count for reports.
     *
     * @param tenantId the tenant ID
     * @param year     the year
     * @return list of Object[month, count]
     */
    @Query("""
            SELECT MONTH(b.weddingDate), COUNT(b)
            FROM Booking b
            WHERE b.tenantId = :tenantId
              AND YEAR(b.weddingDate) = :year
            GROUP BY MONTH(b.weddingDate)
            ORDER BY MONTH(b.weddingDate)
            """)
    List<Object[]> countByMonthInYear(
            @Param("tenantId") UUID tenantId,
            @Param("year") int year);
}
