package mz.multicore.erp.modules.recurring.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.recurring.model.ContractStatus;
import mz.multicore.erp.modules.recurring.model.RecurringContract;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Changes a contract's status along the allowed transitions ({@link ContractStatus#canChangeTo}): expired and
 * cancelled are final. A suspension means the service stopped, so on reactivation the suspended periods are by
 * default not billed: they are logged as skipped and billing resumes at the first period from today. Billing them is
 * an explicit choice of whoever reactivates the contract.
 */
@Component
public class RecurringContractStatusChange {

    /** Guards against a malformed contract looping forever (50 years of monthly periods). */
    private static final int MAX_PERIODS = 600;

    private final RecurringPeriodBiller biller;

    public RecurringContractStatusChange(RecurringPeriodBiller biller) {
        this.biller = biller;
    }

    /** Due dates before {@code today} that a suspended contract has not billed; empty for any other status. */
    public List<LocalDate> missedPeriods(RecurringContract contract, LocalDate today) {
        List<LocalDate> missed = new ArrayList<>();
        if (contract.getStatus() != ContractStatus.SUSPENDED || contract.getNextBillingDate() == null) return missed;
        LocalDate period = contract.getNextBillingDate();
        while (period.isBefore(today) && withinTerm(contract, period) && missed.size() < MAX_PERIODS) {
            missed.add(period);
            period = RecurringPeriodBiller.nextBillingDate(period, contract.getFrequency(), contract.getBillingDayOfMonth());
        }
        return missed;
    }

    void change(RecurringContract contract, ContractStatus target, LocalDate today, boolean billMissedPeriods) {
        ContractStatus current = contract.getStatus();
        if (current == target) return;
        if (!current.canChangeTo(target)) {
            throw new BusinessRuleException(current.isFinal()
                    ? "O contrato " + contract.getContractNumber() + " está " + current.label().toLowerCase()
                      + " e não pode ser reaberto. Para continuar a faturar, use Renovar: cria um contrato novo a partir deste."
                    : "Um contrato só passa a expirado pela faturação, no fim do prazo.");
        }
        if (current == ContractStatus.SUSPENDED && target == ContractStatus.ACTIVE) {
            reactivate(contract, today, billMissedPeriods);
        } else {
            contract.setStatus(target);
        }
    }

    /** Unless {@code billMissedPeriods}, the missed periods are logged as skipped and the next billing date moves past them. */
    private void reactivate(RecurringContract contract, LocalDate today, boolean billMissedPeriods) {
        List<LocalDate> missed = missedPeriods(contract, today);
        contract.setStatus(ContractStatus.ACTIVE);
        if (billMissedPeriods || missed.isEmpty()) return;
        for (LocalDate period : missed) {
            biller.recordSkipped(contract, period, "Período não faturado: o contrato estava suspenso.");
        }
        LocalDate last = missed.get(missed.size() - 1);
        contract.setNextBillingDate(RecurringPeriodBiller.nextBillingDate(last, contract.getFrequency(), contract.getBillingDayOfMonth()));
    }

    private static boolean withinTerm(RecurringContract contract, LocalDate period) {
        return contract.getEndDate() == null || contract.isAutoRenew() || !period.isAfter(contract.getEndDate());
    }
}
