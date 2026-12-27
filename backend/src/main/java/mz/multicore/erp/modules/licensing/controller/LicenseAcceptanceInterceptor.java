package mz.multicore.erp.modules.licensing.controller;

import mz.multicore.erp.architecture.security.JsonErrorResponses;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.licensing.service.LicenseAcceptanceService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * The license applies to the API too, not only to the desktop (decision 2026-12-03, LICENCA_UTILIZADOR_SPEC):
 * a company that has not accepted the license in force is refused. Runs after the security interceptor, so the
 * company of the request is known. Login, the license itself, platform and monitoring are registered as
 * exclusions; integration API keys never reach it (PublicApiRoutes). {@code license.enforce-api=false} switches it
 * off (test profile only).
 */
@Component
public class LicenseAcceptanceInterceptor implements HandlerInterceptor {

    private final LicenseAcceptanceService licenseService;
    private final boolean enforce;

    public LicenseAcceptanceInterceptor(LicenseAcceptanceService licenseService,
                                        @Value("${license.enforce-api:true}") boolean enforce) {
        this.licenseService = licenseService;
        this.enforce = enforce;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        if (!enforce || companyId == null || licenseService.isAccepted(companyId)) return true;
        JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, "A empresa ainda não aceitou o contrato de licença em vigor. Um gestor tem de o aceitar no programa.");
        return false;
    }
}
