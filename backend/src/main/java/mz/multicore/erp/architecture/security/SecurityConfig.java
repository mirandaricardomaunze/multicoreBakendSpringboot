package mz.multicore.erp.architecture.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import mz.multicore.erp.modules.publicapi.service.ApiKeyAuthenticationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

/**
 * Protects the HTTP boundary with opaque bearer sessions. Only login, logout, version and
 * health are accessible remotely without a session. Operational endpoints remain
 * available inside the backend host for diagnostics.
 */
@Configuration
public class SecurityConfig {

    private static final IpAddressMatcher LOOPBACK_IPV4 = new IpAddressMatcher("127.0.0.0/8");
    private static final IpAddressMatcher LOOPBACK_IPV6 = new IpAddressMatcher("::1");

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Prevents Spring from creating a default user; authentication uses opaque sessions. */
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   TokenAuthenticationFilter tokenAuthenticationFilter,
                                                   ApiKeyAuthenticationService apiKeyAuthenticationService,
                                                   PublicApiRateLimiter publicApiRateLimiter,
                                                   OnlineShopRateLimiter onlineShopRateLimiter,
                                                   ClientIpResolver clientIpResolver,
                                                   Environment environment) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Web portal: CSP, DENY and no-referrer; everything else: SAMEORIGIN for the H2 console (dev). PG-09.
                .headers(h -> {
                    h.frameOptions(f -> f.disable());
                    PortalSecurityHeaders.writers().forEach(h::addHeaderWriter);
                })
                // Defense-in-depth: o Spring Security recusa /api/** sem token válido (o filtro popula
                // o SecurityContext). Login/logout e o health check ficam públicos. O SecurityInterceptor
                // continua a resolver empresa/papel e a auditar por cima disto.
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/logout").permitAll()
                        .requestMatchers("/api/version").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/info", "/actuator/metrics", "/actuator/metrics/**",
                                "/actuator/prometheus").access((authentication, context) ->
                                new AuthorizationDecision(isLoopback(context.getRequest())))
                        .requestMatchers("/h2-console/**", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**").access((authentication, context) ->
                                new AuthorizationDecision(isLoopback(context.getRequest())))
                        // Online store: storefront and orders without login; per-IP limits in the filter below. LO-04.
                        .requestMatchers(OnlineShopRoutes.PATTERN).permitAll()
                        // Static pages of the manager portal and the online shop; their API calls stay under /api/**.
                        .requestMatchers("/portal", "/portal/**", "/loja", "/loja/**").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll()
                )
                .exceptionHandling(e -> e.authenticationEntryPoint((request, response, ex) ->
                        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Autenticação necessária.")))
                // Every request body is capped (10 MB; 64 KB on sign-in) before anything reads it.
                .addFilterBefore(new RequestBodyLimitFilter(), UsernamePasswordAuthenticationFilter.class)
                // In prod, the portal is HTTPS-only (direct or X-Forwarded-Proto), before any token. PG-10.
                .addFilterBefore(PortalHttpsOnlyFilter.forEnvironment(environment), UsernamePasswordAuthenticationFilter.class)
                // API pública: só X-Api-Key em /api/public/**; a chave nunca abre o /api/** interno; 60/min por chave. API-03/05.
                .addFilterBefore(new ApiKeyAuthenticationFilter(apiKeyAuthenticationService, publicApiRateLimiter),
                        UsernamePasswordAuthenticationFilter.class)
                // Loja online: 60 pedidos/min e 5 encomendas/hora por IP. LO-04.
                .addFilterBefore(new OnlineShopRateLimitFilter(onlineShopRateLimiter, clientIpResolver),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(tokenAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable);
        return http.build();
    }

    private static boolean isLoopback(HttpServletRequest request) {
        return LOOPBACK_IPV4.matches(request) || LOOPBACK_IPV6.matches(request);
    }
}
