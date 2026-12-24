package mz.multicore.erp.modules.pos.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CashMovementRequest(
        @NotBlank(message = "Tipo de movimento é obrigatório.")
        @Pattern(regexp = "SUPRIMENTO|SANGRIA", message = "Tipo deve ser SUPRIMENTO ou SANGRIA.") @Size(max = 255) String type,
        @NotNull(message = "Valor é obrigatório.")
        @Positive(message = "Valor deve ser positivo.") BigDecimal amount,
        @Size(max = 4_000) String description
) {}
