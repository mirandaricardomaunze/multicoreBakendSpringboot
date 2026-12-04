package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.accounting.dto.AccountingPeriodDTO;
import mz.multicore.erp.modules.accounting.model.AccountingPeriod;
import mz.multicore.erp.modules.accounting.repository.AccountingPeriodRepository;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Monthly close (decision 2026-12-01, docs/FECHO_PERIODO_SPEC.md): the manager closes a month; only the ADMIN
 * reopens it, always with a reason; both are audited. Same shape as the payroll close (PayrollPeriodService).
 */
@Service
public class AccountingPeriodService {

    private final AccountingPeriodRepository periodRepository;
    private final CompanyLookup companyLookup;
    private final AuditLogService auditLogService;

    public AccountingPeriodService(AccountingPeriodRepository periodRepository, CompanyLookup companyLookup,
                                   AuditLogService auditLogService) {
        this.periodRepository = periodRepository;
        this.companyLookup = companyLookup;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<AccountingPeriodDTO> list() {
        return periodRepository.findByCompanyIdOrderByYearDescMonthDesc(CurrentUserContext.requireCurrentCompanyId())
                .stream().map(AccountingPeriodService::toDTO).toList();
    }

    @Transactional
    public AccountingPeriodDTO close(int year, int month) {
        PermissionGuard.requireManagerOrAdmin("fechar o mês");
        requireValidMonth(year, month);
        AccountingPeriod period = findOrCreate(year, month);
        if (period.isClosed()) {
            throw new BusinessRuleException(String.format("O mês %02d/%d já está fechado.", month, year));
        }
        period.setStatus(AccountingPeriod.CLOSED);
        period.setClosedBy(CurrentUserContext.getUsername());
        period.setClosedAt(LocalDateTime.now());
        AccountingPeriod saved = periodRepository.save(period);
        auditLogService.logCurrent("ACCOUNTING_PERIOD_CLOSE",
                String.format("Mês %02d/%d fechado por %s", month, year, saved.getClosedBy()));
        return toDTO(saved);
    }

    @Transactional
    public AccountingPeriodDTO reopen(int year, int month, String reason) {
        PermissionGuard.requireAdmin("reabrir um mês fechado");
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Reabrir um mês fechado exige um motivo.");
        }
        AccountingPeriod period = periodRepository
                .findByCompanyIdAndYearAndMonth(CurrentUserContext.requireCurrentCompanyId(), year, month)
                .filter(AccountingPeriod::isClosed)
                .orElseThrow(() -> new BusinessRuleException(String.format("O mês %02d/%d não está fechado.", month, year)));
        period.setStatus(AccountingPeriod.OPEN);
        period.setReopenedBy(CurrentUserContext.getUsername());
        period.setReopenedAt(LocalDateTime.now());
        period.setReopenReason(reason.trim());
        AccountingPeriod saved = periodRepository.save(period);
        auditLogService.logCurrent("ACCOUNTING_PERIOD_REOPEN", String.format("Mês %02d/%d reaberto por %s. Motivo: %s",
                month, year, saved.getReopenedBy(), saved.getReopenReason()));
        return toDTO(saved);
    }

    private AccountingPeriod findOrCreate(int year, int month) {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        return periodRepository.findByCompanyIdAndYearAndMonth(companyId, year, month).orElseGet(() -> {
            AccountingPeriod period = new AccountingPeriod();
            period.setCompany(companyLookup.requireActive(companyId));
            period.setYear(year);
            period.setMonth(month);
            return period;
        });
    }

    private static void requireValidMonth(int year, int month) {
        if (month < 1 || month > 12 || year < 2000 || year > 2100) {
            throw new BusinessRuleException("Mês inválido: " + month + "/" + year + ".");
        }
    }

    private static AccountingPeriodDTO toDTO(AccountingPeriod p) {
        return new AccountingPeriodDTO(p.getId(), p.getYear(), p.getMonth(), p.isClosed(), p.getClosedBy(),
                p.getClosedAt(), p.getReopenedBy(), p.getReopenedAt(), p.getReopenReason());
    }
}
