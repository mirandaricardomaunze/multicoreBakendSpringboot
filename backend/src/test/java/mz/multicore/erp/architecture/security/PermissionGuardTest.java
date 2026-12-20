package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PermissionGuardTest {

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void requireManagerOrAdmin_comEmployee_lancaBusinessRuleException() {
        CurrentUserContext.setCurrentUser("caixa", "EMPLOYEE");

        assertThrows(BusinessRuleException.class,
                () -> PermissionGuard.requireManagerOrAdmin("anular fatura"));
    }

    @Test
    void requireManagerOrAdmin_comManager_permite() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");

        assertDoesNotThrow(() -> PermissionGuard.requireManagerOrAdmin("anular fatura"));
    }

    @Test
    void requireAdmin_comManager_lancaBusinessRuleException() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");

        assertThrows(BusinessRuleException.class,
                () -> PermissionGuard.requireAdmin("alterar permissões"));
    }

    @Test
    void requireAdmin_comAdmin_permite() {
        CurrentUserContext.setCurrentUser("admin", "ADMIN");

        assertDoesNotThrow(() -> PermissionGuard.requireAdmin("alterar permissões"));
    }

    /**
     * CF-07 — with no context the guard refuses. Previously {@code CurrentUserContext} invented the role
     * "ADMIN", which made this guard — the only role check in the system — a no-op on
     * any thread without a session.
     */
    @Test
    void requireAdmin_semContexto_lancaBusinessRuleException() {
        assertThrows(BusinessRuleException.class,
                () -> PermissionGuard.requireAdmin("gerar cópia de segurança"));
    }

    /** CF-08 — the same through the boolean path, used to hide/show actions. */
    @Test
    void isManagerOrAdmin_semContexto_devolveFalse() {
        assertFalse(PermissionGuard.isManagerOrAdmin());
    }
}
