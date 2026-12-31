package mz.multicore.erp.desktop.session;

import mz.multicore.erp.architecture.security.CurrentUserContext;

import java.util.Locale;

/**
 * The role of whoever is logged in <b>on this client</b>, to decide what to draw.
 *
 * <p><b>This is not a security check, and that distinction is the reason this class exists.</b>
 * What is allowed is decided by the backend, which verifies the role on the HTTP request; what is decided
 * here is only whether it is worth showing a button or asking for data the server will refuse. A
 * client asking itself whether it is a manager always answers whatever suits it - so the
 * answer can only govern pixels.
 *
 * <p>Before this, the desktop called the backend's {@code PermissionGuard}, which lived in the
 * shared artefact. It worked, but it put the authorisation vocabulary inside the jar installed on every
 * customer machine, and made it easy for someone to "check the permission" on the client and believe they
 * had done something. See docs/MULTI_MODULE_ARCHITECTURE_SPEC.md §3.
 *
 * <p>The role comes from {@link CurrentUserContext}, which the desktop itself populates at login. Session context
 * is shared vocabulary; the authorisation decision is not.
 */
public final class SignedInUser {

    public static final String SUPERADMIN = "SUPERADMIN";

    private static final String SELF_APPROVAL_REASON =
            "Criado por si: tem de ser aprovado por outro Gestor ou por um Administrador.";

    private SignedInUser() {
    }

    /** Papel activo, em maiúsculas e nunca nulo. */
    public static String role() {
        String role = CurrentUserContext.getRole();
        return role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
    }

    public static boolean isAdmin() {
        return "ADMIN".equals(role());
    }

    public static boolean isManagerOrAdmin() {
        String role = role();
        return "ADMIN".equals(role) || "MANAGER".equals(role);
    }

    public static boolean isSellerOrAbove() {
        String role = role();
        return "SELLER".equals(role) || "MANAGER".equals(role) || "ADMIN".equals(role);
    }

    /**
     * Whether to show actions that change, delete, cancel, void or approve records (decision 2026-12-26). A seller
     * only creates sales documents; the server refuses the rest (SellerWritePolicy), so the button is not drawn.
     */
    public static boolean canChangeRecords() {
        return !"SELLER".equals(role());
    }

    /**
     * Why the signed-in user may not approve nor reject a document, given its creator, or null when nothing stops them
     * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.6). An administrator always decides.
     */
    public static String selfApprovalReason(String creator) {
        CurrentUserContext.UserSession session = CurrentUserContext.findCurrentUser();
        if (session == null || session.username() == null || creator == null || isAdmin()) return null;
        String author = creator.trim();
        return !author.isEmpty() && author.equalsIgnoreCase(session.username().trim()) ? SELF_APPROVAL_REASON : null;
    }

    public static boolean canNavigate(String role, String cardName) {
        if ("SUPERADMIN".equalsIgnoreCase(role)) {
            return "plataforma".equals(cardName);
        }
        if ("ADMIN".equalsIgnoreCase(role) || "MANAGER".equalsIgnoreCase(role)) {
            return true;
        }
        if ("SELLER".equalsIgnoreCase(role)) {
            // Every module the seller's menu shows (MainFrameSidebarBuilder), sector ones included: before, a click on
            // Levantamentos, Obras, Talho and the like was refused here, so the menu seemed to do nothing.
            return java.util.Set.of("dashboard", "pos", "comercial", "clientes", "crm", "notifications",
                    "levantamentos", "obras", "talho", "validades", "plano-producao", "agenda-encomendas",
                    "consignacao", "vasilhame", "bascula", "stock").contains(cardName); // stock: levels and transfers
        }
        return java.util.Set.of("dashboard", "notifications").contains(cardName);
    }

    public static boolean isSuperAdmin() {
        return SUPERADMIN.equals(role());
    }

    public static boolean canAccessForensicAudit() {
        return isManagerOrAdmin();
    }

    public static boolean canAccessCashFlowForecast() {
        return isManagerOrAdmin();
    }

    public static boolean canAccessSystemMonitoring() {
        return isAdmin();
    }

    public static boolean canApproveStockWaste() {
        return isManagerOrAdmin();
    }

    public static boolean canManageCompanySettings() {
        return isAdmin();
    }
}
