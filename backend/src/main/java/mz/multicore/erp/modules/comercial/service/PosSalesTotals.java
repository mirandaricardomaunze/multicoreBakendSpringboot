package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.OwnDocumentsGuard;
import mz.multicore.erp.modules.comercial.model.SalesChannel;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Number and amount of the POS sales of a period (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7.4); null dates are open. */
public record PosSalesTotals(long count, BigDecimal amount) {

    /** What the current user sees, so that it matches their sales list. */
    static PosSalesTotals visible(InvoiceRepository invoices, Long companyId, LocalDateTime from, LocalDateTime to) {
        if (!OwnDocumentsGuard.scope().includesEverything()) {
            return own(invoices, companyId, from, to);
        }
        return new PosSalesTotals(invoices.countSales(companyId, SalesChannel.POS, from, to),
                invoices.sumSalesTotal(companyId, SalesChannel.POS, from, to));
    }

    /** What the current user created, even when they see everything. */
    static PosSalesTotals own(InvoiceRepository invoices, Long companyId, LocalDateTime from, LocalDateTime to) {
        String creator = OwnDocumentsGuard.scope().ownCreator();
        return new PosSalesTotals(invoices.countSalesByCreator(companyId, SalesChannel.POS, creator, from, to),
                invoices.sumSalesTotalByCreator(companyId, SalesChannel.POS, creator, from, to));
    }
}
