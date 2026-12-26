package mz.multicore.erp.modules.printing;

import mz.multicore.erp.modules.comercial.model.CreditNoteReason;
import mz.multicore.erp.modules.comercial.model.DebitNoteReason;

import java.util.Map;

/** Portuguese texts for the internal values that appear on printed documents. */
final class DocumentLabels {

    private static final Map<String, String> STATUS = Map.ofEntries(
            Map.entry("DRAFT", "Rascunho"),
            Map.entry("PENDING_APPROVAL", "Pendente de aprovação"),
            Map.entry("PENDING_DISCOUNT_APPROVAL", "Desconto por aprovar"),
            Map.entry("APPROVED", "Aprovada"),
            Map.entry("PARTIALLY_PAID", "Parcialmente paga"),
            Map.entry("PAID", "Paga"),
            Map.entry("REJECTED", "Rejeitada"),
            Map.entry("CANCELLED", "Anulada"));

    private DocumentLabels() {}

    static String status(Enum<?> status) {
        return status == null ? "—" : STATUS.getOrDefault(status.name(), status.name());
    }

    static String reason(CreditNoteReason reason) {
        return reason == null ? "—" : reason.label();
    }

    static String reason(DebitNoteReason reason) {
        return reason == null ? "—" : reason.label();
    }
}
