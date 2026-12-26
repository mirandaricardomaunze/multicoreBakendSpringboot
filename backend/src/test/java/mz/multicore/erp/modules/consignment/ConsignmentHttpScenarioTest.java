package mz.multicore.erp.modules.consignment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Consignment as the tester runs it (test report 2026-12-26): the delivery moves stock to the consignment warehouse
 * without revenue, the settlement invoices only the sold part and the ledger (2101, 7101, 2431, 3201) follows the
 * invoice and the stock at cost.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:consignment-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConsignmentHttpScenarioTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Ctx(String token, String companyId, long warehouseId) {}

    private record Books(BigDecimal clients, BigDecimal sales, BigDecimal vat, BigDecimal goods, BigDecimal valuation) {}

    @Test
    void theDeliveryMovesStockWithoutRevenueAndTheSettlementInvoicesOnlyTheSoldPart() throws Exception {
        Ctx c = context();
        long client = client(c);
        long bread = product(c, "Pão TESTE", "10", "4");
        long cake = product(c, "Bolo TESTE", "50", "20");
        entry(c, bread, "300");
        entry(c, cake, "40");
        Books before = books(c);

        JsonNode delivery = json(send(post("/api/consignments"), c, """
                {"companyId":%s,"clientId":%d,"warehouseId":%d,"deliveryDate":"%s","route":"Rota Matola",
                 "lines":[{"productId":%d,"quantity":200},{"productId":%d,"quantity":20}],"requestKey":"cg-%s"}"""
                .formatted(c.companyId(), client, c.warehouseId(), LocalDate.now(), bread, cake, UUID.randomUUID())));
        assertThat(stock(c, bread, true)).isEqualByComparingTo("100");
        assertThat(stock(c, bread, false)).as("bread at the reseller").isEqualByComparingTo("200");
        assertThat(stock(c, cake, false)).isEqualByComparingTo("20");
        Books delivered = books(c);
        assertThat(delivered.clients()).as("2101: no invoice on delivery").isEqualByComparingTo(before.clients());
        assertThat(delivered.sales()).as("7101: no revenue on delivery").isEqualByComparingTo(before.sales());
        assertThat(delivered.goods()).as("3201: a transfer keeps the goods value").isEqualByComparingTo(before.goods());
        assertThat(delivered.valuation()).isEqualByComparingTo(before.valuation());
        assertThat(statement(c, client)).isEqualByComparingTo("0");

        long id = delivery.get("id").asLong();
        long breadLine = lineOf(delivery, bread);
        long cakeLine = lineOf(delivery, cake);
        // More back than delivered, and a line of another delivery: both refused, nothing moves.
        send(post("/api/consignments/" + id + "/settle"), c, settle(c, breadLine, "150", "60", cakeLine, "0", "0"))
                .andExpect(status().isBadRequest());
        send(post("/api/consignments/" + id + "/settle"), c, settle(c, breadLine + 100_000, "200", "0", cakeLine, "20", "0"))
                .andExpect(status().isBadRequest());
        send(post("/api/consignments/" + id + "/settle"), c, settle(c, breadLine, "30", "10", breadLine, "0", "0"))
                .andExpect(status().isBadRequest());
        assertThat(stock(c, bread, false)).isEqualByComparingTo("200");
        assertThat(listed(c, "/api/consignments?companyId=" + c.companyId() + "&days=30", id).get("status").asText()).isEqualTo("OPEN");

        // Bread: 30 back in good condition, 10 stale, 160 sold. Cake: 5 back, 15 sold.
        JsonNode settled = json(send(post("/api/consignments/" + id + "/settle"), c, settle(c, breadLine, "30", "10", cakeLine, "5", "0")));
        assertThat(settled.get("status").asText()).isEqualTo("SETTLED");
        // 160 x 10 + 15 x 50 = 2 350 before VAT, 376 of VAT, 2 726 in all.
        assertThat(new BigDecimal(settled.get("invoiceTotal").asText())).isEqualByComparingTo("2726");
        assertThat(stock(c, bread, true)).as("good returns back in the shop").isEqualByComparingTo("130");
        assertThat(stock(c, cake, true)).isEqualByComparingTo("25");
        assertThat(stock(c, bread, false)).as("nothing left at the reseller").isEqualByComparingTo("0");
        assertThat(stock(c, cake, false)).isEqualByComparingTo("0");

        Books after = books(c);
        assertThat(after.clients().subtract(before.clients())).as("2101").isEqualByComparingTo("2726");
        assertThat(after.sales().subtract(before.sales()).abs()).as("7101").isEqualByComparingTo("2350");
        assertThat(after.vat().subtract(before.vat()).abs()).as("2431").isEqualByComparingTo("376");
        // Out at cost: 160 + 10 bread x 4 and 15 cake x 20 = 980.
        assertThat(after.valuation().subtract(before.valuation())).isEqualByComparingTo("-980");
        assertThat(after.goods().subtract(before.goods())).as("3201 follows the stock at cost")
                .isEqualByComparingTo(after.valuation().subtract(before.valuation()));
        assertThat(statement(c, client)).as("client current account").isEqualByComparingTo("2726");

        send(post("/api/consignments/" + id + "/settle"), c, settle(c, breadLine, "0", "0", cakeLine, "0", "0"))
                .andExpect(status().isBadRequest());
        assertThat(statement(c, client)).isEqualByComparingTo("2726");
    }

    @Test
    void everythingBackMeansNoInvoice() throws Exception {
        Ctx c = context();
        long client = client(c);
        long bread = product(c, "Pão TESTE", "10", "4");
        entry(c, bread, "50");
        Books before = books(c);
        JsonNode delivery = json(send(post("/api/consignments"), c, """
                {"companyId":%s,"clientId":%d,"warehouseId":%d,"deliveryDate":"%s",
                 "lines":[{"productId":%d,"quantity":50}],"requestKey":"cg-%s"}"""
                .formatted(c.companyId(), client, c.warehouseId(), LocalDate.now(), bread, UUID.randomUUID())));
        long line = lineOf(delivery, bread);
        JsonNode settled = json(send(post("/api/consignments/" + delivery.get("id").asLong() + "/settle"), c, """
                {"companyId":%s,"lines":[{"lineId":%d,"returned":50,"damaged":0}]}""".formatted(c.companyId(), line)));
        assertThat(settled.get("invoiceId").isNull()).isTrue();
        assertThat(stock(c, bread, true)).isEqualByComparingTo("50");
        assertThat(books(c)).isEqualTo(before);
        assertThat(statement(c, client)).isEqualByComparingTo("0");
    }

    private String settle(Ctx c, long line1, String returned1, String damaged1, long line2, String returned2, String damaged2) {
        return """
                {"companyId":%s,"lines":[{"lineId":%d,"returned":%s,"damaged":%s},{"lineId":%d,"returned":%s,"damaged":%s}]}"""
                .formatted(c.companyId(), line1, returned1, damaged1, line2, returned2, damaged2);
    }

    private static long lineOf(JsonNode delivery, long productId) {
        for (JsonNode l : delivery.get("lines")) if (l.get("productId").asLong() == productId) return l.get("id").asLong();
        throw new IllegalStateException("No line for product " + productId);
    }

    private JsonNode listed(Ctx c, String path, long id) throws Exception {
        for (JsonNode d : getJson(path, c)) if (d.get("id").asLong() == id) return d;
        throw new IllegalStateException("Delivery " + id + " not listed");
    }

    private Books books(Ctx c) throws Exception {
        return new Books(ledger(c, "2101"), ledger(c, "7101"), ledger(c, "2431"), ledger(c, "3201"), valuation(c));
    }

    /** Stock of the product in the shop warehouse, or in every other warehouse (the consignment one). */
    private BigDecimal stock(Ctx c, long productId, boolean shop) throws Exception {
        BigDecimal total = BigDecimal.ZERO;
        for (JsonNode s : getJson("/api/inventory/stocks?companyId=" + c.companyId(), c)) {
            if (s.path("productId").asLong() != productId) continue;
            if ((s.path("warehouseId").asLong() == c.warehouseId()) == shop) total = total.add(new BigDecimal(s.get("quantity").asText()));
        }
        return total;
    }

    private BigDecimal statement(Ctx c, long clientId) throws Exception {
        return new BigDecimal(getJson("/api/comercial/statements/customer?clientId=" + clientId
                + "&startDate=2000-01-01&endDate=" + LocalDate.now().plusDays(1), c).get("closingBalance").asText());
    }

    private BigDecimal valuation(Ctx c) throws Exception {
        return new BigDecimal(getJson("/api/inventory/valuation?companyId=" + c.companyId(), c).get("totalAtCost").asText());
    }

    private BigDecimal ledger(Ctx c, String account) throws Exception {
        return new BigDecimal(getJson("/api/accounting/ledger/" + account + "?from=2000-01-01&to=" + LocalDate.now().plusDays(1), c)
                .get("closingBalance").asText());
    }

    private long client(Ctx c) throws Exception {
        String nuit = String.valueOf(ThreadLocalRandom.current().nextInt(400000000, 499999999));
        return json(send(post("/api/comercial/clients"), c, """
                {"name":"Revendedor TESTE %s","taxId":"%s","email":"cg%s@exemplo.co.mz","address":"Matola","paymentTermsDays":30}"""
                .formatted(nuit, nuit, nuit))).get("id").asLong();
    }

    private long product(Ctx c, String name, String price, String cost) throws Exception {
        return json(send(post("/api/comercial/products"), c, """
                {"sku":"CS-%s","name":"%s","unitPrice":%s,"purchasePrice":%s,"minStock":0,"unitsPerBox":1,
                 "saleType":"UNIT","stockTracked":true}""".formatted(UUID.randomUUID().toString().substring(0, 8), name, price, cost)))
                .get("id").asLong();
    }

    private void entry(Ctx c, long productId, String qty) throws Exception {
        send(post("/api/inventory/movements"), c, """
                {"productId":%d,"warehouseId":%d,"quantity":%s,"movementType":"ENTRY"}""".formatted(productId, c.warehouseId(), qty))
                .andExpect(status().isOk());
    }

    private Ctx context() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String token = login.get("token").asText();
        for (JsonNode company : login.get("companies")) {
            String companyId = company.get("id").asText();
            JsonNode warehouses = getJson("/api/inventory/warehouses/sales?companyId=" + companyId, new Ctx(token, companyId, 0));
            if (!warehouses.isEmpty()) return new Ctx(token, companyId, warehouses.get(0).get("id").asLong());
        }
        throw new IllegalStateException("No company with a sales warehouse in the seed.");
    }

    private JsonNode json(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        int code = result.andReturn().getResponse().getStatus();
        if (code != 200) throw new AssertionError("HTTP " + code + ": " + body);
        return read(body);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, Ctx c) {
        return req.header("Authorization", "Bearer " + c.token()).header("X-Company-Id", c.companyId());
    }

    private JsonNode getJson(String path, Ctx c) throws Exception {
        return json(mockMvc.perform(auth(get(path), c)));
    }

    private ResultActions send(MockHttpServletRequestBuilder req, Ctx c, String body) throws Exception {
        return mockMvc.perform(auth(req, c).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode read(String body) {
        try {
            return om.readTree(body);
        } catch (Exception e) {
            throw new IllegalStateException(body, e);
        }
    }
}
