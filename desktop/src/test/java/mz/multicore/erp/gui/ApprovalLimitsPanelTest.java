package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.ApprovalApiClient;
import mz.multicore.erp.modules.approvals.dto.ApprovalLimitsDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The approval limits screen of the settings (PERMISSOES_PROFISSIONAIS_SPEC §6, decision 2027-01-01): a manager reads the
 * company's limits; only the administrator changes them.
 */
class ApprovalLimitsPanelTest {

    private static final ApprovalLimitsDTO COMPANY = new ApprovalLimitsDTO(new BigDecimal("10000.00"),
            new BigDecimal("100000.00"), new BigDecimal("50000.00"), new BigDecimal("250000.00"), true, "ana",
            LocalDateTime.of(2027, 1, 1, 9, 30));

    @AfterEach
    void clearSession() throws Exception {
        onEdt(CurrentUserContext::clear);
    }

    @Test
    void aManagerReadsTheLimitsButCannotChangeThem() throws Exception {
        onEdt(() -> {
            CurrentUserContext.setCurrentUser("gestor", "MANAGER");
            ApprovalLimitsPanel panel = new ApprovalLimitsPanel(mock(ApprovalApiClient.class));
            panel.apply(COMPANY);
            assertThat(panel.automaticField().getText()).isEqualTo("10.000,00");
            assertThat(panel.managerField().getText()).isEqualTo("100.000,00");
            assertThat(panel.automaticField().isEnabled()).isFalse();
            assertThat(panel.saveButton().isEnabled()).isFalse();
            assertThat(panel.status().getText()).contains("Definidos por ana em 01/01/2027 09:30", "Só o Administrador");
        });
    }

    @Test
    void theAdministratorChangesThem() throws Exception {
        onEdt(() -> {
            CurrentUserContext.setCurrentUser("ana", "ADMIN");
            ApprovalLimitsPanel panel = new ApprovalLimitsPanel(mock(ApprovalApiClient.class));
            panel.apply(new ApprovalLimitsDTO(new BigDecimal("50000.00"), new BigDecimal("250000.00"),
                    new BigDecimal("50000.00"), new BigDecimal("250000.00"), false, null, null));
            assertThat(panel.managerField().isEnabled()).isTrue();
            assertThat(panel.saveButton().isEnabled()).isTrue();
            assertThat(panel.status().getText()).contains("limites de base").doesNotContain("Só o Administrador");
        });
    }

    private static void onEdt(Runnable action) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            }
        });
        if (failure.get() instanceof Error error) throw error;
        if (failure.get() instanceof Exception exception) throw exception;
        if (failure.get() != null) throw new IllegalStateException(failure.get());
    }
}
