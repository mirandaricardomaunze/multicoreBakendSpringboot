package mz.multicore.erp.modules.performance.dto;


import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.performance.model.BonusStatus;

import java.math.BigDecimal;

public record SalesGoalBonusDTO(
        Long id,
        Long goalId,
        @Size(max = 255) String goalName,
        Long employeeId,
        @Size(max = 255) String employeeName,
        Long companyId,
        BigDecimal calculatedAmount,
        BigDecimal approvedAmount,
        @Size(max = 4_000) String justification,
        BonusStatus status,
        Long payslipId,
        @Size(max = 255) String createdBy,
        @Size(max = 255) String approvedBy
) {}
