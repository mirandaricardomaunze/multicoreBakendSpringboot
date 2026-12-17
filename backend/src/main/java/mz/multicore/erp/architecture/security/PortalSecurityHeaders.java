package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.header.HeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.header.writers.frameoptions.XFrameOptionsHeaderWriter;
import org.springframework.security.web.header.writers.frameoptions.XFrameOptionsHeaderWriter.XFrameOptionsMode;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.util.List;

/**
 * Security headers for the web pages served by the backend: the manager portal (PORTAL_GESTOR_SPEC §3.5, PG-09)
 * and the public online store page, which follows the same technical rules (LOJA_ONLINE_SPEC §3.2, LO-11).
 *
 * <p>On {@code /portal}, {@code /loja} and everything beneath them: {@code Content-Security-Policy} with only {@code 'self'}/{@code 'none'}
 * (no {@code unsafe-inline} and no external origins), {@code X-Frame-Options: DENY} and
 * {@code Referrer-Policy: no-referrer}. The rest of the application keeps the {@code SAMEORIGIN} that the H2
 * console needs in development.
 */
public final class PortalSecurityHeaders {

    public static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self'",
            "img-src 'self'",
            "connect-src 'self'",
            "manifest-src 'self'",
            "font-src 'self'",
            "object-src 'none'",
            "base-uri 'none'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    /**
     * Matches {@code /portal} and {@code /loja} and everything beneath them, whole segment ({@code /portalx} and
     * {@code /lojax} are excluded).
     */
    public static final RequestMatcher PORTAL_PAGES = PortalSecurityHeaders::isPortalPath;

    private PortalSecurityHeaders() {
    }

    /** Writers to register in {@code HttpSecurity.headers()} instead of the global {@code frameOptions}. */
    public static List<HeaderWriter> writers() {
        RequestMatcher rest = new NegatedRequestMatcher(PORTAL_PAGES);
        return List.of(
                new DelegatingRequestMatcherHeaderWriter(PORTAL_PAGES, new XFrameOptionsHeaderWriter(XFrameOptionsMode.DENY)),
                new DelegatingRequestMatcherHeaderWriter(PORTAL_PAGES,
                        new StaticHeadersWriter("Content-Security-Policy", CONTENT_SECURITY_POLICY)),
                new DelegatingRequestMatcherHeaderWriter(PORTAL_PAGES,
                        new ReferrerPolicyHeaderWriter(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)),
                // Consola H2 (dev) e restantes rotas: comportamento anterior.
                new DelegatingRequestMatcherHeaderWriter(rest, new XFrameOptionsHeaderWriter(XFrameOptionsMode.SAMEORIGIN)));
    }

    static boolean isPortalPath(HttpServletRequest request) {
        String path = RequestPaths.withinApplication(request);
        return RequestPaths.isUnder(path, "/portal") || RequestPaths.isUnder(path, "/loja");
    }
}
