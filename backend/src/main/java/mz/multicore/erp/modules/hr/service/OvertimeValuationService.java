package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.hr.dto.OvertimeValuationDTO;
import mz.multicore.erp.modules.hr.dto.TimeSheetDTO;
import mz.multicore.erp.modules.hr.model.OvertimeRateConfig;
import mz.multicore.erp.modules.hr.model.OvertimeTier;
import mz.multicore.erp.modules.hr.repository.OvertimeRateConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Turns computed overtime hours into an amount payable. See docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>A separate service because these are two distinct responsibilities: {@code TimeSheetService} counts
 * hours, this one prices them. Counting depends on no legislation; valuing depends entirely on it.
 *
 * <p><b>Without surcharge configuration, it refuses to value</b> and says why. The alternative was to
 * multiply by an invented number, which looks right and pays wrongly.
 */
@Service
public class OvertimeValuationService {

    private final TimeSheetService timeSheetService;
    private final OvertimeRateConfigRepository configRepository;

    public OvertimeValuationService(TimeSheetService timeSheetService,
                                    OvertimeRateConfigRepository configRepository) {
        this.timeSheetService = timeSheetService;
        this.configRepository = configRepository;
    }

    /**
     * Value of an employee's overtime hours in a month, from the time sheet.
     * Returns empty when there is no sheet for the employee in that month.
     */
    @Transactional(readOnly = true)
    public Optional<OvertimeValuationDTO> valueFor(Long employeeId, int year, int month, BigDecimal baseSalary) {
        Optional<TimeSheetDTO.TimeSheetLineDTO> line =
                timeSheetService.findEmployeeLine(employeeId, year, month);
        if (line.isEmpty()) {
            return Optional.empty();
        }
        TimeSheetDTO.TimeSheetLineDTO sheet = line.get();
        BigDecimal totalExtra = sheet.overtimeDayHours()
                .add(sheet.overtimeNightHours())
                .add(sheet.restDayHours());
        if (totalExtra.signum() == 0) {
            return Optional.of(new OvertimeValuationDTO(
                    sheet.overtimeDayHours(), sheet.overtimeNightHours(), sheet.restDayHours(),
                    BigDecimal.ZERO, null, null));
        }

        OvertimeRateConfig config = activeConfig(LocalDate.of(year, month, 1));
        BigDecimal hourlyRate = hourlyRate(baseSalary, sheet.expectedHours());

        BigDecimal amount = tierAmount(hourlyRate, sheet.overtimeDayHours(), config, OvertimeTier.DIURNA)
                .add(tierAmount(hourlyRate, sheet.overtimeNightHours(), config, OvertimeTier.NOCTURNA))
                .add(tierAmount(hourlyRate, sheet.restDayHours(), config, OvertimeTier.DESCANSO));

        return Optional.of(new OvertimeValuationDTO(
                sheet.overtimeDayHours(), sheet.overtimeNightHours(), sheet.restDayHours(),
                amount.setScale(2, RoundingMode.HALF_UP), config.getName(), config.getLegalBasis()));
    }

    /**
     * The normal hourly rate. Derived from the agreed salary divided by the hours <b>scheduled in that month</b>,
     * and not by a fixed divisor: a month of 22 working days and one of 20 do not value the hour at the same
     * price, and the schedule already says how many hours the month had.
     */
    private BigDecimal hourlyRate(BigDecimal baseSalary, BigDecimal expectedHours) {
        if (baseSalary == null || baseSalary.signum() <= 0) {
            throw new BusinessRuleException(
                    "Não é possível valorizar horas extra sem salário base definido no contrato.");
        }
        if (expectedHours == null || expectedHours.signum() <= 0) {
            throw new BusinessRuleException(
                    "O horário de trabalho não prevê horas neste mês — não há valor/hora que apurar.");
        }
        return baseSalary.divide(expectedHours, 6, RoundingMode.HALF_UP);
    }

    private BigDecimal tierAmount(BigDecimal hourlyRate, BigDecimal hours,
                                  OvertimeRateConfig config, OvertimeTier tier) {
        if (hours == null || hours.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return hourlyRate.multiply(hours).multiply(config.multiplierFor(tier));
    }

    /**
     * The configuration in force on the date. Its absence is an error that is stated loudly: the
     * statutory multipliers must be confirmed with the accountant, and the system does not guess them.
     */
    private OvertimeRateConfig activeConfig(LocalDate date) {
        return configRepository
                .findByCompanyIdOrderByEffectiveFromDesc(CurrentUserContext.requireCurrentCompanyId())
                .stream()
                .filter(config -> config.coversDate(date))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleException(
                        "Há horas extra apuradas mas não existe configuração de acréscimos em vigor. "
                                + "Configure os multiplicadores em RH › Acréscimos de Hora Extra "
                                + "(os valores devem ser confirmados com o contabilista da empresa)."));
    }
}
