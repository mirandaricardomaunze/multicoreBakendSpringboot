package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** History of one record in the details dialog: docs/DETALHES_REGISTO_SPEC.md (DR-04, DR-05). */
class AuditLogReferenceHistoryTest {

    private static AuditLog log(String details) {
        AuditLog log = new AuditLog();
        log.setUsername("ana");
        log.setCompanyId(2L);
        log.setAction("INVOICE_ISSUE");
        log.setDetails(details);
        return log;
    }

    @Test
    void dr04_matchesTheWholeReferenceOnly() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        when(repository.findTop200ByCompanyIdAndDetailsContainingOrderByEventTimeDesc(2L, "FT-2026/2")).thenReturn(List.of(
                log("Fatura FT-2026/2 emitida e aprovada para Consumidor Final."),
                log("Fatura FT-2026/20 emitida e aprovada para Loja Beira."),
                log("Recibo RC-2026/1 liquidou FT-2026/2.")));

        List<AuditLog> history = new AuditLogService(repository).getLogsMentioning(2L, " FT-2026/2 ");

        assertThat(history).extracting(AuditLog::getDetails).containsExactly(
                "Fatura FT-2026/2 emitida e aprovada para Consumidor Final.",
                "Recibo RC-2026/1 liquidou FT-2026/2.");
    }

    @Test
    void dr05_shortOrMissingReferencesReturnNothing() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        AuditLogService service = new AuditLogService(repository);

        assertThat(service.getLogsMentioning(2L, "33")).isEmpty();
        assertThat(service.getLogsMentioning(2L, null)).isEmpty();
        assertThat(service.getLogsMentioning(null, "FT-2026/2")).isEmpty();
        verifyNoInteractions(repository);
    }
}
