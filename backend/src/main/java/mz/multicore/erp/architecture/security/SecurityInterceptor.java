package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

@Component
public class SecurityInterceptor implements HandlerInterceptor {

    static final String COMPANY_REQUIRED_CODE = "COMPANY_REQUIRED";
    static final String COMPANY_REQUIRED_MESSAGE =
            "Falta indicar a empresa: envie o cabeçalho X-Company-Id com o número da empresa.";

    private final TenantAccessService tenantAccessService;
    private final AuthSessionService authSessionService;
    private final PortalLoginPolicy portalLoginPolicy;

    public SecurityInterceptor(TenantAccessService tenantAccessService, AuthSessionService authSessionService,
                               PortalLoginPolicy portalLoginPolicy) {
        this.tenantAccessService = tenantAccessService;
        this.authSessionService = authSessionService;
        this.portalLoginPolicy = portalLoginPolicy;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        CurrentUserContext.clear();
        boolean accepted = false;
        try {
            accepted = authorizeRequest(request, response);
            return accepted;
        } finally {
            if (!accepted) {
                CurrentUserContext.clear();
            }
        }
    }

    private boolean authorizeRequest(HttpServletRequest request, HttpServletResponse response) throws Exception {
        String authorization = request.getHeader("Authorization");

        // Platform endpoints are managed by the superadmin: token required, but no company.
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/api/platform/")) {
            return handlePlatform(request, response, authorization);
        }
        if (uri != null && uri.startsWith("/api/monitoring/")) {
            return handleMonitoring(request, response, authorization);
        }

        if (authorization == null || !authorization.startsWith("Bearer ")) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_UNAUTHORIZED, "Token é obrigatório.");
            return false;
        }

        try {
            var session = usableSession(authorization);
            String companyId = request.getHeader("X-Company-Id");
            if (companyId == null || companyId.isBlank()) {
                // Valid session: the only problem is the missing company, not the identity (so not a 401).
                JsonErrorResponses.write(response, HttpServletResponse.SC_BAD_REQUEST, COMPANY_REQUIRED_CODE,
                        COMPANY_REQUIRED_MESSAGE);
                return false;
            }
            Long requestedCompanyId = Long.parseLong(companyId);
            var user = tenantAccessService.requireAccess(session.username(), requestedCompanyId);
            String role = user.getRoleForCompany(requestedCompanyId);
            if (session.portal()) {
                portalLoginPolicy.requireCompanyRole(role); // PG-06
            }
            if (!ApiRolePolicy.allows(role, request.getMethod(), uri)) {
                JsonErrorResponses.write(response, HttpServletResponse.SC_FORBIDDEN, "PERMISSION_DENIED",
                        PermissionDenialMessage.forRequest(request.getMethod(), uri));
                return false;
            }
            CurrentUserContext.setCurrentUser(user.getUsername(), role);
            CurrentUserContext.setCurrentCompanyId(requestedCompanyId);
            updateSecurityContextAuthority(user.getUsername(), role);
            @SuppressWarnings("unchecked")
            Map<String, String> pathVariables = (Map<String, String>) request.getAttribute(
                    HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
            TenantRequestBoundaryGuard.validateUrlCompany(request.getParameter("companyId"), pathVariables);
            return true;
        } catch (NumberFormatException ex) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_BAD_REQUEST, "Empresa inválida.");
        } catch (RuntimeException ex) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, ex.getMessage());
        }
        return false;
    }

    private String usableSessionUser(String authorization) {
        return usableSession(authorization).username();
    }

    private AuthSessionService.AuthSession usableSession(String authorization) {
        var session = authSessionService.requireValid(authorization.substring(7).trim());
        if (session.restricted()) {
            throw new BusinessRuleException("Conclua primeiro a segurança da conta: senha e dupla autenticação.");
        }
        return session;
    }

    private boolean handlePlatform(HttpServletRequest request, HttpServletResponse response, String authorization)
            throws Exception {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_UNAUTHORIZED, "Token é obrigatório.");
            return false;
        }
        try {
            String username = usableSessionUser(authorization);
            var user = tenantAccessService.requireSuperAdmin(username);
            CurrentUserContext.setCurrentUser(user.getUsername(), PermissionGuard.SUPERADMIN_ROLE);
            updateSecurityContextAuthority(user.getUsername(), PermissionGuard.SUPERADMIN_ROLE);
            return true;
        } catch (RuntimeException ex) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, ex.getMessage());
            return false;
        }
    }

    private boolean handleMonitoring(HttpServletRequest request, HttpServletResponse response, String authorization)
            throws Exception {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_UNAUTHORIZED, "Token é obrigatório.");
            return false;
        }
        try {
            String username = usableSessionUser(authorization);
            String companyHeader = request.getHeader("X-Company-Id");
            if (companyHeader == null || companyHeader.isBlank()) {
                var user = tenantAccessService.requireSuperAdmin(username);
                CurrentUserContext.setCurrentUser(user.getUsername(), PermissionGuard.SUPERADMIN_ROLE);
            } else {
                Long companyId = Long.parseLong(companyHeader);
                var user = tenantAccessService.requireAccess(username, companyId);
                String role = user.getRoleForCompany(companyId);
                if (!"ADMIN".equalsIgnoreCase(role)) {
                    JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, "A monitorização exige perfil ADMIN.");
                    return false;
                }
                String uri = request.getRequestURI();
                if (uri != null && (uri.endsWith("/incidents") || uri.endsWith("/test-email-alert"))) {
                    JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, "Esta operação exige administrador da plataforma.");
                    return false;
                }
                CurrentUserContext.setCurrentUser(user.getUsername(), role);
                CurrentUserContext.setCurrentCompanyId(companyId);
                updateSecurityContextAuthority(user.getUsername(), role);
            }
            return true;
        } catch (NumberFormatException ex) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_BAD_REQUEST, "Empresa inválida.");
            return false;
        } catch (RuntimeException ex) {
            JsonErrorResponses.refuse(response, HttpServletResponse.SC_FORBIDDEN, ex.getMessage());
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        CurrentUserContext.clear();
        mz.multicore.erp.architecture.warnings.OperationWarnings.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    private void updateSecurityContextAuthority(String username, String role) {
        if (role == null || role.isBlank()) {
            return;
        }
        String authority = role.startsWith("ROLE_")
                ? role.toUpperCase(java.util.Locale.ROOT)
                : "ROLE_" + role.toUpperCase(java.util.Locale.ROOT);
        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                username, null, java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(authority)));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
