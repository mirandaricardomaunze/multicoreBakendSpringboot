package mz.multicore.erp.modules.printing;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.crm.model.WorkSheet;
import mz.multicore.erp.modules.crm.service.WorkSheetLookup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PDF of the technical-assistance Job Sheet: the paper the technician leaves signed at the customer's.
 *
 * <p><b>Not a fiscal document.</b> Amounts are shown without VAT and the footer says so. What the customer
 * pays appears on the invoice issued from this sheet ("Faturar Folha de Obra").
 */
@Service
public class WorkSheetPrintService {

    private final WorkSheetLookup workSheetLookup;
    private final WorkSheetDocumentRenderer documentRenderer;

    @Autowired
    public WorkSheetPrintService(WorkSheetLookup workSheetLookup,
                                 WorkSheetDocumentRenderer documentRenderer) {
        this.workSheetLookup = workSheetLookup;
        this.documentRenderer = documentRenderer;
    }

    public WorkSheetPrintService(WorkSheetLookup workSheetLookup) {
        this(workSheetLookup, new WorkSheetDocumentRenderer());
    }

    @Transactional(readOnly = true)
    public byte[] render(Long workSheetId) {
        WorkSheet ws = workSheetLookup.requireForCompany(workSheetId, CurrentUserContext.getCurrentCompanyId());
        return documentRenderer.renderA4(ws);
    }
}
