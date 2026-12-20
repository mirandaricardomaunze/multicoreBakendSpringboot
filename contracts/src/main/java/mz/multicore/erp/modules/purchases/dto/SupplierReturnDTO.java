package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Supplier return note (internal series DF): reduces the debt, the stock and the deductible VAT. */
public record SupplierReturnDTO(
        Long id,
        String returnNumber,
        Long purchaseId,
        String purchaseNumber,
        String supplierName,
        LocalDateTime returnDate,
        BigDecimal netAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String reason
) {}
