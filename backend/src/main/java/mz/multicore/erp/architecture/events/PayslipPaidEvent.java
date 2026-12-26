package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A payslip was paid.
 *
 * <p><b>Why an event and not a direct call:</b> the largest fixed cost of a retail
 * company is payroll, and until now it did not reach the ledger or the trial balance (declared missing in
 * CONTABILIDADE_SPEC §7). Closing that gap with {@code HRService} calling accounting
 * would create a dependency that the commercial module does not have, and HR would come to know a module that is not
 * its concern. The event carries <b>numbers</b>, never JPA entities.
 *
 * <p>Spring's {@code @EventListener}s run synchronously and in the <b>same transaction</b>: if
 * the entry fails, the payslip is not left half paid.
 *
 * @param grossPay          base + allowances + overtime
 * @param absenceDeduction  deduction for unpaid absences (reduces the month's cost)
 * @param irps              IRPS withheld from the employee
 * @param employeeInss      INSS deducted from the employee
 * @param employerInss      INSS borne by the company: a cost to it, not a deduction
 * @param otherDeductions   other deductions withheld on the payslip
 * @param netPay            what leaves treasury for the employee
 * @param irpsRefund        excess IRPS of earlier months returned on this payslip (debits the IRPS account)
 */
public record PayslipPaidEvent(
        Long companyId,
        Long payslipId,
        String payslipNumber,
        String employeeName,
        LocalDate date,
        BigDecimal grossPay,
        BigDecimal absenceDeduction,
        BigDecimal irps,
        BigDecimal employeeInss,
        BigDecimal employerInss,
        BigDecimal otherDeductions,
        BigDecimal netPay,
        boolean cashPayment,
        BigDecimal irpsRefund
) {
    public PayslipPaidEvent(Long companyId, Long payslipId, String payslipNumber, String employeeName, LocalDate date,
                            BigDecimal grossPay, BigDecimal absenceDeduction, BigDecimal irps, BigDecimal employeeInss,
                            BigDecimal employerInss, BigDecimal otherDeductions, BigDecimal netPay, boolean cashPayment) {
        this(companyId, payslipId, payslipNumber, employeeName, date, grossPay, absenceDeduction, irps, employeeInss,
                employerInss, otherDeductions, netPay, cashPayment, BigDecimal.ZERO);
    }

    /** Paid in cash through the Cash account (the path that predates choosing the account). */
    public PayslipPaidEvent(Long companyId, Long payslipId, String payslipNumber, String employeeName, LocalDate date,
                            BigDecimal grossPay, BigDecimal absenceDeduction, BigDecimal irps, BigDecimal employeeInss,
                            BigDecimal employerInss, BigDecimal otherDeductions, BigDecimal netPay) {
        this(companyId, payslipId, payslipNumber, employeeName, date, grossPay, absenceDeduction, irps, employeeInss,
                employerInss, otherDeductions, netPay, true, BigDecimal.ZERO);
    }
}
