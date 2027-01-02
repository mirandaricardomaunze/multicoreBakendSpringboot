package mz.multicore.erp.gui.sector;

import mz.multicore.erp.modules.activity.dto.MenuModuleOptionDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** MV-UI-03, docs/MODULOS_VISIVEIS_SPEC.md. */
class MenuModuleSelectionTest {

    private static final List<MenuModuleOptionDTO> MODULES = List.of(
            new MenuModuleOptionDTO("stock", "Stock", "", false, List.of("BUTCHER", "SERVICES")),
            new MenuModuleOptionDTO("manufacturing", "Produção", "", true, List.of("BUTCHER")),
            new MenuModuleOptionDTO("fleet", "Frotas", "", true, List.of("GAS")),
            new MenuModuleOptionDTO("assets", "Activos", "", true, List.of()));

    private static MenuModuleSelection loaded(List<String> inUse, List<String> stored) {
        MenuModuleSelection selection = new MenuModuleSelection();
        selection.load(MODULES, inUse, stored);
        return selection;
    }

    @Test
    @DisplayName("Opening the screen changes nothing for a company that never chose")
    void nothingChangesByItself() {
        MenuModuleSelection selection = loaded(List.of(), null);
        assertThat(selection.changed()).isFalse();
        assertThat(selection.toRequest()).isNull();
    }

    @Test
    @DisplayName("Changing sector suggests its modules and keeps those with records")
    void suggestionFollowsSectorAndRecords() {
        MenuModuleSelection selection = loaded(List.of("assets"), null);
        selection.profilesChanged(Set.of("BUTCHER"));
        assertThat(selection.toRequest()).containsExactly("fleet");
        selection.profilesChanged(Set.of("BUTCHER", "GAS"));
        assertThat(selection.changed()).isFalse();
    }

    @Test
    @DisplayName("A stored or manual choice is only replaced on request")
    void choiceIsRespected() {
        MenuModuleSelection stored = loaded(List.of(), List.of("stock"));
        stored.profilesChanged(Set.of("BUTCHER"));
        assertThat(stored.toRequest()).containsExactly("stock");
        stored.suggest(Set.of("BUTCHER"));
        assertThat(stored.toRequest()).containsExactlyInAnyOrder("fleet", "assets");
        stored.reset();
        assertThat(stored.toRequest()).containsExactly("stock");

        MenuModuleSelection manual = loaded(List.of(), null);
        manual.setVisible("stock", false);
        manual.profilesChanged(Set.of("GAS"));
        assertThat(manual.toRequest()).containsExactly("stock");
    }

    @Test
    @DisplayName("Turning everything back on is sent as an empty list, not as no choice")
    void everythingVisibleIsAChoice() {
        MenuModuleSelection selection = loaded(List.of(), List.of("fleet"));
        selection.setVisible("fleet", true);
        assertThat(selection.toRequest()).isEmpty();
    }
}
