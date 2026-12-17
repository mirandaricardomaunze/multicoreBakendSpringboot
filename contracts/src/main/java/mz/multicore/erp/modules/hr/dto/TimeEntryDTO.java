package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/** A clocking entry. {@code workedHours} is derived from the entity — it is not a column. */
public record TimeEntryDTO(
        Long id,
        Long employeeId,
        String employeeName,
        LocalDate entryDate,
        LocalTime checkIn,
        LocalTime checkOut,
        int breakMinutes,
        BigDecimal workedHours,
        boolean crossesMidnight,
        String source,
        String sourceLabel,
        String recordedBy,
        String notes
) {}
