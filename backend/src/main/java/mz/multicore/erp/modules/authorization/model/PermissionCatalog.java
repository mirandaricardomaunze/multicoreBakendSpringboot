package mz.multicore.erp.modules.authorization.model;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Every permission that exists (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.1): each {@link PermissionArea} with the
 * actions it supports. A new permission is a change to the area, never to this class.
 */
public final class PermissionCatalog {

    private static final List<Permission> ALL = Arrays.stream(PermissionArea.values())
            .flatMap(area -> area.actions().stream().map(action -> new Permission(area, action)))
            .toList();

    private static final Map<String, Permission> BY_KEY =
            ALL.stream().collect(Collectors.toUnmodifiableMap(Permission::key, Function.identity()));

    private PermissionCatalog() {
    }

    /** All permissions, in matrix order. */
    public static List<Permission> all() {
        return ALL;
    }

    /** The permission with this exact key; empty when there is none, so an unknown key never grants anything. */
    public static Optional<Permission> find(String key) {
        return key == null ? Optional.empty() : Optional.ofNullable(BY_KEY.get(key));
    }
}
