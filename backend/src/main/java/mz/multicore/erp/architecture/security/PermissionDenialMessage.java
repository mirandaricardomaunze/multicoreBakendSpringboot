package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.PermissionDeniedException;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Message of a request {@link ApiRolePolicy} refuses:
 * "Sem permissão. O seu perfil não pode cancelar cotações. Peça a um Gestor ou Administrador."
 * The action comes from the method and the last path segment, the area from the path.
 */
final class PermissionDenialMessage {

    private static final Map<String, String> VERBS = Map.ofEntries(
            Map.entry("cancel", "cancelar"), Map.entry("void", "anular"), Map.entry("approve", "aprovar"),
            Map.entry("reject", "recusar"), Map.entry("bill", "faturar"), Map.entry("fulfillment-bill", "faturar"),
            Map.entry("convert-to-invoice", "faturar"), Map.entry("convert", "converter"), Map.entry("close", "fechar"), Map.entry("reopen", "reabrir"),
            Map.entry("extend", "prolongar"), Map.entry("accept", "registar a decisão sobre"),
            Map.entry("send", "marcar como enviadas"), Map.entry("settle", "liquidar"), Map.entry("deliver", "entregar"),
            Map.entry("mark-paid", "pagar"), Map.entry("renew", "renovar"), Map.entry("status", "mudar o estado de"));

    /** Most specific prefix first. */
    private static final Map<String, String> AREAS = new LinkedHashMap<>();

    static {
        AREAS.put("/api/comercial/quotations", "cotações");
        AREAS.put("/api/comercial/orders", "encomendas");
        AREAS.put("/api/comercial/invoices", "faturas");
        AREAS.put("/api/comercial/receipts", "recibos");
        AREAS.put("/api/comercial/clients", "clientes");
        AREAS.put("/api/comercial/products", "artigos");
        AREAS.put("/api/comercial", "documentos comerciais");
        AREAS.put("/api/pos/returns", "devoluções no caixa");
        AREAS.put("/api/pos", "movimentos de caixa");
        AREAS.put("/api/hr/payslips", "salários");
        AREAS.put("/api/hr", "recursos humanos");
        AREAS.put("/api/accounting", "a contabilidade");
        AREAS.put("/api/finance", "a tesouraria");
        AREAS.put("/api/fiscal", "a área fiscal");
        AREAS.put("/api/purchases", "compras");
        AREAS.put("/api/inventory", "o stock");
        AREAS.put("/api/crm", "a assistência técnica");
        AREAS.put("/api/subscription", "a subscrição da empresa");
        AREAS.put("/api/users", "utilizadores");
        AREAS.put("/api/company-roles", "perfis");
        AREAS.put("/api/approvals", "aprovações");
        AREAS.put("/api/audit/permission-denials", "as recusas de permissão");
    }

    private PermissionDenialMessage() {}

    static String forRequest(String method, String uri) {
        String path = uri == null ? "" : uri.split("\\?", 2)[0];
        String area = AREAS.entrySet().stream().filter(e -> path.equals(e.getKey()) || path.startsWith(e.getKey() + "/"))
                .map(Map.Entry::getValue).findFirst().orElse("esta área");
        String action = verb(method, path) + " " + area;
        String whomToAsk = ApiRolePolicy.allows("MANAGER", method, uri) ? PermissionGuard.MANAGER_OR_ADMIN : "um Administrador";
        return PermissionDeniedException.message(action, whomToAsk);
    }

    private static String verb(String method, String path) {
        String m = method == null ? "GET" : method.toUpperCase(Locale.ROOT);
        if ("GET".equals(m)) return "ver";
        if ("DELETE".equals(m)) return "apagar";
        String last = path.substring(path.lastIndexOf('/') + 1);
        if (VERBS.containsKey(last)) return VERBS.get(last);
        return "POST".equals(m) && !last.matches("\\d+") && path.split("/").length <= 4 ? "registar" : "alterar";
    }
}
