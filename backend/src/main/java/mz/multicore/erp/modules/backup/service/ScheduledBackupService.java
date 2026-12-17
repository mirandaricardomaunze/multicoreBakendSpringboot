package mz.multicore.erp.modules.backup.service;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.backup.dto.PhysicalBackupResultDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * <b>Automatic and scheduled</b> physical backup of the database (disaster recovery).
 *
 * <p>Runs in a system context (no authenticated user), so it calls the core of
 * {@link DatabaseBackupService#runPhysicalBackup()} without a permission check. Then it applies
 * <b>retention</b> (deletes backups past the deadline) and <b>records/alerts</b> the result (audit +
 * log + last-run status for the UI).
 *
 * <p>Only acts when {@code backup.schedule.enabled=true} (desktop/prod profiles on PostgreSQL). See
 * {@code docs/BACKUP_AUTOMATICO_SPEC.md}.
 */
@Service
public class ScheduledBackupService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledBackupService.class);
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private final DatabaseBackupService databaseBackupService;
    private final BackupService backupService;
    private final AuditLogService auditLogService;
    private final boolean enabled;
    private final int retentionDays;
    private final String backupDir;

    private volatile LastRun lastRun; // null until the first run

    public ScheduledBackupService(
            DatabaseBackupService databaseBackupService,
            BackupService backupService,
            AuditLogService auditLogService,
            @Value("${backup.schedule.enabled:false}") boolean enabled,
            @Value("${backup.retention-days:30}") int retentionDays,
            @Value("${backup.dir:backups}") String backupDir) {
        this.databaseBackupService = databaseBackupService;
        this.backupService = backupService;
        this.auditLogService = auditLogService;
        this.enabled = enabled;
        this.retentionDays = retentionDays;
        this.backupDir = backupDir;
    }

    /** Runs at the configured time (default 23:00 daily). No-op when disabled. */
    @Scheduled(cron = "${backup.schedule.cron:0 0 23 * * *}")
    public void scheduledBackup() {
        if (!enabled) return;
        runAndRecord();
    }

    /**
     * Runs the physical backup + retention and records the result (audit + status). <b>Does not throw</b>
     * — a failure is recorded and alerted, it does not interrupt the app. Returns the run status.
     */
    public LastRun runAndRecord() {
        try {
            if (!databaseBackupService.supportsPhysicalBackup()) {
                String path = backupService.executeBackup();
                String msg = "Backup automático lógico concluído: " + path
                        + " (ambiente sem PostgreSQL)";
                lastRun = new LastRun(LocalDateTime.now(), true, msg);
                auditLogService.logEvent(null, null, "BACKUP_AUTO_OK", msg);
                log.info(msg);
                return lastRun;
            }
            PhysicalBackupResultDTO result = databaseBackupService.runPhysicalBackup();
            int removed = applyRetention();
            String msg = "Backup automático concluído: " + result.filePath()
                    + " (" + (result.sizeBytes() / 1024) + " KB)"
                    + (removed > 0 ? "; " + DisplayCounts.of(removed, "cópia antiga removida", "cópias antigas removidas") : "");
            lastRun = new LastRun(LocalDateTime.now(), true, msg);
            auditLogService.logEvent(null, null, "BACKUP_AUTO_OK", msg);
            log.info(msg);
        } catch (RuntimeException ex) {
            String msg = "Backup automático FALHOU: " + ex.getMessage();
            lastRun = new LastRun(LocalDateTime.now(), false, msg);
            auditLogService.logEvent(null, null, "BACKUP_AUTO_FAILED", msg);
            log.error(msg, ex);
        }
        return lastRun;
    }

    /** Deletes physical backups (.dump) past the retention period. Returns how many it removed. */
    int applyRetention() {
        File dir = new File(backupDir);
        File[] files = dir.listFiles();
        if (files == null) return 0;
        long now = System.currentTimeMillis();
        int removed = 0;
        for (File f : files) {
            if (f.isFile() && isExpiredBackup(f.getName(), f.lastModified(), now, retentionDays)
                    && f.delete()) {
                removed++;
            }
        }
        return removed;
    }

    public LastRun getLastRun() {
        return lastRun;
    }

    public boolean isEnabled() {
        return enabled;
    }

    // ─── Lógica pura (testável sem ambiente) ─────────────────────────────────

    /**
     * Is it a physical backup file ({@code .dump}) eligible for retention and already past the deadline?
     * Retention {@code <= 0} means "keep everything" (never deletes).
     */
    static boolean isExpiredBackup(String name, long lastModifiedMs, long nowMs, int retentionDays) {
        if (retentionDays <= 0) return false;
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".dump") && !lower.endsWith(".dump.enc")) return false;
        long ageMs = nowMs - lastModifiedMs;
        return ageMs > retentionDays * DAY_MS;
    }

    /** Status of the last automatic run (for visibility/alerting in the UI). */
    public record LastRun(LocalDateTime time, boolean success, String message) {
    }
}
