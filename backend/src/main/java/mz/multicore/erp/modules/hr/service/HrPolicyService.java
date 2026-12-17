package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.hr.dto.HrPolicyConfigDTO;
import mz.multicore.erp.modules.hr.dto.SaveHrPolicyConfigRequest;
import mz.multicore.erp.modules.hr.model.HrPolicyConfig;
import mz.multicore.erp.modules.hr.model.PayrollLiabilityType;
import mz.multicore.erp.modules.hr.repository.HrPolicyConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Single source of the HR <b>statutory values</b>: vacation entitlement by seniority, remittance deadlines
 * for withholdings, and notice periods. See docs/RH_COMPLETO_SPEC.md §6.
 *
 * <p><b>What this service never does is invent a number.</b> Each answer is an
 * {@link Optional}: the caller has to decide explicitly what to do about the absence, and that is what
 * stops a default value from settling in by accident and going unnoticed, which is
 * exactly how {@code DEFAULT_ANNUAL_VACATION_DAYS = 22} survived compiled into the code.
 */
@Service
public class HrPolicyService {

    private final HrPolicyConfigRepository repository;
    private final CompanyLookup companyLookup;
    private final AuditLogService auditLogService;

    public HrPolicyService(HrPolicyConfigRepository repository,
                           CompanyLookup companyLookup,
                           AuditLogService auditLogService) {
        this.repository = repository;
        this.companyLookup = companyLookup;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<HrPolicyConfigDTO> list() {
        return repository.findByCompanyIdOrderByEffectiveFromDesc(currentCompanyId())
                .stream().map(HrPolicyService::toDTO).toList();
    }

    /** The configuration in force on a date. Empty when the company has not configured anything yet. */
    @Transactional(readOnly = true)
    public Optional<HrPolicyConfig> applicableOn(LocalDate date) {
        return repository.findApplicable(currentCompanyId(), date).stream().findFirst();
    }

    /**
     * Annual vacation entitlement for a seniority. Empty when there is no configuration, in which case
     * the caller must state, in the response to the user, that a default value is being used.
     */
    @Transactional(readOnly = true)
    public Optional<Integer> annualVacationDays(int completedYears, LocalDate on) {
        return applicableOn(on)
                .map(config -> config.vacationDaysForSeniority(completedYears));
    }

    /**
     * Remittance deadline of a withholding for the period {@code year/month}: the configured day of the
     * <b>following</b> month. Empty when the deadline is not configured; the obligation is created anyway, with no
     * date, and the dashboard says "prazo por configurar" instead of inventing one.
     */
    @Transactional(readOnly = true)
    public Optional<LocalDate> deliveryDeadline(PayrollLiabilityType type, int year, int month) {
        LocalDate periodStart = LocalDate.of(year, month, 1);
        return applicableOn(periodStart)
                .map(config -> type.isSocialSecurity()
                        ? config.getInssDeliveryDay() : config.getIrpsDeliveryDay())
                .map(day -> {
                    LocalDate nextMonth = periodStart.plusMonths(1);
                    return nextMonth.withDayOfMonth(Math.min(day, nextMonth.lengthOfMonth()));
                });
    }

    /** Days of notice by initiative of each party. Empty when not configured. */
    @Transactional(readOnly = true)
    public Optional<Integer> noticeDays(boolean employerInitiative, LocalDate on) {
        return applicableOn(on).map(config -> employerInitiative
                ? config.getNoticeDaysEmployer() : config.getNoticeDaysEmployee());
    }

    @Transactional
    public HrPolicyConfigDTO create(SaveHrPolicyConfigRequest request) {
        PermissionGuard.requireManagerOrAdmin("configurar os valores legais de RH");
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom())) {
            throw new BusinessRuleException("O fim da vigência não pode ser anterior ao início.");
        }
        HrPolicyConfig config = new HrPolicyConfig();
        config.setCompany(companyLookup.requireActive(currentCompanyId()));
        config.setName(request.name().trim());
        config.setEffectiveFrom(request.effectiveFrom());
        config.setEffectiveTo(request.effectiveTo());
        config.setVacationDaysYear1(request.vacationDaysYear1());
        config.setVacationDaysYear2(request.vacationDaysYear2());
        config.setVacationDaysYear3Plus(request.vacationDaysYear3Plus());
        config.setIrpsDeliveryDay(request.irpsDeliveryDay());
        config.setInssDeliveryDay(request.inssDeliveryDay());
        config.setNoticeDaysEmployee(request.noticeDaysEmployee());
        config.setNoticeDaysEmployer(request.noticeDaysEmployer());
        config.setLegalBasis(blankToNull(request.legalBasis()));
        config.setActive(true);

        HrPolicyConfig saved = repository.save(config);
        auditLogService.logCurrent("HR_POLICY_SAVE", String.format(
                "Valores legais de RH \"%s\" (desde %s): férias %s/%s/%s dias, entrega IRPS dia %s, "
                        + "INSS dia %s, aviso prévio %s/%s dias. Base: %s",
                saved.getName(), saved.getEffectiveFrom(),
                orDash(saved.getVacationDaysYear1()), orDash(saved.getVacationDaysYear2()),
                orDash(saved.getVacationDaysYear3Plus()), orDash(saved.getIrpsDeliveryDay()),
                orDash(saved.getInssDeliveryDay()), orDash(saved.getNoticeDaysEmployee()),
                orDash(saved.getNoticeDaysEmployer()),
                saved.getLegalBasis() == null ? "não indicada" : saved.getLegalBasis()));
        return toDTO(saved);
    }

    @Transactional
    public void deactivate(Long id) {
        PermissionGuard.requireManagerOrAdmin("configurar os valores legais de RH");
        HrPolicyConfig config = repository.findByIdAndCompanyId(id, currentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Configuração não encontrada."));
        config.setActive(false);
        repository.save(config);
        auditLogService.logCurrent("HR_POLICY_DEACTIVATE",
                "Valores legais de RH \"" + config.getName() + "\" desactivados");
    }

    private Long currentCompanyId() {
        return CurrentUserContext.requireCurrentCompanyId();
    }

    private static String orDash(Integer value) {
        return value == null ? "—" : String.valueOf(value);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static HrPolicyConfigDTO toDTO(HrPolicyConfig c) {
        return new HrPolicyConfigDTO(c.getId(), c.getName(), c.getEffectiveFrom(), c.getEffectiveTo(),
                c.getVacationDaysYear1(), c.getVacationDaysYear2(), c.getVacationDaysYear3Plus(),
                c.getIrpsDeliveryDay(), c.getInssDeliveryDay(),
                c.getNoticeDaysEmployee(), c.getNoticeDaysEmployer(),
                c.getLegalBasis(), c.isActive());
    }
}
