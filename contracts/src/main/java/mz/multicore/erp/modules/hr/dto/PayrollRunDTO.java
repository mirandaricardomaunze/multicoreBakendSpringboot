package mz.multicore.erp.modules.hr.dto;

import java.util.List;

/**
 * Result of processing the monthly payroll: what was generated <b>and who was left out, and why</b>.
 *
 * <p>Returning only the list of payslips was the problem: whoever ran the payroll saw "12 payslips generated" and
 * had no way of knowing that the 13th employee was skipped because their contract had ended. A silence
 * like that is only discovered at the end of the month, when someone asks for their salary.
 * See docs/RH_COMPLETO_SPEC.md §B1.
 */
public record PayrollRunDTO(
        List<PayslipDTO> generated,
        List<PayrollSkipDTO> skipped
) {
    /** An employee the payroll did not process, and the reason in PT-MZ. */
    public record PayrollSkipDTO(Long employeeId, String employeeName, String reason) {}

    /**
     * What to tell whoever pressed "Processar". <b>Single source</b> of this sentence — the panel does not
     * rebuild it, so whoever was skipped appears in the same box, instead of somewhere nobody opens.
     */
    public String summaryMessage() {
        StringBuilder message = new StringBuilder()
                .append(generated.size()).append(" recibo(s) processado(s).");
        if (!skipped.isEmpty()) {
            message.append("\n\n").append(skipped.size())
                    .append(" colaborador(es) não processado(s):");
            for (PayrollSkipDTO skip : skipped) {
                message.append("\n  • ").append(skip.employeeName()).append(" — ").append(skip.reason());
            }
        }
        return message.toString();
    }
}
