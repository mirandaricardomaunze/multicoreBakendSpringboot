package mz.multicore.erp.modules.authorization;

import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionCatalog;
import mz.multicore.erp.modules.authorization.model.RoutePermission;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PC-05: what a request needs from a company's own role (PERMISSOES_PROFISSIONAIS_SPEC §5.4). */
class RoutePermissionTest {

    private static final Set<Permission> NOTHING = Set.of();
    private static final Set<Permission> EVERYTHING = Set.copyOf(PermissionCatalog.all());

    @Test
    @DisplayName("PC-05: sem a permissão o pedido é recusado; com ela, vale o perfil mais baixo que a tem")
    void requiredPermission() {
        assertThat(RoutePermission.parse("orders.approve").levelFor(NOTHING)).isEmpty();
        assertThat(RoutePermission.parse("orders.approve").levelFor(Set.of(permission("orders.view")))).isEmpty();
        assertThat(RoutePermission.parse("orders.approve").levelFor(Set.of(permission("orders.approve"))))
                .contains(BuiltInRole.MANAGER);
        assertThat(RoutePermission.parse("orders.view").levelFor(EVERYTHING)).contains(BuiltInRole.SELLER);
        assertThat(RoutePermission.parse("backup.view").levelFor(EVERYTHING)).contains(BuiltInRole.ADMIN);
    }

    @Test
    @DisplayName("PC-05: o que é de todos continua aberto, e a permissão só alarga o que se vê")
    void openToEveryUser() {
        assertThat(RoutePermission.parse("payroll.view?").levelFor(NOTHING)).contains(BuiltInRole.EMPLOYEE);
        assertThat(RoutePermission.parse("payroll.view?").levelFor(Set.of(permission("payroll.view"))))
                .contains(BuiltInRole.MANAGER);
        assertThat(RoutePermission.parse("everyone").levelFor(EVERYTHING)).contains(BuiltInRole.EMPLOYEE);
    }

    @Test
    @DisplayName("PC-05: uma operação reservada nunca se liga por perfil, e uma permissão desconhecida é um erro")
    void reservedAndUnknown() {
        assertThat(RoutePermission.parse("reserved").levelFor(EVERYTHING)).isEmpty();
        assertThatThrownBy(() -> RoutePermission.parse("orders.aprove")).isInstanceOf(IllegalArgumentException.class);
    }

    private static Permission permission(String key) {
        return PermissionCatalog.find(key).orElseThrow();
    }
}
