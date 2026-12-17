package mz.multicore.erp.modules.backup.dto;

import java.time.LocalDateTime;

/** Automatic backup status for the UI (flattened; last-run fields are null if it never ran). */
public record BackupStatusDTO(
        boolean autoEnabled,
        LocalDateTime lastTime,
        Boolean lastSuccess,
        String lastMessage
) {}
