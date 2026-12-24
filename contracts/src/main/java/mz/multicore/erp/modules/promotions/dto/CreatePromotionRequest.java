package mz.multicore.erp.modules.promotions.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Promotion creation request. Type-dependent rules (percentage vs buy-X-pay-Y,
 * product vs category scope) are validated in PromotionService with {@code BusinessRuleException}.
 */
public record CreatePromotionRequest(
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        @NotBlank(message = "Nome da promoção é obrigatório.") @Size(max = 255) String name,
        @NotBlank(message = "Tipo de promoção é obrigatório.") @Size(max = 255) String type,
        Long productId,
        Long categoryId,
        BigDecimal percentValue,
        Integer buyQuantity,
        Integer payQuantity,
        @NotNull(message = "Data de início é obrigatória.") LocalDate startDate,
        @NotNull(message = "Data de fim é obrigatória.") LocalDate endDate
) {}
