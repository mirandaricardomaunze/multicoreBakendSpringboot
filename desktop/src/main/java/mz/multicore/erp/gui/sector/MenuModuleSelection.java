package mz.multicore.erp.gui.sector;

import mz.multicore.erp.modules.activity.dto.MenuModuleOptionDTO;

import java.util.*;

/**
 * Menu modules being chosen for a company ({@code docs/MODULOS_VISIVEIS_SPEC.md}). While the company has no stored
 * choice, changing its sectors applies the suggestion; after a stored or manual choice only {@link #suggest} does.
 */
final class MenuModuleSelection {

    private List<MenuModuleOptionDTO> modules = List.of();
    private Set<String> inUse = Set.of();
    private Set<String> saved = Set.of();
    private boolean chosen;
    private boolean manual;
    private final Set<String> hidden = new LinkedHashSet<>();

    /** {@code storedHidden} is null when the company never chose. */
    void load(List<MenuModuleOptionDTO> modules, Collection<String> inUse, Collection<String> storedHidden) {
        this.modules = modules == null ? List.of() : List.copyOf(modules);
        this.inUse = Set.copyOf(inUse);
        saved(storedHidden);
    }

    void saved(Collection<String> storedHidden) {
        chosen = storedHidden != null;
        saved = chosen ? Set.copyOf(storedHidden) : Set.of();
        reset();
    }

    void reset() {
        manual = false;
        hidden.clear();
        hidden.addAll(saved);
    }

    void profilesChanged(Set<String> profiles) {
        if (!chosen && !manual) suggest(profiles);
    }

    /** Hides the optional modules that no chosen sector uses and that hold no records; shows all the others. */
    void suggest(Set<String> profiles) {
        hidden.clear();
        for (MenuModuleOptionDTO module : modules) {
            if (module.optional() && !inUse.contains(module.code())
                    && Collections.disjoint(module.suggestedProfiles(), profiles)) hidden.add(module.code());
        }
    }

    void setVisible(String code, boolean visible) {
        manual = true;
        if (visible) hidden.remove(code); else hidden.add(code);
    }

    List<MenuModuleOptionDTO> modules() {
        return modules;
    }

    boolean visible(String code) {
        return !hidden.contains(code);
    }

    boolean inUse(String code) {
        return inUse.contains(code);
    }

    boolean changed() {
        return !hidden.equals(saved);
    }

    /** What to send on save: null leaves a company that never chose as it is. */
    List<String> toRequest() {
        return chosen || changed() ? List.copyOf(hidden) : null;
    }
}
