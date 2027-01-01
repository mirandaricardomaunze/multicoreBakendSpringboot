package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.modules.comercial.dto.InvoiceDTO;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;

/**
 * What to tell the user when the invoice just created waits for an approver (a discount above 10%, or a seller's total
 * above the company's automatic limit): it has no number yet and moves no stock. Null when it was issued at once.
 */
public final class PendingInvoiceNotice {

    private PendingInvoiceNotice() {
    }

    public static String of(InvoiceDTO invoice) {
        String after = " Só recebe número e sai do stock depois de aprovada ("
                + DisplayNumbers.money(invoice.totalAmount()) + " MT).";
        if (invoice.status() == InvoiceStatus.PENDING_DISCOUNT_APPROVAL) {
            return "Fatura com desconto superior a 10%: aguarda a aprovação de um Gestor." + after;
        }
        if (invoice.status() == InvoiceStatus.PENDING_APPROVAL) {
            return "Fatura acima do limite de aprovação automática: aguarda aprovação." + after;
        }
        return null;
    }
}
