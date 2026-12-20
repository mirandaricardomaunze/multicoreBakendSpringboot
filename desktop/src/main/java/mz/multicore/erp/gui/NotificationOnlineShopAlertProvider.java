package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.OnlineShopApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.NotificationFeed.NotificationItem;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.onlineshop.dto.OnlineShopUnbilledOrderDTO;

import java.util.List;

/**
 * Online shop orders in the notification bell (docs/LOJA_ONLINE_SPEC.md §3.5, LO-UI-03): one line per
 * {@code LOJA_ONLINE} order not yet invoiced and not cancelled, which opens the orders card. Only sales roles
 * ({@link SignedInUser#isSellerOrAbove()}) see them; the others do not make requests.
 */
final class NotificationOnlineShopAlertProvider {

    static final String TYPE = "Loja online";
    static final String TITLE = "Encomenda da loja online por facturar";
    static final String MODULE_CARD = "comercial";
    static final int PRIORITY = 2;

    private NotificationOnlineShopAlertProvider() {}

    static void addOnlineShopOrders(List<NotificationItem> items, OnlineShopApiClient onlineShopApiClient) {
        if (onlineShopApiClient == null || !SignedInUser.isSellerOrAbove()) return;
        try {
            List<OnlineShopUnbilledOrderDTO> orders = onlineShopApiClient.unbilledOrders();
            if (orders == null) return;
            for (OnlineShopUnbilledOrderDTO order : orders) {
                items.add(new NotificationItem(TYPE, TITLE, detail(order), when(order), MODULE_CARD, PRIORITY));
            }
        } catch (Exception ignored) {
            // O sino nunca falha por um fornecedor: sem encomendas online, mostra os restantes.
        }
    }

    /** "{número} — {cliente} · {fulfilmentLabel}", without the parts that are missing. */
    static String detail(OnlineShopUnbilledOrderDTO order) {
        StringBuilder text = new StringBuilder(order.number() == null ? "" : order.number());
        if (order.customerName() != null && !order.customerName().isBlank()) {
            text.append(" — ").append(order.customerName());
        }
        if (order.fulfilmentLabel() != null && !order.fulfilmentLabel().isBlank()) {
            text.append(" · ").append(order.fulfilmentLabel());
        }
        return text.toString();
    }

    private static String when(OnlineShopUnbilledOrderDTO order) {
        return order.createdAt() == null ? "Por facturar" : order.createdAt().toLocalDate().format(UIHelper.DATE_FMT);
    }
}
