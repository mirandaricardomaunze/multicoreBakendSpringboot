package mz.multicore.erp.modules.hr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateExpenseClaimRequest(
    @NotNull(message = "O ID do colaborador é obrigatório.")
    Long employeeId,

    @NotNull(message = "O valor da despesa é obrigatório.")
    @Positive(message = "O valor da despesa deve ser superior a zero.")
    BigDecimal amount,

    @NotBlank(message = "A categoria é obrigatória.")
    @Size(max = 255) String category,

    @NotBlank(message = "A descrição é obrigatória.")
    @Size(max = 500, message = "A descrição não pode exceder 500 caracteres.")
    String description,

    /** Optional cost centre of the reimbursement posting; empty uses the company's default centre. */
    Long costCenterId
) {
    /** Claim without an explicit cost centre. */
    public CreateExpenseClaimRequest(Long employeeId, BigDecimal amount, String category, String description) {
        this(employeeId, amount, category, description, null);
    }
}
