package mz.multicore.erp.modules.performance.dto;


import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record EmployeeRankingDTO(
        int rank,
        Long employeeId,
        @Size(max = 255) String employeeName,
        BigDecimal revenue,
        BigDecimal grossMargin,
        BigDecimal avgTicket,
        int invoiceCount,
        BigDecimal goalProgressPct
) {}
