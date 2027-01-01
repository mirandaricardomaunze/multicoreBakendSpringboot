package mz.multicore.erp.modules.activity.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.activity.model.ActivityProfile;
import mz.multicore.erp.modules.activity.model.MenuModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** MV-01, docs/MODULOS_VISIVEIS_SPEC.md. */
class MenuModuleRulesTest {

    @Test
    @DisplayName("MV-01: Unique codes, and essential modules cannot be hidden")
    void essentialModulesAreNotListed() {
        List<String> codes = Arrays.stream(MenuModule.values()).map(MenuModule::code).toList();
        assertThat(codes).doesNotHaveDuplicates().doesNotContain("dashboard", "comercial", "clientes", "financeiro",
                "fiscal", "approvals", "notifications", "config");
        assertThatThrownBy(() -> CompanyMenuModuleService.parse(List.of("fiscal"))).isInstanceOf(BusinessRuleException.class);
        assertThat(CompanyMenuModuleService.parse(List.of("fleet"))).containsExactly(MenuModule.FLEET);
    }

    @Test
    @DisplayName("MV-01: Optional modules are suggested only to the sectors that use them")
    void suggestionsFollowTheSector() {
        assertThat(MenuModule.MANUFACTURING.suggestedProfiles()).contains(ActivityProfile.BUTCHER, ActivityProfile.BAKERY)
                .doesNotContain(ActivityProfile.SERVICES, ActivityProfile.GROCERY);
        assertThat(MenuModule.FLEET.suggestedProfiles()).contains(ActivityProfile.GAS).doesNotContain(ActivityProfile.BUTCHER);
        assertThat(MenuModule.RECURRING.suggestedProfiles()).containsExactly(ActivityProfile.SERVICES);
        assertThat(MenuModule.ASSETS.suggestedProfiles()).isEmpty();
        assertThat(Arrays.stream(MenuModule.values()).filter(m -> !m.optional()))
                .allMatch(m -> m.suggestedProfiles().size() == ActivityProfile.values().length);
    }
}
