package com.goatweddings.common.exception;

import com.goatweddings.common.constant.AppConstants;
import com.goatweddings.common.dto.ApiResponse;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.JDBCConnectionException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Global exception handler for the application.
 * Catches all exceptions and returns standardized API responses.
 *
 * <h2>SECURITY: Information Disclosure Prevention</h2>
 * <p>This handler implements OWASP security best practices:</p>
 * <ul>
 *   <li>NEVER expose stack traces to clients</li>
 *   <li>NEVER expose database schema, table names, or column names</li>
 *   <li>NEVER expose internal system paths or configurations</li>
 *   <li>ALWAYS log full error details internally for debugging</li>
 *   <li>ALWAYS return generic messages for 500 errors</li>
 *   <li>Use error reference IDs to correlate client errors with server logs</li>
 * </ul>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Generic error message for internal server errors.
     * SECURITY: Never change this to expose internal details.
     */
    private static final String GENERIC_ERROR_MESSAGE =
            "An unexpected error occurred. Please try again later.";

    /**
     * Generic database error message.
     * SECURITY: Hides all database-specific information.
     */
    private static final String GENERIC_DB_ERROR_MESSAGE =
            "A data processing error occurred. Please try again later.";

    // ==================== Custom Exceptions ====================

    /**
     * Handles ResourceNotFoundException (404 Not Found).
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleResourceNotFoundException(
            ResourceNotFoundException ex) {
        log.warn("Resource not found: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage(), AppConstants.ERROR_CODE_NOT_FOUND));
    }

    /**
     * Handles BadRequestException (400 Bad Request).
     */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleBadRequestException(
            BadRequestException ex) {
        log.warn("Bad request: {}", ex.getMessage());

        String errorCode = ex.getErrorCode() != null
                ? ex.getErrorCode()
                : AppConstants.ERROR_CODE_VALIDATION;

        if (ex.getErrors() != null && !ex.getErrors().isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(ex.getMessage(), errorCode, ex.getErrors()));
        }

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(ex.getMessage(), errorCode, null));
    }

    /**
     * Handles UnauthorizedException (401 Unauthorized).
     */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnauthorizedException(
            UnauthorizedException ex) {
        log.warn("Unauthorized access: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ex.getMessage(), ex.getErrorCode()));
    }

    // ==================== Validation Exceptions ====================

    /**
     * Handles validation errors from @Valid annotation (400 Bad Request).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidationException(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();

        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = error instanceof FieldError
                    ? ((FieldError) error).getField()
                    : error.getObjectName();
            String message = error.getDefaultMessage();
            errors.put(fieldName, message);
        });

        log.warn("Validation failed: {}", errors);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("Validation failed", AppConstants.ERROR_CODE_VALIDATION, errors));
    }

    /**
     * Handles constraint violation exceptions (400 Bad Request).
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleConstraintViolationException(
            ConstraintViolationException ex) {
        Map<String, String> errors = ex.getConstraintViolations().stream()
                .collect(Collectors.toMap(
                        violation -> getFieldName(violation),
                        ConstraintViolation::getMessage,
                        (existing, replacement) -> existing
                ));

        log.warn("Constraint violation: {}", errors);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("Validation failed", AppConstants.ERROR_CODE_VALIDATION, errors));
    }

    private String getFieldName(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath().toString();
        return path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
    }

    // ==================== Security Exceptions ====================

    /**
     * Handles authentication exceptions (401 Unauthorized).
     * SECURITY: Never expose specific auth failure reasons in production.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthenticationException(
            AuthenticationException ex) {
        // Log detailed info internally
        log.warn("Authentication failed - Type: {}, Message: {}",
                ex.getClass().getSimpleName(), ex.getMessage());

        String message = "Authentication failed";
        String errorCode = AppConstants.ERROR_CODE_UNAUTHORIZED;

        // Provide slightly more specific messages for user experience
        // but never reveal system internals
        if (ex instanceof BadCredentialsException) {
            message = "Invalid username or password";
            errorCode = "INVALID_CREDENTIALS";
        } else if (ex instanceof LockedException) {
            message = "Account is locked";
            errorCode = "ACCOUNT_LOCKED";
        } else if (ex instanceof DisabledException) {
            message = "Account is disabled";
            errorCode = "ACCOUNT_DISABLED";
        }

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(message, errorCode));
    }

    /**
     * Handles access denied exceptions (403 Forbidden).
     * SECURITY: Generic message to prevent role/permission enumeration.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(
            AccessDeniedException ex) {
        // Log what permission was missing (for admin debugging)
        log.warn("Access denied: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(
                        "You do not have permission to access this resource",
                        AppConstants.ERROR_CODE_FORBIDDEN));
    }

    // ==================== Request Exceptions ====================

    /**
     * Handles missing request parameters (400 Bad Request).
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameterException(
            MissingServletRequestParameterException ex) {
        log.warn("Missing parameter: {}", ex.getParameterName());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(
                        String.format("Required parameter '%s' is missing", ex.getParameterName()),
                        "MISSING_PARAMETER"));
    }

    /**
     * Handles type mismatch exceptions (400 Bad Request).
     * SECURITY: Don't expose expected Java types.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatchException(
            MethodArgumentTypeMismatchException ex) {
        // Log full details internally
        log.warn("Type mismatch for parameter '{}': value='{}', expectedType={}",
                ex.getName(), ex.getValue(),
                ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown");

        // Return generic message without exposing internal types
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(
                        String.format("Invalid value for parameter '%s'", ex.getName()),
                        "TYPE_MISMATCH"));
    }

    /**
     * Handles malformed JSON request body (400 Bad Request).
     * SECURITY: Don't expose JSON parsing details.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleMessageNotReadableException(
            HttpMessageNotReadableException ex) {
        // Log full details internally for debugging
        log.warn("Malformed JSON request: {}", ex.getMessage());

        // Return generic message
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("Invalid request body format", "MALFORMED_REQUEST"));
    }

    /**
     * Handles unsupported HTTP method (405 Method Not Allowed).
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupportedException(
            HttpRequestMethodNotSupportedException ex) {
        log.warn("Method not supported: {}", ex.getMethod());

        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ApiResponse.error(
                        String.format("HTTP method '%s' is not supported for this endpoint", ex.getMethod()),
                        "METHOD_NOT_ALLOWED"));
    }

    /**
     * Handles unsupported media type (415 Unsupported Media Type).
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaTypeNotSupportedException(
            HttpMediaTypeNotSupportedException ex) {
        log.warn("Media type not supported: {}", ex.getContentType());

        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(ApiResponse.error(
                        "Unsupported content type",
                        "UNSUPPORTED_MEDIA_TYPE"));
    }

    /**
     * Handles 404 Not Found for unknown endpoints.
     * SECURITY: Don't echo back the full URL (could contain sensitive data).
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoHandlerFoundException(
            NoHandlerFoundException ex) {
        log.warn("No handler found: {} {}", ex.getHttpMethod(), ex.getRequestURL());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Endpoint not found", "ENDPOINT_NOT_FOUND"));
    }

    /**
     * Handles 404 for missing static resources (e.g. accessing root /).
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResourceFoundException(
            NoResourceFoundException ex) {
        log.warn("No resource found: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Resource not found", "RESOURCE_NOT_FOUND"));
    }

    // ==================== File Upload Exceptions ====================

    /**
     * Handles file upload size exceeded (413 Payload Too Large).
     * SECURITY: Don't expose max file size limits.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException ex) {
        log.warn("File upload size exceeded: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ApiResponse.error(
                        "File size exceeds the maximum allowed limit",
                        "FILE_TOO_LARGE"));
    }

    // ==================== Database Exceptions (SECURITY CRITICAL) ====================

    /**
     * Handles data integrity violations (409 Conflict).
     * SECURITY: NEVER expose constraint names, table names, or column names.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolationException(
            DataIntegrityViolationException ex) {
        // Generate error reference ID for log correlation
        String errorRef = generateErrorReference();

        // Log FULL details internally for debugging (includes constraint names, etc.)
        log.error("[ErrorRef: {}] Data integrity violation: {}", errorRef, ex.getMessage());
        log.debug("[ErrorRef: {}] Full stack trace: ", errorRef, ex);

        // SECURITY: Return GENERIC message - no database schema exposure
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(
                        "The operation could not be completed due to a data conflict. " +
                        "Please verify your data and try again.",
                        AppConstants.ERROR_CODE_CONFLICT));
    }

    /**
     * Handles JPA EntityNotFoundException.
     * SECURITY: Don't expose entity class names.
     */
    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleEntityNotFoundException(
            EntityNotFoundException ex) {
        log.warn("Entity not found: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(
                        "The requested resource was not found",
                        AppConstants.ERROR_CODE_NOT_FOUND));
    }

    /**
     * Handles optimistic locking exceptions (409 Conflict).
     * SECURITY: Don't expose versioning details.
     */
    @ExceptionHandler(OptimisticLockException.class)
    public ResponseEntity<ApiResponse<Void>> handleOptimisticLockException(
            OptimisticLockException ex) {
        String errorRef = generateErrorReference();
        log.warn("[ErrorRef: {}] Optimistic lock exception: {}", errorRef, ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(
                        "The data was modified by another user. Please refresh and try again.",
                        "CONCURRENT_MODIFICATION"));
    }

    /**
     * Handles database connection issues.
     * SECURITY: NEVER expose connection strings, host names, or ports.
     */
    @ExceptionHandler(JDBCConnectionException.class)
    public ResponseEntity<ApiResponse<Void>> handleJDBCConnectionException(
            JDBCConnectionException ex) {
        String errorRef = generateErrorReference();

        // Log full details for ops team
        log.error("[ErrorRef: {}] CRITICAL - Database connection failure: {}",
                errorRef, ex.getMessage(), ex);

        // SECURITY: Generic message for clients
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error(
                        "Service temporarily unavailable. Please try again later.",
                        "SERVICE_UNAVAILABLE"));
    }

    /**
     * Handles query timeout exceptions.
     * SECURITY: Don't expose query details or timeout values.
     */
    @ExceptionHandler(QueryTimeoutException.class)
    public ResponseEntity<ApiResponse<Void>> handleQueryTimeoutException(
            QueryTimeoutException ex) {
        String errorRef = generateErrorReference();
        log.error("[ErrorRef: {}] Query timeout: {}", errorRef, ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.REQUEST_TIMEOUT)
                .body(ApiResponse.error(
                        "The request took too long to process. Please try again.",
                        "REQUEST_TIMEOUT"));
    }

    /**
     * Handles SQL exceptions.
     * SECURITY: CRITICAL - NEVER expose SQL errors, syntax, or database info.
     */
    @ExceptionHandler(SQLException.class)
    public ResponseEntity<ApiResponse<Void>> handleSQLException(SQLException ex) {
        String errorRef = generateErrorReference();

        // Log full SQL error internally (includes SQL state, error code, etc.)
        log.error("[ErrorRef: {}] SQL Exception - State: {}, ErrorCode: {}, Message: {}",
                errorRef, ex.getSQLState(), ex.getErrorCode(), ex.getMessage(), ex);

        // SECURITY: NEVER expose SQL details to client
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(GENERIC_DB_ERROR_MESSAGE, AppConstants.ERROR_CODE_INTERNAL));
    }

    /**
     * Handles general JPA/Persistence exceptions.
     * SECURITY: Don't expose ORM internals.
     */
    @ExceptionHandler(PersistenceException.class)
    public ResponseEntity<ApiResponse<Void>> handlePersistenceException(
            PersistenceException ex) {
        String errorRef = generateErrorReference();
        log.error("[ErrorRef: {}] Persistence exception: {}", errorRef, ex.getMessage(), ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(GENERIC_DB_ERROR_MESSAGE, AppConstants.ERROR_CODE_INTERNAL));
    }

    /**
     * Handles general Spring Data Access exceptions.
     * SECURITY: Catch-all for any data layer exceptions.
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataAccessException(
            DataAccessException ex) {
        String errorRef = generateErrorReference();
        log.error("[ErrorRef: {}] Data access exception: {}", errorRef, ex.getMessage(), ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(GENERIC_DB_ERROR_MESSAGE, AppConstants.ERROR_CODE_INTERNAL));
    }

    // ==================== Generic Exception Handlers (SECURITY CRITICAL) ====================

    /**
     * Handles RuntimeException as safety net.
     * SECURITY: Catches any uncaught runtime exceptions.
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Void>> handleRuntimeException(RuntimeException ex) {
        String errorRef = generateErrorReference();

        // Log full stack trace for debugging
        log.error("[ErrorRef: {}] Uncaught runtime exception: ", errorRef, ex);

        // SECURITY: Return generic message - no internal details
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(GENERIC_ERROR_MESSAGE, AppConstants.ERROR_CODE_INTERNAL));
    }

    /**
     * Handles all other uncaught exceptions (500 Internal Server Error).
     * SECURITY: Final catch-all - NEVER expose ANY internal error details to clients.
     *
     * <p>This is the LAST LINE OF DEFENSE against information disclosure.</p>
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGenericException(Exception ex) {
        // Generate unique error reference for log correlation
        String errorRef = generateErrorReference();

        // Log the FULL stack trace internally for debugging
        // This is the ONLY place where full details are recorded
        log.error("[ErrorRef: {}] UNEXPECTED ERROR - Class: {}, Message: {}",
                errorRef, ex.getClass().getName(), ex.getMessage());
        log.error("[ErrorRef: {}] Full stack trace: ", errorRef, ex);

        // SECURITY: Return GENERIC message to client
        // NEVER include: stack traces, class names, SQL, file paths, config values
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(GENERIC_ERROR_MESSAGE, AppConstants.ERROR_CODE_INTERNAL));
    }

    // ==================== Helper Methods ====================

    /**
     * Generates a unique error reference ID for log correlation.
     * Allows support teams to find detailed logs without exposing them to clients.
     *
     * @return Short unique reference ID (e.g., "ERR-A1B2C3D4")
     */
    private String generateErrorReference() {
        return "ERR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
