package com.goatweddings.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Standard API response wrapper for all endpoints.
 * Provides a consistent response format across the application.
 *
 * @param <T> the type of data contained in the response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    /**
     * Indicates whether the operation was successful.
     */
    private boolean success;

    /**
     * A message describing the result of the operation.
     */
    private String message;

    /**
     * The response data payload.
     */
    private T data;

    /**
     * Error code for failed operations (optional).
     */
    private String errorCode;

    /**
     * Timestamp of the response.
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    // ==================== Factory Methods ====================

    /**
     * Creates a successful response with data and message.
     *
     * @param message the success message
     * @param data    the response data
     * @param <T>     the type of data
     * @return ApiResponse with success status
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates a successful response with data only.
     *
     * @param data the response data
     * @param <T>  the type of data
     * @return ApiResponse with success status
     */
    public static <T> ApiResponse<T> success(T data) {
        return success("Operation successful", data);
    }

    /**
     * Creates a successful response with message only (no data).
     *
     * @param message the success message
     * @return ApiResponse with success status
     */
    public static ApiResponse<Void> success(String message) {
        return ApiResponse.<Void>builder()
                .success(true)
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates an error response with message.
     *
     * @param message the error message
     * @param <T>     the type of data
     * @return ApiResponse with error status
     */
    public static <T> ApiResponse<T> error(String message) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates an error response with message and error code.
     *
     * @param message   the error message
     * @param errorCode the error code
     * @param <T>       the type of data
     * @return ApiResponse with error status
     */
    public static <T> ApiResponse<T> error(String message, String errorCode) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .errorCode(errorCode)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates an error response with message, error code, and additional data.
     *
     * @param message   the error message
     * @param errorCode the error code
     * @param data      additional error details (e.g., validation errors)
     * @param <T>       the type of data
     * @return ApiResponse with error status
     */
    public static <T> ApiResponse<T> error(String message, String errorCode, T data) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .errorCode(errorCode)
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates a response for resource creation (201 Created).
     *
     * @param message the success message
     * @param data    the created resource
     * @param <T>     the type of data
     * @return ApiResponse with success status
     */
    public static <T> ApiResponse<T> created(String message, T data) {
        return success(message, data);
    }

    /**
     * Creates a response for resource creation with default message.
     *
     * @param data the created resource
     * @param <T>  the type of data
     * @return ApiResponse with success status
     */
    public static <T> ApiResponse<T> created(T data) {
        return success("Resource created successfully", data);
    }

    /**
     * Creates a response for resource deletion.
     *
     * @return ApiResponse with success status
     */
    public static ApiResponse<Void> deleted() {
        return success("Resource deleted successfully");
    }

    /**
     * Creates a response for resource update.
     *
     * @param data the updated resource
     * @param <T>  the type of data
     * @return ApiResponse with success status
     */
    public static <T> ApiResponse<T> updated(T data) {
        return success("Resource updated successfully", data);
    }
}
