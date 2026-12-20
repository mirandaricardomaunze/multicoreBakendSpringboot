package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import org.springframework.stereotype.Service;

/**
 * Preview and save the opening balances (IMPORTACAO_DADOS_SPEC §5): opening stock, client debts (SI) and
 * supplier debts (SIF). Each entity is classified by its import service and saved by its writer,
 * which rejects the file on any {@code ERRO}. The transaction and the audit trail are those of {@link DataImportService}.
 */
@Service
public class OpeningBalanceImportService {

    private final StockOpeningImportService stockImport;
    private final StockOpeningWriter stockWriter;
    private final OpeningReceivableImportService receivableImport;
    private final OpeningReceivableWriter receivableWriter;
    private final OpeningPayableImportService payableImport;
    private final OpeningPayableWriter payableWriter;

    public OpeningBalanceImportService(StockOpeningImportService stockImport, StockOpeningWriter stockWriter,
                                       OpeningReceivableImportService receivableImport,
                                       OpeningReceivableWriter receivableWriter,
                                       OpeningPayableImportService payableImport, OpeningPayableWriter payableWriter) {
        this.stockImport = stockImport;
        this.stockWriter = stockWriter;
        this.receivableImport = receivableImport;
        this.receivableWriter = receivableWriter;
        this.payableImport = payableImport;
        this.payableWriter = payableWriter;
    }

    /** §3.1 step 2: classifies each row without saving anything. */
    ImportPreviewDTO preview(ImportEntity entity, byte[] content) {
        return switch (entity) {
            case OPENING_STOCK -> stockImport.preview(content);
            case OPENING_RECEIVABLES -> receivableImport.preview(content);
            case OPENING_PAYABLES -> payableImport.preview(content);
            default -> throw notOpeningBalance(entity);
        };
    }

    /** §3.1 step 3: classifies the file again from scratch and saves all or nothing; returns the classification that was saved. */
    ImportPreviewDTO commit(ImportEntity entity, byte[] content) {
        return switch (entity) {
            case OPENING_STOCK -> stockWriter.write(stockImport.plan(content));
            case OPENING_RECEIVABLES -> receivableWriter.write(receivableImport.plan(content));
            case OPENING_PAYABLES -> payableWriter.write(payableImport.plan(content));
            default -> throw notOpeningBalance(entity);
        };
    }

    private static IllegalArgumentException notOpeningBalance(ImportEntity entity) {
        return new IllegalArgumentException("Não é um saldo inicial: " + entity);
    }
}
