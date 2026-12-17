package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A payroll withholding was remitted to the State.
 *
 * <p>Closes the pair with {@link PayslipPaidEvent}: that one <b>creates</b> the debt to the State in the ledger, this one
 * <b>settles it</b>. Without the second, the withholdings-payable account would grow forever and the
 * trial balance would stop matching reality: the money had left the till and the debt was still
 * there.
 *
 * @param liabilityType IRPS · INSS_TRABALHADOR · INSS_PATRONAL
 */
public record PayrollLiabilityDeliveredEvent(
        Long companyId,
        Long liabilityId,
        String liabilityType,
        int year,
        int month,
        LocalDate date,
        BigDecimal amount,
        String paymentReference
) {}
