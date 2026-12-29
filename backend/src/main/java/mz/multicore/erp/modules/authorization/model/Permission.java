package mz.multicore.erp.modules.authorization.model;

/** One cell of the permission matrix: an action that exists in an area. */
public record Permission(PermissionArea area, PermissionAction action) {

    public Permission {
        if (!area.actions().contains(action)) {
            throw new IllegalArgumentException("Area " + area.key() + " has no action " + action.key());
        }
    }

    /** Stable {@code domain.action} key, for example {@code orders.approve}. */
    public String key() {
        return area.key() + "." + action.key();
    }
}
