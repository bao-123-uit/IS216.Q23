package com.goatweddings.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when a requested resource is not found.
 * Maps to HTTP 404 Not Found status.
 */
@Getter
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    private final String resourceName;
    private final String fieldName;
    private final Object fieldValue;

    /**
     * Creates exception with a simple message.
     *
     * @param message the error message
     */
    public ResourceNotFoundException(String message) {
        super(message);
        this.resourceName = null;
        this.fieldName = null;
        this.fieldValue = null;
    }

    /**
     * Creates exception with resource details.
     * Generates message like: "Booking not found with id: 123"
     *
     * @param resourceName the name of the resource (e.g., "Booking", "Hall")
     * @param fieldName    the field used to search (e.g., "id", "code")
     * @param fieldValue   the value that was not found
     */
    public ResourceNotFoundException(String resourceName, String fieldName, Object fieldValue) {
        super(String.format("%s not found with %s: '%s'", resourceName, fieldName, fieldValue));
        this.resourceName = resourceName;
        this.fieldName = fieldName;
        this.fieldValue = fieldValue;
    }

    /**
     * Creates exception for ID-based lookup.
     * Shorthand for common case of finding by ID.
     *
     * @param resourceName the name of the resource
     * @param id           the ID that was not found
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException forId(String resourceName, Long id) {
        return new ResourceNotFoundException(resourceName, "id", id);
    }

    /**
     * Creates exception for code-based lookup.
     *
     * @param resourceName the name of the resource
     * @param code         the code that was not found
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException forCode(String resourceName, String code) {
        return new ResourceNotFoundException(resourceName, "code", code);
    }

    /**
     * Creates exception for Booking not found.
     *
     * @param id the booking ID
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException booking(Long id) {
        return forId("Booking", id);
    }

    /**
     * Creates exception for Hall not found.
     *
     * @param id the hall ID
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException hall(Long id) {
        return forId("Hall", id);
    }

    /**
     * Creates exception for Invoice not found.
     *
     * @param id the invoice ID
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException invoice(Long id) {
        return forId("Invoice", id);
    }

    /**
     * Creates exception for Tenant not found.
     *
     * @param id the tenant ID
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException tenant(Long id) {
        return forId("Tenant", id);
    }

    /**
     * Creates exception for User not found.
     *
     * @param id the user ID
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException user(Long id) {
        return forId("User", id);
    }

    /**
     * Creates exception for User not found by username.
     *
     * @param username the username
     * @return ResourceNotFoundException
     */
    public static ResourceNotFoundException userByUsername(String username) {
        return new ResourceNotFoundException("User", "username", username);
    }
}
