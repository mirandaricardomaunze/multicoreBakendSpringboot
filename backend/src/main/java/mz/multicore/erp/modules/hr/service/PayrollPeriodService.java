package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.hr.dto.PayrollPeriodDTO;
import mz.multicore.erp.modules.hr.model.PayrollPeriod;
import mz.multicore.erp.modules.hr.repository.PayrollPeriodRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Closing of the <b>payroll month</b>. See docs/RH_COMPLETO_SPEC.md §B8.6.
 *
 * <p><b>What it closes:</b> {@code processMonthlyPayroll} ran for any month, always. A month already
 * paid, already remitted to the State and already booked kept accepting new payslips, and each new
 * payslip threw off the already-declared withholding (§B5) without any warning.
 *
 * <p><b>Not to be confused with closing the time sheet.</b> Time is closed <i>before</i> payroll
 * runs, so hours stop changing; payroll is closed <i>after</i> it is paid, so the month
 * stops accepting payslips. They are two closes with different owners and moments, and one does not replace the
 * other; combining them would force a choice of which of the two problems to ignore.
 *
 * <p>A period with no row at all is <b>open</b>: no opening step is required that nobody
 * knows exists, exactly as {@code TimeSheet} does.
 */
@Service
public class PayrollPeriodService {

    private final PayrollPeriodRepository periodRepository;
    private final CompanyLookup companyLookup;
    private final AuditLogService auditLogService;

    public PayrollPeriodService(PayrollPeriodRepository periodRepository,
                                CompanyLookup companyLookup,
                                AuditLogService auditLogService) {
        this.periodRepository = periodRepository;
        this.companyLookup = companyLookup;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public boolean isClosed(int year, int month) {
        return periodRepository.findByCompanyIdAndYearAndMonth(currentCompanyId(), year, month)
                .map(PayrollPeriod::isClosed).orElse(false);
    }

    /** Recusa mexer num mês fechado, nomeando-o. Chamado por quem emite recibos. */
    @Transactional(readOnly = true)
    public void ensureOpen(int year, int month) {
        if (isClosed(year, month)) {
            throw new BusinessRuleException(String.format(
                    "A folha de %d/%d está fechada. Reabra o período antes de emitir recibos nesse "
                            + "mês — um recibo novo num mês já entregue ao Estado desalinha a "
                            + "retenção declarada.", month, year));
        }
    }

    @Transactional(readOnly = true)
    public List<PayrollPeriodDTO> list() {
        return periodRepository.findByCompanyIdOrderByYearDescMonthDesc(currentCompanyId())
                .stream().map(PayrollPeriodService::toDTO).toList();
    }

    @Transactional
    public PayrollPeriodDTO close(int year, int month) {
        PermissionGuard.requireManagerOrAdmin("fechar ou reabrir a folha do mês");
        PayrollPeriod period = findOrCreate(year, month);
        if (period.isClosed()) {
            throw new BusinessRuleException(String.format("A folha de %d/%d já está fechada.", month, year));
        }
        period.setStatus("FECHADO");
        period.setClosedBy(CurrentUserContext.getUsername());
        period.setClosedAt(LocalDateTime.now());
        period.setReopenReason(null);
        PayrollPeriod saved = periodRepository.save(period);
        auditLogService.logCurrent("PAYROLL_PERIOD_CLOSE",
                String.format("Folha salarial de %d/%d fechada por %s",
                        month, year, saved.getClosedBy()));
        return toDTO(saved);
    }

    /**
     * Reopening <b>requires a reason</b> and is audited. Without that, the close would be a button anyone
     * can undo without leaving a trace, and a close that is silently undone protects nothing. Same rule
     * as reopening the time sheet.
     */
    @Transactional
    public PayrollPeriodDTO reopen(int year, int month, String reason) {
        PermissionGuard.requireManagerOrAdmin("fechar ou reabrir a folha do mês");
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Reabrir a folha de um mês exige um motivo.");
        }
        PayrollPeriod period = periodRepository
                .findByCompanyIdAndYearAndMonth(currentCompanyId(), year, month)
                .orElseThrow(() -> new BusinessRuleException(
                        String.format("A folha de %d/%d nunca foi fechada.", month, year)));
        if (!period.isClosed()) {
            throw new BusinessRuleException(String.format("A folha de %d/%d já está aberta.", month, year));
        }
        period.setStatus("ABERTO");
        period.setReopenReason(reason.trim());
        PayrollPeriod saved = periodRepository.save(period);
        auditLogService.logCurrent("PAYROLL_PERIOD_REOPEN", String.format(
                "Folha salarial de %d/%d reaberta por %s. Motivo: %s",
                month, year, CurrentUserContext.getUsername(), reason.trim()));
        return toDTO(saved);
    }

    private PayrollPeriod findOrCreate(int year, int month) {
        Long companyId = currentCompanyId();
        return periodRepository.findByCompanyIdAndYearAndMonth(companyId, year, month)
                .orElseGet(() -> {
                    PayrollPeriod period = new PayrollPeriod();
                    period.setCompany(companyLookup.requireActive(companyId));
                    period.setYear(year);
                    period.setMonth(month);
                    period.setStatus("ABERTO");
                    return period;
                });
    }

    private Long currentCompanyId() {
        return CurrentUserContext.requireCurrentCompanyId();
    }

    private static PayrollPeriodDTO toDTO(PayrollPeriod p) {
        return new PayrollPeriodDTO(p.getId(), p.getYear(), p.getMonth(), p.getStatus(),
                p.isClosed() ? "Fechada" : "Aberta", p.getClosedBy(), p.getClosedAt(),
                p.getReopenReason());
    }
}
