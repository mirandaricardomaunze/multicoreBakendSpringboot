package mz.multicore.erp.modules.hr.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param compensationAmount termination compensation, when applicable. <b>Entered by whoever terminates,
 *                           not calculated by the system</b>: the formula is legal, varies with the
 *                           reason and seniority, and it is not the AI that decides it (§6). Null = no
 *                           compensation, and the settlement says so instead of pretending to have calculated it.
 */
public record CreateTerminationRequest(
        @NotNull(message = "Indique o colaborador.") Long employeeId,
        @NotNull(message = "Indique a data de saída.") LocalDate terminationDate,
        @NotBlank(message = "Indique o motivo da cessação.") @Size(max = 4_000) String reason,
        boolean noticeServed,
        BigDecimal compensationAmount,
        @Size(max = 4_000) String notes
) {}
