package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request for an "Saldo Inicial" document (series SI): an open invoice of a client of the active company, brought in
 * from another ERP (IMPORTACAO_DADOS_SPEC §5.2). The key is client + {@code originalNumber}.
 *
 * @param clientId       client linked to the active company
 * @param originalNumber invoice number in the old system
 * @param documentDate   date of the old invoice
 * @param dueDate        due date of the old invoice
 * @param amount         amount still owed
 * @param description    optional free-form description
 */
public record CreateOpeningReceivableRequest(
        Long clientId,
        String originalNumber,
        LocalDate documentDate,
        LocalDate dueDate,
        BigDecimal amount,
        String description
) {
}
