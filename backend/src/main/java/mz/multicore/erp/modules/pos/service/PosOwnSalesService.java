package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.comercial.service.PosSalesTotals;
import mz.multicore.erp.modules.pos.dto.PosOwnSalesDTO;
import mz.multicore.erp.modules.pos.model.TillSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sales figures of the seller's home screen (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7.4): only their own sales, even in
 * a till received from a colleague.
 */
@Service
public class PosOwnSalesService {

    private final TillVisibility visibility;
    private final InvoiceLookup invoiceLookup;

    public PosOwnSalesService(TillVisibility visibility, InvoiceLookup invoiceLookup) {
        this.visibility = visibility;
        this.invoiceLookup = invoiceLookup;
    }

    @Transactional(readOnly = true)
    public PosOwnSalesDTO inSession(Long sessionId) {
        TillSession session = visibility.require(sessionId);
        PosSalesTotals own = invoiceLookup.ownPosSales(
                session.getCompany().getId(), session.getOpenDate(), session.getCloseDate());
        return new PosOwnSalesDTO(own.amount(), own.count());
    }
}
