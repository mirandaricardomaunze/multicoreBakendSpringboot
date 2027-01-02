package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.*;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.gui.components.CollapsibleSidebar;
import mz.multicore.erp.gui.components.GlobalSearchDialog;
import mz.multicore.erp.gui.components.SidebarFavoritesManager;
import mz.multicore.erp.gui.components.SidebarNavItem;
import mz.multicore.erp.gui.sector.ActivityCapabilities;
import mz.multicore.erp.gui.sector.ModulePage;
import mz.multicore.erp.modules.activity.dto.CompanyActivityDTO;
import mz.multicore.erp.modules.activity.model.MenuModule;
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
    @DisplayName("MV-UI-01: The company's choice hides general entries; another company does not inherit it")
    void companyHidesGeneralModules() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = managerSidebar(modules);
        List<String> left = new java.util.ArrayList<>();
        modules.onActiveModuleHidden(left::add);

        modules.applyProfile(new CompanyActivityDTO(1L, true, List.of("SERVICES"), List.of("PRICE_LISTS"), List.of("fleet", "excepcoes")));
        assertThat(item(sidebar, "Gestão de Frotas").isAvailable()).isFalse();
        assertThat(item(sidebar, "Excepções").isAvailable()).isFalse();
        assertThat(item(sidebar, "Stock").isAvailable()).isTrue();
        var search = List.of(searchItem("mod_fleet"), searchItem("mod_stock"));
        assertThat(modules.withoutHidden(search)).extracting(GlobalSearchDialog.SearchItem::id).containsExactly("mod_stock");
        assertThat(left).as("no hidden module was open").isEmpty();

        modules.applyProfile(new CompanyActivityDTO(2L, true, List.of("SERVICES"), List.of("PRICE_LISTS")));
        assertThat(item(sidebar, "Gestão de Frotas").isAvailable()).as("company B never chose").isTrue();

        item(sidebar, "Gestão de Frotas").setActive(true);
        modules.applyProfile(new CompanyActivityDTO(1L, true, List.of("SERVICES"), List.of("PRICE_LISTS"), List.of("fleet")));
        assertThat(left).containsExactly("fleet");
    }

    @Test
    @DisplayName("MV-UI-02: Every module of the list exists in the manager's menu")
    void everyMenuModuleIsInTheSidebar() {
        for (MenuModule module : MenuModule.values()) {
            SectorModules modules = modules();
            CollapsibleSidebar sidebar = managerSidebar(modules);
            long before = sidebar.getNavItems().stream().filter(SidebarNavItem::isAvailable).count();
            modules.applyProfile(new CompanyActivityDTO(1L, false, List.of(), List.of(), List.of(module.code())));
            assertThat(sidebar.getNavItems().stream().filter(SidebarNavItem::isAvailable).count())
                    .as(module.code()).isEqualTo(before - 1);
        }
    }

    @Test
    @DisplayName("MV-UI-04: Favourites neither bring back a hidden module nor show an entry twice")
    void favouritesRespectHiddenModules() {
        SidebarFavoritesManager favourites = SidebarFavoritesManager.getInstance();
        List<String> original = favourites.getFavorites();
        try {
            favourites.setFavorites(List.of("Stock", "Gestão de Frotas"));
            SectorModules modules = modules();
            CollapsibleSidebar sidebar = managerSidebar(modules);
            CompanyActivityDTO hidesFleet = new CompanyActivityDTO(1L, true, List.of("SERVICES"), List.of("PRICE_LISTS"), List.of("fleet"));
            modules.applyProfile(hidesFleet);
            assertThat(shown(sidebar, "Stock")).as("only in the favourites").isEqualTo(1);
            assertThat(shown(sidebar, "Gestão de Frotas")).isZero();

            favourites.setFavorites(List.of("Stock"));
            assertThat(shown(sidebar, "Gestão de Frotas")).as("unmarking a favourite does not bring it back").isZero();

            modules.applyProfile(new CompanyActivityDTO(1L, true, List.of("SERVICES"), List.of("PRICE_LISTS"), List.of()));
            assertThat(shown(sidebar, "Gestão de Frotas")).isEqualTo(1);
        } finally {
            favourites.setFavorites(original);
        }
    }

    @Test
    @DisplayName("MV-UI-05: A hidden module leaves no gap in the menu")
    void hiddenModulesLeaveNoGap() {
        SectorModules modules = modules();
        CollapsibleSidebar sidebar = managerSidebar(modules);
        modules.applyProfile(new CompanyActivityDTO(1L, false, List.of(), List.of(), List.of()));
        java.awt.Component entry = item(sidebar, "Gestão de Frotas");
        java.awt.Container menu = entry.getParent();
        int entryHeight = entry.getPreferredSize().height + 2;
        int before = new javax.swing.BoxLayout(menu, javax.swing.BoxLayout.Y_AXIS).preferredLayoutSize(menu).height;
        modules.applyProfile(new CompanyActivityDTO(1L, false, List.of(), List.of(), List.of("fleet", "hr")));
        int after = new javax.swing.BoxLayout(menu, javax.swing.BoxLayout.Y_AXIS).preferredLayoutSize(menu).height;
        assertThat(before - after).isEqualTo(2 * entryHeight);
    }

    /** How many entries with this label the whole sidebar shows, favourites included. */
    private static long shown(java.awt.Container root, String label) {
        long count = 0;
        for (java.awt.Component child : root.getComponents()) {
            if (child instanceof SidebarNavItem entry) {
                if (entry.isVisible() && label.equals(entry.getLabel())) count++;
            } else if (child instanceof java.awt.Container container) {
                count += shown(container, label);
            }
        }
        return count;
    }

    private static GlobalSearchDialog.SearchItem searchItem(String id) {
        return new GlobalSearchDialog.SearchItem(id, id, "Módulos", null, null, null, () -> { }, List.of());
    }

    private static CollapsibleSidebar managerSidebar(SectorModules modules) {
        DesktopSession session = mock(DesktopSession.class);
        org.mockito.Mockito.when(session.activeRole()).thenReturn("MANAGER");
        return MainFrameSidebarBuilder.build(session, false, card -> { }, null, modules);
    }

    private static SidebarNavItem item(CollapsibleSidebar sidebar, String label) {
        return sidebar.getNavItems().stream().filter(i -> label.equals(i.getLabel())).findFirst().orElseThrow();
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
