package mz.multicore.erp.gui;

/**
 * Which sidebar item represents the open screen. The screen title is not always the item name:
 * Sales opens through Pedidos e Movimentos, and the salesperson's menu has its own names.
 */
final class SidebarActiveItem {

    private SidebarActiveItem() {}

    static String labelFor(String card, String moduleTitle, String role, ComercialPanel commercial) {
        return labelFor(card, moduleTitle, role, commercial == null ? "" : commercial.activeTabTitle());
    }

    static String labelFor(String card, String moduleTitle, String role, String commercialTab) {
        boolean seller = "SELLER".equalsIgnoreCase(role);
        return switch (card) {
            case "comercial" -> {
                if (seller) yield "Pedidos e Cotações";
                yield commercialTab != null && commercialTab.startsWith("Movimentos") ? "Movimentos" : "Pedidos";
            }
            case "dashboard" -> seller ? "Painel do Vendedor" : moduleTitle;
            case "crm" -> seller ? "CRM e Assistência" : moduleTitle;
            case "desempenho" -> "Desempenho";
            default -> moduleTitle;
        };
    }
}
