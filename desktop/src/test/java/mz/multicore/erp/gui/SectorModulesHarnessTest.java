package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.*;
import mz.multicore.erp.gui.components.CollapsibleSidebar;
import mz.multicore.erp.gui.components.SidebarNavItem;
import mz.multicore.erp.gui.sector.ActivityCapabilities;
import mz.multicore.erp.gui.sector.ModulePage;
import mz.multicore.erp.modules.activity.dto.CompanyActivityDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Sector modules as first-class screens: own cards, titles, sidebar entries and profile-driven menu. */
class SectorModulesHarnessTest {

    /** applyCapabilities feeds the app-wide ActivityCapabilities; clear it so later tests see no profile. */
    @AfterEach
    void clearActivityCapabilities() {
        mz.multicore.erp.gui.sector.ActivityCapabilities.apply(List.of());
    }


    private static SectorModules modules() {
        return SectorModules.create(null, null, null, mock(ComercialApiClient.class), mock(InventoryApiClient.class),
                mock(PromotionApiClient.class), null, mock(UnitsApiClient.class), mock(PricingApiClient.class),
                mock(PickupApiClient.class), mock(BulkStockApiClient.class), mock(ProjectsApiClient.class),
                mock(FinanceApiClient.class), mock(ProductionApiClient.class),
                new SectorApiClients(mock(AdvancesApiClient.class), mock(ButcheryApiClient.class), mock(ExpiryApiClient.class),
                        mock(ProductionPlanApiClient.class), mock(CustomOrdersApiClient.class),
                        mock(ConsignmentApiClient.class), mock(ReturnablesApiClient.class),
                        mock(VariantsApiClient.class), mock(WeighbridgeApiClient.class),
                        mock(ExceptionsApiClient.class)));
    }

    @Test
    @DisplayName("SM-01: Preços, Levantamentos, Obras and Adiantamentos are their own pages with a module header")
    void modulesHaveOwnPages() {
        Map<String, JComponent> cards = new LinkedHashMap<>();
        modules().registerCards((page, card) -> cards.put(card, page));
        assertThat(cards.keySet()).containsExactlyInAnyOrder("precos", "levantamentos", "obras", "adiantamentos", "talho", "validades", "plano-producao", "agenda-encomendas", "consignacao", "vasilhame", "variantes", "bascula", "excepcoes");
        cards.values().forEach(page -> assertThat(page).isInstanceOf(ModulePage.class));
        assertThat(MainFrameModuleTitles.titleFor("levantamentos")).isEqualTo("Levantamentos");
        assertThat(MainFrameModuleTitles.titleFor("obras")).isEqualTo("Obras");
        assertThat(MainFrameModuleTitles.titleFor("precos")).isEqualTo("Preços");
        assertThat(MainFrameModuleTitles.titleFor("adiantamentos")).isEqualTo("Adiantamentos");
        assertThat(MainFrameModuleTitles.titleFor("stock")).isEqualTo("Stock");
    }

    @Test
    @DisplayName("SM-02: Sellers see Levantamentos and Obras but not Preços nor Adiantamentos (they issue invoices)")
    void sellerSidebar() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = new CollapsibleSidebar("MULTICORE", "Teste");
        modules.addSidebarItem(sidebar, SectorModules.PICKUPS, true, card -> { });
        modules.addSidebarItem(sidebar, SectorModules.PROJECTS, true, card -> { });
        modules.addSidebarItem(sidebar, SectorModules.PRICES, true, card -> { });
        modules.addSidebarItem(sidebar, SectorModules.ADVANCES, true, card -> { });
        List<SidebarNavItem> items = sidebar.getNavItems();
        assertThat(items).hasSize(2);
    }

    @Test
    @DisplayName("SM-03: The activity profile hides modules the business does not use; no profile shows all")
    void profileDrivesMenu() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = new CollapsibleSidebar("MULTICORE", "Teste");
        for (String card : List.of(SectorModules.PRICES, SectorModules.PICKUPS, SectorModules.PROJECTS, SectorModules.ADVANCES)) {
            modules.addSidebarItem(sidebar, card, false, c -> { });
        }
        List<SidebarNavItem> items = sidebar.getNavItems();
        modules.applyCapabilities(List.of("PRICE_LISTS"));
        assertThat(items.stream().filter(SidebarNavItem::isVisible).count()).as("general retail: only Preços").isEqualTo(1);
        modules.applyCapabilities(List.of("PRICE_LISTS", "PENDING_PICKUP", "CUSTOMER_PROJECTS"));
        assertThat(items.stream().filter(SidebarNavItem::isVisible).count()).as("building materials: three").isEqualTo(3);
        modules.applyCapabilities(List.of("PRICE_LISTS", "ADVANCE_PAYMENTS"));
        assertThat(items.stream().filter(SidebarNavItem::isVisible).count()).as("bakery: prices and advances").isEqualTo(2);
        modules.applyCapabilities(List.of());
        assertThat(items.stream().filter(SidebarNavItem::isVisible).count()).as("unknown profile: show all").isEqualTo(4);
    }

    @Test
    @DisplayName("SM-06: A company that never saved a profile sees every module, although the server reports Comércio geral")
    void unconfiguredCompanyIsNotRestricted() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = new CollapsibleSidebar("MULTICORE", "Teste");
        for (String card : List.of(SectorModules.PRICES, SectorModules.PICKUPS, SectorModules.PROJECTS, SectorModules.ADVANCES)) {
            modules.addSidebarItem(sidebar, card, false, c -> { });
        }
        List<SidebarNavItem> items = sidebar.getNavItems();
        modules.applyProfile(new CompanyActivityDTO(1L, false, List.of("GENERAL_RETAIL"), List.of("PRICE_LISTS")));
        assertThat(items).allMatch(SidebarNavItem::isVisible);
        assertThat(ActivityCapabilities.enabled(ActivityCapabilities.MULTI_UNIT_SALES)).isTrue();

        modules.applyProfile(new CompanyActivityDTO(1L, true, List.of("GENERAL_RETAIL"), List.of("PRICE_LISTS")));
        assertThat(items.stream().filter(SidebarNavItem::isVisible).count()).as("saved Comércio geral: only Preços").isEqualTo(1);
        assertThat(ActivityCapabilities.enabled(ActivityCapabilities.MULTI_UNIT_SALES)).isFalse();
    }

    @Test
    @DisplayName("SM-07: Switching company replaces the previous company's profile; an unreadable profile shows everything")
    void companySwitchReplacesProfile() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = new CollapsibleSidebar("MULTICORE", "Teste");
        modules.addSidebarItem(sidebar, SectorModules.BUTCHERY, false, c -> { });
        modules.addSidebarItem(sidebar, SectorModules.PICKUPS, false, c -> { });
        SidebarNavItem talho = sidebar.getNavItems().get(0);
        SidebarNavItem pickups = sidebar.getNavItems().get(1);

        modules.applyProfile(new CompanyActivityDTO(1L, true, List.of("BUTCHER"), List.of("CARCASS_BREAKDOWN")));
        assertThat(talho.isVisible()).isTrue();
        assertThat(pickups.isVisible()).isFalse();

        modules.applyProfile(new CompanyActivityDTO(2L, true, List.of("BUILDING_MATERIALS"), List.of("PENDING_PICKUP")));
        assertThat(talho.isVisible()).as("company B is not a butcher").isFalse();
        assertThat(pickups.isVisible()).isTrue();

        modules.applyProfileAsync(sidebar);  // no activity client here: the profile cannot be read
        assertThat(talho.isVisible()).as("no stale profile from the previous company").isTrue();
        assertThat(pickups.isVisible()).isTrue();
    }

    @Test
    @DisplayName("SM-08: When the profile turns off the module on screen, the frame is told to leave it; other pages stay")
    void hidingTheOpenModuleLeavesIt() {
        SectorModules modules = modules();
        java.awt.CardLayout layout = new java.awt.CardLayout();
        javax.swing.JPanel content = new javax.swing.JPanel(layout);
        modules.registerCards((page, card) -> content.add(page, card));
        List<String> left = new java.util.ArrayList<>();
        modules.onActiveModuleHidden(left::add);

        layout.show(content, SectorModules.BUTCHERY);
        modules.applyCapabilities(List.of("CARCASS_BREAKDOWN"));
        assertThat(left).as("Talho still in the profile").isEmpty();

        modules.applyCapabilities(List.of("PENDING_PICKUP"));
        assertThat(left).containsExactly(SectorModules.BUTCHERY);

        left.clear();
        layout.show(content, SectorModules.EXCEPTIONS);
        modules.applyCapabilities(List.of("PRICE_LISTS"));
        assertThat(left).as("Excepções has no capability").isEmpty();
    }

    @Test
    @DisplayName("SM-04: Talho shows only for the butcher capability; a bakery with production does not see it")
    void butcheryFollowsItsOwnCapability() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = new CollapsibleSidebar("MULTICORE", "Teste");
        modules.addSidebarItem(sidebar, SectorModules.BUTCHERY, true, c -> { });
        SidebarNavItem talho = sidebar.getNavItems().get(0);
        modules.applyCapabilities(List.of("PRODUCTION", "CUSTOM_ORDERS"));
        assertThat(talho.isVisible()).isFalse();
        modules.applyCapabilities(List.of("CARCASS_BREAKDOWN"));
        assertThat(talho.isVisible()).isTrue();
        assertThat(MainFrameModuleTitles.titleFor("talho")).isEqualTo("Talho");
    }

    @Test
    @DisplayName("SM-05: Excepções has no capability, so every manager sees it whatever the activity profile")
    void exceptionsAlwaysVisibleToManagers() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = new CollapsibleSidebar("MULTICORE", "Teste");
        modules.addSidebarItem(sidebar, SectorModules.EXCEPTIONS, false, c -> { });
        modules.addSidebarItem(sidebar, SectorModules.EXCEPTIONS, true, c -> { });
        assertThat(sidebar.getNavItems()).as("not for sellers").hasSize(1);
        modules.applyCapabilities(List.of("PRICE_LISTS"));
        assertThat(sidebar.getNavItems().get(0).isVisible()).isTrue();
    }
}
