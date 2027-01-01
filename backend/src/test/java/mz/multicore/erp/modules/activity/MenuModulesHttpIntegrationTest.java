package mz.multicore.erp.modules.activity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.repository.AppUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** MV-02 to MV-05, docs/MODULOS_VISIVEIS_SPEC.md. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:menu-modules;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MenuModulesHttpIntegrationTest {

    private record Ctx(String token, String companyId) {}

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private CompanyRepository companies;
    @Autowired private AppUserRepository users;
    @Autowired private PasswordEncoder passwords;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    @DisplayName("MV-02..MV-04: never chosen is null; the choice is kept, validated and closed to sellers")
    void choiceIsStoredPerCompany() throws Exception {
        Ctx admin = login("ana", null);
        assertThat(company(admin).get("hiddenModules").isNull()).as("never chosen").isTrue();
        assertThat(save(admin, null).get("hiddenModules").isNull()).as("an older client does not choose").isTrue();

        assertThat(texts(save(admin, "[\"fleet\",\"assets\"]").get("hiddenModules"))).containsExactlyInAnyOrder("fleet", "assets");
        assertThat(texts(company(admin).get("hiddenModules"))).containsExactlyInAnyOrder("fleet", "assets");
        assertThat(texts(save(admin, null).get("hiddenModules"))).as("MV-03").containsExactlyInAnyOrder("fleet", "assets");

        for (String refused : List.of("fiscal", "nao-existe")) {
            MvcResult result = put(admin, "[\"" + refused + "\"]");
            assertThat(result.getResponse().getStatus()).isEqualTo(400);
            assertThat(body(result)).contains("não pode ser escondido");
        }
        assertThat(texts(company(admin).get("hiddenModules"))).hasSize(2);

        JsonNode everything = save(admin, "[]").get("hiddenModules");
        assertThat(everything.isArray() && everything.isEmpty()).as("all visible is a choice").isTrue();

        Ctx seller = seller(admin);
        assertThat(company(seller).get("hiddenModules").isArray()).isTrue();
        assertThat(put(seller, "[\"fleet\"]").getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("MV-05: an optional module with records is reported as in use, for its own company only")
    void modulesWithRecordsAreInUse() throws Exception {
        Ctx admin = login("ana", null);
        List<String> before = inUse(admin);
        MvcResult created = mockMvc.perform(auth(post("/api/fleet/vehicles"), admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"licensePlate\":\"MV-05-MC\",\"make\":\"Toyota\",\"model\":\"Dyna\",\"manufacturingYear\":2020,"
                        + "\"fuelType\":\"DIESEL\",\"initialOdometerKm\":10}")).andReturn();
        assertThat(created.getResponse().getStatus()).as(body(created)).isBetween(200, 201);
        assertThat(inUse(admin)).contains("fleet").containsAll(before);

        MvcResult other = mockMvc.perform(auth(get("/api/activity/modules-in-use?companyId=999999"), admin)).andReturn();
        assertThat(other.getResponse().getStatus()).as("another company").isGreaterThanOrEqualTo(400);
    }

    private List<String> inUse(Ctx ctx) throws Exception {
        return texts(read(mockMvc.perform(auth(get("/api/activity/modules-in-use?companyId=" + ctx.companyId()), ctx)).andReturn()));
    }

    private JsonNode company(Ctx ctx) throws Exception {
        return read(mockMvc.perform(auth(get("/api/activity/company?companyId=" + ctx.companyId()), ctx)).andReturn());
    }

    private JsonNode save(Ctx ctx, String hidden) throws Exception {
        return read(put(ctx, hidden));
    }

    private MvcResult put(Ctx ctx, String hidden) throws Exception {
        String modules = hidden == null ? "" : ",\"hiddenModules\":" + hidden;
        return mockMvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/activity/company"), ctx)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"companyId\":" + ctx.companyId() + ",\"profiles\":[\"SERVICES\"]" + modules + "}")).andReturn();
    }

    private Ctx seller(Ctx admin) throws Exception {
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            AppUser seller = new AppUser();
            seller.setUsername("vendedor-modulos");
            seller.setName("Vendedor Módulos");
            seller.setPassword(passwords.encode("password"));
            seller.setRole("SELLER");
            seller.setActive(true);
            seller.grantCompany(companies.findById(Long.valueOf(admin.companyId())).orElseThrow(), "SELLER");
            users.save(seller);
        });
        return login("vendedor-modulos", admin.companyId());
    }

    private Ctx login(String username, String companyId) throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"password\"}")).andReturn());
        return new Ctx(login.get("token").asText(),
                companyId != null ? companyId : login.get("companies").get(0).get("id").asText());
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, Ctx ctx) {
        return request.header("Authorization", "Bearer " + ctx.token()).header("X-Company-Id", ctx.companyId());
    }

    private JsonNode read(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        return om.readTree(body(result));
    }

    private static List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }

    private static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
