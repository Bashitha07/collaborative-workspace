package com.workspace.app.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * SupabaseJwtFilter — a Spring Security servlet filter that intercepts every
 * incoming HTTP request exactly once (via {@link OncePerRequestFilter}) and
 * validates the Supabase-issued JWT in the Authorization header.
 *
 * <p>Architectural responsibility: this is the authentication boundary of the
 * API. It is the only place that reads the raw token. On success it stores the
 * caller's UUID in the {@link SecurityContextHolder}, so controllers receive
 * it through {@code @AuthenticationPrincipal} and never parse tokens. On
 * failure it writes a JSON error and stops the request before it reaches any
 * controller or database query.
 *
 * <p>Flow per request:
 * <ol>
 *   <li>Extract the raw Bearer token from the {@code Authorization} header.</li>
 *   <li>Parse and cryptographically verify the token's HS256 signature using
 *       the Supabase JWT secret.</li>
 *   <li>Extract the user's UUID from the {@code sub} (subject) claim.</li>
 *   <li>Build a {@link UsernamePasswordAuthenticationToken} and inject it into
 *       the {@link SecurityContextHolder} so that downstream controllers can
 *       access the authenticated user via {@code @AuthenticationPrincipal}.</li>
 * </ol>
 *
 * <p>If any step fails (missing token, expired token, invalid signature) the
 * filter writes an appropriate HTTP error response and does NOT call the rest
 * of the filter chain — preventing unauthenticated requests from reaching
 * controller logic. A request with no {@code Authorization} header is passed
 * down the chain; Spring Security then rejects it with {@code 401} on every
 * protected route.
 *
 * <p>Thread safety: the filter is a singleton, but it keeps no per-request
 * state in instance fields. The signing key is immutable and thread-safe. The
 * {@link SecurityContextHolder} is thread-local, so concurrent requests never
 * see each other's identity.
 *
 * @since 1.0.0
 */
@Component
public class SupabaseJwtFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(SupabaseJwtFilter.class);

    /** The prefix Supabase (and every OAuth2 compliant client) prepends to tokens. */
    private static final String BEARER_PREFIX = "Bearer ";

    /** Supabase role claim key embedded in every JWT payload. */
    private static final String CLAIM_ROLE = "role";

    /** The signing key derived from the Supabase JWT secret at startup. */
    private final SecretKey signingKey;

    /**
     * Constructor injection of the JWT secret. Spring resolves the
     * {@code supabase.jwt.secret} property from application.properties or
     * the {@code SUPABASE_JWT_SECRET} environment variable.
     *
     * <p>We build the HMAC key once here rather than on every request to
     * avoid repeated key-setup overhead.
     *
     * @param jwtSecret the raw UTF-8 secret from the Supabase dashboard
     *                  (Project Settings → API → JWT Secret). Must not be
     *                  {@code null} and must be at least 32 bytes long for
     *                  HS256.
     * @throws io.jsonwebtoken.security.WeakKeyException if the secret is
     *         shorter than 32 bytes, because HS256 requires a 256-bit key.
     *         The context fails to start in that case.
     */
    public SupabaseJwtFilter(@Value("${supabase.jwt.secret}") String jwtSecret) {
        // Supabase issues the secret as a plain UTF-8 string (not base64).
        // Keys.hmacShaKeyFor requires the raw bytes of that string.
        this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Core filter logic executed once per HTTP request.
     *
     * <p>Business intent: prove that the caller is a real Supabase user and
     * tell the rest of the request who that user is. The raw token is never
     * logged and never forwarded to controllers.
     *
     * @param request     the incoming servlet request; must not be
     *                    {@code null}. Read for the {@code Authorization}
     *                    header and, for audit details, its remote address,
     *                    method and URI.
     * @param response    the outgoing servlet response; must not be
     *                    {@code null}. Written only on authentication failure.
     * @param filterChain the remaining filter chain to invoke on success;
     *                    must not be {@code null}.
     * @throws ServletException if a later filter in the chain throws it.
     * @throws IOException if reading the request or writing the error body
     *                     fails, for example when the client closes the
     *                     connection early.
     */
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // ------------------------------------------------------------------
        // 1. EXTRACT TOKEN FROM Authorization HEADER
        // ------------------------------------------------------------------
        final String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            // No token present — let the request continue. If the endpoint
            // requires authentication, Spring Security's AuthorizationFilter
            // will reject it with 401 after this filter chain completes.
            filterChain.doFilter(request, response);
            return;
        }

        // Strip the "Bearer " prefix to isolate the raw token string
        final String rawToken = authHeader.substring(BEARER_PREFIX.length()).trim();

        if (rawToken.isBlank()) {
            sendError(response, HttpStatus.UNAUTHORIZED, "Authorization token is empty.");
            return;
        }

        // ------------------------------------------------------------------
        // 2. PARSE AND VERIFY THE JWT
        // ------------------------------------------------------------------
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(signingKey)     // Validates HS256 signature
                    .build()
                    .parseSignedClaims(rawToken)
                    .getPayload();

        } catch (ExpiredJwtException ex) {
            log.warn("Rejected expired JWT from {}: {}", request.getRemoteAddr(), ex.getMessage());
            sendError(response, HttpStatus.UNAUTHORIZED, "JWT token has expired. Please sign in again.");
            return;

        } catch (JwtException ex) {
            // Covers MalformedJwtException, SignatureException, UnsupportedJwtException, etc.
            log.warn("Rejected invalid JWT from {}: {}", request.getRemoteAddr(), ex.getMessage());
            sendError(response, HttpStatus.UNAUTHORIZED, "JWT token is invalid or has been tampered with.");
            return;
        }

        // ------------------------------------------------------------------
        // 3. EXTRACT USER IDENTITY FROM CLAIMS
        // ------------------------------------------------------------------
        // The `sub` claim in a Supabase JWT is the user's UUID (matching
        // auth.users.id and our public.users.id).
        final String subject = claims.getSubject();

        if (subject == null || subject.isBlank()) {
            log.warn("JWT from {} is missing the `sub` claim.", request.getRemoteAddr());
            sendError(response, HttpStatus.UNAUTHORIZED, "JWT does not contain a valid subject claim.");
            return;
        }

        UUID userId;
        try {
            userId = UUID.fromString(subject);
        } catch (IllegalArgumentException ex) {
            log.warn("JWT `sub` claim is not a valid UUID: {}", subject);
            sendError(response, HttpStatus.UNAUTHORIZED, "JWT subject is not a valid UUID.");
            return;
        }

        // The `role` claim is set by Supabase ("authenticated" for logged-in
        // users, "anon" for unauthenticated). We map it to a Spring authority.
        final String supabaseRole = claims.get(CLAIM_ROLE, String.class);
        final String springRole   = "ROLE_" + (supabaseRole != null ? supabaseRole.toUpperCase() : "AUTHENTICATED");

        // ------------------------------------------------------------------
        // 4. POPULATE THE SECURITY CONTEXT
        // ------------------------------------------------------------------
        // Build the Authentication token that Spring Security recognises.
        // - principal : the user's UUID (accessible via @AuthenticationPrincipal)
        // - credentials: null — we never expose the raw JWT downstream
        // - authorities: mapped from the Supabase role claim
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        userId,
                        null,
                        List.of(new SimpleGrantedAuthority(springRole))
                );

        // Attach request details (remote IP, session ID) to the token.
        // This enables Spring Security's audit events to record source info.
        authentication.setDetails(
                new org.springframework.security.web.authentication.WebAuthenticationDetailsSource()
                        .buildDetails(request)
        );

        // Placing the token in the SecurityContextHolder makes the identity
        // available to every component within this request's thread.
        SecurityContextHolder.getContext().setAuthentication(authentication);

        log.debug("Authenticated user {} ({}) for {} {}",
                userId, supabaseRole, request.getMethod(), request.getRequestURI());

        // ------------------------------------------------------------------
        // 5. CONTINUE THE FILTER CHAIN
        // ------------------------------------------------------------------
        filterChain.doFilter(request, response);
    }

    /**
     * Writes a JSON error body and sets the given HTTP status code.
     * Called on any JWT validation failure to short-circuit the request
     * before it reaches controller logic.
     *
     * <p>The body has the same shape as the REST {@code ApiErrorResponse}
     * DTO: {@code status}, {@code error} and {@code message}. The message is
     * fixed text and never echoes the token or a stack trace.
     *
     * @param response the HTTP response to write to; must not be {@code null}.
     * @param status   the HTTP status code to set; must not be {@code null}.
     *                 Callers pass {@code 401 Unauthorized}.
     * @param message  the human-readable error description. Must be plain
     *                 text without double quotes, because it is inserted into
     *                 a JSON string without escaping.
     * @throws IOException if the response writer cannot be obtained or the
     *                     write fails, for example when the client has
     *                     already closed the connection.
     */
    private void sendError(
            HttpServletResponse response,
            HttpStatus status,
            String message
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                String.format("{\"status\":%d,\"error\":\"%s\",\"message\":\"%s\"}",
                        status.value(), status.getReasonPhrase(), message)
        );
    }
}
