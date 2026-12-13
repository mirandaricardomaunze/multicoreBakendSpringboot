package mz.multicore.erp.modules.monitoring.service;

import mz.multicore.erp.modules.monitoring.dto.SystemAlertTestResultDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SystemAlertRecipientFallbackTest {

    @SuppressWarnings("unchecked")
    private static SystemAlertMailDispatcher dispatcher(String adminEmail) {
        ObjectProvider<JavaMailSender> noSmtp = mock(ObjectProvider.class);
        return new SystemAlertMailDispatcher(noSmtp, adminEmail, "loja@gmail.com");
    }

    @Test
    @DisplayName("Sem ALERT_EMAIL, os alertas vão para a conta SMTP que os envia")
    void blankRecipientFallsBackToSender() {
        SystemAlertTestResultDTO result = dispatcher("  ").testEmailAlert(null);
        assertThat(result.success()).isTrue();
        assertThat(dispatcher("").sendCriticalAlert("Backup", "Loja", "Falhou", null)).isTrue();
    }

    @Test
    @DisplayName("Com ALERT_EMAIL definido, é esse o destino")
    void configuredRecipientIsKept() {
        assertThat(dispatcher("dono@loja.co.mz").sendCriticalAlert("Backup", "Loja", "Falhou", null)).isTrue();
        assertThat(dispatcher("não-é-email").sendCriticalAlert("Backup", "Loja", "Falhou", null)).isFalse();
    }
}
