package com.goatweddings.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * Exception thrown when a request is invalid or malformed.
 * Maps to HTTP 400 Bad Request status.
 */
@Getter
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class BadRequestException extends RuntimeException {

    private final String errorCode;
    private final Map<String, String> errors;

    /**
     * Creates exception with a simple message.
     *
     * @param message the error message
     */
    public BadRequestException(String message) {
        super(message);
        this.errorCode = null;
        this.errors = null;
    }

    /**
     * Creates exception with message and error code.
     *
     * @param message   the error message
     * @param errorCode the error code for client handling
     */
    public BadRequestException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
        this.errors = null;
    }

    /**
     * Creates exception with message and field-level errors.
     * Useful for validation errors.
     *
     * @param message the main error message
     * @param errors  map of field names to error messages
     */
    public BadRequestException(String message, Map<String, String> errors) {
        super(message);
        this.errorCode = "VALIDATION_ERROR";
        this.errors = errors;
    }

    /**
     * Creates exception with message, error code, and field-level errors.
     *
     * @param message   the main error message
     * @param errorCode the error code
     * @param errors    map of field names to error messages
     */
    public BadRequestException(String message, String errorCode, Map<String, String> errors) {
        super(message);
        this.errorCode = errorCode;
        this.errors = errors;
    }

    // ==================== Factory Methods ====================

    /**
     * Creates exception for invalid field value.
     *
     * @param fieldName the field name
     * @param reason    why the value is invalid
     * @return BadRequestException
     */
    public static BadRequestException invalidField(String fieldName, String reason) {
        return new BadRequestException(
                String.format("Invalid value for field '%s': %s", fieldName, reason),
                "INVALID_FIELD"
        );
    }

    /**
     * Creates exception for missing required field.
     *
     * @param fieldName the missing field name
     * @return BadRequestException
     */
    public static BadRequestException missingField(String fieldName) {
        return new BadRequestException(
                String.format("Required field '%s' is missing", fieldName),
                "MISSING_FIELD"
        );
    }

    /**
     * Creates exception for duplicate resource.
     *
     * @param resourceName the resource type
     * @param fieldName    the field that must be unique
     * @param value        the duplicate value
     * @return BadRequestException
     */
    public static BadRequestException duplicate(String resourceName, String fieldName, Object value) {
        return new BadRequestException(
                String.format("%s with %s '%s' already exists", resourceName, fieldName, value),
                "DUPLICATE_RESOURCE"
        );
    }

    /**
     * Creates exception for invalid date range.
     *
     * @return BadRequestException
     */
    public static BadRequestException invalidDateRange() {
        return new BadRequestException(
                "Start date must be before end date",
                "INVALID_DATE_RANGE"
        );
    }

    /**
     * Creates exception for date in the past.
     *
     * @param fieldName the date field name
     * @return BadRequestException
     */
    public static BadRequestException dateInPast(String fieldName) {
        return new BadRequestException(
                String.format("'%s' cannot be in the past", fieldName),
                "DATE_IN_PAST"
        );
    }

    /**
     * Creates exception for invalid file type.
     *
     * @param actualType   the uploaded file type
     * @param allowedTypes the allowed file types
     * @return BadRequestException
     */
    public static BadRequestException invalidFileType(String actualType, String allowedTypes) {
        return new BadRequestException(
                String.format("File type '%s' is not allowed. Allowed types: %s", actualType, allowedTypes),
                "INVALID_FILE_TYPE"
        );
    }

    /**
     * Creates exception for file too large.
     *
     * @param actualSize the uploaded file size
     * @param maxSize    the maximum allowed size
     * @return BadRequestException
     */
    public static BadRequestException fileTooLarge(long actualSize, long maxSize) {
        return new BadRequestException(
                String.format("File size %d bytes exceeds maximum allowed size of %d bytes", actualSize, maxSize),
                "FILE_TOO_LARGE"
        );
    }

    /**
     * Creates exception for hall not available.
     *
     * @param hallId    the hall ID
     * @param eventDate the requested date
     * @return BadRequestException
     */
    public static BadRequestException hallNotAvailable(Long hallId, String eventDate) {
        return new BadRequestException(
                String.format("Hall %d is not available on %s", hallId, eventDate),
                "HALL_NOT_AVAILABLE"
        );
    }

    /**
     * Creates exception for booking cancellation not allowed.
     *
     * @param reason the reason cancellation is not allowed
     * @return BadRequestException
     */
    public static BadRequestException cannotCancelBooking(String reason) {
        return new BadRequestException(
                String.format("Cannot cancel booking: %s", reason),
                "CANNOT_CANCEL_BOOKING"
        );
    }

    /**
     * Creates exception for invalid status transition.
     *
     * @param currentStatus the current status
     * @param targetStatus  the target status
     * @return BadRequestException
     */
    public static BadRequestException invalidStatusTransition(String currentStatus, String targetStatus) {
        return new BadRequestException(
                String.format("Cannot transition from status '%s' to '%s'", currentStatus, targetStatus),
                "INVALID_STATUS_TRANSITION"
        );
    }

    /**
     * Creates exception for payment amount exceeds remaining.
     *
     * @param paymentAmount   the payment amount
     * @param remainingAmount the remaining amount
     * @return BadRequestException
     */
    public static BadRequestException paymentExceedsRemaining(double paymentAmount, double remainingAmount) {
        return new BadRequestException(
                String.format("Payment amount %.2f exceeds remaining amount %.2f", paymentAmount, remainingAmount),
                "PAYMENT_EXCEEDS_REMAINING"
        );
    }

    // ==================== Builder for Multiple Errors ====================

    /**
     * Builder for creating BadRequestException with multiple field errors.
     */
    public static class Builder {
        private final String message;
        private final Map<String, String> errors = new HashMap<>();

        public Builder(String message) {
            this.message = message;
        }

        public Builder addError(String field, String error) {
            this.errors.put(field, error);
            return this;
        }

        public BadRequestException build() {
            if (errors.isEmpty()) {
                return new BadRequestException(message);
            }
            return new BadRequestException(message, errors);
        }
    }

    /**
     * Creates a builder for BadRequestException with multiple errors.
     *
     * @param message the main error message
     * @return Builder instance
     */
    public static Builder builder(String message) {
        return new Builder(message);
    }
}
