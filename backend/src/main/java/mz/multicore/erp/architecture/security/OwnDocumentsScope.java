package mz.multicore.erp.architecture.security;

import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionAction;
import mz.multicore.erp.modules.authorization.model.PermissionArea;

import java.util.Locale;

/**
 * Which sales documents a user sees (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7): the ones they created, or all of them
 * with {@code documents.viewAll}, which the manager and the administrator have. Pure rule: it receives the user and the
 * creator of each document, and does not check whether the user may open the screen at all.
 */
public final class OwnDocumentsScope {

    private static final Permission VIEW_ALL = new Permission(PermissionArea.DOCUMENTS, PermissionAction.VIEW_ALL);

    private final String username;
    private final boolean everything;

    private OwnDocumentsScope(String username, boolean everything) {
        this.username = username;
        this.everything = everything;
    }

    public static OwnDocumentsScope of(UserSession viewer) {
        return new OwnDocumentsScope(viewer.username(), viewer.has(VIEW_ALL));
    }

    /** Whether every document is seen, so a query needs no creator filter. */
    public boolean includesEverything() {
        return everything;
    }

    /**
     * The creator a paged query must match, in lower case and without surrounding spaces, for whoever does not see
     * everything. Empty when the user cannot own documents: the query must then return nothing, as {@link #includes} does.
     */
    public String ownCreator() {
        return CreatorStamp.hasRealCreator(username) ? username.trim().toLowerCase(Locale.ROOT) : "";
    }

    /** A document without a real creator belongs to nobody, so only who sees everything sees it. */
    public boolean includes(String creator) {
        return everything || CreatorStamp.isCreatedBy(creator, username);
    }
}
