package mz.multicore.erp.modules.backup.controller;

import jakarta.validation.Valid;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import mz.multicore.erp.modules.backup.dto.BackupStatusDTO;
import mz.multicore.erp.modules.backup.dto.BackupVerificationDTO;
import mz.multicore.erp.modules.backup.dto.PhysicalBackupResultDTO;
import mz.multicore.erp.modules.backup.service.BackupService;
import mz.multicore.erp.modules.backup.service.DatabaseBackupService;
import mz.multicore.erp.modules.backup.service.ScheduledBackupService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * <b>Server-side</b> backup (thin client): copies run where the database is — on the server.
 * The endpoints run/list/verify files in the server's backup directory and record the
 * audit here (the desktop no longer calls {@code logEvent}). ADMIN only.
 */
@RestController
@RequestMapping("/api/backup")
public class BackupController {

    private final BackupService backupService;
    private final DatabaseBackupService databaseBackupService;
    private final ScheduledBackupService scheduledBackupService;
    private final AuditLogService auditLogService;
    private final AppUserLookup userLookup;
    private final String backupDir;

    public BackupController(BackupService backupService,
                           DatabaseBackupService databaseBackupService,
                           ScheduledBackupService scheduledBackupService,
                           AuditLogService auditLogService,
                           AppUserLookup userLookup,
                           @Value("${backup.dir:backups}") String backupDir) {
        this.backupService = backupService;
        this.databaseBackupService = databaseBackupService;
        this.scheduledBackupService = scheduledBackupService;
        this.auditLogService = auditLogService;
        this.userLookup = userLookup;
        this.backupDir = backupDir;
    }

    @GetMapping("/status")
    public BackupStatusDTO status() {
        requireAdmin();
        ScheduledBackupService.LastRun last = scheduledBackupService.getLastRun();
        return new BackupStatusDTO(
                scheduledBackupService.isEnabled(),
                last == null ? null : last.time(),
                last == null ? null : last.success(),
                last == null ? null : last.message());
    }

    @GetMapping("/files")
    public List<String> files() {
        requireAdmin();
        File[] files = new File(backupDir).listFiles();
        if (files == null) return List.of();
        return Arrays.stream(files).filter(File::isFile).map(File::getName).sorted().toList();
    }

    @PostMapping("/auto-run")
    public ScheduledBackupService.LastRun runAuto() {
        requireAdmin();
        ScheduledBackupService.LastRun result = scheduledBackupService.runAndRecord();
        audit("BACKUP_AUTO", "Backup automático executado: " + result.message());
        return result;
    }

    @PostMapping("/logical")
    public LogicalBackupResult runLogical() {
        requireAdmin();
        String path = backupService.executeBackup();
        audit("BACKUP_MANUAL", "Cópia de segurança gerada: " + path);
        return new LogicalBackupResult(path);
    }

    @PostMapping("/physical")
    public PhysicalBackupResultDTO runPhysical() {
        requireAdmin();
        PhysicalBackupResultDTO result = databaseBackupService.executePhysicalBackup();
        audit("BACKUP_FISICO", "Backup físico gerado: " + result.filePath());
        return result;
    }

    @PostMapping("/verify")
    public BackupVerificationDTO verify(@RequestBody @Valid VerifyRequest request) {
        requireAdmin();
        String path = resolveInsideBackupDir(request.fileName()).toString();
        BackupVerificationDTO verification = backupService.verifyBackup(path);
        audit("BACKUP_VERIFY", "Backup verificado: " + verification.fileName());
        return verification;
    }

    /**
     * The file name comes from the client. Concatenating it to the directory would let an ADMIN (or a stolen
     * token) point to {@code ..\..\anything} and make the server read it. It is rejected — rather
     * than sanitized — because sanitizing would silently verify a different file from the one requested.
     */
    private Path resolveInsideBackupDir(String fileName) {
        if (fileName == null || fileName.isBlank()
                || fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")
                || fileName.contains(":") || fileName.indexOf('\0') >= 0) {
            throw new BusinessRuleException("Nome de ficheiro de cópia de segurança inválido.");
        }
        Path base = Path.of(backupDir).toAbsolutePath().normalize();
        Path target = base.resolve(fileName).normalize();
        if (!target.startsWith(base)) {
            throw new BusinessRuleException("Nome de ficheiro de cópia de segurança inválido.");
        }
        return target;
    }

    /**
     * The backup is of the whole shared database, with every company in it (decision 2026-12-01): only the
     * platform administrator may run, list or verify it, never the ADMIN of one company.
     */
    private void requireAdmin() {
        boolean platformAdmin = userLookup.findByUsername(CurrentUserContext.getUsername())
                .map(mz.multicore.erp.modules.users.model.AppUser::isPlatformAdmin).orElse(false);
        if (!platformAdmin) {
            throw new BusinessRuleException("Só o administrador da plataforma gere as cópias de segurança da base de dados.");
        }
    }

    private void audit(String action, String details) {
        auditLogService.logEvent(CurrentUserContext.getUsername(), CurrentUserContext.getCurrentCompanyId(),
                action, details);
    }

    public record LogicalBackupResult(String path) {}

    public record VerifyRequest(
            @jakarta.validation.constraints.NotBlank(message = "O nome do ficheiro é obrigatório.")
            @jakarta.validation.constraints.Size(max = 255, message = "O nome do ficheiro não pode exceder 255 caracteres.")
            String fileName) {}
}
