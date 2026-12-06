package mz.multicore.erp.modules.recurring.service;

import mz.multicore.erp.architecture.format.DisplayCounts;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.recurring.dto.BatchBillingResultDTO;
import mz.multicore.erp.modules.recurring.dto.RecurringAutoBillingDTO;
import mz.multicore.erp.modules.recurring.model.RecurringBillingSettings;
import mz.multicore.erp.modules.recurring.repository.RecurringBillingSettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Automatic billing of recurring contracts (decision 2026-12-04): every morning the due periods of each company that
 * switched it on are billed exactly as the manual "Facturar" run does. Off by default; invoices follow the normal
 * approval rules. Each run is recorded on the company's settings and in the audit trail.
 */
@Service
public class RecurringAutoBillingService {

    public static final String SCHEDULE_LABEL = "Todos os dias às 06:00";
    private static final Logger log = LoggerFactory.getLogger(RecurringAutoBillingService.class);

    private final RecurringBillingSettingsRepository settingsRepository;
    private final RecurringBatchBillingProcessor batchProcessor;
    private final AuditLogService auditLogService;
    private final TransactionOperations transactions;

    public RecurringAutoBillingService(RecurringBillingSettingsRepository settingsRepository,
                                       RecurringBatchBillingProcessor batchProcessor, AuditLogService auditLogService,
                                       TransactionOperations transactions) {
        this.settingsRepository = settingsRepository;
        this.batchProcessor = batchProcessor;
        this.auditLogService = auditLogService;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public RecurringAutoBillingDTO current() {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        return settingsRepository.findByCompanyId(companyId).map(RecurringAutoBillingService::toDTO)
                .orElse(new RecurringAutoBillingDTO(false, SCHEDULE_LABEL, null, null));
    }

    @Transactional
    public RecurringAutoBillingDTO setEnabled(boolean enabled) {
        PermissionGuard.requireManagerOrAdmin(enabled ? "ligar a facturação automática" : "desligar a facturação automática");
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        RecurringBillingSettings settings = settingsRepository.findByCompanyId(companyId).orElseGet(() -> {
            RecurringBillingSettings created = new RecurringBillingSettings();
            created.setCompanyId(companyId);
            return created;
        });
        settings.setAutoBillingEnabled(enabled);
        auditLogService.logCurrent("RECURRING_AUTO_BILLING", enabled
                ? "Facturação automática dos contratos ligada (" + SCHEDULE_LABEL + ")."
                : "Facturação automática dos contratos desligada.");
        return toDTO(settingsRepository.save(settings));
    }

    /**
     * The daily run. Not transactional on purpose: the batch gives every billed period its own transaction, and one
     * company failing never stops the others. Returns the number of invoices issued.
     */
    public int runForAllCompanies(LocalDate today) {
        List<Long> companies = transactions.execute(status -> settingsRepository.findByAutoBillingEnabledTrue().stream()
                .map(RecurringBillingSettings::getCompanyId).toList());
        int issued = 0;
        for (Long companyId : companies == null ? List.<Long>of() : companies) {
            String summary;
            try {
                BatchBillingResultDTO result = CurrentUserContext.runAsSystem(companyId,
                        () -> batchProcessor.processBatchBilling(companyId, today));
                issued += result.invoicesGenerated();
                summary = summary(result);
            } catch (RuntimeException e) {
                log.warn("Facturação automática da empresa {} falhou: {}", companyId, e.getClass().getSimpleName());
                summary = "Falhou: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
            record(companyId, summary);
        }
        return issued;
    }

    private void record(Long companyId, String summary) {
        String text = summary.length() > 500 ? summary.substring(0, 497) + "..." : summary;
        CurrentUserContext.runAsSystem(companyId, () -> transactions.executeWithoutResult(status -> {
            settingsRepository.findByCompanyId(companyId).ifPresent(settings -> {
                settings.setLastRunAt(LocalDateTime.now());
                settings.setLastRunSummary(text);
                settingsRepository.save(settings);
            });
            auditLogService.logCurrent("RECURRING_AUTO_BILLING", "Facturação automática: " + text);
        }));
    }

    static String summary(BatchBillingResultDTO result) {
        String text = DisplayCounts.of(result.invoicesGenerated(), "fatura", "faturas") + ", " + DisplayNumbers.money(result.totalBilledAmount())
                + " MT, de " + DisplayCounts.of(result.contractsProcessed(), "contrato", "contratos") + " a facturar";
        return result.errors().isEmpty() ? text + "." : text + "; " + result.errors().size() + " com erro: "
                + String.join(" | ", result.errors());
    }

    private static RecurringAutoBillingDTO toDTO(RecurringBillingSettings settings) {
        return new RecurringAutoBillingDTO(settings.isAutoBillingEnabled(), SCHEDULE_LABEL, settings.getLastRunAt(),
                settings.getLastRunSummary());
    }
}
