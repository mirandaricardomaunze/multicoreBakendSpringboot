package mz.multicore.erp.modules.pickup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.pickup.repository.MaterialPickupRepository;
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
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Server side of the provisional pickup slip printed without connection
 * ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3, harness {@code LEVANTAMENTO_CONTINGENCIA_HARNESS.md}).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pickupContingencySync;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PickupContingencySyncTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private MaterialPickupRepository pickupRepository;

    private record Ctx(String token, String companyId, long warehouseId, long clientId) {}

    private record Account(long id, long lineId) {}

    /** LC2-05: a synchronised provisional slip becomes a normal LV slip keeping its key and real offline time. */
    @Test
    void lc205_syncedProvisionalSlipBecomesNormalLvKeepingKeyAndOfflineTime() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Cimento (teste sincronização)", 50);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusHours(2).truncatedTo(ChronoUnit.SECONDS);

        JsonNode slip = read(sync(c, account, "12", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(slip.get("number").asText()).as("normal LV series").startsWith("LV-");
        assertThat(slip.get("status").asText()).isEqualTo("ISSUED");
        assertThat(slip.get("requestKey").asText()).isEqualTo(key);
        assertThat(LocalDateTime.parse(slip.get("offlineIssuedAt").asText())).isEqualTo(offlineAt);
        assertThat(slip.get("offlineIssuedBy").asText()).isEqualTo("fiel.estaleiro");
        assertThat(balance(c, account)).isEqualByComparingTo("38");
    }

    /** LC2-05: sending the same key again (lost answer, second desktop) returns the same slip, never a second one. */
    @Test
    void lc205_resendingTheSameKeyReturnsTheSameSlipWithoutDuplicating() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Varão 12mm (teste sincronização)", 30);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusMinutes(30).truncatedTo(ChronoUnit.SECONDS);

        JsonNode first = read(sync(c, account, "10", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode again = read(sync(c, account, "10", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(again.get("id").asLong()).isEqualTo(first.get("id").asLong());
        assertThat(again.get("number").asText()).isEqualTo(first.get("number").asText());
        assertThat(balance(c, account)).as("only one slip counted").isEqualByComparingTo("20");
        long withKey = pickupRepository.findAll().stream().filter(p -> key.equals(p.getRequestKey())).count();
        assertThat(withKey).isEqualTo(1);
    }

    /** LC2-05: offline fields only make sense together with the provisional key, time and issuer. */
    @Test
    void lc205_offlineFieldsWithoutKeyAreRejected() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Bloco 15 (teste sincronização)", 20);
        sync(c, account, "5", null, LocalDateTime.now().minusMinutes(5), "fiel.estaleiro")
                .andExpect(status().isBadRequest());
        sync(c, account, "5", provisionalKey(), LocalDateTime.now().minusMinutes(5), null)
                .andExpect(status().isBadRequest());
        assertThat(balance(c, account)).isEqualByComparingTo("20");
    }

    /** LC2-05: an online slip keeps working and carries no offline data. */
    @Test
    void lc205_onlineSlipHasNoOfflineData() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Areia (teste sincronização)", 10);
        JsonNode slip = read(sync(c, account, "3", UUID.randomUUID().toString(), null, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(slip.get("offlineIssuedAt").isNull()).isTrue();
        assertThat(slip.get("offlineIssuedBy").isNull()).isTrue();
    }

    /** LC2-06: a provisional slip refused by a business rule becomes a "Para rever" incident and no LV slip. */
    @Test
    void lc206_refusedProvisionalSlipBecomesReviewIncidentWithoutIssuingLv() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Brita (teste incidente)", 10);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.SECONDS);

        String error = sync(c, account, "15", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(read(error).get("message").asText()).contains(key).contains("Para rever");
        assertThat(balance(c, account)).as("no LV slip issued").isEqualByComparingTo("10");
        assertThat(pickupRepository.findAll().stream().anyMatch(p -> key.equals(p.getRequestKey()))).isFalse();

        JsonNode incident = reviewIncident(c, key);
        assertThat(incident).as("incident for " + key).isNotNull();
        assertThat(incident.get("status").asText()).isEqualTo("REVIEW_NEEDED");
        assertThat(incident.get("statusLabel").asText()).isEqualTo("Para rever");
        assertThat(incident.get("accountId").asLong()).isEqualTo(account.id());
        assertThat(incident.get("invoiceNumber").asText()).isNotBlank();
        assertThat(incident.get("collectorName").asText()).isEqualTo("João Motorista");
        assertThat(incident.get("vehiclePlate").asText()).isEqualTo("ABC-123-MP");
        assertThat(LocalDateTime.parse(incident.get("offlineIssuedAt").asText())).isEqualTo(offlineAt);
        assertThat(incident.get("offlineIssuedBy").asText()).isEqualTo("fiel.estaleiro");
        assertThat(incident.get("reason").asText()).as("refusal reason kept").isNotBlank().doesNotContain("Para rever");
        assertThat(incident.get("lines")).hasSize(1);
        assertThat(incident.get("lines").get(0).get("invoiceLineId").asLong()).isEqualTo(account.lineId());
        assertThat(new BigDecimal(incident.get("lines").get(0).get("quantity").asText())).isEqualByComparingTo("15");
        assertThat(incident.get("lines").get(0).get("productName").asText()).isEqualTo("Brita (teste incidente)");
    }

    /** LC2-06: resending a refused key answers the same refusal and never creates a second incident. */
    @Test
    void lc206_resendingARefusedKeyDoesNotDuplicateTheIncident() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Tijolo (teste incidente)", 5);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusMinutes(20).truncatedTo(ChronoUnit.SECONDS);

        sync(c, account, "8", key, offlineAt, "fiel.estaleiro").andExpect(status().isBadRequest());
        String again = sync(c, account, "8", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(read(again).get("message").asText()).contains(key).contains("Para rever");
        long incidents = 0;
        for (JsonNode incident : getJson("/api/pickups/incidents/review-needed?companyId=" + c.companyId(), c)) {
            if (key.equals(incident.get("requestKey").asText())) incidents++;
        }
        assertThat(incidents).isEqualTo(1);
        assertThat(balance(c, account)).isEqualByComparingTo("5");
    }

    /** LC2-06: a completed account (everything already collected online) also sends the slip to review. */
    @Test
    void lc206_provisionalSlipOnCompletedAccountGoesToReview() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Telha (teste incidente)", 4);
        sync(c, account, "4", UUID.randomUUID().toString(), null, null).andExpect(status().isOk());
        String key = provisionalKey();

        sync(c, account, "2", key, LocalDateTime.now().minusMinutes(10).truncatedTo(ChronoUnit.SECONDS), "fiel.estaleiro")
                .andExpect(status().isBadRequest());

        JsonNode incident = reviewIncident(c, key);
        assertThat(incident).isNotNull();
        assertThat(incident.get("reason").asText()).contains("já foi levantado");
    }

    /** LC2-06: refusals of an online slip and incomplete offline data never create incidents. */
    @Test
    void lc206_onlineRefusalAndIncompleteOfflineDataCreateNoIncident() throws Exception {
        Ctx c = context();
        Account account = paidAccount(c, "Cal (teste incidente)", 3);
        String onlineKey = UUID.randomUUID().toString();
        sync(c, account, "9", onlineKey, null, null).andExpect(status().isBadRequest());
        String incompleteKey = provisionalKey();
        sync(c, account, "9", incompleteKey, LocalDateTime.now().minusMinutes(5), null).andExpect(status().isBadRequest());

        assertThat(reviewIncident(c, onlineKey)).isNull();
        assertThat(reviewIncident(c, incompleteKey)).isNull();
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private static String provisionalKey() {
        return "CONT-LV-20261128-101500-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
    }

    private JsonNode reviewIncident(Ctx c, String key) throws Exception {
        for (JsonNode incident : getJson("/api/pickups/incidents/review-needed?companyId=" + c.companyId(), c)) {
            if (key.equals(incident.get("requestKey").asText())) return incident;
        }
        return null;
    }

    private ResultActions sync(Ctx c, Account account, String qty, String key, LocalDateTime offlineAt, String offlineBy)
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

    private Account paidAccount(Ctx c, String productName, int quantity) throws Exception {
        long productId = read(send(post("/api/comercial/products"), c, """
                {"sku":"LC2-%s","name":"%s","unitPrice":650,"purchasePrice":1,"minStock":0,"unitsPerBox":1,
                 "saleType":"UNIT","stockTracked":true}""".formatted(UUID.randomUUID().toString().substring(0, 8), productName))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        send(post("/api/inventory/movements"), c, """
                {"productId":%d,"warehouseId":%d,"quantity":%d,"movementType":"ENTRY"}"""
                .formatted(productId, c.warehouseId(), quantity)).andExpect(status().isOk());
        long invoiceId = read(send(post("/api/comercial/invoices"), c, """
                {"clientId":%d,"companyId":%s,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":%d,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(c.clientId(), c.companyId(), c.warehouseId(), productId, quantity))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        JsonNode account = read(send(post("/api/pickups/accounts"), c, """
                {"companyId":%s,"invoiceId":%d}""".formatted(c.companyId(), invoiceId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        return new Account(account.get("summary").get("id").asLong(), account.get("lines").get(0).get("invoiceLineId").asLong());
    }

    private BigDecimal balance(Ctx c, Account account) throws Exception {
        JsonNode detail = getJson("/api/pickups/accounts/" + account.id() + "?companyId=" + c.companyId(), c);
        return new BigDecimal(detail.get("lines").get(0).get("balance").asText());
    }

    private Ctx context() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"password\"}"))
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

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, Ctx c) {
        return req.header("Authorization", "Bearer " + c.token()).header("X-Company-Id", c.companyId());
    }

    private JsonNode getJson(String path, Ctx c) throws Exception {
        return read(mockMvc.perform(auth(get(path), c)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private ResultActions send(MockHttpServletRequestBuilder req, Ctx c, String json) throws Exception {
        return mockMvc.perform(auth(req, c).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private JsonNode read(String body) {
        try {
            return om.readTree(body);
        } catch (Exception e) {
            throw new IllegalStateException(body, e);
        }
    }
}
