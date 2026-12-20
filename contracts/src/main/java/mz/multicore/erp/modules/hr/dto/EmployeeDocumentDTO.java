package mz.multicore.erp.modules.hr.dto;

import java.time.LocalDate;

/**
 * A document of the employee and its validity. See docs/RH_COMPLETO_SPEC.md §B8.8.
 *
 * @param expiryDate      null = does not expire (NUIT, lifetime BI)
 * @param daysUntilExpiry negative when already expired; null when it does not expire
 * @param expired         derived from the date against today, never stored
 */
public record EmployeeDocumentDTO(
        Long id,
        Long employeeId,
        String employeeName,
        String documentType,
        String documentNumber,
        LocalDate issueDate,
        LocalDate expiryDate,
        Long daysUntilExpiry,
        boolean expired,
        String notes
) {}
