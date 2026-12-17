package mz.multicore.erp.modules.monitoring.dto;

import java.time.Instant;

/**
 * Canonical DTO with the result of testing alarm channels (e-mail or sound).
 */
public record SystemAlertTestResultDTO(
        String channel, // "EMAIL", "AUDIO"
        boolean success,
        String message,
        Instant timestamp
) {}
