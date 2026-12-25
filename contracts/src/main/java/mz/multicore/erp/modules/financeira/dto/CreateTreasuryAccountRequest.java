package mz.multicore.erp.modules.financeira.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;

/** A treasury account opened by the company itself: a cash drawer, or a bank account with its number. */
public record CreateTreasuryAccountRequest(
    @NotBlank(message = "Indique o nome da conta.")
    @Size(max = 120, message = "O nome da conta tem no máximo 120 caracteres.")
    String name,

    @NotNull(message = "Indique o tipo de conta: caixa ou banco.")
    TreasuryAccountType accountType,

    @Size(max = 60, message = "O número da conta tem no máximo 60 caracteres.")
    String accountNumber
) {}
