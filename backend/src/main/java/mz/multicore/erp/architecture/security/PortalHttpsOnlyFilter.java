package mz.multicore.erp.architecture.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * In production, the manager web portal only responds over HTTPS (PORTAL_GESTOR_SPEC §3.5, PG-10).
 *
 * <p>Covers the pages ({@code /portal}, {@code /portal/**}) and its own endpoint ({@code /api/portal/**}).
 * A direct secure connection or a proxy in front with {@code X-Forwarded-Proto: https} counts as HTTPS;
 * anything else → 403 with a PT-MZ message. Outside the {@code prod} profile it restricts nothing (development over http).
 * It is not a {@code @Component} so it is not registered twice: {@link SecurityConfig} creates and wires it.
 */
public class PortalHttpsOnlyFilter extends OncePerRequestFilter {

    static final String HTTPS_REQUIRED_MESSAGE = "O portal só abre por ligação segura (https://).";

    private final boolean enforce;

    PortalHttpsOnlyFilter(boolean enforce) {
        this.enforce = enforce;
    }

    /** Only enforces HTTPS when the {@code prod} profile is active. */
    public static PortalHttpsOnlyFilter forEnvironment(Environment environment) {
        return new PortalHttpsOnlyFilter(environment.acceptsProfiles(Profiles.of("prod")));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enforce || !isPortalRoute(RequestPaths.withinApplication(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!isHttps(request)) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, HTTPS_REQUIRED_MESSAGE);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isHttps(HttpServletRequest request) {
        return request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"));
    }

    private static boolean isPortalRoute(String path) {
        return RequestPaths.isUnder(path, "/portal") || RequestPaths.isUnder(path, "/api/portal");
    }
}
