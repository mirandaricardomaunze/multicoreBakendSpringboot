package mz.multicore.erp.modules.hr.dto;

import java.time.LocalDate;

/** Summary without detailed clinical information, safe for the worker's general record. */
public record OccupationalHealthSummaryDTO(
        Long employeeId, boolean hasExam, String fitnessResult,
        LocalDate examDate, LocalDate expiryDate, Long daysUntilExpiry, String validityStatus
) {}
