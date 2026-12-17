package mz.multicore.erp.modules.hr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * @param expiryDate null is a legitimate answer — it means <b>does not expire</b> (NUIT, lifetime BI),
 *                   and not "not filled in yet". That is why it is not required.
 */
public record SaveEmployeeDocumentRequest(
        @NotNull(message = "Indique o colaborador.") Long employeeId,
        @NotBlank(message = "Indique o tipo de documento (BI, DIRE, PASSAPORTE, NUIT, …).")
        String documentType,
        String documentNumber,
        LocalDate issueDate,
        LocalDate expiryDate,
        String notes
) {}
