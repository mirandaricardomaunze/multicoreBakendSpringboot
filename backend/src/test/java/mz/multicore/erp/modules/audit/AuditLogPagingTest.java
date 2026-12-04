package mz.multicore.erp.modules.audit;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** The audit trail is read a page at a time (never the whole table) and the search runs on the server. */
class AuditLogPagingTest {

    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final AuditLogService service = new AuditLogService(repository);

    @Test
    void pageIsCappedAndSearchIsLowerCased() {
        AuditLog log = new AuditLog();
        log.setUsername("gerente");
        log.setAction("DOC_CANCEL");
        when(repository.findPage(eq(1L), eq("anulou fatura"), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(log), inv.getArgument(2), 1));

        PageResponse<AuditLogDTO> page = service.getLogPage(1L, "  Anulou FATURA ", 0, 5000);

        verify(repository).findPage(1L, "anulou fatura", PageRequest.of(0, 200));
        assertEquals(1, page.items().size());
        assertEquals("gerente", page.items().get(0).username());
    }

    @Test
    void noActiveCompany_readsNothing() {
        assertTrue(service.getLogPage(null, null, 0, 50).items().isEmpty());
        verifyNoInteractions(repository);
    }
}
