package mz.multicore.erp.modules.approvals.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.approvals.dto.ApprovalLimitsDTO;
import mz.multicore.erp.modules.approvals.dto.UpdateApprovalLimitsRequest;
import mz.multicore.erp.modules.approvals.model.ApprovalLimits;
import mz.multicore.erp.modules.approvals.repository.ApprovalLimitsRepository;
import mz.multicore.erp.modules.audit.service.AuditTrail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * The approvals engine's limits of each company (decision 2027-01-01, PERMISSOES_PROFISSIONAIS_SPEC §6). Anyone reads
 * them through the engine; only the administrator changes them, so a manager never raises the limit of what they
 * approve themselves.
 */
@Service
public class ApprovalLimitsService {

    private final ApprovalLimitsRepository repository;
    private final AuditTrail auditTrail;

    public ApprovalLimitsService(ApprovalLimitsRepository repository, AuditTrail auditTrail) {
        this.repository = repository;
        this.auditTrail = auditTrail;
    }

    /** The thresholds that decide a document of the active company; the base ones while it chose none. */
    @Transactional(readOnly = true)
    public ApprovalThresholds current() {
        return companyLimits().map(l -> new ApprovalThresholds(l.getAutoApproveLimit(), l.getManagerLimit()))
                .orElse(ApprovalThresholds.BASE);
    }

    @Transactional(readOnly = true)
    public ApprovalLimitsDTO get() {
        return toDTO(companyLimits());
    }

    @Transactional
    public ApprovalLimitsDTO update(UpdateApprovalLimitsRequest request) {
        PermissionGuard.requireAdmin("alterar os limites de aprovação");
        BigDecimal automatic = money(request.autoApproveLimit());
        BigDecimal manager = money(request.managerLimit());
        if (manager.compareTo(automatic) < 0) {
            throw new BusinessRuleException("O limite do Gestor não pode ser inferior ao limite de aprovação automática.");
        }
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        ApprovalLimits limits = repository.findByCompanyId(companyId).orElseGet(ApprovalLimits::new);
        limits.setCompanyId(companyId);
        limits.setAutoApproveLimit(automatic);
        limits.setManagerLimit(manager);
        limits.setUpdatedBy(CurrentUserContext.getUsername());
        ApprovalLimits saved = repository.save(limits);
        auditTrail.logCurrent("APPROVAL_LIMITS_UPDATE", "Limites de aprovação: automática até "
                + DisplayNumbers.money(automatic) + " MT, Gestor até " + DisplayNumbers.money(manager)
                + " MT, acima disso o Administrador.");
        return toDTO(Optional.of(saved));
    }

    private Optional<ApprovalLimits> companyLimits() {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        return companyId == null ? Optional.empty() : repository.findByCompanyId(companyId);
    }

    private static BigDecimal money(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new BusinessRuleException("Os limites de aprovação não podem ser negativos.");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static ApprovalLimitsDTO toDTO(Optional<ApprovalLimits> limits) {
        ApprovalThresholds base = ApprovalThresholds.BASE;
        return limits.map(l -> new ApprovalLimitsDTO(l.getAutoApproveLimit(), l.getManagerLimit(), base.autoApprove(),
                        base.manager(), true, l.getUpdatedBy(), l.getUpdatedAt()))
                .orElse(new ApprovalLimitsDTO(base.autoApprove(), base.manager(), base.autoApprove(), base.manager(),
                        false, null, null));
    }
}
