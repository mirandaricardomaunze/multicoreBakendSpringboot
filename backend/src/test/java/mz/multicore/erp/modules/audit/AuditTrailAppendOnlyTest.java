package mz.multicore.erp.modules.audit;

import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** The audit trail is append-only and never leaks other companies' events. */
class AuditTrailAppendOnlyTest {

    @Test
    void repositoryOffersNoDeleteOrBulkUpdate() {
        String[] forbidden = Arrays.stream(AuditLogRepository.class.getMethods()).map(Method::getName)
                .filter(name -> name.startsWith("delete") || name.startsWith("saveAll") || name.startsWith("flush"))
                .toArray(String[]::new);
        assertEquals(0, forbidden.length, "O registo de auditoria não se apaga nem se altera: " + Arrays.toString(forbidden));
        assertFalse(org.springframework.data.jpa.repository.JpaRepository.class.isAssignableFrom(AuditLogRepository.class));
    }

    @Test
    void entityIsImmutable() {
        assertTrue(AuditLog.class.isAnnotationPresent(org.hibernate.annotations.Immutable.class));
    }

    @Test
    void withoutActiveCompany_nothingIsListed() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        assertTrue(new AuditLogService(repository).getLogsByCompany(null).isEmpty());
        verify(repository, never()).findByOrderByEventTimeDesc();
    }
}
