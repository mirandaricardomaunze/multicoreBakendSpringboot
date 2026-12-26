package mz.multicore.erp.modules.projects;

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
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Client projects as the tester runs them ({@code docs/OBRAS_CLIENTE_SPEC.md}): a contractor's site follows each order
 * to its invoice, payments and cancellations, and a closed site or another client's order is refused.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:projects-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomerProjectHttpScenarioTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Ctx(String token, String companyId, long warehouseId) {}

    @Test
    void statementFollowsOrdersInvoicesPaymentsAndCancellations() throws Exception {
        Ctx c = context();
        long client = client(c);
        long product = product(c);
        long project = project(c, client, "Moradia Triunfo").get("id").asLong();

        // 100 blocks at 45 + 16% VAT = 5 220, billed; 10 blocks = 522 still to bill.
        long billed = order(c, client, product, 100);
        long pending = order(c, client, product, 10);
        attach(c, project, billed).andExpect(status().isOk());
        attach(c, project, pending).andExpect(status().isOk());
        JsonNode invoice = json(send(post("/api/comercial/orders/" + billed + "/bill"), c, ""));
        assertThat(stock(c, product)).isEqualByComparingTo("900");

        JsonNode s = statement(c, project);
        assertThat(s.get("lines").size()).isEqualTo(2);
        assertThat(money(s, "orderedTotal")).isEqualByComparingTo("5742");
        assertThat(money(s, "invoicedTotal")).isEqualByComparingTo("5220");
        assertThat(money(s, "outstanding")).isEqualByComparingTo("5220");

        // A partial payment lowers the debt of the site; cancelling the receipt puts it back.
        long account = getJson("/api/finance/accounts", c).get(0).get("id").asLong();
        long receipt = json(send(post("/api/comercial/receipts"), c, """
                {"invoiceId":%d,"treasuryAccountId":%d,"paymentMethod":"BANK_TRANSFER","amountPaid":2000}"""
                .formatted(invoice.get("id").asLong(), account))).get("id").asLong();
        assertThat(money(statement(c, project), "outstanding")).isEqualByComparingTo("3220");
        JsonNode listed = projectInList(c, client, project);
        assertThat(money(listed, "outstanding")).isEqualByComparingTo("3220");
        assertThat(money(listed, "orderedTotal")).isEqualByComparingTo("5742");
        assertThat(listed.get("orderCount").asInt()).isEqualTo(2);
        send(post("/api/comercial/receipts/" + receipt + "/cancel"), c, "{\"reason\":\"Engano\"}").andExpect(status().is2xxSuccessful());
        assertThat(money(statement(c, project), "outstanding")).isEqualByComparingTo("5220");

        // A cancelled order is no longer something the client ordered for the site.
        send(post("/api/comercial/orders/" + pending + "/cancel"), c, "{\"reason\":\"Cliente desistiu\"}")
                .andExpect(status().is2xxSuccessful());
        s = statement(c, project);
        assertThat(money(s, "orderedTotal")).as("ordered after cancelling the pending order").isEqualByComparingTo("5220");
        assertThat(money(projectInList(c, client, project), "orderedTotal")).isEqualByComparingTo("5220");

        // Voiding the invoice: nothing billed and nothing owed on the site any more; stock comes back.
        send(post("/api/comercial/invoices/" + invoice.get("id").asLong() + "/cancel"), c, "{\"reason\":\"Fatura errada\"}")
                .andExpect(status().is2xxSuccessful());
        s = statement(c, project);
        assertThat(money(s, "invoicedTotal")).isEqualByComparingTo("0");
        assertThat(money(s, "outstanding")).isEqualByComparingTo("0");
        assertThat(stock(c, product)).isEqualByComparingTo("1000");
    }

    @Test
    void closedSitesOtherClientsAndClientChangesAreRefused() throws Exception {
        Ctx c = context();
        long client = client(c);
        long other = client(c);
        long product = product(c);
        JsonNode first = project(c, client, "Armazém da Matola");
        JsonNode second = project(c, client, "Escola de Boane");
        assertThat(first.get("code").asText()).matches("OB-\\d{4}");
        assertThat(second.get("code").asText()).isNotEqualTo(first.get("code").asText());
        long project = first.get("id").asLong();

        long foreign = order(c, other, product, 5);
        attach(c, project, foreign).andExpect(status().isBadRequest());

        long order = order(c, client, product, 5);
        attach(c, project, order).andExpect(status().isOk());
        // The order moves to the second site: only one site per order.
        attach(c, second.get("id").asLong(), order).andExpect(status().isOk());
        assertThat(statement(c, project).get("lines").size()).isZero();
        assertThat(statement(c, second.get("id").asLong()).get("lines").size()).isEqualTo(1);
        assertThat(getJson("/api/projects/orders/" + order + "?companyId=" + c.companyId(), c).get("id").asLong())
                .isEqualTo(second.get("id").asLong());

        // A site with orders keeps its client.
        send(put("/api/projects"), c, """
                {"id":%d,"companyId":%s,"clientId":%d,"name":"Escola de Boane","active":true}"""
                .formatted(second.get("id").asLong(), c.companyId(), other)).andExpect(status().isBadRequest());

        // Closing the first site: it accepts no more orders.
        json(send(put("/api/projects"), c, """
                {"id":%d,"companyId":%s,"clientId":%d,"name":"Armazém da Matola","active":false}"""
                .formatted(project, c.companyId(), client)));
        attach(c, project, order(c, client, product, 5)).andExpect(status().isBadRequest());

        // Blank name is refused at the boundary.
        send(put("/api/projects"), c, """
                {"companyId":%s,"clientId":%d,"name":"  ","active":true}""".formatted(c.companyId(), client))
                .andExpect(status().isBadRequest());
    }

    private JsonNode project(Ctx c, long client, String name) throws Exception {
        return json(send(put("/api/projects"), c, """
                {"companyId":%s,"clientId":%d,"name":"%s","address":"Maputo","contact":"Eng. Sitoe","active":true}"""
                .formatted(c.companyId(), client, name)));
    }

    private ResultActions attach(Ctx c, long project, long order) throws Exception {
        return send(put("/api/projects/" + project + "/orders/" + order + "?companyId=" + c.companyId()), c, "{}");
    }

    private JsonNode statement(Ctx c, long project) throws Exception {
        return getJson("/api/projects/" + project + "/statement?companyId=" + c.companyId(), c);
    }

    private JsonNode projectInList(Ctx c, long client, long project) throws Exception {
        for (JsonNode p : getJson("/api/projects?companyId=" + c.companyId() + "&clientId=" + client, c)) {
            if (p.get("id").asLong() == project) return p;
        }
        throw new AssertionError("Project " + project + " not listed");
    }

    private long client(Ctx c) throws Exception {
        String nuit = String.valueOf(ThreadLocalRandom.current().nextInt(100_000_000, 999_999_999));
        return json(send(post("/api/comercial/clients"), c, """
                {"name":"Construtora %s","taxId":"%s","email":"obra%s@exemplo.co.mz","address":"Matola","paymentTermsDays":30}"""
                .formatted(nuit, nuit, nuit))).get("id").asLong();
    }

    private long product(Ctx c) throws Exception {
        long id = json(send(post("/api/comercial/products"), c, """
                {"sku":"OB-%s","name":"Bloco 15 (teste obra)","unitPrice":45,"purchasePrice":30,"minStock":0,"unitsPerBox":1,
                 "saleType":"UNIT","stockTracked":true}""".formatted(UUID.randomUUID().toString().substring(0, 8)))).get("id").asLong();
        send(post("/api/inventory/movements"), c, """
                {"productId":%d,"warehouseId":%d,"quantity":1000,"movementType":"ENTRY"}""".formatted(id, c.warehouseId()))
                .andExpect(status().isOk());
        return id;
    }

    private long order(Ctx c, long client, long product, int quantity) throws Exception {
        return json(send(post("/api/comercial/orders"), c, """
                {"clientId":%d,"companyId":%s,"warehouseId":%d,"lines":[{"productId":%d,"quantity":%d,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(client, c.companyId(), c.warehouseId(), product, quantity))).get("id").asLong();
    }

    private BigDecimal stock(Ctx c, long productId) throws Exception {
        for (JsonNode s : getJson("/api/inventory/stocks?companyId=" + c.companyId() + "&warehouseId=" + c.warehouseId(), c)) {
            if (s.path("productId").asLong() == productId) return new BigDecimal(s.get("quantity").asText());
        }
        return BigDecimal.ZERO;
    }

    private static BigDecimal money(JsonNode node, String field) {
        return new BigDecimal(node.get(field).asText());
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
        return mockMvc.perform(auth(req, c).contentType(MediaType.APPLICATION_JSON).content(body.isEmpty() ? "{}" : body));
    }

    private JsonNode read(String body) {
        try {
            return om.readTree(body);
        } catch (Exception e) {
            throw new IllegalStateException(body, e);
        }
    }
}
