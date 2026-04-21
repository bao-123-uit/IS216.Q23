package com.goatweddings.common.util;

import com.goatweddings.common.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Utility class for PATH TRAVERSAL prevention.
 *
 * <h2>SECURITY: Path Traversal Attack Prevention</h2>
 * <p>This class implements multiple layers of defense against path traversal attacks:</p>
 * <ul>
 *   <li>Block traversal sequences: {@code ../}, {@code ..\}, {@code ..%2f}, etc.</li>
 *   <li>Path canonicalization to detect encoded attacks</li>
 *   <li>Whitelist validation for allowed directories</li>
 *   <li>Filename sanitization to remove dangerous characters</li>
 *   <li>Extension whitelist validation</li>
 * </ul>
 *
 * <h3>Attack Patterns Blocked:</h3>
 * <ul>
 *   <li>{@code ../../../etc/passwd}</li>
 *   <li>{@code ..\..\windows\system32}</li>
 *   <li>{@code ....//....//etc/passwd}</li>
 *   <li>{@code %2e%2e%2f} (URL encoded)</li>
 *   <li>{@code ..%252f} (double encoded)</li>
 *   <li>{@code /absolute/path/attack}</li>
 * </ul>
 *
 * @see <a href="https://owasp.org/www-community/attacks/Path_Traversal">OWASP Path Traversal</a>
 */
@Slf4j
@Component
public class PathValidator {

    /**
     * Base upload directory from configuration.
     */
    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    /**
     * Whitelist of allowed base directories.
     * Files can ONLY be accessed within these directories.
     */
    private static final Set<String> ALLOWED_BASE_DIRS = Set.of(
            "uploads",
            "images",
            "documents",
            "temp",
            "exports"
    );

    /**
     * Whitelist of allowed file extensions.
     */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "webp",  // Images
            "pdf", "doc", "docx", "xls", "xlsx",  // Documents
            "csv", "txt",                          // Text files
            "zip"                                  // Archives
    );

    /**
     * Dangerous file extensions that are ALWAYS blocked.
     */
    private static final Set<String> BLOCKED_EXTENSIONS = Set.of(
            "exe", "bat", "cmd", "sh", "bash",    // Executables
            "ps1", "vbs", "js",                    // Scripts
            "php", "jsp", "asp", "aspx",           // Server scripts
            "dll", "so", "dylib",                  // Libraries
            "jar", "war", "ear",                   // Java archives
            "htaccess", "htpasswd"                 // Config files
    );

    /**
     * Pattern to detect path traversal sequences.
     * Matches: ../, ..\, .../, ....//
     */
    private static final Pattern TRAVERSAL_PATTERN = Pattern.compile(
            "\\.\\.[\\\\/]|" +           // ../ or ..\
            "\\.\\.\\.+[\\\\/]|" +        // .../ or more dots
            "[\\\\/]\\.\\.[\\\\/]|" +     // /../
            "[\\\\/]\\.\\.$"              // /.. at end
    );

    /**
     * Pattern to detect URL-encoded traversal sequences.
     * Matches: %2e%2e%2f, %252e, etc.
     */
    private static final Pattern ENCODED_TRAVERSAL_PATTERN = Pattern.compile(
            "%2e%2e%2f|" +               // URL encoded ../
            "%2e%2e/|" +                  // Partial encoded
            "\\.\\.%2f|" +                // Partial encoded
            "%2e%2e%5c|" +                // URL encoded ..\
            "%252e|" +                    // Double encoded .
            "%255c|" +                    // Double encoded \
            "%c0%ae|" +                   // Overlong UTF-8 encoded .
            "%c1%9c",                     // Overlong UTF-8 encoded \
            Pattern.CASE_INSENSITIVE
    );

    /**
     * Pattern for dangerous characters in filenames.
     */
    private static final Pattern DANGEROUS_CHARS_PATTERN = Pattern.compile(
            "[<>:\"|?*\\x00-\\x1f]|" +    // Windows invalid chars + control chars
            "^\\s|\\s$|" +                 // Leading/trailing whitespace
            "^\\.|" +                      // Hidden files (starting with .)
            "\\.\\.+"                      // Multiple dots
    );

    // ==================== Public Validation Methods ====================

    /**
     * Validates a file path is safe and within allowed directories.
     * This is the MAIN validation method to use.
     *
     * @param baseDir  the allowed base directory
     * @param filePath the user-provided file path
     * @return the validated, canonicalized Path
     * @throws BadRequestException if path is invalid or outside allowed directory
     */
    public Path validateAndResolvePath(String baseDir, String filePath) {
        // 1. Check for null/empty
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new BadRequestException("File path cannot be empty");
        }

        // 2. Check for traversal patterns BEFORE any processing
        if (containsTraversalSequence(filePath)) {
            log.warn("SECURITY: Path traversal attempt detected: {}", filePath);
            throw new BadRequestException("Invalid file path");
        }

        // 3. Check base directory is allowed
        if (!isAllowedBaseDirectory(baseDir)) {
            log.warn("SECURITY: Access to non-whitelisted directory: {}", baseDir);
            throw new BadRequestException("Access denied");
        }

        // 4. Resolve and canonicalize paths
        try {
            Path basePath = Paths.get(baseDir).toAbsolutePath().normalize();
            Path resolvedPath = basePath.resolve(filePath).normalize();

            // 5. CRITICAL: Verify resolved path is still within base directory
            if (!resolvedPath.startsWith(basePath)) {
                log.warn("SECURITY: Path traversal attempt - resolved path outside base: " +
                        "base={}, resolved={}", basePath, resolvedPath);
                throw new BadRequestException("Invalid file path");
            }

            return resolvedPath;

        } catch (InvalidPathException e) {
            log.warn("SECURITY: Invalid path format: {}", filePath);
            throw new BadRequestException("Invalid file path format");
        }
    }

    /**
     * Validates a filename (not a full path) is safe.
     *
     * @param filename the filename to validate
     * @return sanitized filename
     * @throws BadRequestException if filename is invalid
     */
    public String validateFilename(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            throw new BadRequestException("Filename cannot be empty");
        }

        // Check for path separators (should be filename only)
        if (filename.contains("/") || filename.contains("\\")) {
            log.warn("SECURITY: Path separator in filename: {}", filename);
            throw new BadRequestException("Invalid filename");
        }

        // Check for traversal sequences
        if (filename.contains("..")) {
            log.warn("SECURITY: Traversal sequence in filename: {}", filename);
            throw new BadRequestException("Invalid filename");
        }

        // Check for dangerous characters
        if (DANGEROUS_CHARS_PATTERN.matcher(filename).find()) {
            log.warn("SECURITY: Dangerous characters in filename: {}", filename);
            throw new BadRequestException("Invalid filename");
        }

        // Validate extension
        String extension = getExtension(filename);
        if (!extension.isEmpty() && BLOCKED_EXTENSIONS.contains(extension.toLowerCase())) {
            log.warn("SECURITY: Blocked file extension: {}", extension);
            throw new BadRequestException("File type not allowed");
        }

        return filename.trim();
    }

    /**
     * Validates filename and checks extension against whitelist.
     *
     * @param filename the filename to validate
     * @return sanitized filename
     * @throws BadRequestException if filename or extension is invalid
     */
    public String validateFilenameWithExtension(String filename) {
        String validated = validateFilename(filename);

        String extension = getExtension(validated);
        if (extension.isEmpty() || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase())) {
            log.warn("SECURITY: File extension not in whitelist: {}", extension);
            throw new BadRequestException("File type not allowed. Allowed types: " +
                    String.join(", ", ALLOWED_EXTENSIONS));
        }

        return validated;
    }

    /**
     * Sanitizes a filename by removing/replacing dangerous characters.
     * Use this when you need to accept user input but make it safe.
     *
     * @param filename the original filename
     * @return sanitized filename safe for filesystem use
     */
    public String sanitizeFilename(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            return "unnamed";
        }

        String sanitized = filename.trim();

        // Remove path separators
        sanitized = sanitized.replaceAll("[\\\\/]", "");

        // Remove traversal sequences
        sanitized = sanitized.replaceAll("\\.\\.", "");

        // Remove dangerous characters
        sanitized = sanitized.replaceAll("[<>:\"|?*\\x00-\\x1f]", "");

        // Remove leading dots (hidden files)
        sanitized = sanitized.replaceFirst("^\\.+", "");

        // Replace multiple spaces/dots with single
        sanitized = sanitized.replaceAll("\\s+", "_");
        sanitized = sanitized.replaceAll("\\.+", ".");

        // Trim to reasonable length
        if (sanitized.length() > 255) {
            String ext = getExtension(sanitized);
            String name = getNameWithoutExtension(sanitized);
            int maxNameLength = 255 - ext.length() - 1;
            sanitized = name.substring(0, Math.min(name.length(), maxNameLength)) +
                    (ext.isEmpty() ? "" : "." + ext);
        }

        // If completely sanitized away, use default
        if (sanitized.isEmpty() || sanitized.equals(".")) {
            return "unnamed";
        }

        return sanitized;
    }

    // ==================== Detection Methods ====================

    /**
     * Checks if a path contains traversal sequences.
     *
     * @param path the path to check
     * @return true if traversal sequences detected
     */
    public boolean containsTraversalSequence(String path) {
        if (path == null) {
            return false;
        }

        // Check raw path for traversal patterns
        if (TRAVERSAL_PATTERN.matcher(path).find()) {
            return true;
        }

        // Check for URL-encoded traversal attempts
        if (ENCODED_TRAVERSAL_PATTERN.matcher(path).find()) {
            return true;
        }

        // Check for absolute paths (potential bypass)
        if (path.startsWith("/") || path.startsWith("\\") ||
                (path.length() > 1 && path.charAt(1) == ':')) {
            return true;
        }

        // Decode and check again (catch double-encoding)
        String decoded = urlDecode(path);
        if (!decoded.equals(path)) {
            if (TRAVERSAL_PATTERN.matcher(decoded).find()) {
                return true;
            }
        }

        return false;
    }

    /**
     * Checks if a directory is in the whitelist.
     *
     * @param directory the directory name
     * @return true if allowed
     */
    public boolean isAllowedBaseDirectory(String directory) {
        if (directory == null || directory.trim().isEmpty()) {
            return false;
        }

        // Normalize the directory name
        String normalized = Paths.get(directory).getFileName().toString().toLowerCase();

        return ALLOWED_BASE_DIRS.contains(normalized);
    }

    /**
     * Checks if a file extension is allowed.
     *
     * @param filename the filename to check
     * @return true if extension is allowed
     */
    public boolean hasAllowedExtension(String filename) {
        String extension = getExtension(filename);
        return !extension.isEmpty() && ALLOWED_EXTENSIONS.contains(extension.toLowerCase());
    }

    /**
     * Checks if a file extension is blocked.
     *
     * @param filename the filename to check
     * @return true if extension is blocked
     */
    public boolean hasBlockedExtension(String filename) {
        String extension = getExtension(filename);
        return BLOCKED_EXTENSIONS.contains(extension.toLowerCase());
    }

    // ==================== Path Resolution Methods ====================

    /**
     * Safely resolves a path within the upload directory.
     *
     * @param relativePath relative path within upload directory
     * @return validated absolute Path
     * @throws BadRequestException if path is invalid
     */
    public Path resolveUploadPath(String relativePath) {
        return validateAndResolvePath(uploadDir, relativePath);
    }

    /**
     * Safely resolves a path within a tenant's directory.
     *
     * @param tenantId     the tenant ID
     * @param relativePath relative path within tenant directory
     * @return validated absolute Path
     * @throws BadRequestException if path is invalid
     */
    public Path resolveTenantPath(String tenantId, String relativePath) {
        // Validate tenant ID (should be UUID format)
        if (tenantId == null || !tenantId.matches("^[a-fA-F0-9-]{36}$")) {
            throw new BadRequestException("Invalid tenant ID");
        }

        String tenantDir = uploadDir + File.separator + tenantId;
        return validateAndResolvePath(tenantDir, relativePath);
    }

    /**
     * Gets the canonical path, detecting symlink attacks.
     *
     * @param path the path to canonicalize
     * @return canonical path
     * @throws BadRequestException if canonicalization fails
     */
    public Path getCanonicalPath(Path path) {
        try {
            File file = path.toFile();
            String canonical = file.getCanonicalPath();
            String absolute = file.getAbsolutePath();

            // If canonical differs from absolute, there might be symlinks
            if (!canonical.equals(absolute)) {
                log.warn("SECURITY: Path differs after canonicalization - " +
                        "absolute={}, canonical={}", absolute, canonical);
            }

            return Paths.get(canonical);

        } catch (IOException e) {
            log.warn("SECURITY: Failed to canonicalize path: {}", path);
            throw new BadRequestException("Invalid file path");
        }
    }

    // ==================== Helper Methods ====================

    /**
     * Extracts file extension from filename.
     *
     * @param filename the filename
     * @return extension without dot, or empty string
     */
    public String getExtension(String filename) {
        if (filename == null || filename.isEmpty()) {
            return "";
        }

        int lastDot = filename.lastIndexOf('.');
        int lastSeparator = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));

        if (lastDot > lastSeparator && lastDot < filename.length() - 1) {
            return filename.substring(lastDot + 1).toLowerCase();
        }

        return "";
    }

    /**
     * Gets filename without extension.
     *
     * @param filename the filename
     * @return filename without extension
     */
    public String getNameWithoutExtension(String filename) {
        if (filename == null || filename.isEmpty()) {
            return "";
        }

        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0) {
            return filename.substring(0, lastDot);
        }

        return filename;
    }

    /**
     * Simple URL decode for traversal detection.
     */
    private String urlDecode(String input) {
        if (input == null) {
            return null;
        }

        try {
            return java.net.URLDecoder.decode(input, "UTF-8");
        } catch (Exception e) {
            // If decode fails, return original
            return input;
        }
    }

    // ==================== Static Utility Methods ====================

    /**
     * Validates path without Spring context (for use in static contexts).
     *
     * @param baseDir  base directory
     * @param filePath file path to validate
     * @return true if path is safe
     */
    public static boolean isPathSafe(String baseDir, String filePath) {
        try {
            if (filePath == null || filePath.contains("..")) {
                return false;
            }

            Path basePath = Paths.get(baseDir).toAbsolutePath().normalize();
            Path resolvedPath = basePath.resolve(filePath).normalize();

            return resolvedPath.startsWith(basePath);

        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Quick check for traversal patterns (for use in filters).
     *
     * @param input the string to check
     * @return true if contains traversal patterns
     */
    public static boolean containsTraversal(String input) {
        if (input == null) {
            return false;
        }

        return input.contains("..") ||
                input.contains("%2e") ||
                input.contains("%2E") ||
                input.startsWith("/") ||
                input.startsWith("\\") ||
                (input.length() > 1 && input.charAt(1) == ':');
    }
}
