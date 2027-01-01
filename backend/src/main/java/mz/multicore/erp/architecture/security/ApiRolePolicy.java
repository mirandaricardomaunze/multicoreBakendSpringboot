package mz.multicore.erp.architecture.security;

import java.util.Locale;
import java.util.Set;

/** HTTP permissions per area; the Services keep the guards for sensitive operations. */
public final class ApiRolePolicy {

    private static final Set<String> MANAGER_AREAS = Set.of(
            "/api/finance", "/api/accounting", "/api/fiscal", "/api/audit",
            "/api/reports", "/api/purchases", "/api/business-units",
            "/api/approvals", "/api/assets", "/api/manufacturing",
            "/api/fleet", "/api/performance", "/api/movimentos",
            "/api/comercial/receivables", "/api/comercial/credit-risk",
            "/api/comercial/statements", "/api/comercial/receipts",
            "/api/credit-notes",
            "/api/debit-notes", "/api/recurring-contracts",
            "/api/recurring/contracts", "/api/inventory/counts",
            "/api/inventory/physical-counting", "/api/inventory/waste",
            "/api/inventory/movements",
            "/api/inventory/warehouses/all", "/api/inventory/valuation", "/api/intelligence", "/api/hr", "/api/quality", "/api/portal");

    /** Roots that have a deliberate decision in this policy, even when the fine-grained decision is per method. */
    private static final Set<String> EXPLICIT_AREAS = Set.of(
            "/api/auth", "/api/version", "/api/changes", "/api/platform", "/api/monitoring",
            "/api/backup", "/api/users", "/api/data-import", "/api/documents",
            "/api/license", "/api/subscription", "/api/dashboard", "/api/crm",
            "/api/support/tickets", "/api/promotions", "/api/comercial", "/api/pos",
            "/api/product-categories", "/api/inventory", "/api/print",
            "/api/finance", "/api/accounting", "/api/fiscal", "/api/audit",
            "/api/reports", "/api/purchases", "/api/business-units", "/api/approvals",
            "/api/assets", "/api/manufacturing", "/api/fleet", "/api/performance",
            "/api/movimentos", "/api/credit-notes", "/api/debit-notes",
            "/api/recurring-contracts", "/api/recurring/contracts", "/api/intelligence",
            "/api/hr", "/api/quality", "/api/activity", "/api/units", "/api/pricing", "/api/pickups", "/api/bulk-stock", "/api/projects",
            "/api/advances", "/api/butchery", "/api/expiry", "/api/production-plans",
            "/api/custom-orders", "/api/consignments", "/api/exchange-rates",
            "/api/returnables", "/api/variants", "/api/weighbridge", "/api/exceptions", "/api/portal",
            // Public API: no user role ever reaches it; each route demands its key permission (PublicApiPermissions).
            "/api/public",
            // Online shop: public without login, per-IP limits (LOJA_ONLINE_SPEC §3.2); no user role reaches it.
            "/api/shop",
            // Integrations (API keys, webhooks): ADMIN only (API_PUBLICA_WEBHOOKS_SPEC §3.1.1, §4.1).
            "/api/integrations",
            // The company's own roles: ADMIN only (PERMISSOES_PROFISSIONAIS_SPEC §5.6).
            "/api/company-roles",
            // Online shop back office: settings ADMIN only (LO-UI-01); product publication like products (LO-UI-02);
            // unbilled online orders read by the sales roles (LO-UI-03).
            "/api/online-shop");

    /** Business-sector areas (SA-C01..C03): every role may read, only management may change. */
    private static final Set<String> READ_SELLER_WRITE_MANAGER_AREAS = Set.of(
            "/api/activity", "/api/units", "/api/pricing");

    private static final String PHYSICAL_COUNTING = "/api/inventory/physical-counting";

    private ApiRolePolicy() {
    }

    private static boolean isEmployeeSelfService(String method, String uri) {
        boolean get = "GET".equalsIgnoreCase(method);
        return (get && ("/api/hr/payslips".equals(uri) || "/api/hr/vacations".equals(uri)))
                || ("POST".equalsIgnoreCase(method) && "/api/hr/vacations".equals(uri));
    }

    /**
     * Whether {@code role} may call {@code method uri}. On top of the per-area matrix, a seller's writes are limited to
     * what {@link SellerWritePolicy} lists: a seller creates sales documents but never edits, cancels or approves.
     */
    public static boolean allows(String role, String method, String uri) {
        boolean byArea = allowsByArea(role, method, uri);
        boolean sellerWrite = role != null && "SELLER".equals(role.trim().toUpperCase(Locale.ROOT))
                && method != null && !"GET".equalsIgnoreCase(method);
        return byArea && (!sellerWrite || SellerWritePolicy.allows(method, uri));
    }

    private static boolean allowsByArea(String role, String method, String uri) {
        String normalized = role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
        if ("ADMIN".equals(normalized)) {
            return true;
        }
        if (uri == null || method == null) {
            return false;
        }
        if (matches(uri, "/api/backup") || matches(uri, "/api/data-import") || matches(uri, "/api/integrations")
                || matches(uri, "/api/online-shop/settings") || matches(uri, "/api/audit/permission-denials")
                || matches(uri, "/api/company-roles")
                || (matches(uri, "/api/users")
                && !"/api/users/verify-pin".equals(uri))) {
            return false;
        }
        if ("GET".equalsIgnoreCase(method)
                && uri.matches("/api/hr/occupational-health/employee/[^/]+/summary")) {
            return !normalized.isBlank();
        }
        boolean manager = "MANAGER".equals(normalized);
        if (matches(uri, "/api/documents/template")) {
            // MODELOS_DOCUMENTO_SPEC §3.3: alterar e pré-visualizar o modelo só ADMIN; consultar a gestão.
            return manager && "GET".equalsIgnoreCase(method);
        }
        if (matches(uri, "/api/exchange-rates")) {
            // Foreign-currency SPEC §3.2: only ADMIN can create/correct; whoever records purchases can read.
            return manager && "GET".equalsIgnoreCase(method);
        }
        if (matches(uri, PHYSICAL_COUNTING) && !manager) {
            // INVENTARIO_CONTAGEM_FISICA_SPEC §5.4: whoever counts reads sessions and records counts; the rest is management.
            boolean read = "GET".equalsIgnoreCase(method) && uri.matches(PHYSICAL_COUNTING + "(/[0-9]+)?");
            boolean count = "POST".equalsIgnoreCase(method) && uri.matches(PHYSICAL_COUNTING + "/[0-9]+/count");
            return !normalized.isBlank() && (read || count);
        }
        if (isEmployeeSelfService(method, uri)) {
            // Self-service (decision 2026-12-03): any role sees its own payslips and asks for its own vacations;
            // the HR services filter to the employee linked to the account.
            return !normalized.isBlank();
        }
        if ("GET".equalsIgnoreCase(method) && uri.matches("/api/manufacturing/boms(/[0-9]+)?")) {
            // PLANO_PRODUCAO_SPEC (decision 2026-12-20): the production plan is for sellers and is built from the recipes
            // (BOMs), so a seller reads them; creating or changing a recipe stays with management.
            return manager || "SELLER".equals(normalized);
        }
        if (MANAGER_AREAS.stream().anyMatch(area -> matches(uri, area))) {
            return manager;
        }
        boolean seller = "SELLER".equals(normalized) || manager;
        if (matches(uri, "/api/comercial/delivery-guides") || matches(uri, "/api/inventory/transfers")) {
            return seller; // 2026-12-31: a seller issues them (SellerWritePolicy: create only); a manager decides.
        }
        // Change counter for auto-refresh: any authenticated role of the company may poll it.
        if (matches(uri, "/api/subscription") && !"GET".equalsIgnoreCase(method)) {
            // Renewing and paying the company's subscription is the administrator's (ADMIN returned above).
            return false;
        }
        if (matches(uri, "/api/license") || matches(uri, "/api/subscription") || matches(uri, "/api/changes")
                || matches(uri, "/api/comercial/document-scope")) {
            return !normalized.isBlank();
        }
        if (matches(uri, "/api/dashboard") || matches(uri, "/api/crm") || matches(uri, "/api/support/tickets")) {
            return seller;
        }
        if (READ_SELLER_WRITE_MANAGER_AREAS.stream().anyMatch(area -> matches(uri, area))) {
            return "GET".equalsIgnoreCase(method) ? seller : manager;
        }
        if (matches(uri, "/api/exceptions")) {
            return manager;
        }
        if (matches(uri, "/api/weighbridge")) {
            return seller;
        }
        if (matches(uri, "/api/variants")) {
            return "GET".equalsIgnoreCase(method) ? seller : manager;
        }
        if (matches(uri, "/api/returnables")) {
            boolean managerOnly = "PUT".equalsIgnoreCase(method) || uri.endsWith("/charges");
            return managerOnly ? manager : seller;
        }
        if (matches(uri, "/api/consignments")) {
            return uri.endsWith("/settle") ? manager : seller;
        }
        if (matches(uri, "/api/custom-orders")) {
            return seller;
        }
        if (matches(uri, "/api/production-plans")) {
            return seller;
        }
        if (matches(uri, "/api/expiry")) {
            boolean managerOnly = "PUT".equalsIgnoreCase(method) || uri.contains("/markdowns");
            return managerOnly ? manager : seller;
        }
        if (matches(uri, "/api/butchery")) {
            boolean managerOnly = "PUT".equalsIgnoreCase(method) || uri.endsWith("/cancel");
            return managerOnly ? manager : seller;
        }
        if (matches(uri, "/api/advances")) {
            return "GET".equalsIgnoreCase(method) ? seller : manager;
        }
        if (matches(uri, "/api/projects")) {
            return "DELETE".equalsIgnoreCase(method) ? manager : seller;
        }
        if (matches(uri, "/api/bulk-stock")) {
            boolean managerOnly = ("PUT".equalsIgnoreCase(method) && uri.endsWith("/settings"))
                    || uri.endsWith("/approve") || uri.endsWith("/reject");
            return managerOnly ? manager : seller;
        }
        if (matches(uri, "/api/pickups")) {
            // LC2-06/LC2-09: provisional-slip incidents are for management only.
            return uri.endsWith("/cancel") || matches(uri, "/api/pickups/incidents") ? manager : seller;
        }
        if (matches(uri, "/api/promotions")) {
            return "GET".equalsIgnoreCase(method) ? seller : manager;
        }
        if (matches(uri, "/api/comercial/quotations")) {
            return seller;
        }
        if (matches(uri, "/api/pos")) {
            return seller && (!matches(uri, "/api/pos/returns") || manager);
        }
        if (matches(uri, "/api/comercial/orders")) {
            return uri.matches(".*/(approve|reject|cancel|transfer)$") ? manager : seller;
        }
        if (matches(uri, "/api/comercial/pos-sales")) {
            // The POS sales list and its day totals (no costs): the seller's own counter screen.
            return "GET".equalsIgnoreCase(method) ? seller : manager;
        }
        if (matches(uri, "/api/comercial/invoices")) {
            return seller; // 2026-12-31: a seller invoices; SellerWritePolicy keeps cancelling and the rest to managers.
        }
        if (matches(uri, "/api/comercial/products") || matches(uri, "/api/product-categories")
                || matches(uri, "/api/online-shop/products")) {
            return "GET".equalsIgnoreCase(method) ? seller : manager;
        }
        if (matches(uri, "/api/online-shop/orders")) {
            // LO-UI-03: the sales roles read the online orders still to be billed (bell); nothing to change here.
            return seller && "GET".equalsIgnoreCase(method);
        }
        if (matches(uri, "/api/comercial/clients")) {
            return "DELETE".equalsIgnoreCase(method) ? manager : seller;
        }
        if (matches(uri, "/api/inventory")) {
            return "GET".equalsIgnoreCase(method) ? seller : manager;
        }
        if (matches(uri, "/api/print")) {
            return allowsPrint(seller, manager, uri);
        }
        return manager && isExplicitlyClassified(method, uri);
    }

    /**
     * Tells whether an HTTP mapping was consciously included in the matrix. It is separate from
     * {@link #allows(String, String, String)} so the harness can detect new endpoints without
     * confusing "denied" with "forgotten".
     */
    public static boolean isExplicitlyClassified(String method, String uri) {
        if (method == null || method.isBlank() || uri == null || uri.isBlank()) {
            return false;
        }
        return EXPLICIT_AREAS.stream().anyMatch(area -> matches(uri, area));
    }

    private static boolean allowsPrint(boolean seller, boolean manager, String uri) {
        if (manager) {
            return true;
        }
        if (!seller) {
            return false;
        }
        // A table export prints the rows the screen already shows, so a seller may export what it can see.
        return matches(uri, "/api/print/table")
                || matches(uri, "/api/print/invoice")
                || matches(uri, "/api/print/order")
                || matches(uri, "/api/print/quotation")
                || matches(uri, "/api/print/receipt")
                || matches(uri, "/api/print/pos-z-report")
                || matches(uri, "/api/print/pos-voucher")
                || matches(uri, "/api/print/product-label")
                || uri.matches("/api/print/(delivery-guide|guide|stock-transfer)/.+") // 2026-12-31: guides a seller issues
                || matches(uri, "/api/print/status");
    }

    private static boolean matches(String uri, String area) {
        return uri.equals(area) || uri.startsWith(area + "/");
    }
}
