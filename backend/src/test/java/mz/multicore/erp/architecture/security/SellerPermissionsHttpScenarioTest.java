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
        long client = createClient();
        long product = createStockedProduct(5);

        String seller = login("joao");
        JsonNode order = read(call(post("/api/comercial/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":%d,"companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":1,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(client, companyId(), warehouseId(), product)), seller));
        assertThat(order.get("status").asText()).isEqualTo("PENDING_APPROVAL");

        String path = "/api/comercial/orders/" + order.get("id").asLong();
        for (MockHttpServletRequestBuilder decision : List.of(post(path + "/approve"), post(path + "/reject"),
                post(path + "/cancel"), post(path + "/transfer"), put(path))) {
            assertRefused(decision, seller);
        }
        // The seller invoices, but only what a manager approved: the pending order is refused by its status.
        MvcResult bill = call(post(path + "/bill"), seller);
        assertThat(bill.getResponse().getStatus()).isEqualTo(400);
        assertThat(message(bill)).contains("só se fatura o que está por faturar");
        assertThat(jdbc.queryForObject("select status from customer_orders where id = ?", String.class,
                order.get("id").asLong())).isEqualTo("PENDING_APPROVAL");
    }

    /** Decision 2027-01-01: discounts on orders are given by a manager, never by a seller. */
    @Test
    void onlyAManagerDiscountsAnOrder() throws Exception {
        long client = createClient();
        long product = createStockedProduct(5);
        String body = """
                {"clientId":%d,"companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":1,"taxRate":0.16,"discountPercentage":5}]}"""
                .formatted(client, companyId(), warehouseId(), product);

        MvcResult refused = call(post("/api/comercial/orders").contentType(MediaType.APPLICATION_JSON).content(body), login("joao"));
        assertThat(refused.getResponse().getStatus()).isEqualTo(400);
        assertThat(message(refused)).contains("Só um Gestor pode dar desconto numa encomenda");

        joaoIsAManagerAgain();
        JsonNode order = read(call(post("/api/comercial/orders").contentType(MediaType.APPLICATION_JSON).content(body), login("joao")));
        assertThat(order.get("lines").get(0).get("discountPercentage").decimalValue()).isEqualByComparingTo("5");
    }

    /**
     * Decision 2026-12-31: a seller invoices; an invoice above the approvals engine's automatic limit (50 000 MT) gets
     * no number and moves no stock until a manager approves it.
     */
    @Test
    void aSellerInvoicesAndABigInvoiceWaitsForApproval() throws Exception {
        long client = createClient();
        long product = createStockedProduct(600);
        String seller = login("joao");

        JsonNode small = read(call(invoice(client, product, 5), seller));
        assertThat(small.get("status").asText()).isEqualTo("APPROVED");
        assertThat(small.get("invoiceNumber").asText()).isNotBlank();
        assertThat(stockOf(product)).isEqualByComparingTo("595");

        JsonNode big = read(call(invoice(client, product, 500), seller)); // 50 000 + IVA = 58 000 MT
        assertThat(big.get("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(big.get("invoiceNumber").isNull()).isTrue();
        assertThat(stockOf(product)).isEqualByComparingTo("595");
        assertThat(jdbc.queryForObject("select count(*) from approval_requests where document_type = 'INVOICE' "
                + "and document_id = ? and status = 'PENDING'", Integer.class, big.get("id").asLong())).isEqualTo(1);
    }

    /**
     * Decision 2027-01-01: each company sets the approvals engine's limits (automatic and manager's); only the
     * administrator changes them, so a manager never raises the limit of what they approve themselves.
     */
    @Test
    void theAdministratorSetsTheApprovalLimitsThatASellersInvoiceFollows() throws Exception {
        String admin = login("ana");
        JsonNode defaults = read(call(get("/api/approvals/limits"), admin));
        assertThat(defaults.get("autoApproveLimit").decimalValue()).isEqualByComparingTo("50000");
        assertThat(defaults.get("managerLimit").decimalValue()).isEqualByComparingTo("250000");
        assertThat(defaults.get("companyDefined").asBoolean()).isFalse();

        assertRefused(limits(1000, 5000), login("joao"));
        setJoaoRole("MANAGER");
        try {
            MvcResult byManager = call(limits(1000, 5000), login("joao"));
            assertThat(byManager.getResponse().getStatus()).isEqualTo(403);
            assertThat(message(byManager)).contains("Administrador");
        } finally {
            setJoaoRole("SELLER");
        }
        MvcResult inverted = call(limits(2000, 1000), admin);
        assertThat(inverted.getResponse().getStatus()).isEqualTo(400);
        assertThat(message(inverted)).contains("limite do Gestor não pode ser inferior");
        assertThat(call(limits(-1, 1000), admin).getResponse().getStatus()).isEqualTo(400);

        try {
            JsonNode saved = read(call(limits(1000, 5000), admin));
            assertThat(saved.get("companyDefined").asBoolean()).isTrue();
            long client = createClient();
            long product = createStockedProduct(100);
            String seller = login("joao");
            JsonNode small = read(call(invoice(client, product, 5), seller)); // 580 MT
            assertThat(small.get("status").asText()).isEqualTo("APPROVED");
            JsonNode forManager = read(call(invoice(client, product, 10), seller)); // 1 160 MT
            JsonNode forAdmin = read(call(invoice(client, product, 50), seller)); // 5 800 MT
            assertThat(requiredRole(forManager.get("id").asLong())).isEqualTo("MANAGER");
            assertThat(requiredRole(forAdmin.get("id").asLong())).isEqualTo("ADMIN");
        } finally {
            read(call(limits(50000, 250000), admin));
        }
    }

    private MockHttpServletRequestBuilder limits(int automatic, int manager) {
        return put("/api/approvals/limits").contentType(MediaType.APPLICATION_JSON)
                .content("{\"autoApproveLimit\":%d,\"managerLimit\":%d}".formatted(automatic, manager));
    }

    private String requiredRole(long invoiceId) {
        return jdbc.queryForObject("select required_role from approval_requests where document_type = 'INVOICE' "
                + "and document_id = ? and status = 'PENDING'", String.class, invoiceId);
    }

    /** The same limit holds when a seller converts a big quotation into an invoice. */
    @Test
    void aSellersBigQuotationInvoiceWaitsForApproval() throws Exception {
        long product = createStockedProduct(600);
        String seller = login("joao");
        long quotation = read(call(post("/api/comercial/quotations").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":%d,"companyId":%d,"warehouseId":%d,"validityDays":15,
                 "lines":[{"productId":%d,"quantity":500,"discountPercentage":0}]}"""
                .formatted(createClient(), companyId(), warehouseId(), product)), seller)).get("id").asLong();

        JsonNode invoice = read(call(post("/api/comercial/quotations/" + quotation + "/convert-to-invoice"), seller));
        assertThat(invoice.get("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(invoice.get("invoiceNumber").isNull()).isTrue();
        assertThat(stockOf(product)).isEqualByComparingTo("600");
    }

    /** A seller issues a delivery guide; it waits for a manager, and the seller cannot decide it. */
    @Test
    void aSellerIssuesAGuideThatAManagerApproves() throws Exception {
        String seller = login("joao");
        MvcResult created = call(post("/api/comercial/delivery-guides/standalone").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":%d,"warehouseId":%d,"responsible":"Motorista Jaime","vehicle":"AAA-123-MC",
                 "lines":[{"productId":%d,"quantity":1}]}""".formatted(createClient(), warehouseId(), createStockedProduct(5))), seller);
        assertThat(created.getResponse().getStatus()).as(created.getResponse().getContentAsString()).isEqualTo(201);
        JsonNode guide = objectMapper.readTree(created.getResponse().getContentAsString());
        assertThat(guide.get("status").asText()).isEqualTo("PENDING_APPROVAL");

        String path = "/api/comercial/delivery-guides/" + guide.get("id").asLong();
        for (String decision : List.of("/approve", "/reject", "/cancel", "/deliver")) {
            assertRefused(post(path + decision), seller);
        }
    }

    /** Decision 2026-12-31: a seller creates and submits a stock transfer; only a manager's approval moves the stock. */
    @Test
    void aSellersTransferWaitsForAManager() throws Exception {
        long product = createStockedProduct(5);
        String seller = login("joao");
        long transfer = read(call(post("/api/inventory/transfers").contentType(MediaType.APPLICATION_JSON).content("""
                {"companyId":%d,"originWarehouseId":%d,"destinationWarehouseId":%d,"driverName":"Motorista Jaime",
                 "vehiclePlate":"AAA-123-MC","lines":[{"productId":%d,"quantity":2}]}"""
                .formatted(companyId(), warehouseId(), otherWarehouseId(), product)), seller)).get("id").asLong();
        JsonNode submitted = read(call(post("/api/inventory/transfers/" + transfer + "/submit"), seller));
        assertThat(submitted.get("status").asText()).isEqualTo("AWAITING_SEPARATION");
        assertThat(jdbc.queryForObject("select required_role from approval_requests where document_type = 'STOCK_TRANSFER' "
                + "and document_id = ? and status = 'PENDING'", String.class, transfer)).isEqualTo("MANAGER");

        String path = "/api/inventory/transfers/" + transfer;
        for (String decision : List.of("/approve", "/reject", "/cancel", "/receive", "/complete-separation")) {
            assertRefused(post(path + decision), seller);
        }
        assertRefused(put(path), seller);
        assertThat(stockOf(product)).isEqualByComparingTo("5");
    }

    /** What stays with management: approvals, moving stock directly, purchases, credit notes and receipts. */
    @Test
    void aSellerNeverApprovesOrMovesStockDirectly() throws Exception {
        String seller = login("joao");
        for (String route : List.of(
                "/api/comercial/orders/999999/fulfillment-bill", "/api/comercial/orders/999999/picking-confirm",
                "/api/comercial/orders/999999/separate", "/api/comercial/invoices/999999/cancel",
                "/api/inventory/movements", "/api/inventory/movements/packaged", "/api/inventory/adjustments",
                "/api/purchases/orders", "/api/credit-notes", "/api/comercial/receipts")) {
            assertRefused(post(route), seller);
        }
    }

    private MockHttpServletRequestBuilder invoice(long client, long product, int units) {
        return post("/api/comercial/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":%d,"companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":%d,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(client, companyId(), warehouseId(), product, units));
    }

    private long createClient() throws Exception {
        return read(call(post("/api/comercial/clients").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Obra Matola %1$d","taxId":"%1$d","address":"Matola","paymentTermsDays":0}"""
                .formatted(ThreadLocalRandom.current().nextInt(100_000_000, 999_999_999))), login("ana"))).get("id").asLong();
    }

    /** An article at 100 MT the unit with this stock in the main warehouse. */
    private long createStockedProduct(int units) throws Exception {
        String admin = login("ana");
        long product = read(call(post("/api/comercial/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"SP-%d","name":"Cimento (teste)","unitPrice":100,"purchasePrice":80,"minStock":0,
                 "unitsPerBox":1,"saleType":"UNIT","stockTracked":true}""".formatted(System.nanoTime())), admin)).get("id").asLong();
        read(call(post("/api/inventory/movements").contentType(MediaType.APPLICATION_JSON).content("""
                {"productId":%d,"warehouseId":%d,"quantity":%d,"movementType":"ENTRY"}""".formatted(product, warehouseId(), units)), admin));
        return product;
    }

    private java.math.BigDecimal stockOf(long product) {
        return jdbc.queryForObject("select coalesce(sum(quantity), 0) from stocks where product_id = ? and warehouse_id = ?",
                java.math.BigDecimal.class, product, warehouseId());
    }

    private long otherWarehouseId() {
        return jdbc.queryForObject("select max(id) from warehouses where company_id = ?", Long.class, companyId());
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
