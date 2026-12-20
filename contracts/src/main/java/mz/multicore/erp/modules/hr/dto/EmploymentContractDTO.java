package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contract across the boundary. {@code expired} and {@code daysUntilEnd} are <b>derived</b> from the
 * entity against today's date — they are not columns. See {@code ContractStatus}.
 */
public record EmploymentContractDTO(
        Long id,
        String contractNumber,
        Long employeeId,
        String employeeName,
        String contractType,
        String contractTypeLabel,
        String status,
        String statusLabel,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate probationEndDate,
        BigDecimal agreedSalary,
        int weeklyHours,
        String jobTitle,
        String workLocation,
        String termReason,
        Long renewedFromId,
        String renewedFromNumber,
        LocalDate terminationDate,
        String terminationReason,
        boolean expired,
        boolean inProbation,
        Long daysUntilEnd
) {}
