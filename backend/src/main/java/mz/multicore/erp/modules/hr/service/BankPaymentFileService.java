package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.hr.dto.BankPaymentFileDTO;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Bank payment file for the month's payroll. See docs/RH_COMPLETO_SPEC.md §B8.7.
 *
 * <p><b>The problem:</b> on a payroll of 30 people, each was paid one by one: 30 manual transfers,
 * 30 chances to mistype a digit.
 *
 * <p><b>CSV, rather than any particular bank's format.</b> Payment file formats
 * vary from bank to bank; choosing one would leave the product wrong for every other customer.
 * CSV is what any Mozambican bank imports or converts, and it is human-readable, which
 * matters when checking a payment before submitting it.
 */
@Service
public class BankPaymentFileService {

    /** Statuses whose net pay goes into the file: already approved, not yet out of the account. */
    private static final String APPROVED = "APPROVED";

    private final PayslipRepository payslipRepository;
    private final AuditLogService auditLogService;

    public BankPaymentFileService(PayslipRepository payslipRepository,
                                  AuditLogService auditLogService) {
        this.payslipRepository = payslipRepository;
        this.auditLogService = auditLogService;
    }

    /**
     * Generates the file of the period's <b>approved</b> payslips.
     *
     * <p>Approved only: a draft can still change value, and a paid payslip has already left the account;
     * including it would pay the same person twice, which is exactly the error that a batch
     * payment file makes easy and costly.
     */
    @Transactional(readOnly = true)
    public BankPaymentFileDTO generate(int year, int month) {
        PermissionGuard.requireManagerOrAdmin("gerar o ficheiro de pagamento");
        List<Payslip> approved = payslipRepository
                .findByCompanyIdAndYearAndMonth(currentCompanyId(), year, month).stream()
                .filter(p -> APPROVED.equals(p.getStatus()))
                .toList();
        if (approved.isEmpty()) {
            throw new BusinessRuleException(String.format(
                    "Não há recibos aprovados em %d/%d. Aprove a folha antes de gerar o ficheiro de "
                            + "pagamento.", month, year));
        }

        List<BankPaymentFileDTO.BankPaymentLineDTO> lines = new ArrayList<>();
        List<String> missingAccount = new ArrayList<>();
        for (Payslip p : approved) {
            String account = p.getEmployee().getBankAccount();
            if (account == null || account.isBlank()) {
                // Left out of the file, but NEVER silently: a missing payment is the thing that
                // must not disappear without warning.
                missingAccount.add(p.getEmployee().getName());
                continue;
            }
            lines.add(new BankPaymentFileDTO.BankPaymentLineDTO(
                    p.getEmployee().getEmployeeNumber(), p.getEmployee().getName(),
                    p.getEmployee().getBankName(), account, p.getPayslipNumber(), p.getNetPay()));
        }

        BigDecimal total = lines.stream()
                .map(BankPaymentFileDTO.BankPaymentLineDTO::netPay)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        auditLogService.logCurrent("PAYROLL_BANK_FILE", String.format(
                "Ficheiro de pagamento de %d/%d gerado: %s, total %s%s",
                month, year, DisplayCounts.of(lines.size(), "pagamento", "pagamentos"), DisplayNumbers.money(total),
                missingAccount.isEmpty() ? "" : ", " + missingAccount.size() + " sem conta bancária"));
        return new BankPaymentFileDTO(year, month, total, lines.size(), lines, missingAccount,
                toCsv(year, month, lines));
    }

    private String toCsv(int year, int month, List<BankPaymentFileDTO.BankPaymentLineDTO> lines) {
        StringBuilder csv = new StringBuilder(
                "numero_colaborador;nome;banco;conta;recibo;referencia;valor\n");
        String reference = String.format("SALARIO %02d/%d", month, year);
        for (BankPaymentFileDTO.BankPaymentLineDTO line : lines) {
            csv.append(csvCell(line.employeeNumber())).append(';')
                    .append(csvCell(line.employeeName())).append(';')
                    .append(csvCell(line.bankName())).append(';')
                    .append(csvCell(line.bankAccount())).append(';')
                    .append(csvCell(line.payslipNumber())).append(';')
                    .append(reference).append(';')
                    .append(line.netPay().toPlainString()).append('\n');
        }
        return csv.toString();
    }

    /**
     * The separator is ';' and an employee's name may contain it ("Silva; Jr." splits the line in
     * two and the bank reads the wrong value in the wrong column). Quoting and escaping, as CSV prescribes.
     */
    private String csvCell(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    private Long currentCompanyId() {
        return CurrentUserContext.requireCurrentCompanyId();
    }

}
