package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.comercial.dto.CreateOpeningReceivableRequest;
import mz.multicore.erp.modules.comercial.service.OpeningReceivableCommandService;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import org.springframework.stereotype.Component;

/**
 * Saves the client debts classified by {@link OpeningReceivableImportService} (IMPORTACAO_DADOS_SPEC §5.2).
 * All or nothing: with any {@code ERRO} it saves no rows. Each {@code NOVO} row becomes a "Saldo
 * Inicial" document (series SI) through the commercial service, owner of invoices. The transaction is that of the confirmation that calls it.
 */
@Component
public class OpeningReceivableWriter {

    private final OpeningReceivableCommandService commandService;

    public OpeningReceivableWriter(OpeningReceivableCommandService commandService) {
        this.commandService = commandService;
    }

    /** Rejects the file if it has errors and saves the rows in file order; returns the classification that was saved. */
    ImportPreviewDTO write(ImportPlan<CreateOpeningReceivableRequest> plan) {
        plan.requireNoErrors().toWrite().forEach(commandService::create);
        return plan.preview();
    }
}
