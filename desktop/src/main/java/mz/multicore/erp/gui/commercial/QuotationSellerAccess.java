package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.ActionMenuButton;
import mz.multicore.erp.modules.comercial.dto.QuotationDTO;

/**
 * A seller creates quotations and converts them to orders or, since 2026-12-31, to invoices; nothing else (decision
 * 2026-12-26; the server refuses the rest): marking as sent, extending, production orders and the client's decisions are not drawn, and a saved
 * quotation opens read-only.
 */
final class QuotationSellerAccess {

    private QuotationSellerAccess() {
    }

    static void hideForSeller(ActionMenuButton manage, ActionMenuButton decision) {
        if (SignedInUser.canChangeRecords()) return;
        for (int i = 2; i < manage.actionCount(); i++) manage.actionAt(i).setVisible(false);
        for (int i = 0; i < decision.actionCount(); i++) {
            String action = decision.actionAt(i).getText();
            if (!"Converter em Encomenda".equals(action) && !"Converter em Fatura".equals(action)) decision.actionAt(i).setVisible(false);
        }
    }

    /** Why a saved quotation opens read-only, or null when it may be edited. */
    static String readOnlyReason(QuotationDTO quotation) {
        if (!SignedInUser.canChangeRecords()) {
            return "O seu perfil só consulta as cotações gravadas. Para as alterar, peça a um Gestor ou Administrador.";
        }
        return "DRAFT".equals(quotation.status()) ? null
                : "Depois do envio, a cotação fica apenas para consulta. Use as operações próprias do estado.";
    }
}
