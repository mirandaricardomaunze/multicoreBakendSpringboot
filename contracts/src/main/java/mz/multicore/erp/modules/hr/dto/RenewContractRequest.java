package mz.multicore.erp.modules.hr.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Renewal. Only what changes is stated — the rest is inherited from the previous contract, which stays intact: the
 * history of what was agreed is immutable.
 */
public record RenewContractRequest(
        @NotNull(message = "A data de início da renovação é obrigatória.") LocalDate startDate,
        LocalDate endDate,
        /** Null keeps the previous contract's salary. */
        @Positive(message = "O salário acordado deve ser superior a zero.") BigDecimal agreedSalary,
        @Size(max = 500, message = "O motivo do termo não pode exceder 500 caracteres.") String termReason
) {}
