package mz.multicore.erp.modules.authorization;

import mz.multicore.erp.architecture.security.ApiRolePolicy;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionCatalog;
import mz.multicore.erp.modules.users.model.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * PC-02: the built-in roles hold exactly what they can do today (PERMISSOES_PROFISSIONAIS_SPEC §5.2). Each permission
 * is compared, role by role, with the answer the current policy gives to a request that uses it.
 */
class BuiltInRolePermissionsTest {

    private static final String REQUESTS = "/authorization/permission-requests.txt";
    private static final Map<String, Baseline> BASELINES = readBaselines();

    @Test
    @DisplayName("PC-02: cada permissão do catálogo tem um pedido de referência, e só essas")
    void everyPermissionHasABaseline() {
        assertThat(BASELINES.keySet()).containsExactlyInAnyOrderElementsOf(keys(PermissionCatalog.all()));
    }

    @ParameterizedTest
    @EnumSource(BuiltInRole.class)
    @DisplayName("PC-02: o perfil de base tem exactamente as permissões de hoje")
    void roleHoldsExactlyWhatItCanDoToday(BuiltInRole role) {
        Set<String> today = BASELINES.entrySet().stream()
                .filter(entry -> entry.getValue().allows(role)).map(Map.Entry::getKey).collect(Collectors.toSet());

        assertThat(keys(role.permissions())).containsExactlyInAnyOrderElementsOf(today);
    }

    @Test
    @DisplayName("PC-02: os perfis de base são os perfis que os utilizadores já têm")
    void rolesAreTheOnesUsersAlreadyHave() {
        assertThat(BuiltInRole.values()).extracting(Enum::name)
                .containsExactly(Arrays.stream(UserRole.values()).map(Enum::name).toArray(String[]::new));
    }

    @Test
    @DisplayName("PC-02: o Administrador tem todas as permissões e cada perfil inclui as do anterior")
    void eachRoleIncludesThePreviousOne() {
        assertThat(BuiltInRole.ADMIN.permissions()).containsExactlyInAnyOrderElementsOf(PermissionCatalog.all());
        BuiltInRole[] roles = BuiltInRole.values();
        for (int i = 1; i < roles.length; i++) {
            assertThat(roles[i].permissions()).as(roles[i].name()).containsAll(roles[i - 1].permissions());
        }
    }

    @Test
    @DisplayName("PC-02: o Vendedor cria documentos de venda, mas não altera, anula, aprova, vê custos nem dá crédito")
    void sellerOnlyCreates() {
        assertThat(keys(BuiltInRole.SELLER.permissions()))
                .contains("quotations.create", "orders.create", "clients.create", "pos.create")
                .doesNotContain("costs.view", "clients.grantCredit", "documents.viewAll")
                .noneMatch(key -> key.matches(".*\\.(update|cancel|approve)"));
    }

    @Test
    @DisplayName("PC-02: as permissões de um perfil de base não se alteram em execução")
    void permissionsAreImmutable() {
        for (BuiltInRole role : BuiltInRole.values()) {
            assertThatThrownBy(() -> role.permissions().clear()).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    private static Set<String> keys(Collection<Permission> permissions) {
        return permissions.stream().map(Permission::key).collect(Collectors.toSet());
    }

    /** The requests that use a permission, and the lowest role its service accepts when stricter than the route. */
    private record Baseline(List<String> requests, BuiltInRole lowestRole) {

        static Baseline parse(String text) {
            String[] parts = text.split("\\|");
            BuiltInRole lowest = parts.length > 1 ? BuiltInRole.valueOf(parts[1].trim()) : BuiltInRole.EMPLOYEE;
            return new Baseline(Arrays.stream(parts[0].split("&")).map(String::trim).toList(), lowest);
        }

        boolean allows(BuiltInRole role) {
            return role.compareTo(lowestRole) >= 0 && requests.stream()
                    .map(request -> request.split(" "))
                    .allMatch(request -> ApiRolePolicy.allows(role.name(), request[0], request[1]));
        }
    }

    private static Map<String, Baseline> readBaselines() {
        try (InputStream file = BuiltInRolePermissionsTest.class.getResourceAsStream(REQUESTS)) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(" = "))
                    .collect(Collectors.toMap(row -> row[0], row -> Baseline.parse(row[1])));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
