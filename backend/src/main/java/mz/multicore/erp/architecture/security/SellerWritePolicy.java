package mz.multicore.erp.architecture.security;

import java.util.List;
import java.util.regex.Pattern;

/**
 * What a SELLER may write (decision 2026-12-26): sell in the POS, create quotations, create orders (left pending for a
 * manager's approval), register new clients, plus the personal self-service of every user. A seller never edits,
 * deletes, cancels, voids or approves: any write not listed here is refused, whatever its area allows for reading.
 * Applied by {@link ApiRolePolicy#allows(String, String, String)} on top of the per-area matrix.
 */
final class SellerWritePolicy {

    private static final List<Pattern> ALLOWED = List.of(
            // POS: own cash session, the sale and its payment; a discount only with a manager's authorisation.
            route("POST", "/api/pos/checkout"),
            route("POST", "/api/pos/sessions/open"),
            route("POST", "/api/pos/sessions/\\d+/close"),
            route("POST", "/api/pos/sessions/\\d+/shift-handover"),
            route("POST", "/api/pos/discount-authorization"),
            route("POST", "/api/pos/invoices/\\d+/late-payment"),
            route("POST", "/api/pos/mobile-payment/initiate"),
            route("POST", "/api/pos/mobile-payment/[^/]+/simulate-complete"),
            // Sales documents: created, never changed afterwards by the seller.
            route("POST", "/api/comercial/quotations"),
            route("POST", "/api/comercial/quotations/\\d+/convert"),
            route("POST", "/api/comercial/orders"),
            // The screens create a client order through the fulfilment flow (it stays pending approval when needed).
            route("POST", "/api/comercial/orders/fulfillment"),
            route("POST", "/api/comercial/orders/\\d+/print"),
            route("POST", "/api/comercial/clients"),
            // Pick-up slips are the sale's delivery document (Levantamentos).
            route("POST", "/api/pickups/accounts"),
            route("POST", "/api/pickups/slips"),
            route("POST", "/api/bulk-stock/measurements/preview"),
            // Exporting a list to PDF prints the rows already on the seller's screen.
            route("POST", "/api/print/table"),
            // Personal self-service of any user.
            route("POST", "/api/hr/vacations"),
            route("POST", "/api/inventory/physical-counting/\\d+/count"),
            route("POST", "/api/license/accept"),
            route("POST", "/api/support/tickets"),
            route("POST", "/api/support/tickets/\\d+/messages"));

    private SellerWritePolicy() {}

    static boolean allows(String method, String uri) {
        String request = method.toUpperCase(java.util.Locale.ROOT) + " " + stripQuery(uri);
        return ALLOWED.stream().anyMatch(p -> p.matcher(request).matches());
    }

    private static String stripQuery(String uri) {
        int q = uri.indexOf('?');
        return q < 0 ? uri : uri.substring(0, q);
    }

    private static Pattern route(String method, String path) {
        return Pattern.compile(method + " " + path + "/?");
    }
}
