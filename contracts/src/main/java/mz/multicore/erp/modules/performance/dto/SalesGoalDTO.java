package mz.multicore.erp.modules.performance.dto;


import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.performance.model.BonusType;
import mz.multicore.erp.modules.performance.model.GoalPeriod;
import mz.multicore.erp.modules.performance.model.GoalScope;
import mz.multicore.erp.modules.performance.model.GoalStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SalesGoalDTO(
        Long id,
        Long companyId,
        @Size(max = 255) String name,
        GoalPeriod period,
        LocalDate periodStart,
        LocalDate periodEnd,
        GoalScope scope,
        Long scopeRefId,
        @Size(max = 255) String scopeLabel,
        BigDecimal targetRevenue,
        BigDecimal targetMargin,
        BigDecimal targetMarginPct,
        BonusType bonusType,
        BigDecimal bonusValue,
        BigDecimal bonusCap,
        GoalStatus status,
        boolean autoApplyBonus,
        @Size(max = 255) String createdBy
) {}
