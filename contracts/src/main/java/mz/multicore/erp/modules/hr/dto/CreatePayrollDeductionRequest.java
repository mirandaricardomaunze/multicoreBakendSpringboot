package mz.multicore.erp.modules.hr.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Create an advance, a loan or a recurring deduction.
 *
 * <p>The {@code installmentAmount} is <b>optional</b> for an advance (it is the whole amount at once) and
 * for a loan with a number of instalments (derived from the principal). Always asking for it invited
 * entering a value that does not match the principal, and the difference would only show up in the last instalment.
 */
public record CreatePayrollDeductionRequest(
        @NotNull(message = "Indique o colaborador.") Long employeeId,
        @NotBlank(message = "Indique o tipo: ADIANTAMENTO, EMPRESTIMO ou RECORRENTE.") @Size(max = 255) String kind,
        @NotBlank(message = "Descreva o desconto — um desconto sem nome volta a ser um número anónimo.")
        @Size(max = 4_000) String description,
        @DecimalMin(value = "0.01", message = "O valor tem de ser positivo.") BigDecimal principalAmount,
        BigDecimal installmentAmount,
        @Min(value = 1, message = "O número de prestações tem de ser pelo menos 1.") Integer installments,
        @NotNull(message = "Indique a partir de que data desconta.") LocalDate startDate,
        LocalDate endDate,
        @Size(max = 4_000) String notes
) {}
