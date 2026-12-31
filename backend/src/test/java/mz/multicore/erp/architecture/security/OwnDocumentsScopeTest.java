package mz.multicore.erp.architecture.security;

import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionAction;
import mz.multicore.erp.modules.authorization.model.PermissionArea;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** VS-01: which sales documents a user sees, by who created them (PERMISSOES_PROFISSIONAIS_SPEC §7). */
class OwnDocumentsScopeTest {

    private static final String SELLER = "carlos.vendedor";
    private static final String COLLEAGUE = "rita.vendedora";
    private static final Permission VIEW_ALL = new Permission(PermissionArea.DOCUMENTS, PermissionAction.VIEW_ALL);

    @Test
    @DisplayName("VS-01: o Vendedor vê os documentos que criou e não os dos colegas")
    void sellerSeesOnlyOwnDocuments() {
        OwnDocumentsScope scope = OwnDocumentsScope.of(new UserSession(SELLER, "SELLER"));

        assertThat(scope.includes(SELLER)).isTrue();
        assertThat(scope.includes(COLLEAGUE)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CARLOS.VENDEDOR", " carlos.vendedor "})
    @DisplayName("VS-01: a forma de escrever o utilizador não lhe esconde os seus documentos")
    void spellingOfTheUsernameDoesNotHideOwnDocuments(String creator) {
        assertThat(OwnDocumentsScope.of(new UserSession(SELLER, "SELLER")).includes(creator)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANAGER", "ADMIN"})
    @DisplayName("VS-01: o Gestor e o Administrador vêem tudo, incluindo documentos sem criador")
    void managementSeesEverything(String role) {
        OwnDocumentsScope scope = OwnDocumentsScope.of(new UserSession("maria.gestora", role));

        assertThat(scope.includes(SELLER)).isTrue();
        assertThat(scope.includes(CreatorStamp.SYSTEM)).isTrue();
        assertThat(scope.includes(null)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "SYSTEM"})
    @DisplayName("VS-01: um documento com criador SYSTEM ou vazio não é do Vendedor")
    void documentWithoutRealCreatorIsNotTheSellers(String creator) {
        assertThat(OwnDocumentsScope.of(new UserSession(SELLER, "SELLER")).includes(creator)).isFalse();
    }

    @Test
    @DisplayName("VS-01: documents.viewAll dá a visão completa a um perfil da empresa, e só ela")
    void viewAllPermissionOpensEverythingToACompanyRole() {
        Set<Permission> permissions = new HashSet<>(BuiltInRole.SELLER.permissions());
        assertThat(ownRole("SELLER", permissions).includes(COLLEAGUE)).isFalse();

        permissions.add(VIEW_ALL);
        assertThat(ownRole("SELLER", permissions).includes(COLLEAGUE)).isTrue();
    }

    @Test
    @DisplayName("VS-01: num perfil da empresa conta a permissão, e não o nível com que o pedido corre")
    void theLevelOfTheRequestDoesNotReplaceThePermission() {
        assertThat(ownRole("MANAGER", BuiltInRole.SELLER.permissions()).includes(COLLEAGUE)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"SYSTEM"})
    @DisplayName("VS-01: sem utilizador real e sem permissão não se vê nenhum documento")
    void nobodySeesNothing(String username) {
        OwnDocumentsScope scope = OwnDocumentsScope.of(new UserSession(username, ""));

        assertThat(scope.includes(SELLER)).isFalse();
        assertThat(scope.includes(CreatorStamp.SYSTEM)).isFalse();
        assertThat(scope.includes("")).isFalse();
        assertThat(scope.includes(null)).isFalse();
    }

    @Test
    @DisplayName("VS-02: uma consulta paginada filtra pelo criador do Vendedor e não filtra para quem vê tudo")
    void pagedQueriesFilterByTheSellersOwnName() {
        OwnDocumentsScope seller = OwnDocumentsScope.of(new UserSession(" Carlos.Vendedor ", "SELLER"));

        assertThat(seller.includesEverything()).isFalse();
        assertThat(seller.ownCreator()).isEqualTo(SELLER);
        assertThat(OwnDocumentsScope.of(new UserSession("maria.gestora", "MANAGER")).includesEverything()).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "SYSTEM"})
    @DisplayName("VS-02: sem utilizador real não há criador pelo qual filtrar")
    void pagedQueriesHaveNoCreatorWithoutARealUser(String username) {
        assertThat(OwnDocumentsScope.of(new UserSession(username, "SELLER")).ownCreator()).isEmpty();
    }

    private static OwnDocumentsScope ownRole(String level, Set<Permission> permissions) {
        return OwnDocumentsScope.of(new UserSession(SELLER, level, permissions));
    }
}
