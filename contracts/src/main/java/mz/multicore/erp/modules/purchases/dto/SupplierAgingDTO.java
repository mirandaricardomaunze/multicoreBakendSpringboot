package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** What the company owes one supplier, split by how late it is (base currency). */
public record SupplierAgingDTO(
        Long supplierId,
        String supplierName,
        String supplierTaxId,
        BigDecimal corrente,
        BigDecimal ate30,
        BigDecimal de31a60,
        BigDecimal de61a90,
        BigDecimal maisDe90,
        BigDecimal total,
        BigDecimal overdue,
        LocalDate oldestDueDate,
        int maxDaysOverdue
) {}
