package com.goatweddings.common.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;
import java.util.List;

/**
 * OpenAPI/Swagger configuration for API documentation.
 *
 * <p>Access documentation at:</p>
 * <ul>
 *   <li>Swagger UI: http://localhost:8080/api/swagger-ui.html</li>
 *   <li>OpenAPI JSON: http://localhost:8080/api/api-docs</li>
 *   <li>OpenAPI YAML: http://localhost:8080/api/api-docs.yaml</li>
 * </ul>
 */
@Configuration
@SecurityScheme(
        name = "bearerAuth",
        description = "JWT Authentication - Enter your JWT token",
        scheme = "bearer",
        type = SecuritySchemeType.HTTP,
        bearerFormat = "JWT",
        in = SecuritySchemeIn.HEADER
)
public class OpenApiConfig {

    @Value("${spring.application.name:GoatWeddings}")
    private String applicationName;

    @Value("${server.port:8080}")
    private String serverPort;

    @Value("${app.version:1.0.0}")
    private String appVersion;

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(apiInfo())
                .servers(servers())
                .tags(tags())
                .components(new Components())
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }

    /**
     * API Information
     */
    private Info apiInfo() {
        return new Info()
                .title("GoatWeddings API")
                .description("""
                        ## Wedding Management System API

                        GoatWeddings là hệ thống quản lý tiệc cưới (Wedding Management System)
                        được xây dựng theo kiến trúc Multi-tenant SaaS.

                        ### Features:
                        - **Authentication**: JWT-based authentication với access/refresh tokens
                        - **Multi-tenancy**: Hỗ trợ nhiều nhà hàng/địa điểm tổ chức tiệc
                        - **Booking Management**: Quản lý đặt tiệc cưới
                        - **Hall Catalog**: Quản lý sảnh tiệc và dịch vụ
                        - **Invoice & Payment**: Quản lý hóa đơn và thanh toán
                        - **Reporting**: Báo cáo doanh thu theo tháng/năm

                        ### Authentication:
                        1. Call `/api/v1/auth/login` to get JWT token
                        2. Click **Authorize** button above
                        3. Enter token (without "Bearer " prefix)
                        4. All subsequent requests will include the token

                        ### Error Responses:
                        All errors follow the standard format:
                        ```json
                        {
                          "success": false,
                          "message": "Error description",
                          "errorCode": "ERROR_CODE",
                          "timestamp": "2024-01-15T10:30:00"
                        }
                        ```
                        """)
                .version(appVersion)
                .contact(contact())
                .license(license());
    }

    /**
     * Contact Information
     */
    private Contact contact() {
        return new Contact()
                .name("GoatWeddings Team")
                .email("support@goatweddings.com")
                .url("https://goatweddings.com");
    }

    /**
     * License Information
     */
    private License license() {
        return new License()
                .name("MIT License")
                .url("https://opensource.org/licenses/MIT");
    }

    /**
     * Server configurations
     */
    private List<Server> servers() {
        return Arrays.asList(
                new Server()
                        .url("http://localhost:" + serverPort)
                        .description("Local Development Server"),
                new Server()
                        .url("https://api.goatweddings.com")
                        .description("Production Server"),
                new Server()
                        .url("https://staging-api.goatweddings.com")
                        .description("Staging Server")
        );
    }

    /**
     * API Tags for grouping endpoints
     */
    private List<Tag> tags() {
        return Arrays.asList(
                new Tag()
                        .name("Authentication")
                        .description("Login, logout, token refresh, password management"),
                new Tag()
                        .name("Users")
                        .description("User management operations"),
                new Tag()
                        .name("Tenants")
                        .description("Multi-tenant management (Admin only)"),
                new Tag()
                        .name("Halls")
                        .description("Wedding hall catalog management"),
                new Tag()
                        .name("Bookings")
                        .description("Wedding booking operations"),
                new Tag()
                        .name("Invoices")
                        .description("Invoice and billing management"),
                new Tag()
                        .name("Payments")
                        .description("Payment processing"),
                new Tag()
                        .name("Reports")
                        .description("Revenue and analytics reports"),
                new Tag()
                        .name("Services")
                        .description("Additional services catalog (food, decoration, etc.)"),
                new Tag()
                        .name("System")
                        .description("System health and configuration")
        );
    }
}
