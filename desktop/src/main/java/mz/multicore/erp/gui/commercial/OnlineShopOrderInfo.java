package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.gui.components.RecordDetailsDialog;
import mz.multicore.erp.modules.comercial.dto.OrderDTO;

import java.util.ArrayList;
import java.util.List;

/**
 * What the online-shop order shows additionally on the desktop (docs/LOJA_ONLINE_SPEC.md §3.5, LO-UI-03): the
 * "Loja online" mark in the list's "Origem" column and, in the detail, the contact, delivery and address. The labels come from the
 * server ({@code OrderDTO.originLabel}, {@code fulfilmentLabel}); the desktop does not translate them.
 */
public final class OnlineShopOrderInfo {

    public static final String ONLINE_ORIGIN = "LOJA_ONLINE";
    static final String ONLINE_LABEL = "Loja online";

    private OnlineShopOrderInfo() {}

    public static boolean isOnlineShop(OrderDTO order) {
        return order != null && ONLINE_ORIGIN.equals(order.origin());
    }

    /**
     * Text of the "Origem" column: "Loja online" on a shop order; on the others the commercial origin is kept
     * ("Directa" or "Cotação {number}").
     */
    public static String originColumn(OrderDTO order) {
        if (isOnlineShop(order)) {
            return order.originLabel() == null || order.originLabel().isBlank() ? ONLINE_LABEL : order.originLabel();
        }
        return order.quotationNumber() == null ? "Directa" : "Cotação " + order.quotationNumber();
    }

    /** Detail rows: "Contacto", "Entrega" and, only for delivery, "Morada"; empty outside the online shop. */
    public static List<RecordDetailsDialog.PropertyItem> details(OrderDTO order) {
        List<RecordDetailsDialog.PropertyItem> items = new ArrayList<>();
        if (!isOnlineShop(order)) return items;
        addIfPresent(items, "Contacto", order.contactPhone());
        addIfPresent(items, "Entrega", order.fulfilmentLabel());
        addIfPresent(items, "Morada", order.deliveryAddress());
        return items;
    }

    private static void addIfPresent(List<RecordDetailsDialog.PropertyItem> items, String label, String value) {
        if (value != null && !value.isBlank()) items.add(new RecordDetailsDialog.PropertyItem(label, value));
    }
}
