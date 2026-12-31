package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Decision 2026-12-26: a seller creates sales documents but never edits, cancels or approves, and never receives the
 * purchase price. A refusal is a 403 that says what was refused and whom to ask.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:seller-permissions;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SellerPermissionsHttpScenarioTest {

    private static final String COMPANY = "Multicore Matola Lda";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    void joaoIsASeller() {
        setJoaoRole("SELLER");
    }

    @AfterEach
    void joaoIsAManagerAgain() {
        setJoaoRole("MANAGER");
    }

    @Test
    void aSellerIsRefusedWithAMessageThatSaysWhatAndWhomToAsk() throws Exception {
        String token = login("joao");

        MvcResult edit = call(put("/api/comercial/quotations/999999").contentType(MediaType.APPLICATION_JSON).content("{}"), token);
        assertThat(edit.getResponse().getStatus()).isEqualTo(403);
        assertThat(message(edit)).isEqualTo("Sem permissão. O seu perfil não pode alterar cotações. Peça a um Gestor ou Administrador.");

        MvcResult cancel = call(post("/api/comercial/quotations/999999/cancel"), token);
        assertThat(cancel.getResponse().getStatus()).isEqualTo(403);
        assertThat(message(cancel)).contains("não pode cancelar cotações");

        MvcResult payroll = call(get("/api/hr/employees"), token);
        assertThat(payroll.getResponse().getStatus()).isEqualTo(403);
        assertThat(message(payroll)).contains("não pode ver recursos humanos");
    }

    @Test
    void aSellerNeverReceivesThePurchasePrice() throws Exception {
        JsonNode asSeller = read(call(get("/api/comercial/products"), login("joao")));
        assertThat(asSeller.size()).isPositive();
        asSeller.forEach(p -> assertThat(p.get("purchasePrice").isNull()).as(p.get("name").asText()).isTrue());

        JsonNode asAdmin = read(call(get("/api/comercial/products"), login("ana")));
        assertThat(asAdmin.findValues("purchasePrice").stream().anyMatch(v -> !v.isNull())).isTrue();
    }

    @Test
    void aSellerOpensTheExpiryBoardWithoutCosts() throws Exception {
        Integer lots = jdbc.update("update product_batches set expiration_date = current_date - 1, quantity = 2 where id = "
                + "(select min(b.id) from product_batches b join warehouses w on w.id = b.warehouse_id where w.company_id = ?)", companyId());
        assertThat(lots).as("the seed has a lot to expire").isEqualTo(1);

        JsonNode board = read(call(get("/api/expiry/board?companyId=" + companyId() + "&days=14"), login("joao")));
        assertThat(board.get("lots").size()).isPositive();
        assertThat(board.get("expiredCostValue").isNull()).isTrue();
        assertThat(board.get("atRiskCostValue").isNull()).isTrue();
        board.get("lots").forEach(l -> assertThat(l.get("costValue").isNull()).isTrue());
    }

    @Test
    void aSellerSellsAtThePosWithTheAccountNamesButNoBalances() throws Exception {
        String token = login("joao");
        JsonNode accounts = read(call(get("/api/pos/payment-accounts"), token));
        assertThat(accounts.size()).as("the seller can pick where a card or M-Pesa payment goes").isPositive();
        accounts.forEach(a -> {
            assertThat(a.get("name").asText()).isNotBlank();
            assertThat(a.has("balance")).as("no balances for a seller").isFalse();
        });

        read(call(get("/api/comercial/pos-sales/summary?companyId=" + companyId()), token));
        read(call(get("/api/comercial/pos-sales/page?companyId=" + companyId()), token));
        assertThat(call(get("/api/finance/accounts"), token).getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void aSellerRegistersAClientButNeverGivesItCredit() throws Exception {
        String token = login("joao");
        String nuit = String.valueOf(400_000_000 + (System.nanoTime() % 99_999_999));
        MvcResult withCredit = call(post("/api/comercial/clients").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Cliente com crédito (teste)","taxId":"%s","creditLimit":1000000,"paymentTermsDays":90}"""
                .formatted(nuit)), token);
        assertThat(withCredit.getResponse().getStatus()).isEqualTo(403);
        assertThat(message(withCredit)).isEqualTo("Sem permissão. O seu perfil não pode dar crédito nem prazo de pagamento"
                + " a um cliente. Peça a um Gestor ou Administrador.");

        JsonNode plain = read(call(post("/api/comercial/clients").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Cliente a pronto (teste)","taxId":"%s"}""".formatted(nuit)), token));
        assertThat(plain.get("paymentTermsDays").asInt()).isZero();
        assertThat(plain.get("creditLimit").decimalValue()).as("no credit until a manager sets it, not unlimited")
                .isEqualByComparingTo("0");
    }

    @Test
    void theSellerDashboardRefreshes() throws Exception {
        String token = login("joao");
        long company = companyId();
        MvcResult opened = call(post("/api/pos/sessions/open").contentType(MediaType.APPLICATION_JSON)
                .content("{\"operator\":\"joao\",\"openingBalance\":0,\"companyId\":" + company + "}"), token);
        assertThat(opened.getResponse().getStatus()).as(opened.getResponse().getContentAsString()).isIn(200, 400);
        MvcResult active = call(get("/api/pos/sessions/active?operator=joao&companyId=" + company), token);
        assertThat(active.getResponse().getStatus()).as(active.getResponse().getContentAsString()).isIn(200, 204);
        if (active.getResponse().getStatus() == 200) {
            read(call(get("/api/pos/sessions/" + read(active).get("id").asLong() + "/z-report"), token));
        }
        read(call(get("/api/comercial/orders/pending?companyId=" + company), token));
        read(call(get("/api/comercial/quotations/open?companyId=" + company), token));
    }

    /** A seller's formal order waits for a manager; the seller can neither decide it nor change it afterwards. */
    @Test
    void aSellersOrderWaitsForAManager() throws Exception {
        String admin = login("ana");
        long client = read(call(post("/api/comercial/clients").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Obra Matola %1$d","taxId":"%1$d","address":"Matola","paymentTermsDays":30}"""
                .formatted(ThreadLocalRandom.current().nextInt(100_000_000, 999_999_999))), admin)).get("id").asLong();
        long product = read(call(post("/api/comercial/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"SP-%d","name":"Cimento (teste)","unitPrice":100,"purchasePrice":80,"minStock":0,
                 "unitsPerBox":1,"saleType":"UNIT","stockTracked":true}""".formatted(System.nanoTime())), admin)).get("id").asLong();
        read(call(post("/api/inventory/movements").contentType(MediaType.APPLICATION_JSON).content("""
                {"productId":%d,"warehouseId":%d,"quantity":5,"movementType":"ENTRY"}""".formatted(product, warehouseId())), admin));

        String seller = login("joao");
        JsonNode order = read(call(post("/api/comercial/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":%d,"companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":1,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(client, companyId(), warehouseId(), product)), seller));
        assertThat(order.get("status").asText()).isEqualTo("PENDING_APPROVAL");

        String path = "/api/comercial/orders/" + order.get("id").asLong();
        for (MockHttpServletRequestBuilder decision : List.of(post(path + "/approve"), post(path + "/reject"),
                post(path + "/bill"), post(path + "/cancel"), post(path + "/transfer"), put(path))) {
            assertRefused(decision, seller);
        }
        assertThat(jdbc.queryForObject("select status from customer_orders where id = ?", String.class,
                order.get("id").asLong())).isEqualTo("PENDING_APPROVAL");
    }

    /** A seller sells; invoicing, delivery and transfer guides, stock and purchases belong to management. */
    @Test
    void aSellerNeverInvoicesIssuesGuidesOrMovesStock() throws Exception {
        String seller = login("joao");
        for (String route : List.of(
                "/api/comercial/invoices", "/api/comercial/quotations/999999/convert-to-invoice",
                "/api/comercial/orders/999999/fulfillment-bill", "/api/comercial/orders/999999/picking-confirm",
                "/api/comercial/orders/999999/separate",
                "/api/comercial/delivery-guides", "/api/comercial/delivery-guides/standalone",
                "/api/comercial/delivery-guides/999999/approve", "/api/comercial/delivery-guides/999999/bill",
                "/api/comercial/delivery-guides/999999/deliver",
                "/api/inventory/transfers", "/api/inventory/transfers/999999/approve",
                "/api/inventory/transfers/999999/receive",
                "/api/inventory/movements", "/api/inventory/movements/packaged", "/api/inventory/adjustments",
                "/api/purchases/orders", "/api/credit-notes", "/api/comercial/receipts")) {
            assertRefused(post(route), seller);
        }
    }

    private void assertRefused(MockHttpServletRequestBuilder request, String token) throws Exception {
        MvcResult result = call(request.contentType(MediaType.APPLICATION_JSON).content("{}"), token);
        assertThat(result.getResponse().getStatus()).as(result.getRequest().getMethod() + " " + result.getRequest().getRequestURI())
                .isEqualTo(403);
        assertThat(message(result)).as(result.getRequest().getRequestURI()).startsWith("Sem permissão.");
    }

    private long warehouseId() {
        return jdbc.queryForObject("select min(id) from warehouses where company_id = ?", Long.class, companyId());
    }

    @Test
    void everyRefusalSaysWhy() throws Exception {
        // A request for another company (a page still loading the active company after a refresh) was refused with
        // an empty body, so the screens could only say "O servidor recusou o pedido."
        MvcResult otherCompany = call(get("/api/comercial/quotations/open?companyId=999999"), login("joao"));
        assertThat(otherCompany.getResponse().getStatus()).isEqualTo(403);
        assertThat(message(otherCompany)).isNotBlank();
    }

    private void setJoaoRole(String role) {
        jdbc.update("update app_user_companies set role = ? where company_id = ? and user_id = "
                + "(select id from app_users where username = 'joao')", role, companyId());
    }

    private long companyId() {
        return jdbc.queryForObject("select id from companies where name = ?", Long.class, COMPANY);
    }

    private MvcResult call(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token)
                .header("X-Company-Id", String.valueOf(companyId()))).andReturn();
    }

    private String message(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("message").asText();
    }

    private JsonNode read(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(200);
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String login(String username) throws Exception {
        PortalTwoFactorFixture.disable(jdbc, username);
        return objectMapper.readTree(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username)))
                .andReturn().getResponse().getContentAsString()).get("token").asText();
    }
}
