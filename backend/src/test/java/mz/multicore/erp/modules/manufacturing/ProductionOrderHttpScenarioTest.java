package mz.multicore.erp.modules.manufacturing;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Production orders end to end through the API, as the tester runs them (test report 2026-12-26): two raw materials,
 * a BOM with scrap, labour and overhead, an order started and completed. Stock, average cost and the ledger must agree.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:production-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductionOrderHttpScenarioTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Ctx(String token, String companyId, long warehouseId) {}

    private record Setup(long flour, long sugar, long cake, long bom) {}

    @Test
    void completedOrderMovesStockCostAndLedgerTogether() throws Exception {
        Ctx c = context();
        Setup s = setup(c, "100", "50");
        BigDecimal goods = ledger(c, "3201");
        BigDecimal finished = ledger(c, "3401");
        BigDecimal valuation = valuation(c);

        long order = createOrder(c, s.bom(), "20");
        json(send(post("/api/manufacturing/orders/" + order + "/start"), c, ""));
        JsonNode done = json(send(post("/api/manufacturing/orders/" + order + "/complete?producedQuantity=20"), c, ""));

        // Flour 2 per 10 with 5 % scrap -> 4,2 x 40 = 168; sugar 1 per 10 -> 2 x 10 = 20; labour + overhead 150 per 10 -> 300.
        assertThat(done.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(new BigDecimal(done.get("totalProductionCost").asText())).isEqualByComparingTo("488");
        assertThat(stock(c, s.flour())).isEqualByComparingTo("95.8");
        assertThat(stock(c, s.sugar())).isEqualByComparingTo("48");
        assertThat(stock(c, s.cake())).isEqualByComparingTo("20");
        assertThat(ledger(c, "3201").subtract(goods)).as("matérias-primas consumidas").isEqualByComparingTo("-188");
        assertThat(ledger(c, "3401").subtract(finished)).as("produto acabado").isEqualByComparingTo("488");
        // The books and the stock at cost move by the same amount.
        assertThat(valuation(c).subtract(valuation)).as("valor do stock ao custo").isEqualByComparingTo("300");

        send(post("/api/manufacturing/orders/" + order + "/complete"), c, "").andExpect(status().is4xxClientError());
        send(post("/api/manufacturing/orders/" + order + "/cancel"), c, "").andExpect(status().is4xxClientError());
    }

    @Test
    void producingMoreThanPlannedNeverTakesStockBelowZero() throws Exception {
        Ctx c = context();
        // Exactly enough flour for the 10 planned (2,1), not for 20.
        Setup s = setup(c, "2.1", "50");
        long order = createOrder(c, s.bom(), "10");

        send(post("/api/manufacturing/orders/" + order + "/complete?producedQuantity=20"), c, "").andExpect(status().is4xxClientError());
        assertThat(stock(c, s.flour())).isEqualByComparingTo("2.1");
        assertThat(stock(c, s.cake())).isEqualByComparingTo("0");
    }

    @Test
    void producingLessThanPlannedOnlyNeedsTheStockItConsumes() throws Exception {
        Ctx c = context();
        // Flour for 10 cakes (2,1) on an order of 20: producing 10 must go through.
        Setup s = setup(c, "2.1", "50");
        long order = createOrder(c, s.bom(), "20");

        JsonNode done = json(send(post("/api/manufacturing/orders/" + order + "/complete?producedQuantity=10"), c, ""));
        assertThat(stock(c, s.flour())).isEqualByComparingTo("0");
        assertThat(stock(c, s.cake())).isEqualByComparingTo("10");
        // Flour 2,1 x 40 = 84; sugar 1 x 10 = 10; labour + overhead for 10 = 150. Same unit cost as the full order.
        assertThat(new BigDecimal(done.get("totalProductionCost").asText())).isEqualByComparingTo("244");
        assertThat(new BigDecimal(done.get("unitProductionCost").asText())).isEqualByComparingTo("24.4");
    }

    private Setup setup(Ctx c, String flourQty, String sugarQty) throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 6);
        long flour = product(c, "Farinha TESTE " + tag, "0", "40");
        long sugar = product(c, "Acucar TESTE " + tag, "0", "10");
        long cake = product(c, "Bolo TESTE " + tag, "60", "0");
        entry(c, flour, flourQty);
        entry(c, sugar, sugarQty);
        long bom = json(send(post("/api/manufacturing/boms"), c, """
                {"bomCode":"BL-%s","name":"Bolo","finishedProductId":%d,"baseQuantity":10,
                 "estimatedLaborCost":100,"estimatedOverheadCost":50,
                 "items":[{"rawMaterialProductId":%d,"requiredQuantity":2,"scrapPercentage":5},
                          {"rawMaterialProductId":%d,"requiredQuantity":1}]}""".formatted(tag, cake, flour, sugar))).get("id").asLong();
        return new Setup(flour, sugar, cake, bom);
    }

    private long createOrder(Ctx c, long bom, String qty) throws Exception {
        return json(send(post("/api/manufacturing/orders"), c, """
                {"bomId":%d,"plannedQuantity":%s,"sourceWarehouseId":%d,"targetWarehouseId":%d}"""
                .formatted(bom, qty, c.warehouseId(), c.warehouseId()))).get("id").asLong();
    }

    private BigDecimal stock(Ctx c, long productId) throws Exception {
        for (JsonNode s : getJson("/api/inventory/stocks?companyId=" + c.companyId() + "&warehouseId=" + c.warehouseId(), c)) {
            if (s.path("productId").asLong() == productId) return new BigDecimal(s.get("quantity").asText());
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal valuation(Ctx c) throws Exception {
        return new BigDecimal(getJson("/api/inventory/valuation?companyId=" + c.companyId(), c).get("totalAtCost").asText());
    }

    private BigDecimal ledger(Ctx c, String account) throws Exception {
        return new BigDecimal(getJson("/api/accounting/ledger/" + account + "?from=2000-01-01&to=" + LocalDate.now().plusDays(1), c)
                .get("closingBalance").asText());
    }

    private long product(Ctx c, String name, String price, String cost) throws Exception {
        return json(send(post("/api/comercial/products"), c, """
                {"sku":"PO-%s","name":"%s","unitPrice":%s,"purchasePrice":%s,"minStock":0,"unitsPerBox":1,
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
