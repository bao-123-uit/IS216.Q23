package com.goatweddings.modules.booking.service;

import com.goatweddings.common.dto.PagedResponse;
import com.goatweddings.common.exception.BadRequestException;
import com.goatweddings.common.exception.ResourceNotFoundException;
import com.goatweddings.common.security.TenantContext;
import com.goatweddings.modules.booking.dto.BookingRequest;
import com.goatweddings.modules.booking.dto.BookingResponse;
import com.goatweddings.modules.booking.dto.BookingSearchRequest;
import com.goatweddings.modules.booking.dto.StaffAssignedBookingResponse;
import com.goatweddings.modules.booking.entity.Booking;
import com.goatweddings.modules.booking.entity.Booking.BookingStatus;
import com.goatweddings.modules.booking.entity.Booking.Shift;
import com.goatweddings.modules.booking.entity.BookingFood;
import com.goatweddings.modules.booking.entity.BookingService;
import com.goatweddings.modules.booking.repository.BookingFoodRepository;
import com.goatweddings.modules.booking.repository.BookingRepository;
import com.goatweddings.modules.booking.repository.BookingServiceRepository;
import com.goatweddings.modules.catalog.food.entity.Food;
import com.goatweddings.modules.catalog.food.repository.FoodRepository;
import com.goatweddings.modules.catalog.hall.entity.Hall;
import com.goatweddings.modules.catalog.hall.repository.HallRepository;
import com.goatweddings.modules.catalog.service.entity.WeddingService;
import com.goatweddings.modules.catalog.service.repository.WeddingServiceRepository;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.tenant.repository.TenantRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Implementation of BookingService.
 * Handles wedding booking business logic including validation and price snapshot.
 *
 * <p>Business Rules:</p>
 * <ul>
 *   <li>QD1: Table price >= hall type minimum price</li>
 *   <li>QD2: hall + date + shift must be unique (no double booking)</li>
 *   <li>Total tables (tableCount + reserveTables) <= hall maxTables</li>
 *   <li>Price snapshot: capture food/service prices at booking time</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookingServiceImpl implements com.goatweddings.modules.booking.service.BookingService {

    private final BookingRepository bookingRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final BookingServiceRepository bookingServiceRepository;
    private final HallRepository hallRepository;
    private final FoodRepository foodRepository;
    private final WeddingServiceRepository weddingServiceRepository;
    private final TenantRepository tenantRepository;

    @PersistenceContext
    private EntityManager entityManager;

    // ==================== Create Booking ====================

    /**
     * Creates a new booking with full validation and price snapshot.
     *
     * <p>Business Logic:</p>
     * <ol>
     *   <li>Validate hall is active</li>
     *   <li>Check tablePrice >= hall type minPrice (QD1)</li>
     *   <li>Check totalTables <= hall maxTables</li>
     *   <li>Check no duplicate booking: hall + date + shift (QD2)</li>
     *   <li>Generate booking code</li>
     *   <li>Snapshot food and service prices</li>
     *   <li>Save booking, foods, and services</li>
     * </ol>
     */
    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public BookingResponse create(BookingRequest request) {
        UUID tenantId = getCurrentTenantId();
        Tenant tenant = getTenant(tenantId);

        // 1. Validate hall is active
        Hall hall = hallRepository.findByIdAndTenantIdAndIsActiveTrue(request.getHallId(), tenantId)
                .orElseThrow(() -> new BadRequestException("Sảnh không tồn tại hoặc không hoạt động"));

        // 2. Check price >= minPrice (QD1)
        BigDecimal minPrice = hall.getHallType().getMinTablePrice();
        if (request.getTablePrice().compareTo(minPrice) < 0) {
            throw new BadRequestException(
                    String.format("Đơn giá bàn phải >= %,.0f VND (giá tối thiểu loại sảnh %s)",
                            minPrice, hall.getHallTypeCode()));
        }

        // 3. Check tables <= maxTables
        int totalTables = request.getTotalTables();
        if (totalTables > hall.getMaxTables()) {
            throw new BadRequestException(
                    String.format("Tổng số bàn (%d) vượt quá sức chứa sảnh (%d bàn)",
                            totalTables, hall.getMaxTables()));
        }

        // 4. Check duplicate (QD2): hall + date + shift must be unique
        if (bookingRepository.existsByTenantIdAndHallIdAndWeddingDateAndShift(
                tenantId, request.getHallId(), request.getWeddingDate(), request.getShift())) {
            throw new BadRequestException(
                    String.format("Sảnh %s đã được đặt vào ngày %s ca %s",
                            hall.getName(),
                            request.getWeddingDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                            request.getShift() == Shift.MORNING ? "Sáng" : "Tối"));
        }

        // 5. Generate booking code
        String bookingCode = generateBookingCode(tenantId, request.getWeddingDate());

        // Build booking entity
        Booking booking = Booking.builder()
                .tenant(tenant)
                .code(bookingCode)
                .hall(hall)
                .groomName(request.getGroomName())
                .brideName(request.getBrideName())
                .phone(request.getPhone())
                .weddingDate(request.getWeddingDate())
                .shift(request.getShift())
                .tableCount(request.getTableCount())
                .reserveTables(request.getReserveTablesOrZero())
                .tablePrice(request.getTablePrice())
                .depositAmount(request.getDepositAmountOrZero())
                .status(BookingStatus.PENDING)
                .notes(request.getNotes())
                .hallAssignedStaffIds(request.getHallAssignedStaffIds() != null
                        ? request.getHallAssignedStaffIds().toArray(new UUID[0])
                        : new UUID[0])
                .build();

        // Save booking first to get ID
        booking = bookingRepository.save(booking);
        log.info("Created booking: {} for tenant: {}", bookingCode, tenantId);

        // 6. Snapshot food prices and save
        List<BookingFood> bookingFoods = new ArrayList<>();
        if (request.hasFoods()) {
            bookingFoods = createBookingFoods(tenant, booking, request.getFoods(), tenantId);
        }

        // 7. Snapshot service prices and save
        List<BookingService> bookingServices = new ArrayList<>();
        if (request.hasServices()) {
            bookingServices = createBookingServices(tenant, booking, request.getServices(), tenantId);
        }

        return BookingResponse.fromEntityWithDetails(booking, bookingFoods, bookingServices);
    }

    // ==================== Update Booking ====================

    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public BookingResponse update(Long id, BookingRequest request) {
        // Convert Long to UUID - use the UUID-based method
        return update(UUID.fromString(id.toString()), request);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public BookingResponse update(UUID id, BookingRequest request) {
        UUID tenantId = getCurrentTenantId();
        Tenant tenant = getTenant(tenantId);

        // Find existing booking
        Booking booking = bookingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đặt tiệc"));

        // Check if booking is editable
        if (!booking.isEditable()) {
            throw new BadRequestException("Không thể chỉnh sửa đặt tiệc đã hoàn thành hoặc đã hủy");
        }

        // 1. Validate hall is active
        Hall hall = hallRepository.findByIdAndTenantIdAndIsActiveTrue(request.getHallId(), tenantId)
                .orElseThrow(() -> new BadRequestException("Sảnh không tồn tại hoặc không hoạt động"));

        // 2. Check price >= minPrice (QD1)
        BigDecimal minPrice = hall.getHallType().getMinTablePrice();
        if (request.getTablePrice().compareTo(minPrice) < 0) {
            throw new BadRequestException(
                    String.format("Đơn giá bàn phải >= %,.0f VND (giá tối thiểu loại sảnh %s)",
                            minPrice, hall.getHallTypeCode()));
        }

        // 3. Check tables <= maxTables
        int totalTables = request.getTotalTables();
        if (totalTables > hall.getMaxTables()) {
            throw new BadRequestException(
                    String.format("Tổng số bàn (%d) vượt quá sức chứa sảnh (%d bàn)",
                            totalTables, hall.getMaxTables()));
        }

        // 4. Check duplicate (QD2) - excluding current booking
        if (bookingRepository.existsByTenantIdAndHallIdAndWeddingDateAndShiftAndIdNot(
                tenantId, request.getHallId(), request.getWeddingDate(), request.getShift(), id)) {
            throw new BadRequestException(
                    String.format("Sảnh %s đã được đặt vào ngày %s ca %s",
                            hall.getName(),
                            request.getWeddingDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                            request.getShift() == Shift.MORNING ? "Sáng" : "Tối"));
        }

        // Update booking fields
        booking.setHall(hall);
        booking.setGroomName(request.getGroomName());
        booking.setBrideName(request.getBrideName());
        booking.setPhone(request.getPhone());
        booking.setWeddingDate(request.getWeddingDate());
        booking.setShift(request.getShift());
        booking.setTableCount(request.getTableCount());
        booking.setReserveTables(request.getReserveTablesOrZero());
        booking.setTablePrice(request.getTablePrice());
        booking.setDepositAmount(request.getDepositAmountOrZero());
        booking.setNotes(request.getNotes());
        booking.setHallAssignedStaffIds(request.getHallAssignedStaffIds() != null
                ? request.getHallAssignedStaffIds().toArray(new UUID[0])
                : new UUID[0]);

        booking = bookingRepository.save(booking);

        // Delete existing foods and services, then recreate
        // Flush deletions to DB immediately to avoid unique constraint violation on re-insert
        bookingFoodRepository.deleteByTenantIdAndBookingId(tenantId, id);
        bookingServiceRepository.deleteByTenantIdAndBookingId(tenantId, id);
        entityManager.flush();

        List<BookingFood> bookingFoods = new ArrayList<>();
        if (request.hasFoods()) {
            bookingFoods = createBookingFoods(tenant, booking, request.getFoods(), tenantId);
        }

        List<BookingService> bookingServices = new ArrayList<>();
        if (request.hasServices()) {
            bookingServices = createBookingServices(tenant, booking, request.getServices(), tenantId);
        }

        log.info("Updated booking: {} for tenant: {}", booking.getCode(), tenantId);
        return BookingResponse.fromEntityWithDetails(booking, bookingFoods, bookingServices);
    }

    // ==================== Find by ID ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public BookingResponse findById(Long id) {
        return findById(UUID.fromString(id.toString()));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public BookingResponse findById(UUID id) {
        UUID tenantId = getCurrentTenantId();

        Booking booking = bookingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đặt tiệc"));

        List<BookingFood> foods = bookingFoodRepository.findByTenantIdAndBookingIdWithFood(tenantId, id);
        List<BookingService> services = bookingServiceRepository.findByTenantIdAndBookingIdWithService(tenantId, id);

        return BookingResponse.fromEntityWithDetails(booking, foods, services);
    }

    // ==================== Search (BM3) ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public PagedResponse<BookingResponse> search(BookingSearchRequest searchRequest, int page, int size) {
        UUID tenantId = getCurrentTenantId();

        // Use CriteriaBuilder for dynamic query
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Booking> cq = cb.createQuery(Booking.class);
        Root<Booking> root = cq.from(Booking.class);

        List<Predicate> predicates = new ArrayList<>();

        // Tenant isolation
        predicates.add(cb.equal(root.get("tenantId"), tenantId));

        // Filter by groomName (partial match, case-insensitive)
        if (searchRequest.getGroomName() != null && !searchRequest.getGroomName().isBlank()) {
            predicates.add(cb.like(
                    cb.lower(root.get("groomName")),
                    "%" + searchRequest.getGroomName().toLowerCase() + "%"));
        }

        // Filter by brideName (partial match, case-insensitive)
        if (searchRequest.getBrideName() != null && !searchRequest.getBrideName().isBlank()) {
            predicates.add(cb.like(
                    cb.lower(root.get("brideName")),
                    "%" + searchRequest.getBrideName().toLowerCase() + "%"));
        }

        // Filter by weddingDate (exact match)
        if (searchRequest.getWeddingDate() != null) {
            predicates.add(cb.equal(root.get("weddingDate"), searchRequest.getWeddingDate()));
        }

        // Filter by hallId
        if (searchRequest.getHallId() != null) {
            predicates.add(cb.equal(root.get("hallId"), searchRequest.getHallId()));
        }

        // Filter by status
        if (searchRequest.getStatus() != null) {
            predicates.add(cb.equal(root.get("status"), searchRequest.getStatus()));
        }

        cq.where(predicates.toArray(new Predicate[0]));
        cq.orderBy(cb.desc(root.get("weddingDate")));

        // Execute count query
        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<Booking> countRoot = countQuery.from(Booking.class);
        countQuery.select(cb.count(countRoot));

        List<Predicate> countPredicates = new ArrayList<>();
        countPredicates.add(cb.equal(countRoot.get("tenantId"), tenantId));
        if (searchRequest.getGroomName() != null && !searchRequest.getGroomName().isBlank()) {
            countPredicates.add(cb.like(cb.lower(countRoot.get("groomName")),
                    "%" + searchRequest.getGroomName().toLowerCase() + "%"));
        }
        if (searchRequest.getBrideName() != null && !searchRequest.getBrideName().isBlank()) {
            countPredicates.add(cb.like(cb.lower(countRoot.get("brideName")),
                    "%" + searchRequest.getBrideName().toLowerCase() + "%"));
        }
        if (searchRequest.getWeddingDate() != null) {
            countPredicates.add(cb.equal(countRoot.get("weddingDate"), searchRequest.getWeddingDate()));
        }
        if (searchRequest.getHallId() != null) {
            countPredicates.add(cb.equal(countRoot.get("hallId"), searchRequest.getHallId()));
        }
        if (searchRequest.getStatus() != null) {
            countPredicates.add(cb.equal(countRoot.get("status"), searchRequest.getStatus()));
        }
        countQuery.where(countPredicates.toArray(new Predicate[0]));
        Long totalElements = entityManager.createQuery(countQuery).getSingleResult();

        // Execute paginated query
        List<Booking> bookings = entityManager.createQuery(cq)
                .setFirstResult(page * size)
                .setMaxResults(size)
                .getResultList();

        List<BookingResponse> content = bookings.stream()
                .map(BookingResponse::fromEntity)
                .toList();

        int totalPages = (int) Math.ceil((double) totalElements / size);

        return PagedResponse.<BookingResponse>builder()
                .content(content)
                .page(page)
                .size(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .build();
    }

    // ==================== Cancel Booking ====================

    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public BookingResponse cancel(Long id) {
        return cancel(UUID.fromString(id.toString()));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public BookingResponse cancel(UUID id) {
        UUID tenantId = getCurrentTenantId();

        Booking booking = bookingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đặt tiệc"));

        booking.cancel(); // Uses entity method with status validation
        booking = bookingRepository.save(booking);

        log.info("Cancelled booking: {} for tenant: {}", booking.getCode(), tenantId);

        List<BookingFood> foods = bookingFoodRepository.findByTenantIdAndBookingId(tenantId, id);
        List<BookingService> services = bookingServiceRepository.findByTenantIdAndBookingId(tenantId, id);

        return BookingResponse.fromEntityWithDetails(booking, foods, services);
    }

    // ==================== Confirm Booking ====================

    @Override
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public BookingResponse confirm(Long id) {
        return confirm(UUID.fromString(id.toString()));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public BookingResponse confirm(UUID id) {
        UUID tenantId = getCurrentTenantId();

        Booking booking = bookingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đặt tiệc"));

        booking.confirm(); // Uses entity method with status validation
        booking = bookingRepository.save(booking);

        log.info("Confirmed booking: {} for tenant: {}", booking.getCode(), tenantId);

        List<BookingFood> foods = bookingFoodRepository.findByTenantIdAndBookingId(tenantId, id);
        List<BookingService> services = bookingServiceRepository.findByTenantIdAndBookingId(tenantId, id);

        return BookingResponse.fromEntityWithDetails(booking, foods, services);
    }

    // ==================== Check Availability ====================

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean checkAvailability(Long hallId, LocalDate weddingDate, String shift) {
        Shift shiftEnum = Shift.valueOf(shift.toUpperCase());
        return checkAvailability(UUID.fromString(hallId.toString()), weddingDate, shiftEnum);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public boolean checkAvailability(UUID hallId, LocalDate weddingDate, Shift shift) {
        UUID tenantId = getCurrentTenantId();

        // Check if hall exists and is active
        if (hallRepository.findByIdAndTenantIdAndIsActiveTrue(hallId, tenantId).isEmpty()) {
            return false;
        }

        // Check if slot is already booked
        return !bookingRepository.existsByTenantIdAndHallIdAndWeddingDateAndShift(
                tenantId, hallId, weddingDate, shift);
    }

    // ==================== Get Bookings by Staff ====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @SuppressWarnings("unchecked")
    public List<StaffAssignedBookingResponse> getByStaffId(UUID staffId) {
        UUID tenantId = getCurrentTenantId();
        String tenantStr = tenantId.toString();
        String staffStr = staffId.toString();
        log.info("getByStaffId: staffId={}, tenantId={}", staffId, tenantId);

        try {
            // Split into two separate queries to avoid UNION positional-parameter count mismatch.
            // In a single UNION query, Hibernate counts ?1/?2 appearing twice each as 4 separate
            // JDBC '?' positions, but only 2 are bound → SQLException.
            String sqlFoods =
                "SELECT DISTINCT b.id::text, b.booking_code, b.groom_name, b.bride_name, " +
                "  b.wedding_date::text, b.shift::text " +
                "FROM bkg_booking_foods bf " +
                "JOIN bkg_bookings b ON b.id = bf.booking_id " +
                "WHERE bf.tenant_id = CAST(?1 AS uuid) AND CAST(?2 AS uuid) = ANY(bf.assigned_staff_ids)";

            List<Object[]> rowsFoods = entityManager.createNativeQuery(sqlFoods)
                    .setParameter(1, tenantStr)
                    .setParameter(2, staffStr)
                    .getResultList();

            String sqlServices =
                "SELECT DISTINCT b.id::text, b.booking_code, b.groom_name, b.bride_name, " +
                "  b.wedding_date::text, b.shift::text " +
                "FROM bkg_booking_services bs " +
                "JOIN bkg_bookings b ON b.id = bs.booking_id " +
                "WHERE bs.tenant_id = CAST(?1 AS uuid) AND CAST(?2 AS uuid) = ANY(bs.assigned_staff_ids)";

            List<Object[]> rowsServices = entityManager.createNativeQuery(sqlServices)
                    .setParameter(1, tenantStr)
                    .setParameter(2, staffStr)
                    .getResultList();

            log.info("getByStaffId: foods={} rows, services={} rows", rowsFoods.size(), rowsServices.size());

            // Merge results, deduplicate by booking ID, sort by weddingDate
            Map<String, StaffAssignedBookingResponse> seen = new LinkedHashMap<>();
            Stream.concat(rowsFoods.stream(), rowsServices.stream()).forEach(row -> {
                String bookingId = String.valueOf(row[0]);
                if (!seen.containsKey(bookingId)) {
                    String groomName = String.valueOf(row[2]);
                    String brideName = String.valueOf(row[3]);
                    seen.put(bookingId, StaffAssignedBookingResponse.builder()
                            .id(bookingId)
                            .code(String.valueOf(row[1]))
                            .groomName(groomName)
                            .brideName(brideName)
                            .coupleDisplayName(groomName + " & " + brideName)
                            .weddingDate(String.valueOf(row[4]))
                            .shift(String.valueOf(row[5]))
                            .build());
                }
            });

            return seen.values().stream()
                    .sorted(Comparator.comparing(StaffAssignedBookingResponse::getWeddingDate))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("getByStaffId FAILED: staffId={}, tenantId={}, error={}", staffId, tenantId, e.getMessage(), e);
            throw e;
        }
    }

    // ==================== Get Bookings by Food ====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @SuppressWarnings("unchecked")
    public List<StaffAssignedBookingResponse> getByFoodId(UUID foodId) {
        UUID tenantId = getCurrentTenantId();
        String tenantStr = tenantId.toString();
        String foodStr = foodId.toString();
        log.info("getByFoodId: foodId={}, tenantId={}", foodId, tenantId);

        try {
            String sql =
                "SELECT DISTINCT b.id::text, b.booking_code, b.groom_name, b.bride_name, " +
                "  b.wedding_date::text, b.shift::text " +
                "FROM bkg_booking_foods bf " +
                "JOIN bkg_bookings b ON b.id = bf.booking_id " +
                "WHERE bf.tenant_id = CAST(?1 AS uuid) AND bf.food_id = CAST(?2 AS uuid) " +
                "  AND b.status::text != 'CANCELLED'";

            List<Object[]> rows = entityManager.createNativeQuery(sql)
                    .setParameter(1, tenantStr)
                    .setParameter(2, foodStr)
                    .getResultList();

            log.info("getByFoodId: {} rows", rows.size());

            Map<String, StaffAssignedBookingResponse> seen = new LinkedHashMap<>();
            rows.forEach(row -> {
                String bookingId = String.valueOf(row[0]);
                if (!seen.containsKey(bookingId)) {
                    String groomName = String.valueOf(row[2]);
                    String brideName = String.valueOf(row[3]);
                    seen.put(bookingId, StaffAssignedBookingResponse.builder()
                            .id(bookingId)
                            .code(String.valueOf(row[1]))
                            .groomName(groomName)
                            .brideName(brideName)
                            .coupleDisplayName(groomName + " & " + brideName)
                            .weddingDate(String.valueOf(row[4]))
                            .shift(String.valueOf(row[5]))
                            .build());
                }
            });

            return seen.values().stream()
                    .sorted(Comparator.comparing(StaffAssignedBookingResponse::getWeddingDate))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("getByFoodId FAILED: foodId={}, tenantId={}, error={}", foodId, tenantId, e.getMessage(), e);
            throw e;
        }
    }

    // ==================== Get Bookings by Service ====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @SuppressWarnings("unchecked")
    public List<StaffAssignedBookingResponse> getByServiceId(UUID serviceId) {
        UUID tenantId = getCurrentTenantId();
        String tenantStr = tenantId.toString();
        String serviceStr = serviceId.toString();
        log.info("getByServiceId: serviceId={}, tenantId={}", serviceId, tenantId);

        try {
            String sql =
                "SELECT DISTINCT b.id::text, b.booking_code, b.groom_name, b.bride_name, " +
                "  b.wedding_date::text, b.shift::text " +
                "FROM bkg_booking_services bs " +
                "JOIN bkg_bookings b ON b.id = bs.booking_id " +
                "WHERE bs.tenant_id = CAST(?1 AS uuid) AND bs.service_id = CAST(?2 AS uuid) " +
                "  AND b.status::text != 'CANCELLED'";

            List<Object[]> rows = entityManager.createNativeQuery(sql)
                    .setParameter(1, tenantStr)
                    .setParameter(2, serviceStr)
                    .getResultList();

            log.info("getByServiceId: {} rows", rows.size());

            Map<String, StaffAssignedBookingResponse> seen = new LinkedHashMap<>();
            rows.forEach(row -> {
                String bookingId = String.valueOf(row[0]);
                if (!seen.containsKey(bookingId)) {
                    String groomName = String.valueOf(row[2]);
                    String brideName = String.valueOf(row[3]);
                    seen.put(bookingId, StaffAssignedBookingResponse.builder()
                            .id(bookingId)
                            .code(String.valueOf(row[1]))
                            .groomName(groomName)
                            .brideName(brideName)
                            .coupleDisplayName(groomName + " & " + brideName)
                            .weddingDate(String.valueOf(row[4]))
                            .shift(String.valueOf(row[5]))
                            .build());
                }
            });

            return seen.values().stream()
                    .sorted(Comparator.comparing(StaffAssignedBookingResponse::getWeddingDate))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("getByServiceId FAILED: serviceId={}, tenantId={}, error={}", serviceId, tenantId, e.getMessage(), e);
            throw e;
        }
    }

    // ==================== Busy Hall Staff ====================

    /**
     * Returns staff UUIDs already assigned as hall staff in bookings on the same date+shift,
     * excluding the given booking (for edit mode). Used by the "Thêm nhân viên" picker.
     */
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<UUID> getBusyHallStaffIds(LocalDate weddingDate, Shift shift, UUID excludeBookingId) {
        UUID tenantId = getCurrentTenantId();
        List<Booking> bookings = bookingRepository.findByTenantIdAndWeddingDate(tenantId, weddingDate);
        return bookings.stream()
                .filter(b -> b.getShift() == shift)
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
                .filter(b -> excludeBookingId == null || !b.getId().equals(excludeBookingId))
                .filter(b -> b.getHallAssignedStaffIds() != null && b.getHallAssignedStaffIds().length > 0)
                .flatMap(b -> java.util.Arrays.stream(b.getHallAssignedStaffIds()))
                .distinct()
                .collect(Collectors.toList());
    }

    // ==================== Get Bookings by Month ====================

    /**
     * Returns all bookings for a given calendar month with full food, service and staff details.
     * Used by the work-schedule calendar (Lịch làm việc) to show which bookings and assigned
     * staff are active on each day/shift.
     */
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public List<BookingResponse> getBookingsByMonth(int year, int month) {
        UUID tenantId = getCurrentTenantId();
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate = startDate.withDayOfMonth(startDate.lengthOfMonth());

        List<Booking> bookings = bookingRepository
                .findByTenantIdAndWeddingDateBetween(tenantId, startDate, endDate);

        return bookings.stream()
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
                .sorted(Comparator.comparing(Booking::getWeddingDate)
                        .thenComparing(Booking::getShift))
                .map(b -> {
                    List<BookingFood> foods = bookingFoodRepository
                            .findByTenantIdAndBookingIdWithFood(tenantId, b.getId());
                    List<BookingService> services = bookingServiceRepository
                            .findByTenantIdAndBookingIdWithService(tenantId, b.getId());
                    return BookingResponse.fromEntityWithDetails(b, foods, services);
                })
                .collect(Collectors.toList());
    }

    // ==================== Helper Methods ====================

    /**
     * Gets current tenant ID from TenantContext.
     * Multi-tenant isolation: Ensures all operations are scoped to the authenticated user's tenant.
     *
     * @return the current tenant UUID
     * @throws IllegalStateException if tenant context is not set
     */
    private UUID getCurrentTenantId() {
        return TenantContext.requireCurrentTenantUUID();
    }

    /**
     * Gets tenant entity by ID.
     */
    private Tenant getTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BadRequestException("Không tìm thấy tenant"));
    }

    /**
     * Generates booking code: TC-YYYYMMDD-XXX
     */
    private String generateBookingCode(UUID tenantId, LocalDate weddingDate) {
        String dateStr = weddingDate.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = bookingRepository.countByTenantIdAndWeddingDate(tenantId, weddingDate);
        return String.format("TC-%s-%03d", dateStr, count + 1);
    }

    /**
     * Creates BookingFood entities with price snapshot.
     */
    private List<BookingFood> createBookingFoods(Tenant tenant, Booking booking,
                                                  List<BookingRequest.BookingFoodItem> foodItems,
                                                  UUID tenantId) {
        List<BookingFood> result = new ArrayList<>();

        for (BookingRequest.BookingFoodItem item : foodItems) {
            // Get food and validate
            Food food = foodRepository.findByIdAndTenantIdAndIsActiveTrue(item.getFoodId(), tenantId)
                    .orElseThrow(() -> new BadRequestException(
                            "Món ăn không tồn tại hoặc không hoạt động: " + item.getFoodId()));

            // Determine price (use provided or current food price)
            BigDecimal unitPrice = item.getUnitPrice() != null
                    ? item.getUnitPrice()
                    : food.getUnitPrice();

            UUID[] staffIds = (item.getAssignedStaffIds() != null && !item.getAssignedStaffIds().isEmpty())
                    ? item.getAssignedStaffIds().toArray(new UUID[0])
                    : null;

            BookingFood bookingFood = BookingFood.builder()
                    .tenant(tenant)
                    .booking(booking)
                    .food(food)
                    .unitPrice(unitPrice) // Price snapshot
                    .quantity(item.getQuantity())
                    .notes(item.getNotes())
                    .assignedStaffIds(staffIds)
                    .build();

            result.add(bookingFoodRepository.save(bookingFood));
        }

        return result;
    }

    /**
     * Creates BookingService entities with price snapshot.
     */
    private List<BookingService> createBookingServices(Tenant tenant, Booking booking,
                                                        List<BookingRequest.BookingServiceItem> serviceItems,
                                                        UUID tenantId) {
        List<BookingService> result = new ArrayList<>();

        for (BookingRequest.BookingServiceItem item : serviceItems) {
            // Get service and validate
            WeddingService service = weddingServiceRepository
                    .findByIdAndTenantIdAndIsActiveTrue(item.getServiceId(), tenantId)
                    .orElseThrow(() -> new BadRequestException(
                            "Dịch vụ không tồn tại hoặc không hoạt động: " + item.getServiceId()));

            // Determine price (use provided or current service price)
            BigDecimal unitPrice = item.getUnitPrice() != null
                    ? item.getUnitPrice()
                    : service.getUnitPrice();

            UUID[] staffIds = (item.getAssignedStaffIds() != null && !item.getAssignedStaffIds().isEmpty())
                    ? item.getAssignedStaffIds().toArray(new UUID[0])
                    : null;

            BookingService bookingService = BookingService.builder()
                    .tenant(tenant)
                    .booking(booking)
                    .weddingService(service)
                    .unitPrice(unitPrice) // Price snapshot
                    .quantity(item.getQuantity())
                    .notes(item.getNotes())
                    .assignedStaffIds(staffIds)
                    .build();

            result.add(bookingServiceRepository.save(bookingService));
        }

        return result;
    }
}
