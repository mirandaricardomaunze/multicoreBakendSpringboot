package mz.multicore.erp.modules.recurring.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Fires the automatic billing of recurring contracts every day at 06:00; the rules live in the service. */
@Component
@ConditionalOnProperty(name = "recurring.auto-billing.enabled", havingValue = "true", matchIfMissing = true)
public class RecurringAutoBillingJob {

    private static final Logger log = LoggerFactory.getLogger(RecurringAutoBillingJob.class);

    private final RecurringAutoBillingService autoBillingService;

    public RecurringAutoBillingJob(RecurringAutoBillingService autoBillingService) {
        this.autoBillingService = autoBillingService;
    }

    @Scheduled(cron = "${recurring.auto-billing.cron:0 0 6 * * *}")
    public void run() {
        try {
            int issued = autoBillingService.runForAllCompanies(LocalDate.now());
            if (issued > 0) log.info("Facturação automática dos contratos: {} fatura(s) emitida(s).", issued);
        } catch (RuntimeException e) {
            log.warn("Facturação automática dos contratos falhou: {}", e.getClass().getSimpleName());
        }
    }
}
