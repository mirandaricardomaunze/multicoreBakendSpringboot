package mz.multicore.erp.modules.backup;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.backup.controller.BackupController;
import mz.multicore.erp.modules.backup.service.BackupService;
import mz.multicore.erp.modules.backup.service.DatabaseBackupService;
import mz.multicore.erp.modules.backup.service.ScheduledBackupService;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** The backup holds every company's data: only the platform administrator manages it (decision 2026-12-01). */
class BackupPlatformAdminOnlyTest {

    private final BackupService backupService = mock(BackupService.class);
    private final AppUserLookup users = mock(AppUserLookup.class);
    private final BackupController controller = new BackupController(backupService, mock(DatabaseBackupService.class),
            mock(ScheduledBackupService.class), mock(AuditLogService.class), users, "backups");

    @AfterEach
    void signOut() {
        CurrentUserContext.clear();
    }

    @Test
    void companyAdmin_cannotRunListOrSeeBackups() {
        signIn("admin.loja", false);
        assertThrows(BusinessRuleException.class, controller::runLogical);
        assertThrows(BusinessRuleException.class, controller::files);
        assertThrows(BusinessRuleException.class, controller::status);
        verify(backupService, never()).executeBackup();
    }

    @Test
    void platformAdmin_runsTheBackup() {
        signIn("superadmin", true);
        when(backupService.executeBackup()).thenReturn("backups/x.zip");
        assertEquals("backups/x.zip", controller.runLogical().path());
    }

    private void signIn(String username, boolean platformAdmin) {
        CurrentUserContext.setCurrentUser(username, "ADMIN");
        CurrentUserContext.setCurrentCompanyId(1L);
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPlatformAdmin(platformAdmin);
        when(users.findByUsername(username)).thenReturn(Optional.of(user));
    }
}
