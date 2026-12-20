package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * CF-01..CF-06 of {@code docs/CONTEXTO_FAIL_CLOSED_HARNESS.md}.
 *
 * <p>The context is a {@code ThreadLocal} and the suite runs in a shared JVM
 * ({@code forkCount=1}/{@code reuseForks=true}), so it is cleared before <b>and</b> after each test
 * so as not to contaminate the following classes.
 */
class CurrentUserContextTest {

    @BeforeEach
    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    /** CF-01 — with no context there is no role. It used to return "ADMIN" and open up the whole PermissionGuard. */
    @Test
    void getRole_semContexto_naoDevolvePapelPrivilegiado() {
        assertEquals("", CurrentUserContext.getRole());
    }

    /** CF-02 — the name is kept as an audit label; it was the role that was dangerous. */
    @Test
    void getUsername_semContexto_continuaSystem() {
        assertEquals("SYSTEM", CurrentUserContext.getUsername());
    }

    /** CF-03 — with no context there is no company. It used to return 1L and silently read the wrong tenant. */
    @Test
    void getCurrentCompanyId_semContexto_lanca() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                CurrentUserContext::getCurrentCompanyId);

        assertEquals("Seleccione uma empresa antes de continuar.", ex.getMessage());
    }

    /** CF-04 — the find* variants are for infrastructure that legitimately runs without a tenant: they never throw. */
    @Test
    void findCurrentUserEFindCurrentCompanyId_semContexto_devolvemNull() {
        assertNull(CurrentUserContext.findCurrentUser());
        assertNull(CurrentUserContext.findCurrentCompanyId());
    }

    /** CF-05 — runAsSystem eleva durante a tarefa e repõe o contexto anterior no fim. */
    @Test
    void runAsSystem_elevaDuranteATarefaERepoeContextoAnterior() {
        CurrentUserContext.setCurrentUser("caixa", "EMPLOYEE");
        CurrentUserContext.setCurrentCompanyId(7L);

        String papelDentro = CurrentUserContext.runAsSystem(CurrentUserContext::getRole);

        assertEquals("ADMIN", papelDentro);
        assertEquals("EMPLOYEE", CurrentUserContext.getRole());
        assertEquals("caixa", CurrentUserContext.getUsername());
        assertEquals(7L, CurrentUserContext.getCurrentCompanyId());
    }

    /** CF-05b — the variant with a company binds the tenant explicitly, instead of letting it be guessed. */
    @Test
    void runAsSystem_comEmpresa_ligaTenantExplicitoELimpaNoFim() {
        Long empresaDentro = CurrentUserContext.runAsSystem(3L, CurrentUserContext::getCurrentCompanyId);

        assertEquals(3L, empresaDentro);
        assertNull(CurrentUserContext.findCurrentCompanyId());
        assertNull(CurrentUserContext.findCurrentUser());
    }

    @Test
    void systemTaskWithoutCompanyDoesNotInheritCallerTenant() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(7L);

        Long companyInside = CurrentUserContext.runAsSystem(CurrentUserContext::findCurrentCompanyId);

        assertNull(companyInside);
        assertEquals("gerente", CurrentUserContext.getUsername());
        assertEquals("MANAGER", CurrentUserContext.getRole());
        assertEquals(7L, CurrentUserContext.getCurrentCompanyId());
    }

    /** CF-06 — a task that blows up must not leave the elevated context behind. */
    @Test
    void runAsSystem_comExcepcao_propagaMasRepoeContexto() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(2L);

        assertThrows(IllegalStateException.class, () -> CurrentUserContext.runAsSystem(() -> {
            throw new IllegalStateException("falha a meio");
        }));

        assertEquals("MANAGER", CurrentUserContext.getRole());
        assertEquals(2L, CurrentUserContext.getCurrentCompanyId());
    }
}
