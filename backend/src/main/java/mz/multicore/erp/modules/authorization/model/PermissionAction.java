package mz.multicore.erp.modules.authorization.model;

/** What a role may do inside a {@link PermissionArea}: the columns of the permission matrix. */
public enum PermissionAction {

    VIEW("view", "Ver"),
    CREATE("create", "Criar"),
    UPDATE("update", "Alterar"),
    /** Covers every way of undoing a record: cancel, void, return or delete. */
    CANCEL("cancel", "Cancelar ou anular"),
    APPROVE("approve", "Aprovar"),
    EXPORT("export", "Exportar"),
    GRANT_CREDIT("grantCredit", "Dar crédito"),
    /** Seeing what every user created, and not only one's own. */
    VIEW_ALL("viewAll", "Ver os de todos");

    private final String key;
    private final String label;

    PermissionAction(String key, String label) {
        this.key = key;
        this.label = label;
    }

    /** Stable identifier, the second half of a permission key. */
    public String key() {
        return key;
    }

    /** Text shown to the user. */
    public String label() {
        return label;
    }
}
