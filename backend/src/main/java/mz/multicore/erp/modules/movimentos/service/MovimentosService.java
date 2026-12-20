package mz.multicore.erp.modules.movimentos.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.comercial.service.InvoiceNoteLookup;
import mz.multicore.erp.modules.comercial.service.OrderLookup;
import mz.multicore.erp.modules.comercial.service.ReceiptLookup;
import mz.multicore.erp.modules.inventory.service.StockTransferLookup;
import mz.multicore.erp.modules.movimentos.dto.MovimentoDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Aggregated read of commercial documents in a single list filterable by customer/number and period.
 * Read-only: does not create or change documents. Delegates collection to {@link MovimentoCollector}.
 */
@Service
public class MovimentosService {

    private final MovimentoCollector collector;

    @Autowired
    public MovimentosService(MovimentoCollector collector) {
        this.collector = collector;
    }

    public MovimentosService(
            InvoiceLookup invoiceLookup,
            OrderLookup orderLookup,
            InvoiceNoteLookup noteLookup
    ) {
        this(new MovimentoCollector(invoiceLookup, orderLookup, noteLookup, null, null, null));
    }

    public MovimentosService(
            InvoiceLookup invoiceLookup,
            OrderLookup orderLookup,
            InvoiceNoteLookup noteLookup,
            ReceiptLookup receiptLookup,
            StockTransferLookup stockTransferLookup
    ) {
        this(new MovimentoCollector(invoiceLookup, orderLookup, noteLookup, receiptLookup, stockTransferLookup, null));
    }

    /**
     * Lists the company's commercial movements, ordered by date descending.
     *
     * @param companyId active company (validated against the user's context)
     * @param query     case-insensitive substring over number OR customer; null/empty = no filter
     * @param from      inclusive minimum date; null = no lower bound
     * @param to        inclusive maximum date; null = no upper bound
     */
    @Transactional(readOnly = true)
    public List<MovimentoDTO> listar(Long companyId, String query, LocalDate from, LocalDate to) {
        CurrentUserContext.requireCompany(companyId);
        return collector.collectMovimentos(companyId, query, from, to);
    }
}
