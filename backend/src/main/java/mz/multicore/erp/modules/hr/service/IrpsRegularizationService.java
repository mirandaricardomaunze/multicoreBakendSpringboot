package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.SegregationOfDuties;
import mz.multicore.erp.modules.audit.service.AuditTrail;
import mz.multicore.erp.modules.hr.dto.IrpsRegularizationRowDTO;
import mz.multicore.erp.modules.hr.model.IrpsRefund;
import mz.multicore.erp.modules.hr.model.PayrollTaxConfig;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.IrpsRefundRepository;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Regularisation of the IRPS withheld with the old configuration (annual brackets divided by 12) on payslips of
 * periods the art. 65-A table already covered. The report compares each payslip with the table; nothing changes
 * until the accountant approves the refunds, which then go on each employee's next payslip. Issued payslips are
 * never altered. How the company recovers the excess from the AT is the accountant's call.
 */
@Service
public class IrpsRegularizationService {

    /** Name of the configuration seeded before the art. 65-A table ("MZ IRPS/INSS - Configuração Inicial"). */
    private static final String OLD_NAME_PREFIX = "MZ IRPS/INSS - Configura";
    private static final String OLD_NAME_SUFFIX = "Inicial";
    private static final Set<String> ISSUED = Set.of("APPROVED", "PAID");

    private final PayslipRepository payslipRepository;
    private final IrpsRefundRepository refundRepository;
    private final HrAccessGuard guard;
    private final AuditTrail auditTrail;

    public IrpsRegularizationService(PayslipRepository payslipRepository, IrpsRefundRepository refundRepository,
                                     HrAccessGuard guard, AuditTrail auditTrail) {
        this.payslipRepository = payslipRepository;
        this.refundRepository = refundRepository;
        this.guard = guard;
        this.auditTrail = auditTrail;
    }

    /** Every affected payslip of the active company, oldest first, with its refund status. */
    @Transactional(readOnly = true)
    public List<IrpsRegularizationRowDTO> report() {
        guard.ensureHrManager("consultar a regularização do IRPS");
        Long companyId = guard.currentCompanyId();
        Map<Long, IrpsRefund> refunds = refundRepository.findByCompanyId(companyId).stream()
                .collect(Collectors.toMap(r -> r.getOriginPayslip().getId(), Function.identity()));
        PayrollTaxConfig table = MozambiqueIrpsTable.applyTo(new PayrollTaxConfig());
        List<IrpsRegularizationRowDTO> rows = new ArrayList<>();
        for (Payslip p : payslipRepository.findAllWithEmployeeByCompanyId(companyId)) {
            if (!affected(p)) continue;
            IrpsRefund refund = refunds.get(p.getId());
            int dependents = refund != null ? refund.getDependents() : p.getEmployee().getDependentsCount();
            BigDecimal due = PayrollTaxService.irpsFor(table, p.getTaxableIncome(), dependents);
            BigDecimal difference = p.getIrpsDeduction().subtract(due);
            if (difference.signum() <= 0) continue;
            rows.add(new IrpsRegularizationRowDTO(p.getId(), p.getPayslipNumber(), p.getEmployee().getId(),
                    p.getEmployee().getName(), p.getYear(), p.getMonth(), p.getTaxableIncome(), dependents,
                    p.getIrpsDeduction(), due, difference, status(refund),
                    refund == null || refund.getAppliedPayslip() == null ? null : refund.getAppliedPayslip().getPayslipNumber(),
                    p.getCreatedBy()));
        }
        rows.sort(Comparator.comparing(IrpsRegularizationRowDTO::year).thenComparing(IrpsRegularizationRowDTO::month)
                .thenComparing(IrpsRegularizationRowDTO::employeeName));
        return rows;
    }

    /**
     * Approves the refund of the listed payslips; each goes on the employee's next payslip. The refund is calculated,
     * so segregation of duties follows whoever created the origin payslip.
     */
    @Transactional
    public List<IrpsRegularizationRowDTO> approve(List<Long> payslipIds) {
        guard.ensureHrManager("aprovar a devolução de IRPS");
        PermissionGuard.requireManagerOrAdmin("aprovar a devolução de IRPS");
        Long companyId = guard.currentCompanyId();
        Map<Long, IrpsRegularizationRowDTO> open = report().stream()
                .filter(r -> "TO_APPROVE".equals(r.status()))
                .collect(Collectors.toMap(IrpsRegularizationRowDTO::payslipId, Function.identity()));
        for (Long id : payslipIds) {
            IrpsRegularizationRowDTO row = open.get(id);
            if (row == null) {
                throw new BusinessRuleException("O recibo " + id + " não tem IRPS a devolver por aprovar (já aprovado, "
                        + "sem diferença ou de outra empresa).");
            }
            Payslip payslip = payslipRepository.findByIdWithEmployeeAndCompanyId(id, companyId).orElseThrow();
            SegregationOfDuties.requireMayApprove(payslip, CurrentUserContext.getCurrentUser());
            IrpsRefund refund = new IrpsRefund();
            refund.setCompany(payslip.getCompany());
            refund.setEmployee(payslip.getEmployee());
            refund.setOriginPayslip(payslip);
            refund.setWithheld(row.withheld());
            refund.setDue(row.due());
            refund.setAmount(row.difference());
            refund.setDependents(row.dependents());
            refund.setApprovedBy(CurrentUserContext.getUsername());
            refund.setApprovedAt(LocalDateTime.now());
            refundRepository.save(refund);
            // One entry per refund: the origin payslips of one request may have different creators.
            auditTrail.recordApproval("IRPS_REFUND_APPROVE", String.format(
                    "Devolução de IRPS do recibo %s de %s aprovada, valor %s MT, a devolver no recibo seguinte.",
                    payslip.getPayslipNumber(), payslip.getEmployee().getName(), DisplayNumbers.money(row.difference())), payslip);
        }
        return report();
    }

    static boolean issuedWithOldTable(Payslip p) {
        String name = p.getTaxConfigName();
        return name != null && name.startsWith(OLD_NAME_PREFIX) && name.endsWith(OLD_NAME_SUFFIX);
    }

    private static boolean affected(Payslip p) {
        return ISSUED.contains(p.getStatus()) && issuedWithOldTable(p)
                && !LocalDate.of(p.getYear(), p.getMonth(), 1).isBefore(MozambiqueIrpsTable.EFFECTIVE_FROM);
    }

    private static String status(IrpsRefund refund) {
        if (refund == null) return "TO_APPROVE";
        return refund.getAppliedPayslip() == null ? "APPROVED" : "APPLIED";
    }
}
