package mz.multicore.erp.architecture.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final SecurityInterceptor securityInterceptor;
    private final mz.multicore.erp.architecture.version.ClientVersionInterceptor clientVersionInterceptor;
    private final mz.multicore.erp.modules.licensing.controller.LicenseAcceptanceInterceptor licenseAcceptanceInterceptor;

    public WebConfig(SecurityInterceptor securityInterceptor,
                     mz.multicore.erp.architecture.version.ClientVersionInterceptor clientVersionInterceptor,
                     mz.multicore.erp.modules.licensing.controller.LicenseAcceptanceInterceptor licenseAcceptanceInterceptor) {
        this.securityInterceptor = securityInterceptor;
        this.clientVersionInterceptor = clientVersionInterceptor;
        this.licenseAcceptanceInterceptor = licenseAcceptanceInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // The version check comes FIRST and also covers login: the best moment to
        // say "update the program" is at sign-in, not in the middle of a sale. /api/version is
        // excluded so that a blocked client can still ask which version is the good one.
        registry.addInterceptor(clientVersionInterceptor)
                .addPathPatterns("/api/**")
                // The public API is for external systems, not for the desktop: no version check.
                .excludePathPatterns("/api/version", PublicApiRoutes.PATTERN, OnlineShopRoutes.PATTERN);

        registry.addInterceptor(securityInterceptor)
                .addPathPatterns("/api/**")
                // Login and logout only need the body/token; they do not require a company (the superadmin has none).
                // The public API authenticates by X-Api-Key in ApiKeyAuthenticationFilter; the company is the key's company. API-03.
                // The online store is public (no login): the company is the one for the store code in the address. LO-04.
                .excludePathPatterns("/api/auth/**", "/api/version", PublicApiRoutes.PATTERN, OnlineShopRoutes.PATTERN);

        // The license in force must be accepted before the company uses the API (LICENCA_UTILIZADOR_SPEC).
        registry.addInterceptor(licenseAcceptanceInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/**", "/api/version", "/api/license/**", "/api/platform/**",
                        "/api/monitoring/**", PublicApiRoutes.PATTERN, OnlineShopRoutes.PATTERN);
    }

    /**
     * Manager web portal (PORTAL_GESTOR_SPEC §3.5): {@code /portal} and {@code /portal/} open the static page.
     * Forward (not redirect) so that no http {@code Location} is generated behind the HTTPS proxy.
     */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/portal").setViewName("forward:/portal/index.html");
        registry.addViewController("/portal/").setViewName("forward:/portal/index.html");
        // Online store (LOJA_ONLINE_SPEC §3.1–3.2, LO-11): /loja/{code} opens the same page, which reads the code from the
        // address. The code only has lowercase letters, digits and hyphens, so /loja/loja.js and the like are not matched.
        registry.addViewController("/loja/{code:[a-z0-9-]+}").setViewName("forward:/loja/index.html");
        registry.addViewController("/loja/{code:[a-z0-9-]+}/").setViewName("forward:/loja/index.html");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                .allowedHeaders("Content-Type", "Authorization", "X-Company-Id")
                .exposedHeaders("X-Company-Id");
    }
}
