package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.format.DisplayCounts;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.financeira.dto.BankStatementDTO;
import mz.multicore.erp.modules.financeira.model.BankReconciliationStatus;
import mz.multicore.erp.modules.financeira.model.BankStatement;
import mz.multicore.erp.modules.financeira.model.BankStatementItemStatus;
import mz.multicore.erp.modules.financeira.repository.BankStatementRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Closes a bank statement. With lines still unreconciled it needs the manager's justification, which is kept on
 * the statement and in the audit trail (decision 2026-12-01). A closed statement is final.
 */
@Component
public class BankStatementCloser {

    private final BankStatementRepository statementRepository;
    private final AuditLogService auditLogService;

    public BankStatementCloser(BankStatementRepository statementRepository, AuditLogService auditLogService) {
        this.statementRepository = statementRepository;
        this.auditLogService = auditLogService;
    }

    public BankStatementDTO close(Long statementId, String justification) {
        BankStatement statement = statementRepository.findByIdAndCompanyId(statementId, CurrentUserContext.getCurrentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Extracto não encontrado: " + statementId));
        BankReconciliationGuards.requireOpen(statement);
        long pending = statement.getItems().stream().filter(i -> i.getStatus() == BankStatementItemStatus.UNMATCHED).count();
        String reason = justification == null ? "" : justification.trim();
        if (pending > 0 && reason.isEmpty()) {
            throw new BusinessRuleException("O extracto tem " + DisplayCounts.of(pending, "linha", "linhas") + " por conciliar: indique a justificação do fecho.");
        }
        if (pending > 0) {
            String note = "Fechado com " + DisplayCounts.of(pending, "linha", "linhas") + " por conciliar por " + CurrentUserContext.getUsername() + ": " + reason;
            statement.setNotes(statement.getNotes() == null || statement.getNotes().isBlank() ? note : statement.getNotes() + "\n" + note);
            if (auditLogService != null) {
                auditLogService.logCurrent("BANK_STATEMENT_CLOSE_PENDING", "Extracto " + statement.getStatementReference() + ": " + note);
            }
        }
        statement.setStatus(BankReconciliationStatus.CLOSED);
        statement.setUpdatedAt(LocalDateTime.now());
        return BankReconciliationQueryService.toDTO(statementRepository.save(statement));
    }
}
