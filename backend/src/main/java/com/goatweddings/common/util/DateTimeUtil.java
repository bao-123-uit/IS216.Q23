package com.goatweddings.common.util;

import com.goatweddings.common.constant.AppConstants;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;

/**
 * Utility class for date and time operations.
 * Uses Vietnam timezone (Asia/Ho_Chi_Minh) as default.
 */
public final class DateTimeUtil {

    private DateTimeUtil() {
        throw new IllegalStateException("Utility class - cannot be instantiated");
    }

    // ==================== Timezone & Formatters ====================

    public static final ZoneId VIETNAM_ZONE = ZoneId.of(AppConstants.TIMEZONE_DEFAULT);

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern(AppConstants.DATE_FORMAT);
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern(AppConstants.TIME_FORMAT);
    private static final DateTimeFormatter DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern(AppConstants.DATETIME_FORMAT);
    private static final DateTimeFormatter DATETIME_ISO_FORMATTER =
            DateTimeFormatter.ofPattern(AppConstants.DATETIME_ISO_FORMAT);

    // Vietnamese display format
    private static final DateTimeFormatter VN_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter VN_DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // ==================== Current Date/Time ====================

    /**
     * Gets current date in Vietnam timezone.
     */
    public static LocalDate today() {
        return LocalDate.now(VIETNAM_ZONE);
    }

    /**
     * Gets current time in Vietnam timezone.
     */
    public static LocalTime now() {
        return LocalTime.now(VIETNAM_ZONE);
    }

    /**
     * Gets current date-time in Vietnam timezone.
     */
    public static LocalDateTime nowDateTime() {
        return LocalDateTime.now(VIETNAM_ZONE);
    }

    /**
     * Gets current instant.
     */
    public static Instant nowInstant() {
        return Instant.now();
    }

    /**
     * Gets current timestamp in milliseconds.
     */
    public static long nowMillis() {
        return System.currentTimeMillis();
    }

    // ==================== Formatting ====================

    /**
     * Formats date to string (yyyy-MM-dd).
     */
    public static String formatDate(LocalDate date) {
        return date != null ? date.format(DATE_FORMATTER) : null;
    }

    /**
     * Formats time to string (HH:mm:ss).
     */
    public static String formatTime(LocalTime time) {
        return time != null ? time.format(TIME_FORMATTER) : null;
    }

    /**
     * Formats date-time to string (yyyy-MM-dd HH:mm:ss).
     */
    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DATETIME_FORMATTER) : null;
    }

    /**
     * Formats date-time to ISO format (yyyy-MM-dd'T'HH:mm:ss).
     */
    public static String formatDateTimeIso(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DATETIME_ISO_FORMATTER) : null;
    }

    /**
     * Formats date to Vietnamese display format (dd/MM/yyyy).
     */
    public static String formatDateVN(LocalDate date) {
        return date != null ? date.format(VN_DATE_FORMATTER) : null;
    }

    /**
     * Formats date-time to Vietnamese display format (dd/MM/yyyy HH:mm).
     */
    public static String formatDateTimeVN(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(VN_DATETIME_FORMATTER) : null;
    }

    // ==================== Parsing ====================

    /**
     * Parses string to date (yyyy-MM-dd).
     */
    public static Optional<LocalDate> parseDate(String dateStr) {
        if (ValidationUtil.isBlank(dateStr)) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(dateStr.trim(), DATE_FORMATTER));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /**
     * Parses string to date, returns default if invalid.
     */
    public static LocalDate parseDateOrDefault(String dateStr, LocalDate defaultValue) {
        return parseDate(dateStr).orElse(defaultValue);
    }

    /**
     * Parses string to time (HH:mm:ss or HH:mm).
     */
    public static Optional<LocalTime> parseTime(String timeStr) {
        if (ValidationUtil.isBlank(timeStr)) {
            return Optional.empty();
        }
        try {
            String trimmed = timeStr.trim();
            if (trimmed.length() == 5) { // HH:mm format
                trimmed += ":00";
            }
            return Optional.of(LocalTime.parse(trimmed, TIME_FORMATTER));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /**
     * Parses string to date-time (yyyy-MM-dd HH:mm:ss).
     */
    public static Optional<LocalDateTime> parseDateTime(String dateTimeStr) {
        if (ValidationUtil.isBlank(dateTimeStr)) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDateTime.parse(dateTimeStr.trim(), DATETIME_FORMATTER));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /**
     * Parses Vietnamese date format (dd/MM/yyyy).
     */
    public static Optional<LocalDate> parseDateVN(String dateStr) {
        if (ValidationUtil.isBlank(dateStr)) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(dateStr.trim(), VN_DATE_FORMATTER));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    // ==================== Date Calculations ====================

    /**
     * Calculates days between two dates.
     */
    public static long daysBetween(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(start, end);
    }

    /**
     * Calculates months between two dates.
     */
    public static long monthsBetween(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 0;
        }
        return ChronoUnit.MONTHS.between(start, end);
    }

    /**
     * Adds days to a date.
     */
    public static LocalDate addDays(LocalDate date, int days) {
        return date != null ? date.plusDays(days) : null;
    }

    /**
     * Adds months to a date.
     */
    public static LocalDate addMonths(LocalDate date, int months) {
        return date != null ? date.plusMonths(months) : null;
    }

    /**
     * Gets the start of day (00:00:00).
     */
    public static LocalDateTime startOfDay(LocalDate date) {
        return date != null ? date.atStartOfDay() : null;
    }

    /**
     * Gets the end of day (23:59:59.999999999).
     */
    public static LocalDateTime endOfDay(LocalDate date) {
        return date != null ? date.atTime(LocalTime.MAX) : null;
    }

    /**
     * Gets the first day of month.
     */
    public static LocalDate firstDayOfMonth(LocalDate date) {
        return date != null ? date.with(TemporalAdjusters.firstDayOfMonth()) : null;
    }

    /**
     * Gets the last day of month.
     */
    public static LocalDate lastDayOfMonth(LocalDate date) {
        return date != null ? date.with(TemporalAdjusters.lastDayOfMonth()) : null;
    }

    /**
     * Gets the first day of year.
     */
    public static LocalDate firstDayOfYear(LocalDate date) {
        return date != null ? date.with(TemporalAdjusters.firstDayOfYear()) : null;
    }

    /**
     * Gets the last day of year.
     */
    public static LocalDate lastDayOfYear(LocalDate date) {
        return date != null ? date.with(TemporalAdjusters.lastDayOfYear()) : null;
    }

    // ==================== Date Comparisons ====================

    /**
     * Checks if date is today.
     */
    public static boolean isToday(LocalDate date) {
        return date != null && date.equals(today());
    }

    /**
     * Checks if date is in the past.
     */
    public static boolean isPast(LocalDate date) {
        return date != null && date.isBefore(today());
    }

    /**
     * Checks if date is in the future.
     */
    public static boolean isFuture(LocalDate date) {
        return date != null && date.isAfter(today());
    }

    /**
     * Checks if date is today or in the future.
     */
    public static boolean isTodayOrFuture(LocalDate date) {
        return date != null && !date.isBefore(today());
    }

    /**
     * Checks if a date is within a range (inclusive).
     */
    public static boolean isWithinRange(LocalDate date, LocalDate start, LocalDate end) {
        if (date == null || start == null || end == null) {
            return false;
        }
        return !date.isBefore(start) && !date.isAfter(end);
    }

    /**
     * Checks if two date ranges overlap.
     */
    public static boolean rangesOverlap(LocalDate start1, LocalDate end1,
                                        LocalDate start2, LocalDate end2) {
        if (start1 == null || end1 == null || start2 == null || end2 == null) {
            return false;
        }
        return !start1.isAfter(end2) && !start2.isAfter(end1);
    }

    // ==================== Day of Week ====================

    /**
     * Checks if date is a weekend (Saturday or Sunday).
     */
    public static boolean isWeekend(LocalDate date) {
        if (date == null) {
            return false;
        }
        DayOfWeek day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    /**
     * Checks if date is a weekday (Monday to Friday).
     */
    public static boolean isWeekday(LocalDate date) {
        return date != null && !isWeekend(date);
    }

    /**
     * Gets the next occurrence of a specific day of week.
     */
    public static LocalDate nextDayOfWeek(LocalDate from, DayOfWeek dayOfWeek) {
        return from != null ? from.with(TemporalAdjusters.next(dayOfWeek)) : null;
    }

    /**
     * Gets Vietnamese day of week name.
     */
    public static String getDayOfWeekVN(LocalDate date) {
        if (date == null) {
            return null;
        }
        return switch (date.getDayOfWeek()) {
            case MONDAY -> "Thứ Hai";
            case TUESDAY -> "Thứ Ba";
            case WEDNESDAY -> "Thứ Tư";
            case THURSDAY -> "Thứ Năm";
            case FRIDAY -> "Thứ Sáu";
            case SATURDAY -> "Thứ Bảy";
            case SUNDAY -> "Chủ Nhật";
        };
    }

    // ==================== Booking Related ====================

    /**
     * Checks if booking date is valid (future date, at least N days ahead).
     */
    public static boolean isValidBookingDate(LocalDate eventDate, int minDaysAhead) {
        if (eventDate == null) {
            return false;
        }
        LocalDate minDate = today().plusDays(minDaysAhead);
        return !eventDate.isBefore(minDate);
    }

    /**
     * Checks if cancellation is allowed (more than N days before event).
     */
    public static boolean isCancellationAllowed(LocalDate eventDate, int minDaysBefore) {
        if (eventDate == null) {
            return false;
        }
        long daysUntilEvent = daysBetween(today(), eventDate);
        return daysUntilEvent >= minDaysBefore;
    }

    /**
     * Gets days until event.
     */
    public static long daysUntilEvent(LocalDate eventDate) {
        if (eventDate == null) {
            return -1;
        }
        return daysBetween(today(), eventDate);
    }

    /**
     * Checks if event date is approaching (within N days).
     */
    public static boolean isEventApproaching(LocalDate eventDate, int withinDays) {
        long daysUntil = daysUntilEvent(eventDate);
        return daysUntil >= 0 && daysUntil <= withinDays;
    }

    // ==================== Conversion ====================

    /**
     * Converts LocalDate to epoch millis (start of day in Vietnam timezone).
     */
    public static long toEpochMillis(LocalDate date) {
        if (date == null) {
            return 0;
        }
        return date.atStartOfDay(VIETNAM_ZONE).toInstant().toEpochMilli();
    }

    /**
     * Converts LocalDateTime to epoch millis (in Vietnam timezone).
     */
    public static long toEpochMillis(LocalDateTime dateTime) {
        if (dateTime == null) {
            return 0;
        }
        return dateTime.atZone(VIETNAM_ZONE).toInstant().toEpochMilli();
    }

    /**
     * Converts epoch millis to LocalDate (in Vietnam timezone).
     */
    public static LocalDate fromEpochMillis(long millis) {
        return Instant.ofEpochMilli(millis).atZone(VIETNAM_ZONE).toLocalDate();
    }

    /**
     * Converts epoch millis to LocalDateTime (in Vietnam timezone).
     */
    public static LocalDateTime dateTimeFromEpochMillis(long millis) {
        return Instant.ofEpochMilli(millis).atZone(VIETNAM_ZONE).toLocalDateTime();
    }

    // ==================== Report Periods ====================

    /**
     * Gets date range for current month.
     */
    public static LocalDate[] currentMonthRange() {
        LocalDate today = today();
        return new LocalDate[]{firstDayOfMonth(today), lastDayOfMonth(today)};
    }

    /**
     * Gets date range for previous month.
     */
    public static LocalDate[] previousMonthRange() {
        LocalDate lastMonth = today().minusMonths(1);
        return new LocalDate[]{firstDayOfMonth(lastMonth), lastDayOfMonth(lastMonth)};
    }

    /**
     * Gets date range for current year.
     */
    public static LocalDate[] currentYearRange() {
        LocalDate today = today();
        return new LocalDate[]{firstDayOfYear(today), lastDayOfYear(today)};
    }

    /**
     * Gets date range for last N days (including today).
     */
    public static LocalDate[] lastNDaysRange(int days) {
        LocalDate today = today();
        return new LocalDate[]{today.minusDays(days - 1), today};
    }
}
