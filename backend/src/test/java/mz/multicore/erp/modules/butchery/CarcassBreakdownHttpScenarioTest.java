package mz.multicore.erp.modules.butchery;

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
 * Carcass breakdowns as the tester runs them (test report 2026-12-26): the carcass must be in stock, and the ledger
 * (3201) must follow the stock at cost through a breakdown and its cancellation.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:butchery-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CarcassBreakdownHttpScenarioTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Ctx(String token, String companyId, long warehouseId) {}

    private record Ox(long carcass, long fillet, long steak, long bones) {}

    @Test
    void aBreakdownNeedsTheCarcassInStock() throws Exception {
        Ctx c = context();
        Ox ox = ox(c, "100");
        send(post("/api/butchery/breakdowns"), c, breakdown(c, ox, "150", null)).andExpect(status().is4xxClientError());
        assertThat(stock(c, ox.carcass())).isEqualByComparingTo("100");
        assertThat(stock(c, ox.fillet())).isEqualByComparingTo("0");
    }

    @Test
    void ledgerFollowsTheStockAtCostThroughBreakdownAndCancellation() throws Exception {
        Ctx c = context();
        Ox ox = ox(c, "250");
        BigDecimal goods = ledger(c, "3201");
        BigDecimal valuation = valuation(c);

        // The slaughterhouse invoice says 45 000, not the 200 x 200 = 40 000 the carcass is booked at.
        JsonNode done = json(send(post("/api/butchery/breakdowns"), c, breakdown(c, ox, "200", "45000")));
        assertThat(stock(c, ox.carcass())).isEqualByComparingTo("50");
        // 45 000 over the 120 kg of priced cuts: the 40 kg of bones carry no cost and are not sold.
        assertThat(new BigDecimal(done.get("costPerSaleableKg").asText())).isEqualByComparingTo("375");
        assertThat(ledger(c, "3201").subtract(goods)).as("3201 after the breakdown")
                .isEqualByComparingTo(valuation(c).subtract(valuation));
        assertThat(ledger(c, "3201").subtract(goods)).isEqualByComparingTo("5000");

        json(send(post("/api/butchery/breakdowns/" + done.get("id").asLong() + "/cancel"), c,
                "{\"companyId\":%s,\"reason\":\"Pesagem errada\"}".formatted(c.companyId())));
        assertThat(stock(c, ox.carcass())).isEqualByComparingTo("250");
        assertThat(ledger(c, "3201").subtract(goods)).as("3201 after the cancellation")
                .isEqualByComparingTo(valuation(c).subtract(valuation));
        assertThat(ledger(c, "3201").subtract(goods)).isEqualByComparingTo("0");
    }

    @Test
    void withoutACostTheCarcassGoesAtItsBookValue() throws Exception {
        Ctx c = context();
        Ox ox = ox(c, "250");
        BigDecimal goods = ledger(c, "3201");
        BigDecimal valuation = valuation(c);
        JsonNode done = json(send(post("/api/butchery/breakdowns"), c, breakdown(c, ox, "200", null)));
        assertThat(new BigDecimal(done.get("inputCost").asText())).isEqualByComparingTo("40000");
        assertThat(ledger(c, "3201").subtract(goods)).isEqualByComparingTo("0");
        assertThat(valuation(c).subtract(valuation)).as("valor do stock ao custo").isEqualByComparingTo("0");
    }

    @Test
    void aCutAlreadySoldBlocksTheCancellation() throws Exception {
        Ctx c = context();
        Ox ox = ox(c, "250");
        JsonNode done = json(send(post("/api/butchery/breakdowns"), c, breakdown(c, ox, "200", null)));
        // 5 kg of fillet leave the cold room (written off here, as a sale would take them).
        json(send(post("/api/inventory/waste"), c, """
                {"companyId":%s,"warehouseId":%d,"productId":%d,"quantity":5,"reason":"DAMAGED","notes":"Teste",
                 "idempotencyKey":"w-%s"}""".formatted(c.companyId(), c.warehouseId(), ox.fillet(), UUID.randomUUID())));
        send(post("/api/butchery/breakdowns/" + done.get("id").asLong() + "/cancel"), c,
                "{\"companyId\":%s,\"reason\":\"Teste\"}".formatted(c.companyId())).andExpect(status().is4xxClientError());
        assertThat(stock(c, ox.carcass())).isEqualByComparingTo("50");
        assertThat(stock(c, ox.fillet())).isEqualByComparingTo("15");
    }

    private Ox ox(Ctx c, String carcassKg) throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 6);
        long carcass = product(c, "Boi TESTE " + tag, "0", "200");
        long fillet = product(c, "Lombo TESTE " + tag, "900", "0");
        long steak = product(c, "Bife TESTE " + tag, "420", "0");
        long bones = product(c, "Ossos TESTE " + tag, "0", "0");
        entry(c, carcass, carcassKg);
        return new Ox(carcass, fillet, steak, bones);
    }

    private String breakdown(Ctx c, Ox ox, String inputKg, String inputCost) {
        return """
                {"companyId":%s,"warehouseId":%d,"sourceProductId":%d,"inputKg":%s,"inputCost":%s,"requestKey":"dm-%s",
                 "lines":[{"productId":%d,"kg":20},{"productId":%d,"kg":100},{"productId":%d,"kg":40}]}"""
                .formatted(c.companyId(), c.warehouseId(), ox.carcass(), inputKg, inputCost, UUID.randomUUID(),
                        ox.fillet(), ox.steak(), ox.bones());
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
                {"sku":"TL-%s","name":"%s","unitPrice":%s,"purchasePrice":%s,"minStock":0,"unitsPerBox":1,
                 "saleType":"WEIGHT","stockTracked":true}""".formatted(UUID.randomUUID().toString().substring(0, 8), name, price, cost)))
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
