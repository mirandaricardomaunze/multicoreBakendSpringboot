package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/** Quantity already returned (via credit note) for an invoice line. */
public record ReturnedQtyDTO(Long invoiceLineId, BigDecimal quantity) {}
