package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Accounting fact emitted when a purchase invoice enters the system. */
public record PurchaseRegisteredEvent(
        Long companyId,
        Long purchaseId,
        String purchaseNumber,
        LocalDate date,
        BigDecimal netAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        BigDecimal amountPaidNow,
        boolean cashPayment
) {}
