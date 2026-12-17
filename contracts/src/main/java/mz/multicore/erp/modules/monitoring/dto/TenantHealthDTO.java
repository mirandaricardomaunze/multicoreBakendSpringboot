package mz.multicore.erp.modules.monitoring.dto;

import java.time.Instant;

/**
 * Canonical DTO of multi-tenant operational health.
 * Reports the integrity status, anomalies, backups and user volume of a company.
 */
public record TenantHealthDTO(
        Long companyId,
        String companyName,
        String companyNuit,
        String status, // "HEALTHY", "WARNING", "CRITICAL"
        long activeUsers,
        String lastBackupStatus, // "UP_TO_DATE", "OUTDATED", "FAILED", "NONE"
        int pendingAnomaliesCount,
        Instant lastActivityAt
) {}
