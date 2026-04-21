package com.goatweddings.modules.booking.entity;

import com.goatweddings.modules.catalog.hall.entity.Hall;
import com.goatweddings.modules.system.tenant.entity.Tenant;
import com.goatweddings.modules.system.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Booking entity representing wedding bookings.
 * Maps to table: bkg_bookings
 *
 * <p>Implements BM2 (Biểu Mẫu 2): Wedding booking management.</p>
 *
 * <p>Business Rules:</p>
 * <ul>
 *   <li>Each hall can only have ONE booking per date per shift (UNIQUE constraint)</li>
 *   <li>Shift: MORNING (sáng) or EVENING (tối)</li>
 *   <li>Status flow: PENDING → CONFIRMED → COMPLETED or CANCELLED</li>
 *   <li>Reserve tables must be <= hall's max tables</li>
 *   <li>Table price must meet minimum based on hall type (QD1)</li>
 * </ul>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Multi-tenant isolation via tenant_id</li>
 *   <li>Auto-generated booking code</li>
 *   <li>Soft delete support (deleted_at)</li>
 *   <li>Optimistic locking (version)</li>
 *   <li>Audit trail (created_by, created_at, updated_at)</li>
 * </ul>
 *
 * @see Hall
 * @see Tenant
 * @see Shift
 * @see BookingStatus
 * @see <a href="goatweddings_schema.sql">Database Schema - bkg_bookings</a>
 */
@Entity
@Table(name = "bkg_bookings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_bookings_hall_date_shift",
                        columnNames = {"tenant_id", "hall_id", "wedding_date", "shift"})
        },
        indexes = {
                @Index(name = "idx_bookings_tenant_date", columnList = "tenant_id, wedding_date"),
                @Index(name = "idx_bookings_tenant_status", columnList = "tenant_id, status"),
                @Index(name = "idx_bookings_tenant_hall", columnList = "tenant_id, hall_id"),
                @Index(name = "idx_bookings_search", columnList = "tenant_id, groom_name, bride_name, phone")
        }
)
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Booking {

    // ==================== Shift Enum ====================

    /**
     * Wedding shift (ca tiệc).
     */
    public enum Shift {
        /**
         * Morning shift (Ca sáng).
         */
        MORNING,

        /**
         * Evening shift (Ca tối).
         */
        EVENING
    }

    // ==================== Status Enum ====================

    /**
     * Booking status.
     */
    public enum BookingStatus {
        /**
         * Pending - waiting for confirmation (Chờ xác nhận).
         */
        PENDING,

        /**
         * Confirmed - booking confirmed (Đã xác nhận).
         */
        CONFIRMED,

        /**
         * Completed - wedding completed (Đã hoàn thành).
         */
        COMPLETED,

        /**
         * Cancelled - booking cancelled (Đã hủy).
         */
        CANCELLED
    }

    // ==================== Constants ====================

    /**
     * Minimum tables per booking.
     */
    public static final int MIN_TABLES = 1;

    /**
     * Maximum tables per booking.
     */
    public static final int MAX_TABLES = 500;

    // ==================== Primary Key ====================

    /**
     * Unique identifier (UUID).
     * Generated automatically by PostgreSQL gen_random_uuid().
     */
    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    // ==================== Tenant Relationship ====================

    /**
     * The tenant this booking belongs to.
     * Required - each booking is tenant-specific.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_bookings_tenant"))
    private Tenant tenant;

    /**
     * Direct access to tenant ID without loading the Tenant entity.
     */
    @Column(name = "tenant_id", insertable = false, updatable = false)
    private UUID tenantId;

    // ==================== Booking Code ====================

    /**
     * Booking code (auto-generated).
     * Format: TC-YYYYMMDD-XXX (e.g., TC-20250205-001)
     * Vietnamese: Mã tiệc cưới
     */
    @Size(max = 50, message = "Mã đặt tiệc không được vượt quá 50 ký tự")
    @Column(name = "booking_code", length = 50)
    private String code;

    // ==================== Hall Relationship ====================

    /**
     * The hall for this wedding.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hall_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_bookings_hall"))
    private Hall hall;

    /**
     * Direct access to hall ID without loading the Hall entity.
     */
    @Column(name = "hall_id", insertable = false, updatable = false)
    private UUID hallId;

    // ==================== Customer Data (BM2) ====================

    /**
     * Groom's name (BM2).
     * Vietnamese: Tên chú rể
     */
    @NotBlank(message = "Tên chú rể không được để trống")
    @Size(max = 255, message = "Tên chú rể không được vượt quá 255 ký tự")
    @Column(name = "groom_name", nullable = false, length = 255)
    private String groomName;

    /**
     * Bride's name (BM2).
     * Vietnamese: Tên cô dâu
     */
    @NotBlank(message = "Tên cô dâu không được để trống")
    @Size(max = 255, message = "Tên cô dâu không được vượt quá 255 ký tự")
    @Column(name = "bride_name", nullable = false, length = 255)
    private String brideName;

    /**
     * Contact phone number (BM2).
     * Vietnamese: Số điện thoại
     */
    @NotBlank(message = "Số điện thoại không được để trống")
    @Size(max = 20, message = "Số điện thoại không được vượt quá 20 ký tự")
    @Pattern(regexp = "^[0-9+\\-\\s()]+$", message = "Số điện thoại không hợp lệ")
    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    // ==================== Wedding Details (BM2) ====================

    /**
     * Wedding date (BM2).
     * Vietnamese: Ngày đãi tiệc
     */
    @NotNull(message = "Ngày đãi tiệc không được để trống")
    @Column(name = "wedding_date", nullable = false)
    private LocalDate weddingDate;

    /**
     * Wedding shift - MORNING or EVENING (BM2).
     * Vietnamese: Ca tiệc (Sáng/Tối)
     */
    @NotNull(message = "Ca tiệc không được để trống")
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "shift", nullable = false, length = 20)
    private Shift shift;

    /**
     * Number of tables for guests (BM2).
     * Vietnamese: Số lượng bàn
     */
    @NotNull(message = "Số lượng bàn không được để trống")
    @Min(value = 1, message = "Số lượng bàn phải ít nhất là 1")
    @Max(value = 500, message = "Số lượng bàn không được vượt quá 500")
    @Column(name = "table_count", nullable = false)
    private Integer tableCount;

    /**
     * Number of reserve/backup tables (BM2).
     * Vietnamese: Số bàn dự trữ
     */
    @Builder.Default
    @Min(value = 0, message = "Số bàn dự trữ không được âm")
    @Column(name = "reserve_tables", nullable = false)
    private Integer reserveTables = 0;

    /**
     * Price per table (BM2).
     * Must be >= minimum price from hall type (QD1).
     * Vietnamese: Đơn giá bàn
     */
    @NotNull(message = "Đơn giá bàn không được để trống")
    @DecimalMin(value = "0", message = "Đơn giá bàn phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá bàn không hợp lệ")
    @Column(name = "table_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal tablePrice;

    /**
     * Deposit amount (BM2).
     * Vietnamese: Tiền đặt cọc
     */
    @Builder.Default
    @DecimalMin(value = "0", message = "Tiền đặt cọc phải >= 0")
    @Digits(integer = 13, fraction = 2, message = "Tiền đặt cọc không hợp lệ")
    @Column(name = "deposit_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal depositAmount = BigDecimal.ZERO;

    // ==================== Status ====================

    /**
     * Booking status (BM2).
     * Default: PENDING
     * Vietnamese: Trạng thái
     */
    @Builder.Default
    @NotNull(message = "Trạng thái không được để trống")
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status = BookingStatus.PENDING;

    /**
     * Additional notes.
     * Vietnamese: Ghi chú
     */
    @Size(max = 2000, message = "Ghi chú không được vượt quá 2000 ký tự")
    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /**
     * Hall assigned staff IDs (confirmed hall service staff).
     * Subset of cat_halls.qualified_staff_ids chosen by the user in the booking form.
     */
    @Builder.Default
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "hall_assigned_staff_ids", columnDefinition = "uuid[]")
    private UUID[] hallAssignedStaffIds = new UUID[0];

    // ==================== Optimistic Locking ====================

    /**
     * Version number for optimistic locking.
     */
    @Version
    @Builder.Default
    @Column(name = "version", nullable = false)
    private Integer version = 1;

    // ==================== Audit Fields ====================

    /**
     * User who created this booking.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by",
            foreignKey = @ForeignKey(name = "fk_bookings_created_by"))
    private User createdBy;

    /**
     * Direct access to created by user ID.
     */
    @Column(name = "created_by", insertable = false, updatable = false)
    private UUID createdById;

    /**
     * Record creation timestamp.
     */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /**
     * Record last update timestamp.
     */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /**
     * Soft delete timestamp.
     */
    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    // ==================== Business Methods ====================

    /**
     * Checks if booking is not deleted.
     *
     * @return true if booking is active
     */
    public boolean isActive() {
        return deletedAt == null;
    }

    /**
     * Checks if booking is soft deleted.
     *
     * @return true if deletedAt is not null
     */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Soft deletes this booking.
     */
    public void softDelete() {
        this.deletedAt = OffsetDateTime.now();
    }

    /**
     * Restores a soft-deleted booking.
     */
    public void restore() {
        this.deletedAt = null;
    }

    /**
     * Checks if booking is pending.
     *
     * @return true if status is PENDING
     */
    public boolean isPending() {
        return status == BookingStatus.PENDING;
    }

    /**
     * Checks if booking is confirmed.
     *
     * @return true if status is CONFIRMED
     */
    public boolean isConfirmed() {
        return status == BookingStatus.CONFIRMED;
    }

    /**
     * Checks if booking is completed.
     *
     * @return true if status is COMPLETED
     */
    public boolean isCompleted() {
        return status == BookingStatus.COMPLETED;
    }

    /**
     * Checks if booking is cancelled.
     *
     * @return true if status is CANCELLED
     */
    public boolean isCancelled() {
        return status == BookingStatus.CANCELLED;
    }

    /**
     * Checks if booking can be modified (not completed or cancelled).
     *
     * @return true if booking can be edited
     */
    public boolean isEditable() {
        return status == BookingStatus.PENDING || status == BookingStatus.CONFIRMED;
    }

    /**
     * Confirms the booking.
     *
     * @throws IllegalStateException if not in PENDING status
     */
    public void confirm() {
        if (status != BookingStatus.PENDING) {
            throw new IllegalStateException("Chỉ có thể xác nhận đặt tiệc đang chờ xác nhận");
        }
        this.status = BookingStatus.CONFIRMED;
    }

    /**
     * Completes the booking.
     *
     * @throws IllegalStateException if not in CONFIRMED status
     */
    public void complete() {
        if (status != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Chỉ có thể hoàn thành đặt tiệc đã xác nhận");
        }
        this.status = BookingStatus.COMPLETED;
    }

    /**
     * Cancels the booking.
     *
     * @throws IllegalStateException if already completed or cancelled
     */
    public void cancel() {
        if (status == BookingStatus.COMPLETED || status == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Không thể hủy đặt tiệc đã hoàn thành hoặc đã hủy");
        }
        this.status = BookingStatus.CANCELLED;
    }

    /**
     * Gets total number of tables (table_count + reserve_tables).
     *
     * @return total tables
     */
    public int getTotalTables() {
        return tableCount + (reserveTables != null ? reserveTables : 0);
    }

    /**
     * Calculates base table amount (tableCount * tablePrice).
     * Does not include foods and services.
     *
     * @return base amount
     */
    public BigDecimal calculateTableAmount() {
        return tablePrice.multiply(BigDecimal.valueOf(tableCount));
    }

    /**
     * Gets shift display name in Vietnamese.
     *
     * @return "Sáng" or "Tối"
     */
    public String getShiftDisplayName() {
        return shift == Shift.MORNING ? "Sáng" : "Tối";
    }

    /**
     * Gets status display name in Vietnamese.
     *
     * @return Vietnamese status name
     */
    public String getStatusDisplayName() {
        return switch (status) {
            case PENDING -> "Chờ xác nhận";
            case CONFIRMED -> "Đã xác nhận";
            case COMPLETED -> "Đã hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }

    /**
     * Gets couple display name.
     *
     * @return "groomName & brideName"
     */
    public String getCoupleDisplayName() {
        return groomName + " & " + brideName;
    }

    /**
     * Gets formatted wedding date and shift.
     *
     * @return "dd/MM/yyyy - Ca Sáng/Tối"
     */
    public String getWeddingDateTimeDisplay() {
        return String.format("%s - Ca %s",
                weddingDate.toString(), getShiftDisplayName());
    }

    /**
     * Checks if wedding is in the past.
     *
     * @return true if wedding date is before today
     */
    public boolean isPastWedding() {
        return weddingDate.isBefore(LocalDate.now());
    }

    /**
     * Checks if wedding is today.
     *
     * @return true if wedding date is today
     */
    public boolean isToday() {
        return weddingDate.isEqual(LocalDate.now());
    }

    /**
     * Checks if wedding is in the future.
     *
     * @return true if wedding date is after today
     */
    public boolean isFutureWedding() {
        return weddingDate.isAfter(LocalDate.now());
    }

    // ==================== Lifecycle Callbacks ====================

    /**
     * Initializes defaults before persist.
     */
    @PrePersist
    protected void onCreate() {
        initializeDefaults();
        validateBooking();
    }

    /**
     * Validates before update.
     */
    @PreUpdate
    protected void onUpdate() {
        validateBooking();
    }

    /**
     * Initializes default values.
     */
    private void initializeDefaults() {
        if (status == null) {
            status = BookingStatus.PENDING;
        }
        if (reserveTables == null) {
            reserveTables = 0;
        }
        if (depositAmount == null) {
            depositAmount = BigDecimal.ZERO;
        }
        if (version == null) {
            version = 1;
        }
    }

    /**
     * Validates booking data.
     */
    private void validateBooking() {
        if (tableCount != null && (tableCount < MIN_TABLES || tableCount > MAX_TABLES)) {
            throw new IllegalStateException(
                    String.format("Số bàn phải từ %d đến %d", MIN_TABLES, MAX_TABLES));
        }
        if (reserveTables != null && reserveTables < 0) {
            throw new IllegalStateException("Số bàn dự trữ không được âm");
        }
        if (tablePrice != null && tablePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Đơn giá bàn phải >= 0");
        }
        if (depositAmount != null && depositAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Tiền đặt cọc phải >= 0");
        }
    }

    // ==================== Static Factory Methods ====================

    /**
     * Creates a new Booking with required fields.
     *
     * @param tenant      the tenant
     * @param hall        the hall
     * @param groomName   groom's name
     * @param brideName   bride's name
     * @param phone       contact phone
     * @param weddingDate wedding date
     * @param shift       wedding shift
     * @param tableCount  number of tables
     * @param tablePrice  price per table
     * @return new Booking instance
     */
    public static Booking of(Tenant tenant, Hall hall, String groomName, String brideName,
                             String phone, LocalDate weddingDate, Shift shift,
                             int tableCount, BigDecimal tablePrice) {
        return Booking.builder()
                .tenant(tenant)
                .hall(hall)
                .groomName(groomName)
                .brideName(brideName)
                .phone(phone)
                .weddingDate(weddingDate)
                .shift(shift)
                .tableCount(tableCount)
                .tablePrice(tablePrice)
                .build();
    }

    // ==================== equals & hashCode ====================

    /**
     * Equality based on ID (database identity).
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Booking booking)) return false;
        return id != null && id.equals(booking.id);
    }

    /**
     * HashCode based on class (consistent with JPA proxy).
     */
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Booking{" +
                "id=" + id +
                ", tenantId=" + tenantId +
                ", code='" + code + '\'' +
                ", hallId=" + hallId +
                ", groomName='" + groomName + '\'' +
                ", brideName='" + brideName + '\'' +
                ", weddingDate=" + weddingDate +
                ", shift=" + shift +
                ", tableCount=" + tableCount +
                ", status=" + status +
                ", version=" + version +
                '}';
    }
}
