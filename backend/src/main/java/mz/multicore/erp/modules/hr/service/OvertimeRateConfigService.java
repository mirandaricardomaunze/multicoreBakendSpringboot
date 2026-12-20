package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.hr.dto.OvertimeRateConfigDTO;
import mz.multicore.erp.modules.hr.dto.SaveOvertimeRateConfigRequest;
import mz.multicore.erp.modules.hr.model.OvertimeRateConfig;
import mz.multicore.erp.modules.hr.repository.OvertimeRateConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Configuration of overtime surcharges. Modelled on {@code PayrollTaxConfigService}.
 * See docs/RH_COMPLETO_SPEC.md §B2 and §6.
 *
 * <p>The values belong <b>to the company</b>, not to the system: Mozambican labour law has different
 * surcharges per type of hour and it is up to the accountant to confirm which apply. What the system
 * guarantees is that they are recorded with legal basis and validity, and that nobody pays on a number
 * that was not chosen by someone.
 */
@Service
public class OvertimeRateConfigService {

    private final OvertimeRateConfigRepository repository;
    private final CompanyLookup companyLookup;
    private final AuditLogService auditLogService;

    public OvertimeRateConfigService(OvertimeRateConfigRepository repository,
                                     CompanyLookup companyLookup,
                                     AuditLogService auditLogService) {
        this.repository = repository;
        this.companyLookup = companyLookup;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<OvertimeRateConfigDTO> list() {
        return repository.findByCompanyIdOrderByEffectiveFromDesc(currentCompanyId())
                .stream().map(this::toDTO).toList();
    }

    @Transactional
    public OvertimeRateConfigDTO create(SaveOvertimeRateConfigRequest request) {
        PermissionGuard.requireManagerOrAdmin("configurar acréscimos de hora extra");
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom())) {
            throw new BusinessRuleException("O fim da vigência não pode ser anterior ao início.");
        }
        OvertimeRateConfig config = new OvertimeRateConfig();
        config.setCompany(companyLookup.requireActive(currentCompanyId()));
        config.setName(request.name().trim());
        config.setEffectiveFrom(request.effectiveFrom());
        config.setEffectiveTo(request.effectiveTo());
        config.setDayMultiplier(request.dayMultiplier());
        config.setNightMultiplier(request.nightMultiplier());
        config.setRestDayMultiplier(request.restDayMultiplier());
        config.setLegalBasis(request.legalBasis() == null || request.legalBasis().isBlank()
                ? null : request.legalBasis().trim());
        config.setActive(true);

        OvertimeRateConfig saved = repository.save(config);
        auditLogService.logCurrent("OVERTIME_CONFIG_SAVE", String.format(
                "Acréscimos de hora extra \"%s\" (desde %s): diurna ×%s, nocturna ×%s, descanso ×%s. Base: %s",
                saved.getName(), saved.getEffectiveFrom(), saved.getDayMultiplier(),
                saved.getNightMultiplier(), saved.getRestDayMultiplier(),
                saved.getLegalBasis() == null ? "não indicada" : saved.getLegalBasis()));
        return toDTO(saved);
    }

    @Transactional
    public void deactivate(Long id) {
        PermissionGuard.requireManagerOrAdmin("configurar acréscimos de hora extra");
        OvertimeRateConfig config = repository.findByIdAndCompanyId(id, currentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Configuração não encontrada."));
        config.setActive(false);
        repository.save(config);
        auditLogService.logCurrent("OVERTIME_CONFIG_DEACTIVATE",
                "Acréscimos de hora extra \"" + config.getName() + "\" desactivados");
    }

    private Long currentCompanyId() {
        return CurrentUserContext.requireCurrentCompanyId();
    }

    private OvertimeRateConfigDTO toDTO(OvertimeRateConfig c) {
        return new OvertimeRateConfigDTO(c.getId(), c.getName(), c.getEffectiveFrom(), c.getEffectiveTo(),
                c.getDayMultiplier(), c.getNightMultiplier(), c.getRestDayMultiplier(),
                c.getLegalBasis(), c.isActive());
    }
}
