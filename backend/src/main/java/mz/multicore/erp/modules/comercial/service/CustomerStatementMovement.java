package mz.multicore.erp.modules.comercial.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Raw movement of the customer current account (Invoice, Receipt, Credit or Debit Note).
 */
public record CustomerStatementMovement(
        LocalDate date,
        String type,
        String documentNumber,
        String description,
        String reference,
        BigDecimal debit,
        BigDecimal credit,
        LocalDateTime timestamp,
        Long businessUnitId,
        String businessUnitName
) {}
