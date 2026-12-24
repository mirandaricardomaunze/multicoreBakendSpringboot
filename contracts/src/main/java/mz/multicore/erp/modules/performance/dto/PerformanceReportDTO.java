package mz.multicore.erp.modules.performance.dto;



import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PerformanceReportDTO(
        Long companyId,
        LocalDate from,
        LocalDate to,
        @Size(max = 2_000) @Valid List<SalesGoalDTO> goals,
        @Size(max = 2_000) @Valid List<SalesGoalProgressDTO> progresses,
        @Size(max = 2_000) @Valid List<EmployeeRankingDTO> rankings,
        @Size(max = 2_000) @Valid List<SalesGoalBonusDTO> bonuses,
        BigDecimal totalRevenue,
        BigDecimal totalMargin,
        BigDecimal totalBonuses
) {}
