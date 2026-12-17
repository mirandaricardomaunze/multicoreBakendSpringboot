package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.AccountingApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.NotificationFeed.NotificationItem;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.accounting.dto.BudgetAlertDTO;

import java.util.List;

/**
 * Budget alerts in the bell (docs/CENTROS_CUSTO_ORCAMENTO_SPEC.md §4.3, OR-UI-02): each 90%/100% alert of the year
 * stored by the backend becomes a notification with the backend's PT-MZ text that opens Accounting. Only ADMIN and MANAGER
 * see them; without the profile there is no request.
 */
final class NotificationBudgetAlertProvider {

    static final String TYPE = "Orçamento";
    private static final String MODULE_CARD = "contabilidade";

    private NotificationBudgetAlertProvider() {}

    static void addBudgetAlerts(List<NotificationItem> items, AccountingApiClient accountingApiClient, int year) {
        if (accountingApiClient == null || !SignedInUser.isManagerOrAdmin()) return;
        try {
            List<BudgetAlertDTO> alerts = accountingApiClient.getBudgetAlerts(year);
            if (alerts == null) return;
            for (BudgetAlertDTO alert : alerts) {
                String detail = String.format("Real %s de %s orçados em custos", UIHelper.formatMzn(alert.actual()),
                        UIHelper.formatMzn(alert.budgeted()));
                String when = String.format("%02d/%d", alert.month(), alert.year());
                items.add(new NotificationItem(TYPE, alert.message(), detail, when, MODULE_CARD,
                        alert.thresholdPercent() >= 100 ? 3 : 2));
            }
        } catch (Exception ignored) {
            // The bell never fails because of one provider: without budget alerts, it shows the rest.
        }
    }
}
