package mz.multicore.erp.modules.comercial.model;

/** Where a customer order came in from (docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.4). */
public enum OrderOrigin {
    /** Registered by an operator on the desktop (or converted from a quotation). */
    DESKTOP,
    /** Created by an external system using a public API key. */
    API,
    /** Ordered by the customer in the public online store (docs/LOJA_ONLINE_SPEC.md §3.3). */
    LOJA_ONLINE;

    /**
     * PT-MZ label of the origin for the desktop (docs/LOJA_ONLINE_SPEC.md §3.5): "Desktop", "API · {chave}" or
     * "Loja online"; a missing origin counts as desktop.
     */
    public static String label(OrderOrigin origin, String originName) {
        if (origin == null || origin == DESKTOP) {
            return "Desktop";
        }
        if (origin == API) {
            return originName == null || originName.isBlank() ? "API" : "API · " + originName;
        }
        return "Loja online";
    }
}
