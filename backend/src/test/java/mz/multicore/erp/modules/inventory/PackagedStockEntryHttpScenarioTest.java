package mz.multicore.erp.modules.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.service.CompanyRoleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Stock entry by boxes (docs/CADASTRO_POR_CAIXAS_SPEC.md §6): boxes, packages per box, units per package,
 * loose packages and loose units. The server works out the units per box and the total units, validates every level,
 * and keeps the new composition on the product card for whoever may change products.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:packaged-stock-entry;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PackagedStockEntryHttpScenarioTest {

    private static final String COMPANY = "Multicore Matola Lda";
    private static final String ADMIN = "ana";
    private static final String MANAGER = "joao";
    private static final String ENTRY = "/api/inventory/movements/packaged";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompanyRoleService companyRoles;

    @AfterEach
    void baseRolesAgain() {
        jdbc.update("update app_user_companies set role = 'MANAGER', company_role_id = null where company_id = ? and user_id = "
                + "(select id from app_users where username = ?)", companyId(), MANAGER);
        jdbc.update("delete from company_role_permissions");
        jdbc.update("delete from company_roles");
    }

    @Test
    @DisplayName("Entrada por caixas: 10 cx de 6 emb × 12 un, mais 2 emb e 5 un soltas, dá 749 unidades")
    void boxesPackagesAndLooseUnitsMakeTheTotal() throws Exception {
        long product = createProduct(6, 12);

        JsonNode movement = ok(send(entry(product, 10, 6, 12, 2, 5), ADMIN));

        assertThat(movement.get("quantity").decimalValue()).isEqualByComparingTo("749");
        assertThat(movement.get("movementType").asText()).isEqualTo("ENTRY");
        assertComposition(product, 6, 12, 72);
    }

    @Test
    @DisplayName("A composição escrita na entrada fica na ficha do artigo, com as unidades por caixa calculadas")
    void aNewCompositionIsKeptOnTheProduct() throws Exception {
        long product = createProduct(6, 12);

        JsonNode movement = ok(send(entry(product, 3, 4, 10, 0, 0), ADMIN));

        assertThat(movement.get("quantity").decimalValue()).isEqualByComparingTo("120");
        assertComposition(product, 4, 10, 40);
    }

    @Test
    @DisplayName("Cada nível é validado: soltas abaixo de uma caixa e de uma embalagem, composição e total maiores que zero")
    void everyLevelIsValidated() throws Exception {
        long product = createProduct(6, 12);

        assertRefused(entry(product, 1, 6, 12, 6, 0), "As embalagens soltas devem ser inferiores a uma caixa.");
        assertRefused(entry(product, 1, 6, 12, 0, 12), "As unidades soltas devem ser inferiores a uma embalagem.");
        assertRefused(entry(product, 1, 0, 12, 0, 0), "As embalagens por caixa devem ser maiores que zero.");
        assertRefused(entry(product, 1, 6, 0, 0, 0), "As unidades por embalagem devem ser maiores que zero.");
        assertRefused(entry(product, 0, 6, 12, 0, 0),
                "Indique uma quantidade maior que zero em caixas, embalagens e/ou unidades.");
        assertComposition(product, 6, 12, 72);
        assertThat(jdbc.queryForObject("select count(*) from stock_movements where product_id = ?", Long.class, product))
                .isZero();
    }

    @Test
    @DisplayName("Sem products.update, a entrada com a composição do artigo passa e a que a muda é recusada sem mexer no stock")
    void changingTheCompositionNeedsProductUpdate() throws Exception {
        long product = createProduct(6, 12);
        Set<String> permissions = BuiltInRole.MANAGER.permissions().stream().map(Permission::key)
                .collect(Collectors.toSet());
        permissions.remove("products.update");
        Long role = CurrentUserContext.runAsSystem(companyId(), () -> companyRoles.create(
                new CreateCompanyRoleRequest("Fiel de armazém", "MANAGER", permissions)).id());
        jdbc.update("update app_user_companies set company_role_id = ? where company_id = ? and user_id = "
                + "(select id from app_users where username = ?)", role, companyId(), MANAGER);

        ok(send(entry(product, 1, 6, 12, 0, 0), MANAGER));
        MvcResult refused = send(entry(product, 1, 4, 10, 0, 0), MANAGER);

        assertThat(refused.getResponse().getStatus()).isEqualTo(403);
        assertComposition(product, 6, 12, 72);
        assertThat(jdbc.queryForObject("select count(*) from stock_movements where product_id = ?", Long.class, product))
                .isEqualTo(1L);
    }

    private void assertRefused(MockHttpServletRequestBuilder request, String message) throws Exception {
        MvcResult result = send(request, ADMIN);
        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("message").asText()).isEqualTo(message);
    }

    private void assertComposition(long product, int packagesPerBox, int unitsPerPackage, int unitsPerBox) {
        assertThat(jdbc.queryForList("select packages_per_box, units_per_package, units_per_box from products where id = ?",
                product).getFirst().values().stream().map(value -> ((Number) value).intValue()).toList())
                .containsExactly(packagesPerBox, unitsPerPackage, unitsPerBox);
    }

    private MockHttpServletRequestBuilder entry(long product, int boxes, int packagesPerBox, int unitsPerPackage,
                                                int loosePackages, int looseUnits) {
        return post(ENTRY).contentType(MediaType.APPLICATION_JSON).content("""
                {"productId":%d,"warehouseId":%d,"boxes":%d,"packagesPerBox":%d,"unitsPerPackage":%d,
                 "loosePackages":%d,"looseUnits":%d,"description":"Entrada por caixas"}"""
                .formatted(product, warehouseId(), boxes, packagesPerBox, unitsPerPackage, loosePackages, looseUnits));
    }

    /**
     * CADASTRO_POR_CAIXAS_SPEC §6 point 4: stock is kept in units, so a sale never has to complete a box. 2 boxes of
     * 6 × 12 come in (144 un); 5 loose units and then 1 box + 3 units (75 un) go out at 100 MT + 16% IVA each.
     */
    @Test
    @DisplayName("Vende-se em unidades soltas, sem completar caixa, e o stock e os totais batem certo")
    void looseUnitsAreSoldAndEverythingAddsUp() throws Exception {
        long product = createProduct(6, 12);
        ok(send(post(ENTRY).contentType(MediaType.APPLICATION_JSON).content("""
                {"productId":%d,"warehouseId":%d,"boxes":2,"packagesPerBox":6,"unitsPerPackage":12}"""
                .formatted(product, warehouseId())), ADMIN));
        long client = createClient();

        JsonNode loose = ok(send(invoice(client, product, "5"), ADMIN));
        assertThat(loose.get("totalBeforeTax").decimalValue()).isEqualByComparingTo("500.00");
        assertThat(loose.get("taxAmount").decimalValue()).isEqualByComparingTo("80.00");
        assertThat(loose.get("totalAmount").decimalValue()).isEqualByComparingTo("580.00");
        assertThat(stockOf(product)).isEqualByComparingTo("139");

        JsonNode boxAndUnits = ok(send(invoice(client, product, "75"), ADMIN));
        assertThat(boxAndUnits.get("totalBeforeTax").decimalValue()).isEqualByComparingTo("7500.00");
        assertThat(boxAndUnits.get("totalAmount").decimalValue()).isEqualByComparingTo("8700.00");
        // 64 units left: no full box, 5 packages of 12 and 4 loose units.
        assertThat(stockOf(product)).isEqualByComparingTo("64");

        MvcResult tooMuch = send(invoice(client, product, "65"), ADMIN);
        assertThat(tooMuch.getResponse().getStatus()).isBetween(400, 499);
        assertThat(stockOf(product)).isEqualByComparingTo("64");
    }

    private MockHttpServletRequestBuilder invoice(long client, long product, String units) {
        return post("/api/comercial/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":%d,"companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":%s,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(client, companyId(), warehouseId(), product, units));
    }

    private java.math.BigDecimal stockOf(long product) throws Exception {
        for (JsonNode stock : ok(send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/inventory/stocks?warehouseId=" + warehouseId()), ADMIN))) {
            if (stock.get("productId").asLong() == product) return stock.get("quantity").decimalValue();
        }
        return java.math.BigDecimal.ZERO;
    }

    private long createClient() throws Exception {
        int taxId = java.util.concurrent.ThreadLocalRandom.current().nextInt(100_000_000, 999_999_999);
        return ok(send(post("/api/comercial/clients").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Loja %1$d","taxId":"%1$d","address":"Matola","paymentTermsDays":0}""".formatted(taxId)), ADMIN))
                .get("id").asLong();
    }

    private long createProduct(int packagesPerBox, int unitsPerPackage) throws Exception {
        MockHttpServletRequestBuilder create = post("/api/comercial/products").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"sku":"CX-%d","name":"Artigo em caixas (teste)","unitPrice":100,"purchasePrice":80,"minStock":0,
                         "unitsPerBox":%d,"packagesPerBox":%d,"unitsPerPackage":%d,"saleType":"UNIT","stockTracked":true}"""
                        .formatted(System.nanoTime(), packagesPerBox * unitsPerPackage, packagesPerBox, unitsPerPackage));
        return ok(send(create, ADMIN)).get("id").asLong();
    }

    private MvcResult send(MockHttpServletRequestBuilder request, String username) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + login(username))
                .header("X-Company-Id", String.valueOf(companyId()))).andReturn();
    }

    private JsonNode ok(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(result.getResponse().getStatus()).as(body).isEqualTo(200);
        return objectMapper.readTree(body);
    }

    private String login(String username) throws Exception {
        jdbc.update("update app_users set totp_secret = null, last_totp_step = null where username = ?", username);
        return objectMapper.readTree(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username)))
                .andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    private long companyId() {
        return jdbc.queryForObject("select id from companies where name = ?", Long.class, COMPANY);
    }

    private long warehouseId() {
        return jdbc.queryForObject("select min(id) from warehouses where company_id = ?", Long.class, companyId());
    }
}
