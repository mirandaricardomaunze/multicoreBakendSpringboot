package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionArea;
import mz.multicore.erp.modules.authorization.model.PermissionCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** PC-08: the administrator manages the company's roles over HTTP, and nobody else does (PERMISSOES_PROFISSIONAIS_SPEC §5.6). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:company-role-routes;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompanyRoleHttpScenarioTest {

    private static final String ROLES = "/api/company-roles";
    private static final String COUNTER_ROLE = """
            {"name":"Balcão","baseRole":"SELLER","permissions":["quotations.view","creditNotes.view"]}""";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;

    @AfterEach
    void noCompanyRoles() {
        jdbc.update("update app_user_companies set company_role_id = null");
        jdbc.update("delete from company_role_permissions");
        jdbc.update("delete from company_roles");
    }

    @Test
    @DisplayName("PC-08: o Administrador lista, cria, altera e apaga perfis da empresa")
    void theAdministratorManagesRoles() throws Exception {
        String token = login("ana");
        assertThat(namesListedTo(token)).containsExactly("Funcionário", "Vendedor", "Gestor", "Administrador");

        MockHttpServletResponse created = call(HttpMethod.POST, ROLES, COUNTER_ROLE, token);
        assertThat(created.getStatus()).isEqualTo(201);
        JsonNode role = json(created);
        assertThat(role.get("builtIn").asBoolean()).isFalse();
        assertThat(texts(role.get("permissions"))).containsExactlyInAnyOrder("quotations.view", "creditNotes.view");
        String path = ROLES + "/" + role.get("id").asLong();

        MockHttpServletResponse updated = call(HttpMethod.PUT, path, """
                {"name":"Consulta","permissions":["quotations.view"]}""", token);
        assertThat(updated.getStatus()).isEqualTo(200);
        assertThat(texts(json(updated).get("permissions"))).containsExactly("quotations.view");
        assertThat(namesListedTo(token)).endsWith("Consulta");

        assertThat(call(HttpMethod.DELETE, path, null, token).getStatus()).isEqualTo(204);
        assertThat(namesListedTo(token)).doesNotContain("Consulta");
    }

    @Test
    @DisplayName("PC-08: a matriz traz todas as áreas e acções do catálogo, com o texto a mostrar")
    void theMatrixIsTheWholeCatalogue() throws Exception {
        JsonNode matrix = json(call(HttpMethod.GET, ROLES + "/matrix", null, login("ana")));

        List<String> keys = new ArrayList<>();
        matrix.get("areas").forEach(area -> texts(area.get("actions"))
                .forEach(action -> keys.add(area.get("key").asText() + "." + action)));
        assertThat(keys).containsExactlyElementsOf(PermissionCatalog.all().stream().map(Permission::key).toList());
        assertThat(matrix.get("areas")).hasSize(PermissionArea.values().length);
        assertThat(matrix.get("areas").get(0).get("label").asText()).isEqualTo("Painel operacional");
        assertThat(matrix.get("actions").get(0).get("key").asText()).isEqualTo("view");
        assertThat(matrix.get("actions").get(0).get("label").asText()).isEqualTo("Ver");
    }

    @Test
    @DisplayName("PC-UI-01: a matriz diz que áreas são só do Administrador, porque num perfil da empresa não abrem nada")
    void theMatrixMarksTheAreasOfTheAdministrator() throws Exception {
        JsonNode matrix = json(call(HttpMethod.GET, ROLES + "/matrix", null, login("ana")));

        List<String> administratorOnly = new ArrayList<>();
        matrix.get("areas").forEach(area -> {
            if (area.path("administratorOnly").asBoolean()) administratorOnly.add(area.get("key").asText());
        });
        assertThat(administratorOnly).containsExactly("users", "roles");
    }

    @Test
    @DisplayName("PC-UI-01: a lista de utilizadores diz que perfil da empresa cada um tem, e nenhum com um perfil de base")
    void theUserListTellsTheCompanyRole() throws Exception {
        String token = login("ana");
        long role = json(call(HttpMethod.POST, ROLES, """
                {"name":"Gestor de balcão","baseRole":"MANAGER"}""", token)).get("id").asLong();
        assertThat(companyRoleOf("joao", token).isNull()).isTrue();

        JsonNode assigned = json(call(HttpMethod.PATCH, "/api/users/joao/company-role", """
                {"companyRoleId":%d}""".formatted(role), token));
        assertThat(assigned.path("companyRoleId").asLong()).isEqualTo(role);
        assertThat(companyRoleOf("joao", token).asLong()).isEqualTo(role);

        call(HttpMethod.PATCH, "/api/users/joao/role", """
                {"role":"MANAGER"}""", token);
        assertThat(companyRoleOf("joao", token).isNull()).isTrue();
    }

    private JsonNode companyRoleOf(String username, String token) throws Exception {
        for (JsonNode user : json(call(HttpMethod.GET, "/api/users", null, token))) {
            if (username.equals(user.get("username").asText())) {
                assertThat(user.has("companyRoleId")).isTrue();
                return user.get("companyRoleId");
            }
        }
        throw new AssertionError("User not listed: " + username);
    }

    @Test
    @DisplayName("PC-08: um pedido inválido é recusado com a mensagem da regra")
    void anInvalidRequestIsRefusedWithTheRule() throws Exception {
        MockHttpServletResponse refused = call(HttpMethod.POST, ROLES, """
                {"name":"Gestor","baseRole":"SELLER"}""", login("ana"));

        assertThat(refused.getStatus()).isEqualTo(400);
        assertThat(json(refused).get("message").asText())
                .isEqualTo("Já existe um perfil com o nome \"Gestor\". Escolha outro nome.");
    }

    @Test
    @DisplayName("PC-08: um Gestor não vê nem gere perfis, nem com um perfil da empresa que tenha todas as permissões")
    void nobodyElseManagesRoles() throws Exception {
        long everything = json(call(HttpMethod.POST, ROLES, """
                {"name":"Tudo","baseRole":"ADMIN"}""", login("ana"))).get("id").asLong();
        assertRefused(login("joao"), everything);

        assertThat(call(HttpMethod.PATCH, "/api/users/joao/company-role", """
                {"companyRoleId":%d}""".formatted(everything), login("ana")).getStatus()).isEqualTo(200);
        assertRefused(login("joao"), everything);
    }

    private void assertRefused(String token, long role) throws Exception {
        String path = ROLES + "/" + role;
        MockHttpServletResponse list = call(HttpMethod.GET, ROLES, null, token);
        assertThat(list.getStatus()).isEqualTo(403);
        assertThat(json(list).get("message").asText())
                .isEqualTo("Sem permissão. O seu perfil não pode ver perfis. Peça a um Administrador.");
        assertThat(call(HttpMethod.GET, ROLES + "/matrix", null, token).getStatus()).isEqualTo(403);
        assertThat(call(HttpMethod.POST, ROLES, COUNTER_ROLE, token).getStatus()).isEqualTo(403);
        assertThat(call(HttpMethod.PUT, path, """
                {"name":"Outro","permissions":[]}""", token).getStatus()).isEqualTo(403);
        assertThat(call(HttpMethod.DELETE, path, null, token).getStatus()).isEqualTo(403);
    }

    private List<String> namesListedTo(String token) throws Exception {
        List<String> names = new ArrayList<>();
        json(call(HttpMethod.GET, ROLES, null, token)).forEach(role -> names.add(role.get("name").asText()));
        return names;
    }

    private static List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(value -> values.add(value.asText()));
        return values;
    }

    private MockHttpServletResponse call(HttpMethod method, String path, String body, String token) throws Exception {
        String company = jdbc.queryForObject("select id from companies where name = 'Multicore Matola Lda'", String.class);
        var request = request(method, path).header("Authorization", "Bearer " + token).header("X-Company-Id", company);
        return mockMvc.perform(body == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse();
    }

    private JsonNode json(MockHttpServletResponse response) throws Exception {
        return objectMapper.readTree(response.getContentAsString(StandardCharsets.UTF_8));
    }

    private String login(String username) throws Exception {
        PortalTwoFactorFixture.disable(jdbc, username);
        return json(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username)))
                .andReturn().getResponse()).get("token").asText();
    }
}
