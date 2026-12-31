package mz.multicore.erp.modules.authorization;

import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionAction;
import mz.multicore.erp.modules.authorization.model.PermissionArea;
import mz.multicore.erp.modules.authorization.model.PermissionCatalog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PC-01: the permission catalogue is area × action, with stable English keys (PERMISSOES_PROFISSIONAIS_SPEC §5.1). */
class PermissionCatalogTest {

    private static final String KEY_FORMAT = "[a-z][a-zA-Z]*\\.[a-z][a-zA-Z]*";

    @Test
    @DisplayName("PC-01: chaves domain.action em inglês e sem repetições")
    void keysFollowTheFormatAndAreUnique() {
        List<String> keys = PermissionCatalog.all().stream().map(Permission::key).toList();

        assertThat(keys).isNotEmpty().doesNotHaveDuplicates().allMatch(key -> key.matches(KEY_FORMAT), KEY_FORMAT);
    }

    @Test
    @DisplayName("PC-01: contém as permissões que a SPEC nomeia")
    void containsThePermissionsNamedByTheSpec() {
        assertThat(PermissionCatalog.all()).extracting(Permission::key)
                .contains("orders.approve", "quotations.approve", "costs.view", "clients.grantCredit",
                        "documents.viewAll");
    }

    @Test
    @DisplayName("PC-01: o catálogo é exactamente cada área com as acções que suporta")
    void catalogIsEveryAreaWithItsSupportedActions() {
        for (PermissionArea area : PermissionArea.values()) {
            Set<PermissionAction> listed = PermissionCatalog.all().stream()
                    .filter(permission -> permission.area() == area)
                    .map(Permission::action).collect(Collectors.toSet());
            assertThat(listed).as(area.key()).isEqualTo(area.actions());
            if (area != PermissionArea.DOCUMENTS) {
                assertThat(listed).as(area.key()).contains(PermissionAction.VIEW);
            }
        }
    }

    @Test
    @DisplayName("PC-01: ver os documentos de todos é a única acção da área documents e só existe nela")
    void viewAllOnlyExistsForDocuments() {
        assertThat(PermissionArea.DOCUMENTS.actions()).containsExactly(PermissionAction.VIEW_ALL);
        assertThat(PermissionCatalog.all()).filteredOn(p -> p.action() == PermissionAction.VIEW_ALL)
                .extracting(Permission::key).containsExactly("documents.viewAll");
    }

    @Test
    @DisplayName("PC-01: todas as acções são usadas e dar crédito só existe em clientes")
    void everyActionIsUsed() {
        assertThat(PermissionCatalog.all()).extracting(Permission::action).contains(PermissionAction.values());
        assertThat(PermissionCatalog.all()).filteredOn(p -> p.action() == PermissionAction.GRANT_CREDIT)
                .extracting(Permission::area).containsExactly(PermissionArea.CLIENTS);
    }

    @Test
    @DisplayName("PC-01: procurar pela chave devolve a permissão; uma chave desconhecida não dá nada")
    void findsPermissionsByKey() {
        for (Permission permission : PermissionCatalog.all()) {
            assertThat(PermissionCatalog.find(permission.key())).contains(permission);
        }
        for (String unknown : new String[] {"orders.fly", "costs.approve", "ORDERS.APPROVE", "orders", "", null}) {
            assertThat(PermissionCatalog.find(unknown)).as("key %s", unknown).isEmpty();
        }
    }

    @Test
    @DisplayName("PC-01: não existe permissão para uma acção que a área não suporta")
    void refusesUnsupportedActions() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Permission(PermissionArea.COSTS, PermissionAction.APPROVE));
    }

    @Test
    @DisplayName("PC-01: o catálogo não se altera em execução")
    void catalogIsImmutable() {
        assertThatThrownBy(() -> PermissionCatalog.all().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> PermissionArea.ORDERS.actions().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("PC-01: cada área e cada acção tem um rótulo próprio para a matriz")
    void labelsAreDistinct() {
        assertThat(Arrays.stream(PermissionArea.values()).map(PermissionArea::label))
                .doesNotHaveDuplicates().noneMatch(String::isBlank);
        assertThat(Arrays.stream(PermissionAction.values()).map(PermissionAction::label))
                .doesNotHaveDuplicates().noneMatch(String::isBlank);
    }
}
