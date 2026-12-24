package mz.multicore.erp.modules.pos.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Manager authorisation for a POS discount. */
public final class DiscountAuthorizationDTOs {

    private DiscountAuthorizationDTOs() {}

    public record Request(@NotBlank @Size(max = 32) String pin,
                          @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal maxDiscountPercent) {}

    public record Response(boolean approved, String managerName, String message, String token) {}
}
