package mz.multicore.erp.modules.authorization.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Says in words which permissions a change switched on and off (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.5). An audit
 * entry has a limited size, so a large change takes several, each starting with the same headline.
 */
public final class RoleChangeDescription {

    /** Size of the details of an audit entry. */
    private static final int MAX_LENGTH = 1000;

    private final String headline;
    private final List<String> entries = new ArrayList<>();
    private StringBuilder current;

    private RoleChangeDescription(String headline) {
        this.headline = headline;
        this.current = new StringBuilder(headline);
    }

    /** At least one entry, in matrix order; only the headline when the permissions are the same. */
    public static List<String> of(String headline, Set<Permission> before, Set<Permission> after) {
        RoleChangeDescription description = new RoleChangeDescription(headline);
        description.append(" Permissões ligadas: ", onlyIn(after, before));
        description.append(" Permissões desligadas: ", onlyIn(before, after));
        description.entries.add(description.current.toString());
        return List.copyOf(description.entries);
    }

    private void append(String title, Map<PermissionArea, Set<PermissionAction>> changes) {
        String separator = title;
        for (var change : changes.entrySet()) {
            String text = change.getKey().label() + change.getValue().stream().map(PermissionAction::label)
                    .collect(Collectors.joining(", ", " (", ")"));
            if (current.length() + separator.length() + text.length() >= MAX_LENGTH) {
                entries.add(separator.equals(title) ? current.toString() : current + ".");
                current = new StringBuilder(headline);
                separator = title;
            }
            current.append(separator).append(text);
            separator = "; ";
        }
        if (!changes.isEmpty()) {
            current.append('.');
        }
    }

    private static Map<PermissionArea, Set<PermissionAction>> onlyIn(Set<Permission> some, Set<Permission> others) {
        return some.stream().filter(permission -> !others.contains(permission)).collect(Collectors.groupingBy(
                Permission::area, TreeMap::new,
                Collectors.mapping(Permission::action, Collectors.toCollection(TreeSet::new))));
    }
}
