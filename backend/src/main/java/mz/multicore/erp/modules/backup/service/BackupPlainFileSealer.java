package mz.multicore.erp.modules.backup.service;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.util.Locale;

/** Encrypts backups that stayed in plain form: those from before encryption and those from a failed encryption. */
@Component
public class BackupPlainFileSealer {

    private static final Logger log = LoggerFactory.getLogger(BackupPlainFileSealer.class);
    private static final long QUIET_MS = 60L * 60 * 1000;

    private final BackupFileCipher cipher;
    private final AuditLogService auditLogService;
    private final String backupDir;

    public BackupPlainFileSealer(BackupFileCipher cipher, AuditLogService auditLogService,
                                 @Value("${backup.dir:backups}") String backupDir) {
        this.cipher = cipher;
        this.auditLogService = auditLogService;
        this.backupDir = backupDir;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1H")
    public void sealOnSchedule() {
        sealPlainFiles(System.currentTimeMillis());
    }

    /** A file modified less than an hour ago may still be being written. */
    int sealPlainFiles(long nowMs) {
        File[] files = new File(backupDir).listFiles();
        if (!cipher.isEnabled() || files == null) return 0;
        int sealed = 0;
        for (File file : files) {
            if (!file.isFile() || !isPlainBackup(file.getName()) || nowMs - file.lastModified() < QUIET_MS) continue;
            try {
                seal(file);
                sealed++;
            } catch (IOException | GeneralSecurityException | RuntimeException ex) {
                log.error("Não foi possível cifrar o backup {}: {}", file.getName(), ex.getMessage());
            }
        }
        if (sealed > 0) {
            auditLogService.logEvent(null, null, "BACKUP_PLAIN_SEALED", DisplayCounts.of(sealed, "cópia em claro cifrada", "cópias em claro cifradas") + ".");
        }
        return sealed;
    }

    /** The encrypted copy keeps the original date, so retention does not give it a new lifetime. */
    private void seal(File plain) throws IOException, GeneralSecurityException {
        File encrypted = new File(plain.getPath() + BackupFileCipher.ENCRYPTED_SUFFIX);
        if (!Files.exists(encrypted.toPath())) {
            cipher.encrypt(plain.toPath(), encrypted.toPath());
        }
        if (!cipher.matchesPlain(encrypted.toPath(), plain.toPath())) {
            throw new IOException("a cópia cifrada contém dados diferentes; ambos os ficheiros foram preservados");
        }
        encrypted.setLastModified(plain.lastModified());
        if (!plain.delete()) throw new IOException("a cópia em claro não pôde ser apagada");
    }

    private static boolean isPlainBackup(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".dump") || lower.endsWith(".json");
    }
}
