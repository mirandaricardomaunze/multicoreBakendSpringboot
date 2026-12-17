package mz.multicore.erp.modules.hr.dto;

import java.time.LocalDate;

/**
 * Active worker <b>with no fitness exam at all</b>.
 *
 * <p>It is the compliance gap that cannot be seen: the list of expiring exams only knows those who have already taken
 * an exam, so whoever never took one is exactly who never appears in any warning. Before the
 * labour inspection, it is also the more serious of the two cases.
 */
public record MissingHealthExamDTO(
        Long employeeId, String employeeName, String role, String department,
        LocalDate hireDate, Long daysSinceHire
) {}
