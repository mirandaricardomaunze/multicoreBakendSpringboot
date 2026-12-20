package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request for a "Saldo Inicial Fornecedor" document (SIF series): an unpaid invoice from a supplier of the active company,
 * brought over from another ERP (IMPORTACAO_DADOS_SPEC §5.3). The key is supplier + {@code originalNumber}.
 *
 * @param supplierId     supplier of the active company
 * @param originalNumber invoice number in the old system
 * @param documentDate   date of the old invoice
 * @param dueDate        due date of the old invoice
 * @param amount         amount still owed
 * @param description    free-text description, optional
 */
public record CreateOpeningPayableRequest(
        Long supplierId,
        String originalNumber,
        LocalDate documentDate,
        LocalDate dueDate,
        BigDecimal amount,
        String description
) {
}
