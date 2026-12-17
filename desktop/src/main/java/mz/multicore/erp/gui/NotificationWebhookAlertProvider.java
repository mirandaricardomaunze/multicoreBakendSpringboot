package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.WebhookApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.NotificationFeed.NotificationItem;
import mz.multicore.erp.modules.webhooks.dto.WebhookAlertDTO;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Webhook warnings in the notification bell (docs/API_PUBLICA_WEBHOOKS_SPEC.md §4.4.2, WH-UI-01): each subscription
 * automatically deactivated after 20 consecutive failures becomes a high-priority notification with the backend's PT-MZ text that
 * opens the Configurações. Only ADMIN sees them; any other profile makes no request.
 */
final class NotificationWebhookAlertProvider {

    static final String TYPE = "Webhook";
    static final String MODULE_CARD = "config";
    static final int PRIORITY = 3;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private NotificationWebhookAlertProvider() {}

    static void addWebhookAlerts(List<NotificationItem> items, WebhookApiClient webhookApiClient) {
        if (webhookApiClient == null || !SignedInUser.isAdmin()) return;
        try {
            List<WebhookAlertDTO> alerts = webhookApiClient.alerts();
            if (alerts == null) return;
            for (WebhookAlertDTO alert : alerts) {
                String when = alert.disabledAt() == null ? "" : WHEN.format(alert.disabledAt());
                items.add(new NotificationItem(TYPE, alert.message(), alert.url(), when, MODULE_CARD, PRIORITY));
            }
        } catch (Exception ignored) {
            // The bell never fails because of one provider: without the webhook warnings, it shows the rest.
        }
    }
}
