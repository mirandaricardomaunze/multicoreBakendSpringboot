package mz.multicore.erp.modules.printing;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.security.OwnDocumentsGuard;
import mz.multicore.erp.architecture.security.OwnDocumentsScope;
import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.comercial.service.OrderLookup;
import mz.multicore.erp.modules.pos.service.TillVisibility;
import mz.multicore.erp.modules.printing.dto.SensitiveDocumentType;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Whether the current user may know that a document was printed (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7). The print
 * control only stores the type and the id, so the creator comes from the sales document itself.
 */
@Component
public class PrintedDocumentVisibility {

    private final InvoiceLookup invoiceLookup;
    private final OrderLookup orderLookup;
    private final TillVisibility tillVisibility;

    public PrintedDocumentVisibility(InvoiceLookup invoiceLookup, OrderLookup orderLookup, TillVisibility tillVisibility) {
        this.invoiceLookup = invoiceLookup;
        this.orderLookup = orderLookup;
        this.tillVisibility = tillVisibility;
    }

    public void requireVisible(SensitiveDocumentType type, Long documentId) {
        if (!isVisible(type, documentId)) {
            throw OwnDocumentsGuard.notFound();
        }
    }

    /** Only invoices, POS receipts, customer orders and Z reports follow the rule; the other types are always visible. */
    public boolean isVisible(SensitiveDocumentType type, Long documentId) {
        return switch (type) {
            case INVOICE, RECEIPT -> isOwn(() -> invoiceLookup.find(documentId));
            case ORDER, ORDER_PICKING -> isOwn(() -> orderLookup.findOrder(documentId));
            case POS_Z_REPORT -> tillVisibility.isVisible(documentId);
            default -> true;
        };
    }

    private static boolean isOwn(DocumentSource source) {
        OwnDocumentsScope scope = OwnDocumentsGuard.scope();
        return scope.includesEverything()
                || source.find().filter(document -> scope.includes(document.getCreatedBy())).isPresent();
    }

    /** Read only when needed: for who sees everything it costs no extra query. */
    private interface DocumentSource {
        Optional<? extends BaseEntity> find();
    }
}
