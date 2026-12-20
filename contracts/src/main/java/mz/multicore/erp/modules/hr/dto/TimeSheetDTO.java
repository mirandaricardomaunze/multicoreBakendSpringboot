package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Timesheet for a month: the period status and one line per employee.
 * See docs/RH_COMPLETO_SPEC.md §B2.
 */
public record TimeSheetDTO(
        int year,
        int month,
        String status,
        String statusLabel,
        boolean closed,
        String closedBy,
        List<TimeSheetLineDTO> lines
) {
    /**
     * An employee's tally for the month. Overtime hours come <b>separated by tier</b> because
     * the law treats them differently — adding them into a single total would lose the information that decides
     * how much is paid.
     */
    public record TimeSheetLineDTO(
            Long employeeId,
            String employeeName,
            int expectedDays,
            int workedDays,
            /** Scheduled days without any clocking — candidates for absence. */
            int missingDays,
            BigDecimal expectedHours,
            BigDecimal workedHours,
            BigDecimal normalHours,
            /** Overtime on a normal day, within daytime hours. */
            BigDecimal overtimeDayHours,
            /** Extra em dia normal, dentro da janela nocturna. */
            BigDecimal overtimeNightHours,
            /** Horas prestadas em dia de descanso ou feriado — todas extraordinárias. */
            BigDecimal restDayHours,
            int lateArrivals
    ) {}
}
