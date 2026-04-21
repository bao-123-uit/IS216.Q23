# CLAUDE.md - GoatWeddings Project Guide

## Project Overview

**GoatWeddings** is a Wedding Management System (Quản Lý Tiệc Cưới) built as a Multi-tenant SaaS application. The project follows a Modular Monolith architecture with a clear separation between backend and frontend.

## Tech Stack

| Component | Technology | Version |
|-----------|------------|---------|
| Backend | Spring Boot | 3.4.x |
| Language | Java | 21 |
| Frontend | Next.js (App Router) | 15 |
| Database | PostgreSQL (Supabase) | - |
| Authentication | JWT | - |
| API Docs | SpringDoc OpenAPI | 2.7.0 |

## Project Structure

```
GoatWeddings/
├── backend/                          # Spring Boot API
│   ├── src/main/java/com/goatweddings/
│   │   ├── common/                   # Shared components
│   │   │   ├── config/               # Configuration classes
│   │   │   ├── security/             # JWT, authentication
│   │   │   ├── exception/            # Global exception handling
│   │   │   ├── dto/                  # Common DTOs (ApiResponse, PagedResponse)
│   │   │   ├── util/                 # Utility classes
│   │   │   └── constant/             # Application constants
│   │   │
│   │   └── modules/                  # Business modules
│   │       ├── auth/                 # Authentication module
│   │       ├── system/tenant/        # Multi-tenant management
│   │       ├── catalog/hall/         # Wedding hall catalog
│   │       ├── booking/              # Wedding booking management
│   │       ├── invoice/              # Invoice and payments
│   │       └── report/               # Reporting module
│   │
│   ├── src/main/resources/
│   │   ├── application.yml           # Base config
│   │   ├── application-dev.yml       # Dev profile (uses .env)
│   │   └── application-prod.yml      # Production profile
│   │
│   ├── pom.xml                       # Maven dependencies
│   ├── Dockerfile                    # Container config
│   └── .env.example                  # Environment template
│
├── frontend/                         # Next.js 15 (to be initialized)
│
└── GOATWEDDINGS_PROJECT_SETUP_GUIDE.md  # Detailed setup documentation
```

## Module Architecture

Each business module follows a consistent structure:

```
modules/{module-name}/
├── controller/       # REST API endpoints
├── service/          # Business logic (interface + impl)
├── repository/       # Data access layer (JPA)
├── entity/           # Database entities
└── dto/              # Data Transfer Objects
```

## Development Commands

### Backend

```bash
# Navigate to backend
cd backend

# Build (skip tests)
./mvnw clean install -DskipTests

# Run application
./mvnw spring-boot:run

# Run with specific profile
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Run tests
./mvnw test
```

### Frontend (when initialized)

```bash
cd frontend

# Install dependencies
npm install

# Development server
npm run dev

# Build for production
npm run build

# Lint
npm run lint
```

## Environment Configuration

### Backend Environment Variables

Copy `.env.example` to `.env` in the `backend/` directory:

```env
# Database (Supabase)
SUPABASE_DB_HOST=db.YOUR_PROJECT_REF.supabase.co
SUPABASE_DB_PORT=5432
SUPABASE_DB_NAME=postgres
SUPABASE_DB_USERNAME=postgres
SUPABASE_DB_PASSWORD=your_password_here

# JWT
JWT_SECRET=your-secret-key-at-least-32-characters
JWT_EXPIRATION=86400000
JWT_REFRESH_EXPIRATION=604800000

# Server
SERVER_PORT=8080
```

### Frontend Environment Variables

```env
NEXT_PUBLIC_API_URL=http://localhost:8080/api
NEXT_PUBLIC_APP_NAME=GoatWeddings
```

## API Conventions

- **Base URL**: `http://localhost:8080/api`
- **API Documentation**: `http://localhost:8080/api/swagger-ui.html`
- **OpenAPI Spec**: `http://localhost:8080/api/api-docs`

### Response Format

All API responses should use the standard `ApiResponse` wrapper:

```json
{
  "success": true,
  "message": "Operation successful",
  "data": { ... }
}
```

For paginated responses, use `PagedResponse`:

```json
{
  "content": [...],
  "page": 0,
  "size": 10,
  "totalElements": 100,
  "totalPages": 10
}
```

## Coding Conventions

### Java/Spring Boot

1. **Package naming**: `com.goatweddings.modules.{module}.{layer}`
2. **Entity classes**: Use Lombok annotations (`@Data`, `@Entity`, `@Builder`)
3. **Service pattern**: Interface + Implementation (`XxxService`, `XxxServiceImpl`)
4. **Controllers**: Use `@RestController` with `@RequestMapping("/api/v1/{resource}")`
5. **Validation**: Use `@Valid` with Jakarta validation annotations
6. **Exception handling**: Throw custom exceptions, handled by `GlobalExceptionHandler`

### TypeScript/Next.js (Frontend)

1. **Components**: Use functional components with TypeScript
2. **State management**: Zustand for global state, React Query for server state
3. **Styling**: Tailwind CSS with class-variance-authority
4. **Forms**: react-hook-form with Zod validation
5. **API calls**: Axios client in `lib/api/`

---

## Security Implementation (OWASP Top 10)

This project implements comprehensive security measures covering 10 critical vulnerability categories. Each section details the threat, prevention strategy, and implementation guidelines.

---

### 1. INFORMATION DISCLOSURE

**Threat**: Exposing sensitive data through error messages, logs, API responses, or debug information.

**Prevention Strategy**:

| Area | Implementation |
|------|----------------|
| Error Messages | Use `GlobalExceptionHandler` to return generic messages |
| Stack Traces | Never expose in production responses |
| Sensitive Data | Mask passwords, tokens, PII in logs |
| API Responses | Only return necessary fields via DTOs |
| HTTP Headers | Remove server version headers |

**Implementation in Code**:

```java
// GlobalExceptionHandler.java - Custom error responses
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<?>> handleException(Exception ex) {
        // Log full error internally
        log.error("Internal error: ", ex);

        // Return generic message to client
        return ResponseEntity.status(500)
            .body(ApiResponse.error("An unexpected error occurred"));
    }
}
```

```java
// SecurityConfig.java - Hide server headers
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) {
    http.headers(headers -> headers
        .contentTypeOptions(Customizer.withDefaults())
        .xssProtection(Customizer.withDefaults())
        .cacheControl(Customizer.withDefaults())
        .httpStrictTransportSecurity(Customizer.withDefaults())
        .frameOptions(frame -> frame.deny())
    );
    return http.build();
}
```

```yaml
# application-prod.yml - Disable debug endpoints
management:
  endpoints:
    web:
      exposure:
        include: health
  endpoint:
    health:
      show-details: never

logging:
  level:
    root: WARN
    com.goatweddings: INFO
```

**Files Involved**:
- `common/exception/GlobalExceptionHandler.java`
- `common/config/SecurityConfig.java`
- `application-prod.yml`

---

### 2. PATH TRAVERSAL

**Threat**: Attackers manipulating file paths to access unauthorized files (e.g., `../../etc/passwd`).

**Prevention Strategy**:

| Technique | Description |
|-----------|-------------|
| Whitelist Validation | Only allow predefined file paths |
| Path Canonicalization | Resolve and validate absolute paths |
| Base Directory Check | Ensure path stays within allowed directory |
| Filename Sanitization | Remove `..`, `/`, `\` from user input |

**Implementation in Code**:

```java
// FileService.java - Secure file handling
@Service
public class FileService {

    @Value("${app.upload.dir}")
    private String uploadDir;

    public Resource loadFile(String filename) {
        // Sanitize filename - remove path traversal characters
        String sanitizedName = sanitizeFilename(filename);

        // Build path and canonicalize
        Path basePath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path filePath = basePath.resolve(sanitizedName).normalize();

        // Verify file is within allowed directory
        if (!filePath.startsWith(basePath)) {
            throw new SecurityException("Path traversal attempt detected");
        }

        return new UrlResource(filePath.toUri());
    }

    private String sanitizeFilename(String filename) {
        // Remove path separators and traversal sequences
        return filename
            .replaceAll("\\.\\.", "")
            .replaceAll("[/\\\\]", "")
            .replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
```

```java
// FileUploadController.java - Validate file paths
@PostMapping("/download")
public ResponseEntity<Resource> downloadFile(@RequestParam String filename) {
    // Whitelist allowed extensions
    List<String> allowedExtensions = List.of(".pdf", ".jpg", ".png", ".docx");

    boolean validExtension = allowedExtensions.stream()
        .anyMatch(ext -> filename.toLowerCase().endsWith(ext));

    if (!validExtension) {
        throw new BadRequestException("Invalid file type");
    }

    Resource file = fileService.loadFile(filename);
    return ResponseEntity.ok().body(file);
}
```

**Files Involved**:
- `common/util/FileUtil.java` (to create)
- `modules/catalog/hall/service/HallImageService.java` (for hall images)

---

### 3. AUTHENTICATION

**Threat**: Weak authentication mechanisms allowing unauthorized access.

**Prevention Strategy**:

| Mechanism | Implementation |
|-----------|----------------|
| Password Hashing | BCrypt with strength 12 |
| JWT Tokens | Signed with HS512, short expiration |
| Refresh Tokens | Separate long-lived tokens for renewal |
| Brute Force Protection | Rate limiting on login endpoints |
| Session Management | Stateless JWT, secure cookie flags |

**Implementation in Code**:

```java
// JwtTokenProvider.java - Secure token generation
@Component
public class JwtTokenProvider {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    public String generateToken(UserDetails userDetails) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpiration);

        return Jwts.builder()
            .setSubject(userDetails.getUsername())
            .setIssuedAt(now)
            .setExpiration(expiryDate)
            .claim("roles", userDetails.getAuthorities())
            .claim("tenantId", getTenantId(userDetails))
            .signWith(getSigningKey(), SignatureAlgorithm.HS512)
            .compact();
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            return false;
        }
    }

    private Key getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
```

```java
// AuthServiceImpl.java - Secure login with BCrypt
@Service
public class AuthServiceImpl implements AuthService {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);
    private final int MAX_FAILED_ATTEMPTS = 5;

    @Override
    public LoginResponse login(LoginRequest request) {
        // Check if account is locked
        if (isAccountLocked(request.getUsername())) {
            throw new UnauthorizedException("Account locked due to too many failed attempts");
        }

        User user = userRepository.findByUsername(request.getUsername())
            .orElseThrow(() -> {
                incrementFailedAttempts(request.getUsername());
                return new UnauthorizedException("Invalid credentials");
            });

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            incrementFailedAttempts(request.getUsername());
            throw new UnauthorizedException("Invalid credentials");
        }

        // Reset failed attempts on successful login
        resetFailedAttempts(request.getUsername());

        String accessToken = jwtTokenProvider.generateToken(user);
        String refreshToken = jwtTokenProvider.generateRefreshToken(user);

        return new LoginResponse(accessToken, refreshToken, user.getRoles());
    }
}
```

```java
// JwtAuthenticationFilter.java - Token validation filter
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) {
        String token = extractToken(request);

        if (token != null && jwtTokenProvider.validateToken(token)) {
            String username = jwtTokenProvider.getUsernameFromToken(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());

            SecurityContextHolder.getContext().setAuthentication(authentication);

            // Set tenant context for multi-tenancy
            Long tenantId = jwtTokenProvider.getTenantIdFromToken(token);
            TenantContext.setCurrentTenant(tenantId);
        }

        filterChain.doFilter(request, response);
    }
}
```

**Files Involved**:
- `common/security/JwtTokenProvider.java`
- `common/security/JwtAuthenticationFilter.java`
- `common/security/CustomUserDetailsService.java`
- `modules/auth/service/AuthServiceImpl.java`
- `modules/auth/controller/AuthController.java`

---

### 4. SQL INJECTION (SQLi)

**Threat**: Malicious SQL code injected through user input to manipulate database queries.

**Prevention Strategy**:

| Technique | Description |
|-----------|-------------|
| Parameterized Queries | Use JPA/Hibernate with named parameters |
| Input Validation | Validate and sanitize all user inputs |
| ORM Usage | Prefer Spring Data JPA methods over raw SQL |
| Prepared Statements | Always use PreparedStatement for native queries |

**Implementation in Code**:

```java
// BookingRepository.java - Safe JPA queries
@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    // SAFE: Spring Data JPA generates parameterized query
    List<Booking> findByHallIdAndEventDateBetween(
        Long hallId, LocalDate startDate, LocalDate endDate);

    // SAFE: Named parameters with @Query
    @Query("SELECT b FROM Booking b WHERE b.tenant.id = :tenantId " +
           "AND b.customerName LIKE %:name%")
    List<Booking> searchByCustomerName(
        @Param("tenantId") Long tenantId,
        @Param("name") String name);

    // SAFE: Native query with parameters
    @Query(value = "SELECT * FROM bookings WHERE status = :status " +
                   "AND tenant_id = :tenantId", nativeQuery = true)
    List<Booking> findByStatusNative(
        @Param("status") String status,
        @Param("tenantId") Long tenantId);
}
```

```java
// BookingServiceImpl.java - Safe dynamic queries
@Service
public class BookingServiceImpl implements BookingService {

    @PersistenceContext
    private EntityManager entityManager;

    public List<Booking> searchBookings(BookingSearchRequest request) {
        // SAFE: Using CriteriaBuilder for dynamic queries
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Booking> cq = cb.createQuery(Booking.class);
        Root<Booking> booking = cq.from(Booking.class);

        List<Predicate> predicates = new ArrayList<>();

        // Add tenant isolation
        predicates.add(cb.equal(
            booking.get("tenant").get("id"),
            TenantContext.getCurrentTenant()));

        if (request.getCustomerName() != null) {
            predicates.add(cb.like(
                cb.lower(booking.get("customerName")),
                "%" + request.getCustomerName().toLowerCase() + "%"));
        }

        if (request.getEventDate() != null) {
            predicates.add(cb.equal(
                booking.get("eventDate"),
                request.getEventDate()));
        }

        cq.where(predicates.toArray(new Predicate[0]));

        return entityManager.createQuery(cq).getResultList();
    }
}
```

```java
// NEVER DO THIS - Vulnerable to SQL Injection
// String query = "SELECT * FROM bookings WHERE name = '" + userInput + "'";

// ALWAYS DO THIS - Safe parameterized query
@Query("SELECT b FROM Booking b WHERE b.customerName = :name")
List<Booking> findByName(@Param("name") String name);
```

**Files Involved**:
- `modules/booking/repository/BookingRepository.java`
- `modules/invoice/repository/InvoiceRepository.java`
- All repository interfaces

---

### 5. ACCESS CONTROL

**Threat**: Users accessing resources or performing actions beyond their authorization level.

**Prevention Strategy**:

| Mechanism | Description |
|-----------|-------------|
| RBAC | Role-Based Access Control (ADMIN, MANAGER, STAFF) |
| Method Security | `@PreAuthorize` annotations on service methods |
| Resource Ownership | Verify user owns/has access to resource |
| Multi-tenant Isolation | Filter all queries by tenant ID |

**Implementation in Code**:

```java
// SecurityConfig.java - Enable method security
@Configuration
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/reports/**").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers("/api/v1/bookings/**").hasAnyRole("ADMIN", "MANAGER", "STAFF")
                .anyRequest().authenticated()
            );
        return http.build();
    }
}
```

```java
// BookingServiceImpl.java - Method-level security
@Service
public class BookingServiceImpl implements BookingService {

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    public BookingResponse createBooking(BookingRequest request) {
        // Automatically filter by tenant
        Booking booking = new Booking();
        booking.setTenantId(TenantContext.getCurrentTenant());
        // ... create booking
    }

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void deleteBooking(Long id) {
        Booking booking = bookingRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        // Verify tenant ownership
        if (!booking.getTenantId().equals(TenantContext.getCurrentTenant())) {
            throw new UnauthorizedException("Access denied");
        }

        bookingRepository.delete(booking);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public void approveBooking(Long id) {
        // Only ADMIN can approve
    }
}
```

```java
// TenantContext.java - Multi-tenant isolation
public class TenantContext {
    private static final ThreadLocal<Long> currentTenant = new ThreadLocal<>();

    public static void setCurrentTenant(Long tenantId) {
        currentTenant.set(tenantId);
    }

    public static Long getCurrentTenant() {
        return currentTenant.get();
    }

    public static void clear() {
        currentTenant.remove();
    }
}
```

```java
// BaseEntity.java - Automatic tenant filtering
@MappedSuperclass
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "tenantId", type = Long.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public abstract class BaseEntity {

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @PrePersist
    public void prePersist() {
        if (this.tenantId == null) {
            this.tenantId = TenantContext.getCurrentTenant();
        }
    }
}
```

**Roles Definition**:

| Role | Permissions |
|------|-------------|
| ADMIN | Full access, user management, system settings |
| MANAGER | Bookings, invoices, reports, catalog management |
| STAFF | Create/view bookings, view/create invoices, add payments |

**QUAN TRỌNG — Dual-layer `@PreAuthorize`**:

`@PreAuthorize` được đặt ở **cả Controller lẫn ServiceImpl**. Spring Security kiểm tra **cả hai lớp**. Khi thêm role mới vào một endpoint, phải cập nhật đồng thời cả controller method VÀ service method tương ứng.

```java
// Controller cho phép STAFF — NHƯNG chưa đủ
@GetMapping
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
public ResponseEntity<?> searchInvoices(...) { ... }

// Service cũng PHẢI được cập nhật — nếu không STAFF vẫn bị 403
@Override
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')") // ← phải khớp
public PagedResponse<InvoiceResponse> search(...) { ... }
```

**Files Involved**:
- `common/config/SecurityConfig.java`
- `common/security/TenantContext.java`
- `modules/system/user/entity/Role.java`
- All service implementation classes

---

### 6. CROSS-SITE SCRIPTING (XSS)

**Threat**: Injecting malicious scripts into web pages viewed by other users.

**Prevention Strategy**:

| Technique | Description |
|-----------|-------------|
| Output Encoding | Use OWASP Encoder for all user-generated content |
| Content-Security-Policy | Restrict script sources |
| Input Sanitization | Clean HTML tags from input |
| HttpOnly Cookies | Prevent JavaScript access to session cookies |

**Implementation in Code**:

```java
// XssFilter.java - Request sanitization filter
@Component
public class XssFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
                         FilterChain chain) {
        chain.doFilter(new XssRequestWrapper((HttpServletRequest) request), response);
    }
}

// XssRequestWrapper.java
public class XssRequestWrapper extends HttpServletRequestWrapper {

    @Override
    public String getParameter(String name) {
        String value = super.getParameter(name);
        return sanitize(value);
    }

    @Override
    public String[] getParameterValues(String name) {
        String[] values = super.getParameterValues(name);
        if (values == null) return null;

        return Arrays.stream(values)
            .map(this::sanitize)
            .toArray(String[]::new);
    }

    private String sanitize(String value) {
        if (value == null) return null;
        // Use OWASP Encoder
        return Encode.forHtml(value);
    }
}
```

```java
// BookingResponse.java - Encode output
public class BookingResponse {
    private String customerName;
    private String notes;

    // Encode when setting user-generated content
    public void setCustomerName(String customerName) {
        this.customerName = Encode.forHtml(customerName);
    }

    public void setNotes(String notes) {
        this.notes = Encode.forHtml(notes);
    }
}
```

```java
// SecurityConfig.java - Security headers
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) {
    http.headers(headers -> headers
        .contentSecurityPolicy(csp -> csp
            .policyDirectives("default-src 'self'; " +
                             "script-src 'self'; " +
                             "style-src 'self' 'unsafe-inline'; " +
                             "img-src 'self' data:; " +
                             "frame-ancestors 'none';"))
        .xssProtection(xss -> xss.headerValue(XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK))
    );
    return http.build();
}
```

**Frontend (Next.js)**:

```typescript
// lib/utils/sanitize.ts
import DOMPurify from 'dompurify';

export function sanitizeHtml(dirty: string): string {
  return DOMPurify.sanitize(dirty, {
    ALLOWED_TAGS: ['b', 'i', 'em', 'strong', 'p', 'br'],
    ALLOWED_ATTR: []
  });
}

// Use in components
export function BookingNotes({ notes }: { notes: string }) {
  // React automatically escapes by default
  return <p>{notes}</p>;

  // If you must render HTML (rare), sanitize first
  // return <div dangerouslySetInnerHTML={{ __html: sanitizeHtml(notes) }} />;
}
```

**Files Involved**:
- `common/config/XssFilter.java` (to create)
- `common/config/SecurityConfig.java`
- All DTO response classes

---

### 7. COMMAND INJECTION

**Threat**: Executing arbitrary system commands through user input.

**Prevention Strategy**:

| Technique | Description |
|-----------|-------------|
| Avoid Runtime.exec() | Never execute system commands with user input |
| Input Validation | Strict whitelist validation |
| Use Libraries | Use Java libraries instead of shell commands |
| Parameterization | If unavoidable, use ProcessBuilder with arguments |

**Implementation in Code**:

```java
// ReportService.java - Safe PDF generation (no shell commands)
@Service
public class ReportService {

    // SAFE: Use Java library instead of shell commands
    public byte[] generatePdfReport(Long reportId) {
        Report report = reportRepository.findById(reportId)
            .orElseThrow(() -> new ResourceNotFoundException("Report not found"));

        // Use iText or Apache PDFBox - no shell commands
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, baos);
            document.open();
            document.add(new Paragraph(report.getTitle()));
            // ... add content
            document.close();
            return baos.toByteArray();
        }
    }

    // NEVER DO THIS - Vulnerable to command injection
    // Runtime.getRuntime().exec("wkhtmltopdf " + userInput + " output.pdf");
}
```

```java
// ImageService.java - Safe image processing
@Service
public class ImageService {

    // SAFE: Use Java ImageIO instead of ImageMagick CLI
    public byte[] resizeImage(MultipartFile file, int width, int height) {
        BufferedImage originalImage = ImageIO.read(file.getInputStream());

        BufferedImage resizedImage = new BufferedImage(width, height,
            BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resizedImage.createGraphics();
        g.drawImage(originalImage, 0, 0, width, height, null);
        g.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(resizedImage, "jpg", baos);
        return baos.toByteArray();
    }

    // If external process is absolutely necessary (avoid if possible)
    public void safeExternalProcess(String filename) {
        // Validate filename strictly
        if (!filename.matches("^[a-zA-Z0-9_-]+\\.(jpg|png)$")) {
            throw new BadRequestException("Invalid filename");
        }

        // Use ProcessBuilder with separate arguments (not concatenated string)
        ProcessBuilder pb = new ProcessBuilder(
            "convert",           // command
            filename,            // argument 1
            "-resize", "800x600", // arguments 2-3
            "output_" + filename  // argument 4
        );
        pb.directory(new File("/safe/directory"));
        Process process = pb.start();
    }
}
```

**Files Involved**:
- `modules/report/service/ReportService.java`
- Any service that might process files

---

### 8. FILE UPLOAD VULNERABILITIES

**Threat**: Uploading malicious files (web shells, malware, oversized files).

**Prevention Strategy**:

| Technique | Description |
|-----------|-------------|
| File Type Validation | Check MIME type AND file signature (magic bytes) |
| Extension Whitelist | Only allow specific extensions |
| Size Limits | Enforce maximum file size |
| Rename Files | Generate random filenames, don't use original |
| Separate Storage | Store uploads outside web root |
| Antivirus Scan | Scan uploaded files (optional) |

**Implementation in Code**:

```java
// FileUploadService.java - Comprehensive upload security
@Service
public class FileUploadService {

    @Value("${app.upload.dir}")
    private String uploadDir;

    @Value("${app.upload.max-size}")
    private long maxFileSize; // e.g., 5MB

    private static final Set<String> ALLOWED_EXTENSIONS =
        Set.of("jpg", "jpeg", "png", "gif", "pdf", "docx");

    private static final Map<String, byte[]> FILE_SIGNATURES = Map.of(
        "jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF},
        "png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47},
        "gif", new byte[]{0x47, 0x49, 0x46, 0x38},
        "pdf", new byte[]{0x25, 0x50, 0x44, 0x46}
    );

    public String uploadFile(MultipartFile file) {
        // 1. Check file size
        if (file.getSize() > maxFileSize) {
            throw new BadRequestException("File too large. Max size: " + maxFileSize);
        }

        // 2. Check if file is empty
        if (file.isEmpty()) {
            throw new BadRequestException("File is empty");
        }

        // 3. Validate extension
        String originalFilename = file.getOriginalFilename();
        String extension = getExtension(originalFilename).toLowerCase();

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("File type not allowed: " + extension);
        }

        // 4. Validate MIME type
        String mimeType = file.getContentType();
        if (!isValidMimeType(extension, mimeType)) {
            throw new BadRequestException("Invalid MIME type");
        }

        // 5. Validate file signature (magic bytes)
        if (!isValidFileSignature(file, extension)) {
            throw new BadRequestException("File content does not match extension");
        }

        // 6. Generate random filename
        String newFilename = UUID.randomUUID().toString() + "." + extension;

        // 7. Save to secure location (outside web root)
        Path targetPath = Paths.get(uploadDir)
            .resolve(TenantContext.getCurrentTenant().toString())
            .resolve(newFilename);

        Files.createDirectories(targetPath.getParent());
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        return newFilename;
    }

    private boolean isValidFileSignature(MultipartFile file, String extension) {
        byte[] expectedSignature = FILE_SIGNATURES.get(extension);
        if (expectedSignature == null) return true; // No signature check for this type

        try {
            byte[] fileBytes = file.getBytes();
            if (fileBytes.length < expectedSignature.length) return false;

            for (int i = 0; i < expectedSignature.length; i++) {
                if (fileBytes[i] != expectedSignature[i]) return false;
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private String getExtension(String filename) {
        if (filename == null) return "";
        int lastDot = filename.lastIndexOf('.');
        return lastDot > 0 ? filename.substring(lastDot + 1) : "";
    }
}
```

```java
// HallController.java - Secure file upload endpoint
@RestController
@RequestMapping("/api/v1/halls")
public class HallController {

    @PostMapping("/{id}/image")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<String> uploadHallImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {

        String filename = fileUploadService.uploadFile(file);
        hallService.updateHallImage(id, filename);

        return ApiResponse.success("Image uploaded successfully", filename);
    }
}
```

```yaml
# application.yml - File upload configuration
spring:
  servlet:
    multipart:
      max-file-size: 5MB
      max-request-size: 10MB

app:
  upload:
    dir: /var/goatweddings/uploads
    max-size: 5242880  # 5MB in bytes
```

**Files Involved**:
- `common/util/FileUploadService.java` (to create)
- `modules/catalog/hall/controller/HallController.java`
- `application.yml`

---

### 9. CSRF (Cross-Site Request Forgery)

**Threat**: Attackers tricking authenticated users into performing unwanted actions.

**Prevention Strategy**:

| Technique | Description |
|-----------|-------------|
| CSRF Tokens | Include unique token in forms/requests |
| SameSite Cookies | Set `SameSite=Strict` or `Lax` |
| Origin Validation | Check `Origin` and `Referer` headers |
| Custom Headers | Require custom header for API requests |

**Implementation in Code**:

```java
// SecurityConfig.java - CSRF configuration
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Option 1: CSRF with cookie repository (for traditional forms)
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                // Ignore CSRF for API endpoints using JWT (stateless)
                .ignoringRequestMatchers("/api/v1/**")
            )

            // Option 2: For pure REST API with JWT, use custom header validation
            .addFilterBefore(new ApiKeyFilter(), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
```

```java
// CsrfController.java - Endpoint to get CSRF token
@RestController
@RequestMapping("/api/csrf")
public class CsrfController {

    @GetMapping("/token")
    public CsrfToken getCsrfToken(CsrfToken token) {
        return token;
    }
}
```

```java
// OriginValidationFilter.java - Validate request origin
@Component
public class OriginValidationFilter extends OncePerRequestFilter {

    @Value("${app.allowed-origins}")
    private List<String> allowedOrigins;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) {
        // Skip for safe methods
        if (isSafeMethod(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String origin = request.getHeader("Origin");
        String referer = request.getHeader("Referer");

        if (origin != null && !allowedOrigins.contains(origin)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid origin");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isSafeMethod(String method) {
        return "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method);
    }
}
```

**Frontend (Next.js)** - Include CSRF token:

```typescript
// lib/api/client.ts
import axios from 'axios';

const apiClient = axios.create({
  baseURL: process.env.NEXT_PUBLIC_API_URL,
  withCredentials: true, // Include cookies
});

// Add CSRF token to requests
apiClient.interceptors.request.use(async (config) => {
  if (['POST', 'PUT', 'DELETE', 'PATCH'].includes(config.method?.toUpperCase() || '')) {
    // Get CSRF token from cookie or endpoint
    const csrfToken = getCsrfTokenFromCookie();
    if (csrfToken) {
      config.headers['X-CSRF-TOKEN'] = csrfToken;
    }
  }
  return config;
});

function getCsrfTokenFromCookie(): string | null {
  const match = document.cookie.match(/XSRF-TOKEN=([^;]+)/);
  return match ? decodeURIComponent(match[1]) : null;
}
```

**Files Involved**:
- `common/config/SecurityConfig.java`
- `common/config/OriginValidationFilter.java` (to create)
- Frontend `lib/api/client.ts`

---

### 10. SSRF (Server-Side Request Forgery)

**Threat**: Attackers making the server send requests to internal resources or arbitrary URLs.

**Prevention Strategy**:

| Technique | Description |
|-----------|-------------|
| URL Whitelist | Only allow specific domains/IPs |
| Block Internal IPs | Deny requests to localhost, 10.x, 192.168.x, etc. |
| Disable Redirects | Don't follow HTTP redirects automatically |
| Protocol Restriction | Only allow http/https |
| DNS Resolution Check | Verify resolved IP is not internal |

**Implementation in Code**:

```java
// UrlValidator.java - SSRF prevention
@Component
public class UrlValidator {

    private static final Set<String> ALLOWED_DOMAINS = Set.of(
        "api.trusted-service.com",
        "cdn.goatweddings.com"
    );

    private static final List<String> BLOCKED_IP_RANGES = List.of(
        "127.",          // localhost
        "10.",           // private class A
        "172.16.", "172.17.", "172.18.", "172.19.",
        "172.20.", "172.21.", "172.22.", "172.23.",
        "172.24.", "172.25.", "172.26.", "172.27.",
        "172.28.", "172.29.", "172.30.", "172.31.",  // private class B
        "192.168.",      // private class C
        "169.254.",      // link-local
        "0.",            // current network
        "::1",           // IPv6 localhost
        "fc00:", "fd00:" // IPv6 private
    );

    public void validateUrl(String urlString) {
        try {
            URL url = new URL(urlString);

            // 1. Only allow http/https
            String protocol = url.getProtocol().toLowerCase();
            if (!protocol.equals("http") && !protocol.equals("https")) {
                throw new BadRequestException("Only HTTP/HTTPS protocols allowed");
            }

            // 2. Check domain whitelist
            String host = url.getHost().toLowerCase();
            if (!ALLOWED_DOMAINS.contains(host)) {
                throw new BadRequestException("Domain not in whitelist: " + host);
            }

            // 3. Resolve DNS and check IP
            InetAddress address = InetAddress.getByName(host);
            String ip = address.getHostAddress();

            if (isBlockedIp(ip)) {
                throw new BadRequestException("Access to internal IPs is forbidden");
            }

        } catch (MalformedURLException | UnknownHostException e) {
            throw new BadRequestException("Invalid URL");
        }
    }

    private boolean isBlockedIp(String ip) {
        return BLOCKED_IP_RANGES.stream().anyMatch(ip::startsWith);
    }
}
```

```java
// WebhookService.java - Safe external HTTP calls
@Service
public class WebhookService {

    private final UrlValidator urlValidator;
    private final RestTemplate restTemplate;

    public WebhookService(UrlValidator urlValidator) {
        this.urlValidator = urlValidator;

        // Configure RestTemplate to not follow redirects
        HttpComponentsClientHttpRequestFactory factory =
            new HttpComponentsClientHttpRequestFactory();
        factory.setHttpClient(HttpClients.custom()
            .disableRedirectHandling()  // Don't follow redirects
            .build());

        this.restTemplate = new RestTemplate(factory);
    }

    public void sendWebhook(String url, Object payload) {
        // Validate URL before making request
        urlValidator.validateUrl(url);

        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                url, payload, String.class);

            // Check for redirect (shouldn't happen with redirect disabled)
            if (response.getStatusCode().is3xxRedirection()) {
                throw new BadRequestException("Redirects are not allowed");
            }
        } catch (RestClientException e) {
            log.error("Webhook failed: {}", e.getMessage());
            throw new BadRequestException("Failed to send webhook");
        }
    }
}
```

```java
// ImageProxyService.java - Safe image fetching
@Service
public class ImageProxyService {

    private final UrlValidator urlValidator;

    public byte[] fetchImage(String imageUrl) {
        // Validate URL first
        urlValidator.validateUrl(imageUrl);

        // Set timeout to prevent slow loris attacks
        RequestConfig config = RequestConfig.custom()
            .setConnectTimeout(5000)
            .setSocketTimeout(5000)
            .build();

        try (CloseableHttpClient client = HttpClients.custom()
                .setDefaultRequestConfig(config)
                .disableRedirectHandling()
                .build()) {

            HttpGet request = new HttpGet(imageUrl);

            try (CloseableHttpResponse response = client.execute(request)) {
                // Verify content type is an image
                String contentType = response.getEntity().getContentType().getValue();
                if (!contentType.startsWith("image/")) {
                    throw new BadRequestException("URL does not point to an image");
                }

                return EntityUtils.toByteArray(response.getEntity());
            }
        }
    }
}
```

**Files Involved**:
- `common/util/UrlValidator.java` (to create)
- Any service making external HTTP requests

---

## Security Dependencies (pom.xml)

```xml
<!-- OWASP Encoder for XSS prevention -->
<dependency>
    <groupId>org.owasp.encoder</groupId>
    <artifactId>encoder</artifactId>
    <version>1.3.1</version>
</dependency>

<!-- For secure HTTP client -->
<dependency>
    <groupId>org.apache.httpcomponents.client5</groupId>
    <artifactId>httpclient5</artifactId>
    <version>5.3</version>
</dependency>

<!-- For HTML sanitization (frontend data) -->
<dependency>
    <groupId>org.jsoup</groupId>
    <artifactId>jsoup</artifactId>
    <version>1.17.2</version>
</dependency>
```

---

## Security Testing Checklist

| Vulnerability | Test Method |
|---------------|-------------|
| Information Disclosure | Check error responses don't leak stack traces |
| Path Traversal | Test `../../../etc/passwd` in file parameters |
| Authentication | Test token expiration, brute force protection |
| SQL Injection | Test `' OR '1'='1` in input fields |
| Access Control | Access resources with different user roles |
| XSS | Test `<script>alert(1)</script>` in inputs |
| Command Injection | Test `; ls -la` in parameters |
| File Upload | Upload `.php`, `.jsp`, oversized files |
| CSRF | Submit forms from different origin |
| SSRF | Test `http://localhost`, `http://169.254.169.254` |

---

## Database

- **Type**: PostgreSQL hosted on Supabase
- **ORM**: Spring Data JPA with Hibernate
- **DDL Strategy**: `validate` (schema managed separately)
- **Migrations**: Flyway (in `src/main/resources/db/migration/`)

### YÊU CẦU BẮT BUỘC - Database Schema Compliance

**QUAN TRỌNG**: Tất cả code liên quan đến truy vấn dữ liệu (Entity, Repository, native queries) **PHẢI** tuân thủ theo file `goatweddings_schema.sql`. Cụ thể:

1. **Tên bảng**: Sử dụng ĐÚNG tên bảng với prefix theo module:
   - `sys_` - System tables: `sys_tenants`, `sys_users`, `sys_settings`
   - `cat_` - Catalog tables: `cat_hall_types`, `cat_halls`, `cat_foods`, `cat_services`, `cat_price_histories`
   - `bkg_` - Booking tables: `bkg_bookings`, `bkg_booking_foods`, `bkg_booking_services`
   - `inv_` - Invoice tables: `inv_invoices`, `inv_payments`

2. **Tên cột**: Sử dụng ĐÚNG tên cột như trong schema (snake_case trong DB, camelCase trong Entity với `@Column` mapping)

3. **Indexes**: Tận dụng các index đã tồn tại để tối ưu query:
   - `idx_users_tenant_active`, `idx_users_username`
   - `idx_hall_types_tenant_active`
   - `idx_halls_tenant_type`, `idx_halls_tenant_active`
   - `idx_foods_tenant_active`, `idx_foods_tenant_category`
   - `idx_services_tenant_active`
   - `idx_price_histories_tenant_entity`, `idx_price_histories_tenant_date`
   - `idx_bookings_tenant_date`, `idx_bookings_tenant_status`, `idx_bookings_tenant_hall`, `idx_bookings_search`
   - `idx_booking_foods_tenant_booking`, `idx_booking_services_tenant_booking`
   - `idx_invoices_tenant_date`, `idx_invoices_tenant_status`, `idx_invoices_tenant_booking`
   - `idx_payments_tenant_invoice`, `idx_payments_tenant_date`

4. **ENUM types**: Sử dụng đúng các ENUM đã định nghĩa:
   - `user_role_enum`: `ADMIN`, `MANAGER`, `STAFF`
   - `shift_enum`: `MORNING`, `EVENING`
   - `booking_status_enum`: `PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED`
   - `invoice_status_enum`: `UNPAID`, `PARTIAL`, `PAID`
   - `payment_method_enum`: `CASH`, `TRANSFER`, `VNPAY`

5. **Views**: Có thể sử dụng các view có sẵn cho báo cáo:
   - `vw_monthly_revenue_report` - Báo cáo doanh thu tháng (BM5)
   - `vw_booking_search` - Tra cứu tiệc cưới (BM3)
   - `vw_hall_list` - Danh sách sảnh (BM1)

6. **Functions**: Sử dụng các function có sẵn:
   - `generate_booking_code(tenant_id, wedding_date)` - Sinh mã booking
   - `generate_invoice_code(tenant_id, payment_date)` - Sinh mã invoice
   - `calculate_penalty(tenant_id, wedding_date, payment_date, total_amount)` - Tính tiền phạt

**Tham khảo file**: `goatweddings_schema.sql` để xem chi tiết cấu trúc bảng, constraints, và indexes.

### YÊU CẦU BẮT BUỘC - Kết nối và Truy vấn Database

**QUAN TRỌNG**: Khi cần truy cập hoặc thao tác với database trong quá trình hỗ trợ, **PHẢI** sử dụng công cụ MCP Supabase theo quy tắc sau:

1. **Công cụ sử dụng**: Dùng `mcp__supabase__execute_sql` để thực thi các câu truy vấn SQL trực tiếp lên database Supabase.

2. **Cấu hình kết nối**: Tham chiếu file `.mcp.json` tại thư mục gốc dự án để lấy thông tin kết nối:
   - File: `.mcp.json`
   - Project ID đang hoạt động: `cygeztiaztijcrlybxoz` (status: `ACTIVE_HEALTHY`)

3. **Khi nào sử dụng**:
   - Kiểm tra dữ liệu thực tế trong database (SELECT)
   - Xác minh schema, constraints, indexes
   - Debug dữ liệu khi phát sinh lỗi
   - Thực thi migrations hoặc seed data (dùng `mcp__supabase__apply_migration` cho DDL)

4. **Ưu tiên thứ tự công cụ**:
   - DDL (CREATE, ALTER, DROP): dùng `mcp__supabase__apply_migration`
   - DML & SELECT (INSERT, UPDATE, DELETE, SELECT): dùng `mcp__supabase__execute_sql`
   - Kiểm tra danh sách bảng: dùng `mcp__supabase__list_tables`

## Key Dependencies

### Backend (pom.xml)

- `spring-boot-starter-web` - REST API
- `spring-boot-starter-data-jpa` - Database ORM
- `spring-boot-starter-security` - Authentication
- `spring-boot-starter-validation` - Input validation
- `jjwt-*` (0.12.6) - JWT handling
- `springdoc-openapi-starter-webmvc-ui` - API documentation
- `lombok` - Boilerplate reduction
- `spring-dotenv` - Environment variable loading
- `owasp-encoder` - XSS prevention

### Frontend (package.json - to be set up)

- `@tanstack/react-query` - Server state management
- `zustand` - Client state management
- `react-hook-form` + `zod` - Form handling
- `axios` - HTTP client
- `@radix-ui/*` - UI primitives
- `tailwindcss` - Styling
- `dompurify` - HTML sanitization

## Testing

| Type | Framework | Location |
|------|-----------|----------|
| Unit (Backend) | JUnit 5, Mockito | `src/test/java/.../modules/` |
| Integration | Spring Boot Test | `src/test/java/.../integration/` |
| Security | OWASP ZAP, Burp Suite | Manual testing |
| Unit (Frontend) | Jest, React Testing Library | `__tests__/` |
| E2E | Playwright | `e2e/` |

## Git Workflow

- Main branch: `main`
- Feature branches: `feature/{feature-name}`
- Bug fixes: `fix/{bug-description}`
- Commit messages should be descriptive and follow conventional commits

## Docker

```bash
# Build and run all services
docker-compose up --build

# Run specific service
docker-compose up backend
```

## Additional Resources

- [Project Setup Guide](./GOATWEDDINGS_PROJECT_SETUP_GUIDE.md) - Detailed setup instructions (Vietnamese)
- [OWASP Top 10](https://owasp.org/www-project-top-ten/)
- [Spring Security Reference](https://docs.spring.io/spring-security/reference/)
- [Spring Boot Documentation](https://docs.spring.io/spring-boot/docs/current/reference/html/)
- [Next.js Documentation](https://nextjs.org/docs)
- [Supabase Documentation](https://supabase.com/docs)
