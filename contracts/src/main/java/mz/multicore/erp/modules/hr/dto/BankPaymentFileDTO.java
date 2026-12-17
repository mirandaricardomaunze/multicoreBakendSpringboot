package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bank payment file for the month's payroll. See docs/RH_COMPLETO_SPEC.md §B8.7.
 *
 * <p>On a payroll of 30 people, payments used to be made one by one. The file is produced as <b>CSV</b> — the format that
 * any Mozambican bank imports or converts — instead of one specific bank's proprietary format, which
 * would be wrong for all the other clients.
 *
 * @param missingAccount employees <b>without a bank account</b> on their record. They come in their own list
 *                       instead of being silently left out of the file: a missing payment is the thing
 *                       that can least afford to disappear without notice
 */
public record BankPaymentFileDTO(
        int year,
        int month,
        BigDecimal totalAmount,
        int paymentCount,
        List<BankPaymentLineDTO> lines,
        List<String> missingAccount,
        String csv
) {
    public record BankPaymentLineDTO(
            String employeeNumber,
            String employeeName,
            String bankName,
            String bankAccount,
            String payslipNumber,
            BigDecimal netPay
    ) {}
}
