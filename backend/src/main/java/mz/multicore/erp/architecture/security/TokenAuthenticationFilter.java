package mz.multicore.erp.architecture.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Validates the opaque (Bearer) token against {@link AuthSessionService} and, if valid, populates the
 * {@code SecurityContext}. It is the Spring Security boundary that closes the filter (defense-in-depth):
 * {@link SecurityInterceptor} still resolves company/role and audits, but now Spring
 * Security itself rejects {@code /api/**} without a valid token — instead of the old {@code permitAll()}.
 *
 * <p>Lenient on purpose: missing/invalid token → simply does not authenticate (lets
 * {@code authorizeHttpRequests} return 401). Never throws, so it does not short-circuit login.
 * A valid portal token outside the portal routes ({@link PortalTokenScope}) gets 403.
 */
@Component
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private final AuthSessionService authSessionService;

    public TokenAuthenticationFilter(AuthSessionService authSessionService) {
        this.authSessionService = authSessionService;
    }

    /** The public API only accepts {@code X-Api-Key}: a user token never authenticates there (API-03). */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return PublicApiRoutes.isPublicApi(RequestPaths.withinApplication(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            AuthSessionService.AuthSession session;
            try {
                session = authSessionService.requireValid(authorization.substring(7).trim());
            } catch (RuntimeException invalidToken) {
                // Token ausente/expirado/inválido → segue não-autenticado; o authorizeHttpRequests trata.
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }
            // A portal token only opens the portal routes (PORTAL_GESTOR_SPEC §3.2, PG-05).
            if (session.portal() && !PortalTokenScope.allows(RequestPaths.withinApplication(request))) {
                JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, PortalTokenScope.OUT_OF_SCOPE_MESSAGE);
                return;
            }
            var authentication = new UsernamePasswordAuthenticationToken(
                    session.username(), null, AuthorityUtils.NO_AUTHORITIES);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        filterChain.doFilter(request, response);
    }
}
