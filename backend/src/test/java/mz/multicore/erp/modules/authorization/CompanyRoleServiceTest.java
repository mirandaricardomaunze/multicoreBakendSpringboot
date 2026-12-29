package mz.multicore.erp.modules.authorization;

import jakarta.persistence.EntityManager;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import mz.multicore.erp.architecture.security.AuthSessionService;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.dto.UpdateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionCatalog;
import mz.multicore.erp.modules.authorization.service.CompanyRoleAudit;
import mz.multicore.erp.modules.authorization.service.CompanyRoleLookup;
import mz.multicore.erp.modules.authorization.service.CompanyRoleService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.platform.dto.GrantAccessRequest;
import mz.multicore.erp.modules.platform.service.PlatformUserAccessService;
import mz.multicore.erp.modules.platform.service.PlatformUserAccountService;
import mz.multicore.erp.modules.platform.service.PlatformUserService;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.service.AppUserCommandService;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import mz.multicore.erp.modules.users.service.CompanyRoleAccessUsage;
import mz.multicore.erp.modules.users.service.UserAccountAdministrationService;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

/**
 * PC-03: a company's own roles start from a base role, which is never edited. PC-04: the administrator may do
 * everything and every company keeps an active one (PERMISSOES_PROFISSIONAIS_SPEC §5.3). PC-07: granting access
 * again with another role is audited (§5.5).
 */
@DataJpaTest(showSql = false, properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "logging.level.org.hibernate.SQL=OFF",
        "logging.level.org.springframework=WARN"
})
@Import({CompanyRoleService.class, CompanyRoleAudit.class, CompanyRoleLookup.class, CompanyRoleAccessUsage.class,
        CompanyLookup.class, AppUserLookup.class, AppUserCommandService.class,
        UserAccountAdministrationService.class, PlatformUserAccountService.class, PlatformUserAccessService.class,
        PlatformUserService.class})
class CompanyRoleServiceTest {

    @Autowired private EntityManager entityManager;
    @Autowired private CompanyRoleService service;
    @Autowired private UserAccountAdministrationService companyUsers;
    @Autowired private PlatformUserService platformUsers;
    @MockBean private AuditLogService auditLogService;
    @MockBean private AuthSessionService authSessionService;
    @MockBean private PasswordEncoder passwordEncoder;

    private Long companyId;
    private Long otherCompanyId;

    @BeforeEach
    void signInAsAdministrator() {
        companyId = persistCompany("Loja A");
        otherCompanyId = persistCompany("Loja B");
        CurrentUserContext.setCurrentUser("admin", "ADMIN");
        CurrentUserContext.setCurrentCompanyId(companyId);
    }

    @AfterEach
    void signOut() {
        CurrentUserContext.clear();
    }

    @ParameterizedTest
    @EnumSource(BuiltInRole.class)
    @DisplayName("PC-03: um perfil novo nasce com as permissões do perfil de base")
    void startsWithThePermissionsOfTheBaseRole(BuiltInRole base) {
        CompanyRoleDTO created = service.create(new CreateCompanyRoleRequest("  Perfil próprio ", base.name(), null));

        CompanyRoleDTO stored = reload(created.id());
        assertThat(stored.name()).isEqualTo("Perfil próprio");
        assertThat(stored.baseRole()).isEqualTo(base.name());
        assertThat(stored.builtIn()).isFalse();
        assertThat(stored.permissions()).isEqualTo(keysOf(base));
    }

    @Test
    @DisplayName("PC-03: permissões ligadas e desligadas ficam gravadas sem tocar no perfil de base")
    void switchesPermissionsOnAndOff() {
        Set<String> wanted = keysOf(BuiltInRole.SELLER);
        wanted.add("creditNotes.create");
        wanted.remove("clients.create");

        Long id = service.create(new CreateCompanyRoleRequest("Vendedor com devoluções", "SELLER", wanted)).id();
        assertThat(reload(id).permissions()).isEqualTo(wanted);

        wanted.remove("creditNotes.create");
        wanted.add("orders.update");
        service.update(id, new UpdateCompanyRoleRequest("Vendedor sénior", wanted));

        CompanyRoleDTO updated = reload(id);
        assertThat(updated.name()).isEqualTo("Vendedor sénior");
        assertThat(updated.baseRole()).isEqualTo("SELLER");
        assertThat(updated.permissions()).isEqualTo(wanted);
        assertThat(builtIn("SELLER").permissions()).isEqualTo(keysOf(BuiltInRole.SELLER));
    }

    @Test
    @DisplayName("PC-03: a lista traz os perfis de base, sem id para alterar, e só os perfis da empresa activa")
    void listsBaseRolesAndOwnRoles() {
        createSeller("Zelador");
        createSeller("Balcão");
        CurrentUserContext.setCurrentCompanyId(otherCompanyId);
        createSeller("Da outra empresa");
        CurrentUserContext.setCurrentCompanyId(companyId);

        List<CompanyRoleDTO> roles = service.list();

        assertThat(roles).extracting(CompanyRoleDTO::name)
                .containsExactly("Funcionário", "Vendedor", "Gestor", "Administrador", "Balcão", "Zelador");
        assertThat(roles).filteredOn(CompanyRoleDTO::builtIn).hasSize(BuiltInRole.values().length)
                .allSatisfy(role -> assertThat(role.id()).isNull());
        assertThat(roles).filteredOn(role -> !role.builtIn()).allSatisfy(role -> assertThat(role.id()).isNotNull());
    }

    @Test
    @DisplayName("PC-03: um perfil de outra empresa não se altera")
    void refusesRolesOfAnotherCompany() {
        Long id = createSeller("Balcão").id();
        CurrentUserContext.setCurrentCompanyId(otherCompanyId);

        assertThatThrownBy(() -> service.update(id, new UpdateCompanyRoleRequest("Meu", Set.of())))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Perfil não encontrado nesta empresa.");
        assertThatThrownBy(() -> service.delete(id))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Perfil não encontrado nesta empresa.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"balcão", "Vendedor", " gestor "})
    @DisplayName("PC-03: o nome não repete outro perfil da empresa nem um perfil de base")
    void refusesNamesInUse(String name) {
        createSeller("Balcão");
        Long other = createSeller("Armazém").id();

        assertThatThrownBy(() -> createSeller(name)).isInstanceOf(BusinessRuleException.class)
                .hasMessage("Já existe um perfil com o nome \"" + name.trim() + "\". Escolha outro nome.");
        assertThatThrownBy(() -> service.update(other, new UpdateCompanyRoleRequest(name, Set.of())))
                .isInstanceOf(BusinessRuleException.class).hasMessageStartingWith("Já existe um perfil");
    }

    @Test
    @DisplayName("PC-03: o mesmo nome pode existir noutra empresa, e um perfil pode manter o seu")
    void namesAreUniquePerCompany() {
        Long id = createSeller("Balcão").id();
        assertThat(service.update(id, new UpdateCompanyRoleRequest("BALCÃO", Set.of())).name()).isEqualTo("BALCÃO");

        CurrentUserContext.setCurrentCompanyId(otherCompanyId);
        assertThat(createSeller("Balcão").id()).isNotEqualTo(id);
    }

    @Test
    @DisplayName("PC-03: nome, perfil de base e permissões têm de ser válidos")
    void refusesInvalidRequests() {
        assertRefused(new CreateCompanyRoleRequest(" ", "SELLER", null), "O nome do perfil é obrigatório.");
        assertRefused(new CreateCompanyRoleRequest("a".repeat(61), "SELLER", null),
                "O nome do perfil tem no máximo 60 caracteres.");
        assertRefused(new CreateCompanyRoleRequest("Balcão", null, null), "Escolha o perfil de base.");
        assertRefused(new CreateCompanyRoleRequest("Balcão", "SUPERADMIN", null), "Escolha o perfil de base.");
        assertRefused(new CreateCompanyRoleRequest("Balcão", "SELLER", Set.of("orders.fly")),
                "Permissão desconhecida: orders.fly.");

        Long id = createSeller("Balcão").id();
        assertThatThrownBy(() -> service.update(id, new UpdateCompanyRoleRequest("Balcão", null)))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Indique as permissões do perfil.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"EMPLOYEE", "SELLER", "MANAGER", ""})
    @DisplayName("PC-03: só o Administrador consulta, cria e altera perfis")
    void onlyTheAdministratorManagesRoles(String role) {
        Long id = createSeller("Balcão").id();
        CurrentUserContext.setCurrentUser("outro", role);

        assertThatThrownBy(service::list).isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> createSeller("Novo")).isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> service.update(id, new UpdateCompanyRoleRequest("Novo", Set.of())))
                .isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> service.delete(id)).isInstanceOf(PermissionDeniedException.class);
    }

    @Test
    @DisplayName("PC-04: o Administrador tem todas as permissões, mesmo com um perfil reduzido criado a partir dele")
    void theAdministratorHasEveryPermission() {
        service.create(new CreateCompanyRoleRequest("Administrador limitado", "ADMIN", Set.of("orders.view")));

        assertThat(builtIn("ADMIN").permissions()).isEqualTo(
                PermissionCatalog.all().stream().map(Permission::key).collect(Collectors.toSet()));
    }

    @Test
    @DisplayName("PC-04: nenhum caminho deixa a empresa sem um Administrador activo")
    void keepsTheLastActiveAdministrator() {
        AppUser admin = persistUser("admin", "ADMIN", true);
        persistUser("antigo", "ADMIN", false);

        assertKeepsAdministrator(admin, () -> companyUsers.updateCompanyRole("admin", "MANAGER"));
        assertKeepsAdministrator(admin, () -> companyUsers.toggleUserStatus("admin", false));
        assertKeepsAdministrator(admin, () -> companyUsers.grantCompanyAccess("admin", companyId, "EMPLOYEE"));

        CurrentUserContext.setCurrentUser("superadmin", "SUPERADMIN");
        assertKeepsAdministrator(admin, () -> platformUsers.revokeAccess("admin", companyId));
        assertKeepsAdministrator(admin, () -> platformUsers.setUserActive("admin", false));
        assertKeepsAdministrator(admin,
                () -> platformUsers.grantAccess("admin", new GrantAccessRequest(companyId, "SELLER")));
    }

    @Test
    @DisplayName("PC-04: com outro Administrador activo, um deles pode mudar de perfil")
    void anotherActiveAdministratorAllowsTheChange() {
        persistUser("admin", "ADMIN", true);
        AppUser second = persistUser("segundo", "ADMIN", true);

        companyUsers.grantCompanyAccess("segundo", companyId, "MANAGER");

        assertThat(second.getRoleForCompany(companyId)).isEqualTo("MANAGER");
    }

    @Test
    @DisplayName("PC-07: conceder de novo o acesso com outro perfil é uma mudança de perfil, auditada na empresa em causa")
    void grantingAccessAgainIsAuditedAsARoleChange() {
        persistUser("admin", "ADMIN", true);
        persistUser("segundo", "ADMIN", true);
        CurrentUserContext.setCurrentCompanyId(otherCompanyId);

        companyUsers.grantCompanyAccess("segundo", companyId, "MANAGER");

        verify(auditLogService).logEvent("admin", companyId, "USER_ROLE_CHANGE",
                "Perfil do utilizador segundo na empresa " + companyId + " alterado de ADMIN para MANAGER");
        verify(authSessionService).revokeUser("segundo");
    }

    @Test
    @DisplayName("PC-04: um Administrador inactivo não conta, por isso pode mudar de perfil")
    void anInactiveAdministratorMayChangeRole() {
        persistUser("admin", "ADMIN", true);
        AppUser former = persistUser("antigo", "ADMIN", false);

        companyUsers.updateCompanyRole("antigo", "SELLER");

        assertThat(former.getRoleForCompany(companyId)).isEqualTo("SELLER");
    }

    private void assertKeepsAdministrator(AppUser admin, ThrowingCallable change) {
        assertThatThrownBy(change).isInstanceOf(BusinessRuleException.class).hasMessageContaining("administrador");
        assertThat(admin.isActive()).isTrue();
        assertThat(admin.findCompanyAccess(companyId)).get()
                .satisfies(access -> assertThat(access.getRole()).isEqualTo("ADMIN"));
    }

    private AppUser persistUser(String username, String role, boolean active) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setName(username);
        user.setPassword("hash");
        user.setRole(role);
        user.setActive(active);
        user.grantCompany(entityManager.find(Company.class, companyId), role);
        entityManager.persist(user);
        return user;
    }

    private void assertRefused(CreateCompanyRoleRequest request, String message) {
        assertThatThrownBy(() -> service.create(request)).isInstanceOf(BusinessRuleException.class).hasMessage(message);
    }

    private CompanyRoleDTO createSeller(String name) {
        return service.create(new CreateCompanyRoleRequest(name, "SELLER", null));
    }

    /** Reads the role back from the database, not from the persistence context. */
    private CompanyRoleDTO reload(Long id) {
        entityManager.flush();
        entityManager.clear();
        return service.list().stream().filter(role -> id.equals(role.id())).findFirst().orElseThrow();
    }

    private CompanyRoleDTO builtIn(String baseRole) {
        return service.list().stream().filter(role -> role.builtIn() && role.baseRole().equals(baseRole))
                .findFirst().orElseThrow();
    }

    private static Set<String> keysOf(BuiltInRole role) {
        return role.permissions().stream().map(Permission::key).collect(Collectors.toCollection(HashSet::new));
    }

    private Long persistCompany(String name) {
        Company company = new Company();
        company.setName(name);
        company.setTaxId("role-test-" + name);
        entityManager.persist(company);
        return company.getId();
    }
}
