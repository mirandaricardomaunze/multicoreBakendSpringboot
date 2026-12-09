package mz.multicore.erp.modules.pickup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP helpers shared by the provisional pickup slip tests ({@code docs/LEVANTAMENTO_CONTINGENCIA_HARNESS.md}):
 * login, a paid invoice with its pickup account, synchronising a slip and reading balances/incidents.
 */
final class PickupContingencyFixture {

    record Ctx(String token, String companyId, long warehouseId, long clientId) {}

    record Account(long id, long lineId, long productId) {}

    private final MockMvc mockMvc;
    private final ObjectMapper om;

    PickupContingencyFixture(MockMvc mockMvc, ObjectMapper om) {
        this.mockMvc = mockMvc;
        this.om = om;
    }

    static String provisionalKey() {
        return "CONT-LV-20261128-101500-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
    }

    JsonNode reviewIncident(Ctx c, String key) throws Exception {
        for (JsonNode incident : getJson("/api/pickups/incidents/review-needed?companyId=" + c.companyId(), c)) {
            if (key.equals(incident.get("requestKey").asText())) return incident;
        }
        return null;
    }

    ResultActions sync(Ctx c, Account account, String qty, String key, LocalDateTime offlineAt, String offlineBy)
            throws Exception {
        StringBuilder extra = new StringBuilder();
        if (key != null) extra.append(",\"requestKey\":\"").append(key).append('"');
        if (offlineAt != null) extra.append(",\"offlineIssuedAt\":\"").append(offlineAt).append('"');
        if (offlineBy != null) extra.append(",\"offlineIssuedBy\":\"").append(offlineBy).append('"');
        return send(post("/api/pickups/slips"), c, """
                {"companyId":%s,"accountId":%d,"collectorName":"João Motorista","vehiclePlate":"abc-123-mp"%s,
                 "lines":[{"invoiceLineId":%d,"quantity":%s}]}"""
                .formatted(c.companyId(), account.id(), extra, account.lineId(), qty));
    }

    Account paidAccount(Ctx c, String productName, int quantity) throws Exception {
        long productId = read(send(post("/api/comercial/products"), c, """
                {"sku":"LC2-%s","name":"%s","unitPrice":650,"purchasePrice":1,"minStock":0,"unitsPerBox":1,
                 "saleType":"UNIT","stockTracked":true}""".formatted(UUID.randomUUID().toString().substring(0, 8), productName))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        long invoiceId = paidInvoice(c, productId, quantity);
        JsonNode account = read(send(post("/api/pickups/accounts"), c, """
                {"companyId":%s,"invoiceId":%d}""".formatted(c.companyId(), invoiceId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        return new Account(account.get("summary").get("id").asLong(),
                account.get("lines").get(0).get("invoiceLineId").asLong(), productId);
    }

    /** Puts the quantity in stock and invoices it to the context's named client; returns the invoice id. */
    long paidInvoice(Ctx c, long productId, int quantity) throws Exception {
        send(post("/api/inventory/movements"), c, """
                {"productId":%d,"warehouseId":%d,"quantity":%d,"movementType":"ENTRY"}"""
                .formatted(productId, c.warehouseId(), quantity)).andExpect(status().isOk());
        return read(send(post("/api/comercial/invoices"), c, """
                {"clientId":%d,"companyId":%s,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":%d,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(c.clientId(), c.companyId(), c.warehouseId(), productId, quantity))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    BigDecimal balance(Ctx c, long accountId) throws Exception {
        JsonNode detail = getJson("/api/pickups/accounts/" + accountId + "?companyId=" + c.companyId(), c);
        return new BigDecimal(detail.get("lines").get(0).get("balance").asText());
    }

    Ctx context() throws Exception {
        return context("ana");
    }

    /** Another user working in the same company as {@code base}. */
    Ctx as(String username, Ctx base) throws Exception {
        return new Ctx(token(username), base.companyId(), base.warehouseId(), base.clientId());
    }

    private String token(String username) throws Exception {
        return read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    /** Logs in and picks the first company with a sales warehouse and a named client. */
    Ctx context(String username) throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String token = login.get("token").asText();
        for (JsonNode company : login.get("companies")) {
            String companyId = company.get("id").asText();
            Ctx probe = new Ctx(token, companyId, 0, 0);
            JsonNode warehouses = getJson("/api/inventory/warehouses/sales?companyId=" + companyId, probe);
            Long namedClient = null;
            for (JsonNode client : getJson("/api/comercial/clients", probe)) {
                if (!"000000000".equals(client.path("taxId").asText())) { namedClient = client.get("id").asLong(); break; }
            }
            if (warehouses.isEmpty() || namedClient == null) continue;
            return new Ctx(token, companyId, warehouses.get(0).get("id").asLong(), namedClient);
        }
        throw new IllegalStateException("No company with a sales warehouse and a named client in the seed.");
    }

    MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, Ctx c) {
        return req.header("Authorization", "Bearer " + c.token()).header("X-Company-Id", c.companyId());
    }

    JsonNode getJson(String path, Ctx c) throws Exception {
        return read(mockMvc.perform(auth(get(path), c)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    ResultActions send(MockHttpServletRequestBuilder req, Ctx c, String json) throws Exception {
        return mockMvc.perform(auth(req, c).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    JsonNode read(String body) {
        try {
            return om.readTree(body);
        } catch (Exception e) {
            throw new IllegalStateException(body, e);
        }
    }
}
