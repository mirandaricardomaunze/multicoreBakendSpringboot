package mz.multicore.erp.architecture.security;

import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionArea;
import mz.multicore.erp.modules.authorization.model.RoutePermission;
import mz.multicore.erp.modules.authorization.service.RoutePermissionCatalog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PC-05: every route a company's user can call has its permission, and that permission says the same as the policy of
 * the base roles, so an own role never reaches a management route through a permission of the seller.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:role-policy-coverage;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("test")
class RoutePermissionCoverageHarnessTest {

    /** Without a company, or decided by something other than the user's role in it (see WebConfig). */
    private static final String OUTSIDE_COMPANY_ROLES = "[A-Z]+ /api/(auth|version|platform|monitoring|public|shop)(/.*)?";
    /** Shows only what the user already has on the screen, or how many times a document was printed. */
    private static final String PRINT_HELPERS = "[A-Z]+ /api/print/(table|status/.*)";
    /** The route lets in a role that the service refuses, and the permission follows the service (SPEC §5.2). */
    private static final String STRICTER_SERVICE = "[A-Z]+ /api/(support/tickets(/.*)?|performance/bonuses/\\{id}/.*"
            + "|intelligence/documents/\\{id}/(approve|reject))";
    private static final String USER_ADMINISTRATION = "[A-Z]+ /api/(users|company-roles)(/.*)?";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;
    @Autowired
    private RoutePermissionCatalog catalog;

    @Test
    @DisplayName("PC-05: cada rota da empresa tem uma permissão, e só rotas reais")
    void everyCompanyRouteHasAPermission() {
        Set<String> routes = new TreeSet<>();
        mappings.getHandlerMethods().keySet().forEach(mapping -> mapping.getPatternValues().stream()
                .filter(path -> path.startsWith("/api/"))
                .forEach(path -> mapping.getMethodsCondition().getMethods()
                        .forEach(method -> routes.add(method.name() + " " + path))));
        routes.removeIf(route -> route.matches(OUTSIDE_COMPANY_ROLES));

        assertThat(new TreeSet<>(catalog.all().keySet())).isEqualTo(routes);
    }

    @Test
    @DisplayName("PC-05: a permissão de cada rota dá aos perfis de base o acesso que a política actual já lhes dá")
    void permissionsAgreeWithThePolicyOfTheBaseRoles() {
        Map<String, String> disagreements = new TreeMap<>();
        catalog.all().forEach((route, needed) -> {
            if (needed.access() == RoutePermission.Access.RESERVED || route.matches(PRINT_HELPERS)) {
                return;
            }
            Set<BuiltInRole> byPermission = rolesWhere(role -> needed.levelFor(role.permissions()).isPresent());
            Set<BuiltInRole> byPolicy = rolesWhere(role -> policyAllows(role, route));
            boolean agree = route.matches(STRICTER_SERVICE)
                    ? byPolicy.containsAll(byPermission) : byPolicy.equals(byPermission);
            if (!agree) {
                disagreements.put(route, "permission " + byPermission + ", policy " + byPolicy);
            }
        });
        assertThat(disagreements).isEmpty();
    }

    @Test
    @DisplayName("PC-05: gerir utilizadores e perfis nunca se liga por perfil")
    void userAdministrationIsReserved() {
        Set<String> open = catalog.all().entrySet().stream()
                .filter(entry -> entry.getKey().matches(USER_ADMINISTRATION))
                .filter(entry -> entry.getValue().access() != RoutePermission.Access.RESERVED)
                .map(Map.Entry::getKey).collect(Collectors.toSet());

        assertThat(open).containsExactly("POST /api/users/verify-pin");
    }

    @Test
    @DisplayName("PC-UI-01: a matriz marca como só do Administrador exactamente as áreas que não abrem nenhuma rota")
    void theAreasOfTheAdministratorOpenNoRoute() {
        Set<PermissionArea> opened = catalog.all().values().stream().map(RoutePermission::permission)
                .filter(Objects::nonNull).map(Permission::area).collect(Collectors.toSet());

        // Opens no route either, but widens what the routes of the sales documents show (SPEC §7.5).
        assertThat(opened).doesNotContain(PermissionArea.DOCUMENTS);
        assertThat(PermissionArea.values())
                .filteredOn(area -> !opened.contains(area) && area != PermissionArea.DOCUMENTS)
                .containsExactlyElementsOf(Arrays.stream(PermissionArea.values())
                        .filter(PermissionArea::isAdministratorOnly).toList());
    }

    private static boolean policyAllows(BuiltInRole role, String route) {
        String[] parts = route.split(" ");
        return ApiRolePolicy.allows(role.name(), parts[0], parts[1].replaceAll("\\{[^/]+}", "7"));
    }

    private static Set<BuiltInRole> rolesWhere(Predicate<BuiltInRole> condition) {
        return EnumSet.allOf(BuiltInRole.class).stream().filter(condition).collect(Collectors.toSet());
    }
}
