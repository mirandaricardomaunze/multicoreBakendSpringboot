package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.dto.UpdateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionArea;
import mz.multicore.erp.modules.authorization.service.CompanyRoleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * PC-05 and PC-06: the server decides by the permissions of the user's role in the company, including who sees costs
 * and who grants credit (PERMISSOES_PROFISSIONAIS_SPEC §5.4). PC-07: changes to roles are audited (§5.5).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:configurable-roles;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConfigurableRoleHttpScenarioTest {

    private static final String COMPANY = "Multicore Matola Lda";
    private static final String CREDIT_NOTE_OF_UNKNOWN_INVOICE = """
            {"invoiceId":999999,"reason":"RETURN","lines":[{"invoiceLineId":1,"quantity":1}]}""";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompanyRoleService companyRoles;

    @AfterEach
    void baseRolesAgain() {
        CurrentUserContext.clear();
        setBaseRole("joao", "MANAGER");
        setBaseRole("ana", "ADMIN");
        jdbc.update("delete from company_role_permissions");
        jdbc.update("delete from company_roles");
    }

    @Test
    @DisplayName("PC-05: uma permissão ligada abre a operação ao Vendedor, e só essa")
    void aGrantedPermissionOpensOnlyItsOperation() throws Exception {
        setBaseRole("joao", "SELLER");
        assertThat(status(HttpMethod.GET, "/api/credit-notes", null, login("joao"))).isEqualTo(403);

        Set<String> permissions = keysOf(BuiltInRole.SELLER);
        permissions.addAll(Set.of("creditNotes.view", "creditNotes.create"));
        assign("joao", createRole("Vendedor com devoluções", BuiltInRole.SELLER, permissions));
        String token = login("joao");

        assertThat(status(HttpMethod.GET, "/api/credit-notes", null, token)).isEqualTo(200);
        assertThat(status(HttpMethod.GET, "/api/comercial/orders", null, token)).isEqualTo(200);
        MvcResult create = call(HttpMethod.POST, "/api/credit-notes", CREDIT_NOTE_OF_UNKNOWN_INVOICE, token);
        assertThat(create.getResponse().getStatus()).as("reaches the rule of the service: " + body(create)).isEqualTo(400);
        assertThat(status(HttpMethod.POST, "/api/credit-notes/999999/approve", null, token)).isEqualTo(403);
        assertThat(status(HttpMethod.GET, "/api/finance/accounts", null, token)).isEqualTo(403);
    }

    @Test
    @DisplayName("PC-05: uma permissão desligada fecha a operação logo no pedido seguinte, com a mensagem de sempre")
    void aPermissionSwitchedOffStopsAtOnce() throws Exception {
        Set<String> permissions = keysOf(BuiltInRole.MANAGER);
        Long role = createRole("Gestor de loja", BuiltInRole.MANAGER, permissions);
        assign("joao", role);
        String token = login("joao");
        assertThat(status(HttpMethod.GET, "/api/finance/accounts", null, token)).isEqualTo(200);

        permissions.remove("finance.view");
        CurrentUserContext.runAsSystem(companyId(),
                () -> companyRoles.update(role, new UpdateCompanyRoleRequest("Gestor de loja", permissions)));

        MvcResult refused = call(HttpMethod.GET, "/api/finance/accounts", null, token);
        assertThat(refused.getResponse().getStatus()).isEqualTo(403);
        assertThat(message(refused)).startsWith("Sem permissão. O seu perfil não pode ver a tesouraria.");
    }

    @Test
    @DisplayName("PC-05: sem a permissão de férias, um perfil criado a partir do Gestor só trata das suas")
    void withoutThePermissionOnlyOwnVacationsAreShown() throws Exception {
        String vacationOfAnother = """
                {"employeeId":%d,"startDate":"2027-03-01","endDate":"2027-03-05","yearReference":2027}"""
                .formatted(jdbc.queryForObject("select min(id) from employees where company_id = ? and employment_status = 'ACTIVE' "
                        + "and (app_user_id is null or app_user_id <> (select id from app_users where username = 'joao'))",
                        Long.class, companyId()));
        String manager = login("joao");
        read(call(HttpMethod.POST, "/api/hr/vacations", vacationOfAnother, manager));
        assertThat(read(call(HttpMethod.GET, "/api/hr/vacations", null, manager)).size()).isPositive();

        Set<String> permissions = keysOf(BuiltInRole.MANAGER);
        permissions.removeIf(key -> key.startsWith("attendance."));
        assign("joao", createRole("Gestor sem férias", BuiltInRole.MANAGER, permissions));
        String token = login("joao");

        assertThat(read(call(HttpMethod.GET, "/api/hr/vacations", null, token)).size()).isZero();
        MvcResult forAnother = call(HttpMethod.POST, "/api/hr/vacations", vacationOfAnother, token);
        assertThat(forAnother.getResponse().getStatus()).as(body(forAnother)).isIn(400, 403);
        assertThat(status(HttpMethod.GET, "/api/hr/absences", null, token)).isEqualTo(403);
    }

    @Test
    @DisplayName("PC-05: um perfil com todas as permissões faz as operações ligadas, mas não é Administrador")
    void aRoleWithEverythingIsNotAnAdministrator() throws Exception {
        assign("joao", createRole("Braço direito", BuiltInRole.ADMIN, keysOf(BuiltInRole.ADMIN)));
        String token = login("joao");

        assertThat(status(HttpMethod.GET, "/api/audit/permission-denials", null, token)).isEqualTo(200);
        assertThat(status(HttpMethod.GET, "/api/online-shop/settings", null, token)).isEqualTo(200);
        assertThat(status(HttpMethod.GET, "/api/integrations/webhooks", null, token)).isEqualTo(200);

        assertThat(status(HttpMethod.GET, "/api/users", null, token)).isEqualTo(403);
        assertThat(status(HttpMethod.PATCH, "/api/users/joao/role", "{\"role\":\"ADMIN\"}", token)).isEqualTo(403);
        assertThat(status(HttpMethod.POST, "/api/accounting/periods/2026/1/reopen", null, token)).isEqualTo(403);
        assertThat(status(HttpMethod.POST, "/api/inventory/stock-count-lock", "{}", token)).isEqualTo(403);
        assertThat(status(HttpMethod.GET, "/api/monitoring/system-health", null, token)).isEqualTo(403);
    }

    @Test
    @DisplayName("PC-05: um perfil com todas as permissões aprova o documento de outro, mas não o que criou")
    void aRoleWithEverythingDoesNotApproveItsOwnDocuments() throws Exception {
        assign("joao", createRole("Braço direito", BuiltInRole.ADMIN, keysOf(BuiltInRole.ADMIN)));
        String token = login("joao");
        String own = submitAiDocument(token);
        String ofAnother = submitAiDocument(login("ana"));

        MvcResult refused = call(HttpMethod.POST, own + "/approve", null, token);

        assertThat(refused.getResponse().getStatus()).as(body(refused)).isEqualTo(403);
        assertThat(message(refused)).startsWith("Sem permissão. Não pode aprovar um documento que criou.");
        read(call(HttpMethod.POST, ofAnother + "/approve", null, token));
    }

    @Test
    @DisplayName("PC-05: só o Administrador atribui um perfil, e só um perfil da própria empresa")
    void onlyTheAdministratorAssignsARoleOfTheCompany() throws Exception {
        Long role = createRole("Vendedor sénior", BuiltInRole.SELLER, keysOf(BuiltInRole.SELLER));
        assertThat(assignAs("joao", "joao", role).getResponse().getStatus()).isEqualTo(403);

        Long otherCompany = jdbc.queryForObject("select min(id) from companies where name <> ?", Long.class, COMPANY);
        Long foreignRole = CurrentUserContext.runAsSystem(otherCompany, () -> companyRoles.create(
                new CreateCompanyRoleRequest("De outra empresa", "MANAGER", null)).id());
        MvcResult foreign = assignAs("ana", "joao", foreignRole);
        assertThat(foreign.getResponse().getStatus()).isEqualTo(400);
        assertThat(message(foreign)).isEqualTo("Perfil não encontrado nesta empresa.");

        MvcResult missing = assignAs("ana", "joao", null);
        assertThat(missing.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    @DisplayName("PC-05: o último Administrador não passa a um perfil da empresa, mesmo criado a partir de Administrador")
    void theLastAdministratorKeepsTheRole() throws Exception {
        Long role = createRole("Quase administrador", BuiltInRole.ADMIN, keysOf(BuiltInRole.ADMIN));
        jdbc.update("update app_user_companies set role = 'MANAGER' where company_id = ? and role = 'ADMIN' and user_id <> "
                + "(select id from app_users where username = 'ana')", companyId());

        MvcResult refused = assignAs("ana", "ana", role);

        assertThat(refused.getResponse().getStatus()).isEqualTo(400);
        assertThat(message(refused)).isEqualTo("A empresa deve manter pelo menos um administrador.");
    }

    @Test
    @DisplayName("PC-05: voltar a um perfil de base retira o perfil da empresa e termina as sessões")
    void aBaseRoleReplacesTheOwnRole() throws Exception {
        assign("joao", createRole("Só cotações", BuiltInRole.MANAGER, Set.of("quotations.view")));
        String token = login("joao");
        assertThat(status(HttpMethod.GET, "/api/finance/accounts", null, token)).isEqualTo(403);

        assertThat(status(HttpMethod.PATCH, "/api/users/joao/role", "{\"role\":\"MANAGER\"}", login("ana"))).isEqualTo(200);

        assertThat(status(HttpMethod.GET, "/api/comercial/quotations", null, token)).as("old session").isNotEqualTo(200);
        assertThat(status(HttpMethod.GET, "/api/finance/accounts", null, login("joao"))).isEqualTo(200);
    }

    @Test
    @DisplayName("PC-06: nos perfis de base, o Gestor vê os custos e o Vendedor não, como hoje")
    void baseRolesKeepTheirCostVisibility() throws Exception {
        long product = createPricedProduct();
        assertThat(purchasePriceSeenBy(login("joao"), product).decimalValue()).isEqualByComparingTo("60");

        setBaseRole("joao", "SELLER");

        assertThat(purchasePriceSeenBy(login("joao"), product).isNull()).isTrue();
    }

    @Test
    @DisplayName("PC-06: costs.view mostra os custos a um perfil criado a partir do Vendedor, e só com ela")
    void costsAreShownOnlyWithThePermission() throws Exception {
        long product = createPricedProduct();
        Set<String> permissions = keysOf(BuiltInRole.SELLER);
        assign("joao", createRole("Vendedor sem custos", BuiltInRole.SELLER, permissions));
        String withoutCosts = login("joao");
        assertThat(purchasePriceSeenBy(withoutCosts, product).isNull()).isTrue();
        assertThat(expiredCostSeenBy(withoutCosts).isNull()).isTrue();

        permissions.add("costs.view");
        assign("joao", createRole("Vendedor com custos", BuiltInRole.SELLER, permissions));
        String withCosts = login("joao");
        assertThat(purchasePriceSeenBy(withCosts, product).decimalValue()).isEqualByComparingTo("60");
        assertThat(expiredCostSeenBy(withCosts).isNumber()).isTrue();
        assertThat(status(HttpMethod.GET, "/api/inventory/valuation", null, withCosts)).isEqualTo(200);
    }

    @Test
    @DisplayName("PC-06: um Gestor sem costs.view não recebe os custos e, ao alterar um produto, não apaga o preço de compra")
    void aManagerWithoutCostsKeepsTheStoredPurchasePrice() throws Exception {
        long product = createPricedProduct();
        String path = "/api/comercial/products/" + product;
        assign("joao", createRole("Gestor sem custos", BuiltInRole.MANAGER, managerWithout("costs.view")));
        String token = login("joao");
        assertThat(purchasePriceSeenBy(token, product).isNull()).isTrue();

        String change = productJson("Produto renomeado", 0);
        JsonNode changed = read(call(HttpMethod.PUT, path, change, token));

        assertThat(changed.get("name").asText()).isEqualTo("Produto renomeado");
        assertThat(changed.get("purchasePrice").isNull()).isTrue();
        assertThat(storedPurchasePrice(product)).isEqualByComparingTo("60");

        read(call(HttpMethod.PUT, path, change, login("ana")));
        assertThat(storedPurchasePrice(product)).as("whoever sees costs still changes them").isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("PC-06: clients.grantCredit deixa um perfil criado a partir do Vendedor registar um cliente com crédito")
    void creditIsGrantedOnlyWithThePermission() throws Exception {
        String client = clientJson("400000105", 30, "5000");
        Set<String> permissions = keysOf(BuiltInRole.SELLER);
        assign("joao", createRole("Vendedor sem crédito", BuiltInRole.SELLER, permissions));
        MvcResult refused = call(HttpMethod.POST, "/api/comercial/clients", client, login("joao"));
        assertThat(refused.getResponse().getStatus()).isEqualTo(403);
        assertThat(message(refused)).contains("dar crédito nem prazo de pagamento a um cliente");

        permissions.add("clients.grantCredit");
        assign("joao", createRole("Vendedor com crédito", BuiltInRole.SELLER, permissions));
        JsonNode created = read(call(HttpMethod.POST, "/api/comercial/clients", client, login("joao")));
        assertThat(created.get("creditLimit").decimalValue()).isEqualByComparingTo("5000");
        assertThat(created.get("paymentTermsDays").asInt()).isEqualTo(30);
    }

    @Test
    @DisplayName("PC-06: sem clients.grantCredit altera-se a ficha do cliente, mas não o limite nem o prazo")
    void creditOfAnExistingClientNeedsThePermission() throws Exception {
        String taxId = "400000202";
        String path = "/api/comercial/clients/" + read(call(HttpMethod.POST, "/api/comercial/clients",
                clientJson(taxId, 30, "5000"), login("ana"))).get("id").asLong();
        assign("joao", createRole("Gestor sem crédito", BuiltInRole.MANAGER, managerWithout("clients.grantCredit")));
        String token = login("joao");

        assertThat(status(HttpMethod.PUT, path, clientJson(taxId, 30, "5000.00"), token)).isEqualTo(200);
        assertThat(status(HttpMethod.PUT, path, clientJson(taxId, 30, "9000"), token)).isEqualTo(403);
        assertThat(status(HttpMethod.PUT, path, clientJson(taxId, 30, "null"), token)).as("no limit").isEqualTo(403);
        assertThat(status(HttpMethod.PUT, path, clientJson(taxId, 60, "5000"), token)).isEqualTo(403);
        assertThat(status(HttpMethod.PUT, path, clientJson(taxId, 60, "9000"), login("ana"))).isEqualTo(200);
    }

    @Test
    @DisplayName("PC-07: criar, alterar e apagar um perfil fica auditado, com quem o fez e as permissões que mudaram")
    void everyChangeToARoleIsAudited() {
        signInAsAdministrator();
        Set<String> permissions = keysOf(BuiltInRole.SELLER);
        permissions.addAll(Set.of("creditNotes.view", "creditNotes.create"));
        permissions.remove("clients.create");

        Long role = companyRoles.create(new CreateCompanyRoleRequest("Devoluções", "SELLER", permissions)).id();
        assertThat(audited("COMPANY_ROLE_CREATE", "Devoluções")).containsExactly("Criado o perfil \"Devoluções\" a partir de "
                + "Vendedor. Permissões ligadas: Notas de crédito (Ver, Criar). Permissões desligadas: Clientes (Criar).");

        permissions.remove("creditNotes.create");
        companyRoles.update(role, new UpdateCompanyRoleRequest("Consulta de notas", permissions));
        companyRoles.update(role, new UpdateCompanyRoleRequest("Consulta de notas", permissions));
        assertThat(audited("COMPANY_ROLE_UPDATE", "Consulta de notas")).as("saving without changes is not a change")
                .containsExactly("Alterado o perfil \"Consulta de notas\", antes \"Devoluções\". "
                        + "Permissões desligadas: Notas de crédito (Criar).");

        companyRoles.delete(role);
        assertThat(audited("COMPANY_ROLE_DELETE", "Consulta de notas")).containsExactly(
                "Apagado o perfil \"Consulta de notas\", criado a partir de Vendedor. "
                        + "Permissões ligadas: Notas de crédito (Ver). Permissões desligadas: Clientes (Criar).");
        assertThat(companyRoles.list()).noneMatch(listed -> role.equals(listed.id()));
    }

    @Test
    @DisplayName("PC-07: uma alteração grande reparte-se por várias entradas, sem perder nenhuma área")
    void aLargeChangeIsAuditedInFull() {
        signInAsAdministrator();

        companyRoles.create(new CreateCompanyRoleRequest("Quase tudo", "EMPLOYEE", keysOf(BuiltInRole.ADMIN)));

        List<String> entries = audited("COMPANY_ROLE_CREATE", "Quase tudo");
        assertThat(entries).hasSizeGreaterThan(1).allMatch(entry -> entry.length() <= 1000);
        Set<PermissionArea> changed = BuiltInRole.ADMIN.permissions().stream()
                .filter(permission -> !BuiltInRole.EMPLOYEE.permissions().contains(permission))
                .map(Permission::area).collect(Collectors.toSet());
        assertThat(changed).isNotEmpty()
                .allSatisfy(area -> assertThat(String.join(" ", entries)).contains(area.label() + " ("));
    }

    @Test
    @DisplayName("PC-07: mudar o perfil de um utilizador fica auditado com o nome do perfil anterior e do novo")
    void changingTheRoleOfAUserIsAudited() throws Exception {
        assign("joao", createRole("Balcão", BuiltInRole.SELLER, keysOf(BuiltInRole.SELLER)));
        assign("joao", createRole("Armazém", BuiltInRole.SELLER, keysOf(BuiltInRole.SELLER)));
        assertThat(status(HttpMethod.PATCH, "/api/users/joao/role", "{\"role\":\"MANAGER\"}", login("ana"))).isEqualTo(200);

        String subject = "Perfil do utilizador joao na empresa " + companyId() + " alterado de ";
        assertThat(audited("USER_ROLE_CHANGE", "Balcão")).containsExactly(
                subject + "MANAGER para \"Balcão\"", subject + "\"Balcão\" para \"Armazém\"");
        assertThat(audited("USER_ROLE_CHANGE", "\"Armazém\" para")).containsExactly(subject + "\"Armazém\" para MANAGER");
    }

    @Test
    @DisplayName("PC-07: um perfil atribuído não se apaga, e a recusa não deixa registo de que foi apagado")
    void aRoleInUseIsNotDeleted() throws Exception {
        Long role = createRole("Em uso", BuiltInRole.SELLER, keysOf(BuiltInRole.SELLER));
        assign("joao", role);
        signInAsAdministrator();

        assertThatThrownBy(() -> companyRoles.delete(role)).isInstanceOf(BusinessRuleException.class)
                .hasMessage("O perfil \"Em uso\" está atribuído a 1 utilizador. Atribua-lhe outro perfil antes de o apagar.");
        assertThat(audited("COMPANY_ROLE_DELETE", "Em uso")).isEmpty();
        assertThat(companyRoles.list()).filteredOn(stored -> role.equals(stored.id())).singleElement()
                .satisfies(stored -> assertThat(stored.name()).isEqualTo("Em uso"));

        setBaseRole("joao", "SELLER");
        companyRoles.delete(role);
        assertThat(audited("COMPANY_ROLE_DELETE", "Em uso")).hasSize(1);
    }

    private void signInAsAdministrator() {
        CurrentUserContext.setCurrentUser("ana", "ADMIN");
        CurrentUserContext.setCurrentCompanyId(companyId());
    }

    /** What the audit trail of the company says the administrator did, oldest first. */
    private List<String> audited(String action, String text) {
        return jdbc.queryForList("select details from audit_logs where action = ? and company_id = ? and username = 'ana' "
                + "and details like ? order by id", String.class, action, companyId(), "%" + text + "%");
    }

    private static Set<String> managerWithout(String permission) {
        Set<String> permissions = keysOf(BuiltInRole.MANAGER);
        permissions.remove(permission);
        return permissions;
    }

    private static String clientJson(String taxId, int terms, String creditLimit) {
        return """
                {"name":"Cliente de teste","taxId":"%s","paymentTermsDays":%d,"creditLimit":%s}"""
                .formatted(taxId, terms, creditLimit);
    }

    private static String productJson(String name, int purchasePrice) {
        return """
                {"sku":"PC06-%d","name":"%s","unitPrice":100,"purchasePrice":%d,"minStock":0,"unitsPerBox":1,
                 "saleType":"UNIT","stockTracked":true}""".formatted(System.nanoTime(), name, purchasePrice);
    }

    private long createPricedProduct() throws Exception {
        return read(call(HttpMethod.POST, "/api/comercial/products", productJson("Produto com custo", 60), login("ana")))
                .get("id").asLong();
    }

    private BigDecimal storedPurchasePrice(long product) {
        return jdbc.queryForObject("select purchase_price from products where id = ?", BigDecimal.class, product);
    }

    private JsonNode purchasePriceSeenBy(String token, long product) throws Exception {
        for (JsonNode row : read(call(HttpMethod.GET, "/api/comercial/products", null, token))) {
            if (row.get("id").asLong() == product) {
                return row.get("purchasePrice");
            }
        }
        throw new AssertionError("product not listed: " + product);
    }

    private JsonNode expiredCostSeenBy(String token) throws Exception {
        return read(call(HttpMethod.GET, "/api/expiry/board", null, token)).get("expiredCostValue");
    }

    private String submitAiDocument(String token) throws Exception {
        String document = "/api/intelligence/documents/" + read(call(HttpMethod.POST, "/api/intelligence/documents", """
                {"documentType":"RELATORIO","title":"Vendas de Março","instructions":"Resumo das vendas de Março"}""", token))
                .get("id").asLong();
        read(call(HttpMethod.POST, document + "/submit", null, token));
        return document;
    }

    private Long createRole(String name, BuiltInRole base, Set<String> permissions) {
        return CurrentUserContext.runAsSystem(companyId(), () -> companyRoles.create(
                new CreateCompanyRoleRequest(name, base.name(), permissions)).id());
    }

    private void assign(String username, Long roleId) throws Exception {
        MvcResult result = assignAs("ana", username, roleId);
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    }

    private MvcResult assignAs(String actor, String username, Long roleId) throws Exception {
        return call(HttpMethod.PATCH, "/api/users/" + username + "/company-role", "{\"companyRoleId\":" + roleId + "}",
                login(actor));
    }

    private static Set<String> keysOf(BuiltInRole role) {
        return role.permissions().stream().map(Permission::key).collect(Collectors.toSet());
    }

    private void setBaseRole(String username, String role) {
        jdbc.update("update app_user_companies set role = ?, company_role_id = null where company_id = ? and user_id = "
                + "(select id from app_users where username = ?)", role, companyId(), username);
    }

    private long companyId() {
        return jdbc.queryForObject("select id from companies where name = ?", Long.class, COMPANY);
    }

    private int status(HttpMethod method, String path, String json, String token) throws Exception {
        return call(method, path, json, token).getResponse().getStatus();
    }

    private MvcResult call(HttpMethod method, String path, String json, String token) throws Exception {
        long company = companyId();
        var request = request(method, path).param("companyId", String.valueOf(company))
                .header("Authorization", "Bearer " + token).header("X-Company-Id", String.valueOf(company));
        return mockMvc.perform(json == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
    }

    private static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }

    private String message(MvcResult result) throws Exception {
        return objectMapper.readTree(body(result)).get("message").asText();
    }

    private JsonNode read(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        return objectMapper.readTree(body(result));
    }

    private String login(String username) throws Exception {
        PortalTwoFactorFixture.disable(jdbc, username);
        return objectMapper.readTree(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username)))
                .andReturn().getResponse().getContentAsString()).get("token").asText();
    }
}
