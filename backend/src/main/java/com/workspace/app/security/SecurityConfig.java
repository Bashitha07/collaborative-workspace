package com.workspace.app.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * SecurityConfig — central Spring Security configuration.
 *
 * <p>Architectural responsibility: define the HTTP security chain for the
 * whole API. It decides which routes are public, forces stateless sessions,
 * registers the JWT filter before Spring's username/password filter, enables
 * {@code @PreAuthorize} on controller and service methods, and applies the
 * CORS policy for the React frontend.
 *
 * <p>Dependencies: {@link SupabaseJwtFilter} is injected by constructor. The
 * allowed origins come from {@code app.cors.allowed-origins}, which resolves
 * from the environment variable {@code CORS_ALLOWED_ORIGINS}.
 *
 * <p>Thread safety: this class holds only immutable configuration values that
 * Spring sets before the context starts serving requests. The filter chain
 * and CORS source are safe to share across all request threads.
 *
 * @since 1.0.0
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity   // Enables @PreAuthorize / @PostAuthorize on controller methods
public class SecurityConfig {

    private final SupabaseJwtFilter jwtFilter;

    @Value("${app.cors.allowed-origins:http://localhost:3000}")
    private String allowedOrigins;

    /**
     * Constructor injection of the JWT filter.
     *
     * @param jwtFilter the filter that validates Supabase tokens; must not be
     *                  {@code null}.
     */
    public SecurityConfig(SupabaseJwtFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    /**
     * Builds the stateless HTTP security filter chain.
     *
     * <p>Order of the rules matters: the first matching rule wins. Only
     * {@code /actuator/health} and {@code /api/public/**} are public; every
     * other route requires a valid JWT.
     *
     * @param http the security builder supplied by Spring; must not be
     *             {@code null}.
     * @return the built filter chain, which Spring registers for all requests.
     * @throws Exception if the chain cannot be built, for example when a
     *                   filter or CORS source is invalid.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // ----------------------------------------------------------------
            // CSRF: disabled because JWTs are sent via the Authorization header,
            // not as cookies. CSRF attacks rely on the browser automatically
            // sending a session cookie — which we do not use here.
            // ----------------------------------------------------------------
            .csrf(AbstractHttpConfigurer::disable)

            // ----------------------------------------------------------------
            // CORS: apply the CorsConfigurationSource bean defined below.
            // This must be configured BEFORE adding our JWT filter so that
            // CORS preflight (OPTIONS) requests are handled without authentication.
            // ----------------------------------------------------------------
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // ----------------------------------------------------------------
            // SESSION: STATELESS means Spring will never create or use an
            // HttpSession for security state. Every request must carry a valid
            // JWT to be authenticated.
            // ----------------------------------------------------------------
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            // ----------------------------------------------------------------
            // AUTHORIZATION RULES
            // Rules are evaluated top-to-bottom; the first match wins.
            // ----------------------------------------------------------------
            .authorizeHttpRequests(auth -> auth
                // Actuator health endpoint — visible to monitoring systems
                .requestMatchers("/actuator/health").permitAll()
                // Public API routes (e.g., invite link resolution, public docs)
                .requestMatchers("/api/public/**").permitAll()
                // Every other request requires a valid, authenticated JWT
                .anyRequest().authenticated()
            )

            // ----------------------------------------------------------------
            // JWT FILTER: inserted BEFORE UsernamePasswordAuthenticationFilter
            // so that our token validation runs early in the filter chain and
            // populates the SecurityContext before any authorization check.
            // ----------------------------------------------------------------
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS configuration allowing the React dev server (and production domain)
     * to make credentialed cross-origin requests to the API.
     *
     * <p>Only requests to {@code /api/**} get CORS headers. Origins come from
     * {@code app.cors.allowed-origins} as a comma-separated list; do not use
     * {@code *} together with {@code allowCredentials(true)}.
     *
     * @return a CORS source bound to the {@code /api/**} path pattern.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Allowed origins come from application.properties so they can be
        // overridden per environment via CORS_ALLOWED_ORIGINS env var.
        config.setAllowedOrigins(List.of(allowedOrigins.split(",")));

        // Explicitly list allowed methods — avoid the * wildcard in production
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        // Allow all request headers (Authorization, Content-Type, etc.)
        config.setAllowedHeaders(List.of("*"));

        // Expose the Authorization header to JavaScript in the browser
        config.setExposedHeaders(List.of(org.springframework.http.HttpHeaders.AUTHORIZATION));

        // Allow cookies / Authorization headers in cross-origin requests
        config.setAllowCredentials(true);

        // Cache preflight response for 1 hour to reduce OPTIONS round-trips
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
