package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

/** Presentation context for the signed-in desktop operator. The backend authorises every request independently. */
public final class CurrentUserContext {

    private static final ThreadLocal<UserSession> USER = new ThreadLocal<>();
    private static final ThreadLocal<Long> COMPANY = new ThreadLocal<>();

    public record UserSession(String username, String role) {}

    private CurrentUserContext() {}

    public static void setCurrentUser(String username, String role) {
        USER.set(new UserSession(username, role));
    }

    public static UserSession findCurrentUser() {
        return USER.get();
    }

    public static UserSession getCurrentUser() {
        UserSession session = USER.get();
        return session == null ? new UserSession("SYSTEM", "") : session;
    }

    public static String getUsername() {
        return getCurrentUser().username();
    }

    public static String getRole() {
        return getCurrentUser().role();
    }

    public static void setCurrentCompanyId(Long companyId) {
        COMPANY.set(companyId);
    }

    public static Long findCurrentCompanyId() {
        return COMPANY.get();
    }

    public static Long getCurrentCompanyId() {
        Long companyId = COMPANY.get();
        if (companyId == null) {
            throw new BusinessRuleException("Seleccione uma empresa antes de continuar.");
        }
        return companyId;
    }

    public static Long requireCurrentCompanyId() {
        return getCurrentCompanyId();
    }

    public static void clear() {
        USER.remove();
        COMPANY.remove();
    }
}
