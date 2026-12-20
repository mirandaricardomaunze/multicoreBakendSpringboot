package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.CreateOpeningReceivableRequest;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.service.ClientLookup;
import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowStatus;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * CSV import of client debts (IMPORTACAO_DADOS_SPEC §5.2): each row is an open invoice from the
 * old system, which the confirmation saves as a "Saldo Inicial" document (series SI). The client is the one with that NUIT in the
 * active company. The key is client + {@code numero_original}: already imported → {@code JÁ EXISTE}; repeated in the file
 * → {@code ERRO} on both (§3.3). Dates and amount per the common rules of {@link OpeningDebtColumns}.
 */
@Service
public class OpeningReceivableImportService {

    static final String CLIENT_TAX_ID = "nuit_cliente";

    static final List<String> REQUIRED_COLUMNS = OpeningDebtColumns.requiredColumns(CLIENT_TAX_ID);

    private final CsvImportReader reader = new CsvImportReader();
    private final ImportValueParser parser = new ImportValueParser();
    private final OpeningDebtColumns debtColumns = new OpeningDebtColumns();
    private final ClientLookup clientLookup;
    private final InvoiceLookup invoiceLookup;

    public OpeningReceivableImportService(ClientLookup clientLookup, InvoiceLookup invoiceLookup) {
        this.clientLookup = clientLookup;
        this.invoiceLookup = invoiceLookup;
    }

    /** Reads the file and classifies each row in the active company without saving anything (§3.1 step 2). */
    public ImportPreviewDTO preview(byte[] content) {
        return plan(content).preview();
    }

    /** Classification with the request for each valid row; basis for the preview and the confirmation. */
    ImportPlan<CreateOpeningReceivableRequest> plan(byte[] content) {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        CsvTable table = reader.read(content, REQUIRED_COLUMNS, OpeningDebtColumns.OPTIONAL_COLUMNS);
        Map<String, Optional<Client>> clientsByTaxId = new HashMap<>();
        List<ImportPlan.Line<CreateOpeningReceivableRequest>> converted = table.rows().stream()
                .map(row -> convert(table, row, companyId, clientsByTaxId))
                .toList();
        DuplicateKeys duplicates = DuplicateKeys.ofLines(converted, OpeningReceivableImportService::key);
        List<ImportPlan.Line<CreateOpeningReceivableRequest>> lines = converted.stream()
                .map(line -> line.item() == null ? line : classify(line, duplicates, companyId))
                .toList();
        return new ImportPlan<>(lines, table.header().extraColumns());
    }

    private ImportPlan.Line<CreateOpeningReceivableRequest> classify(
            ImportPlan.Line<CreateOpeningReceivableRequest> line, DuplicateKeys duplicates, Long companyId) {
        int number = line.row().lineNumber();
        CreateOpeningReceivableRequest request = line.item();
        return duplicates.violation(number, key(request), OpeningDebtColumns.ORIGINAL_NUMBER,
                        "Cliente e número original repetidos")
                .map(ImportPlan.Line::<CreateOpeningReceivableRequest>error)
                .orElseGet(() -> new ImportPlan.Line<>(ImportRowDTO.of(number, statusOf(request, companyId)), request));
    }

    private ImportRowStatus statusOf(CreateOpeningReceivableRequest request, Long companyId) {
        return invoiceLookup.existsOpeningReceivable(companyId, request.clientId(), request.originalNumber())
                ? ImportRowStatus.JA_EXISTE
                : ImportRowStatus.NOVO;
    }

    /** Chave cliente + número original (§5.2). */
    private static String key(CreateOpeningReceivableRequest request) {
        return request.clientId() + "|" + request.originalNumber();
    }

    private ImportPlan.Line<CreateOpeningReceivableRequest> convert(CsvTable table, CsvTable.Row row, Long companyId,
                                                                    Map<String, Optional<Client>> clientsByTaxId) {
        try {
            return new ImportPlan.Line<>(ImportRowDTO.of(row.number(), ImportRowStatus.NOVO),
                    toRequest(table, row, companyId, clientsByTaxId));
        } catch (ImportValueException invalidValue) {
            return ImportPlan.Line.error(
                    ImportRowDTO.error(row.number(), invalidValue.getColumn(), invalidValue.getMessage()));
        }
    }

    /** The client first (first template column), then the common columns in their order. */
    private CreateOpeningReceivableRequest toRequest(CsvTable table, CsvTable.Row row, Long companyId,
                                                     Map<String, Optional<Client>> clientsByTaxId) {
        int line = row.number();
        Client client = client(parser.requireText(table.value(row, CLIENT_TAX_ID), line, CLIENT_TAX_ID),
                companyId, clientsByTaxId, line);
        OpeningDebtColumns.Values debt = debtColumns.read(table, row);
        return new CreateOpeningReceivableRequest(client.getId(), debt.originalNumber(), debt.date(), debt.dueDate(),
                debt.amount(), debt.description());
    }

    private Client client(String taxId, Long companyId, Map<String, Optional<Client>> clientsByTaxId, int line) {
        return clientsByTaxId
                .computeIfAbsent(taxId, key -> clientLookup.findForCompanyByTaxId(key, companyId))
                .orElseThrow(() -> new ImportValueException(line, CLIENT_TAX_ID, "o cliente com NUIT «" + taxId
                        + "» não existe na empresa; importe primeiro os clientes."));
    }
}
