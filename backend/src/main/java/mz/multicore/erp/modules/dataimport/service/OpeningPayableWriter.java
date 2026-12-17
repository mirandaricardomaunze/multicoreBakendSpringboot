package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.purchases.dto.CreateOpeningPayableRequest;
import mz.multicore.erp.modules.purchases.service.OpeningPayableCommandService;
import org.springframework.stereotype.Component;

/**
 * Saves the supplier debts classified by {@link OpeningPayableImportService} (IMPORTACAO_DADOS_SPEC §5.3).
 * All or nothing: with any {@code ERRO} it saves no rows. Each {@code NOVO} row becomes a "Saldo
 * Inicial Fornecedor" document (series SIF) through the purchasing service, owner of accounts payable. The transaction is that of the
 * confirmation that calls it.
 */
@Component
public class OpeningPayableWriter {

    private final OpeningPayableCommandService commandService;

    public OpeningPayableWriter(OpeningPayableCommandService commandService) {
        this.commandService = commandService;
    }

    /** Rejects the file if it has errors and saves the rows in file order; returns the classification that was saved. */
    ImportPreviewDTO write(ImportPlan<CreateOpeningPayableRequest> plan) {
        plan.requireNoErrors().toWrite().forEach(commandService::create);
        return plan.preview();
    }
}
