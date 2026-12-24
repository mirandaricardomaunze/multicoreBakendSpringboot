package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/** Settlement of an invoice: treasury account, method and amount paid. */
public record CreateReceiptRequest(
        @NotNull(message = "Fatura é obrigatória.") Long invoiceId,
        @NotNull(message = "Conta de tesouraria é obrigatória.") Long treasuryAccountId,
        @NotNull(message = "Método de pagamento é obrigatório.") @Size(max = 255) String paymentMethod,
        @NotNull(message = "Valor pago é obrigatório.")
        @PositiveOrZero(message = "Valor pago não pode ser negativo.") BigDecimal amountPaid
) {}
