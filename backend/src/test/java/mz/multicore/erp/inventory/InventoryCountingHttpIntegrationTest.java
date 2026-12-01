package mz.multicore.erp.inventory;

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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Harness ICF-16 and ICF-17 (docs/INVENTARIO_CONTAGEM_FISICA_SPEC.md §5.4, §5.5) over HTTP: employees count,
 * management opens, closes, cancels and prints; the close preview is management only.
 * Seeded users: joao=MANAGER (PT), maria=EMPLOYEE (PT). Password "password".
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:inventory-counting-http;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventoryCountingHttpIntegrationTest {

    private static final String BASE = "/api/inventory/physical-counting";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Session(String token, String companyId) {}

    @Test
    void icf16_employeeCountsWithoutSystemFiguresButCannotManage() throws Exception {
        Session manager = login("joao", null);
        Session employee = login("maria", manager.companyId());
        long warehouseId = newWarehouse(manager);

        long draftId = json(send(post(BASE), manager, newSession(warehouseId))).get("id").asLong();
        send(post(BASE), employee, newSession(warehouseId)).andExpect(status().isForbidden());
        mockMvc.perform(auth(get(BASE + "/" + draftId), employee)).andExpect(status().isBadRequest());
        assertThat(ids(getJson(BASE, employee))).doesNotContain(draftId);

        send(post(BASE + "/" + draftId + "/start"), employee, "").andExpect(status().isForbidden());
        JsonNode started = json(send(post(BASE + "/" + draftId + "/start"), manager, ""));
        assertThat(started.get("status").asText()).isEqualTo("IN_PROGRESS");

        assertThat(ids(getJson(BASE, employee))).contains(draftId);
        JsonNode seen = getJson(BASE + "/" + draftId, employee);
        JsonNode item = seen.get("items").get(0);
        JsonNode counted = json(send(post(BASE + "/" + draftId + "/count"), employee,
                "{\"itemId\":%d,\"countedQuantity\":3,\"incrementMode\":false}".formatted(item.get("id").asLong())));
        JsonNode countedItem = byId(counted, item.get("id").asLong());
        assertThat(countedItem.get("counted").asBoolean()).isTrue();
        assertThat(countedItem.get("expectedQuantity").isNull()).as("quem conta não vê o esperado").isTrue();
        assertThat(countedItem.get("difference").isNull()).as("quem conta não vê a diferença").isTrue();

        mockMvc.perform(auth(get(BASE + "/" + draftId + "/close-preview"), employee)).andExpect(status().isForbidden());
        send(post(BASE + "/" + draftId + "/close"), employee, "").andExpect(status().isForbidden());
        send(post(BASE + "/" + draftId + "/cancel"), employee, "").andExpect(status().isForbidden());
        mockMvc.perform(auth(get(BASE + "/" + draftId + "/pdf"), employee)).andExpect(status().isForbidden());

        JsonNode managerView = byId(getJson(BASE + "/" + draftId, manager), item.get("id").asLong());
        assertThat(managerView.get("expectedQuantity").isNull()).isFalse();
        json(send(post(BASE + "/" + draftId + "/cancel"), manager, ""));
    }

    @Test
    void icf16_countsOnlyWhileTheSessionIsCounting() throws Exception {
        Session manager = login("joao", null);
        long sessionId = json(send(post(BASE), manager, newSession(newWarehouse(manager)))).get("id").asLong();
        long itemId = getJson(BASE + "/" + sessionId, manager).get("items").get(0).get("id").asLong();
        String count = "{\"itemId\":%d,\"countedQuantity\":1,\"incrementMode\":false}".formatted(itemId);

        send(post(BASE + "/" + sessionId + "/count"), manager, count).andExpect(status().isBadRequest());
        json(send(post(BASE + "/" + sessionId + "/start"), manager, ""));
        json(send(post(BASE + "/" + sessionId + "/count"), manager, count));
        json(send(post(BASE + "/" + sessionId + "/cancel"), manager, ""));
        send(post(BASE + "/" + sessionId + "/count"), manager, count).andExpect(status().isBadRequest());
    }

    @Test
    void icf17_previewMatchesTheCloseAndCloseWithoutCountsIsRefused() throws Exception {
        Session manager = login("joao", null);
        long sessionId = json(send(post(BASE), manager, newSession(newWarehouse(manager)))).get("id").asLong();
        json(send(post(BASE + "/" + sessionId + "/start"), manager, ""));

        send(post(BASE + "/" + sessionId + "/close"), manager, "").andExpect(status().isBadRequest());

        long itemId = getJson(BASE + "/" + sessionId, manager).get("items").get(0).get("id").asLong();
        json(send(post(BASE + "/" + sessionId + "/count"), manager,
                "{\"itemId\":%d,\"countedQuantity\":7,\"incrementMode\":false}".formatted(itemId)));

        JsonNode preview = getJson(BASE + "/" + sessionId + "/close-preview", manager);
        assertThat(preview.get("countedLines").asInt()).isEqualTo(1);
        JsonNode closed = json(send(post(BASE + "/" + sessionId + "/close"), manager, ""));
        assertThat(closed.get("status").asText()).isEqualTo("CLOSED");
        assertThat(closed.get("netFinancialImpact").decimalValue())
                .isEqualByComparingTo(preview.get("netValue").decimalValue());
    }

    // --- scenario ---

    private long newWarehouse(Session manager) throws Exception {
        String code = "INV" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String body = """
                {"name":"Armazém %s","warehouseNumber":"%s","capacity":100,"location":"Maputo",
                 "companyId":%s,"allowsSales":true}""".formatted(code, code, manager.companyId());
        return json(send(post("/api/inventory/warehouses"), manager, body)).get("id").asLong();
    }

    private static String newSession(long warehouseId) {
        return "{\"description\":\"Inventário HTTP\",\"blindCounting\":false,\"warehouseId\":%d}".formatted(warehouseId);
    }

    private static java.util.List<Long> ids(JsonNode sessions) {
        java.util.List<Long> ids = new java.util.ArrayList<>();
        sessions.forEach(s -> ids.add(s.get("id").asLong()));
        return ids;
    }

    private static JsonNode byId(JsonNode session, long itemId) {
        for (JsonNode item : session.get("items")) {
            if (item.get("id").asLong() == itemId) return item;
        }
        throw new AssertionError("Linha " + itemId + " não encontrada");
    }

    // --- HTTP ---

    private Session login(String username, String companyId) throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String active = companyId != null ? companyId : login.get("companies").get(0).get("id").asText();
        return new Session(login.get("token").asText(), active);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return read(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, Session s) {
        return req.header("Authorization", "Bearer " + s.token()).header("X-Company-Id", s.companyId());
    }

    private JsonNode getJson(String path, Session s) throws Exception {
        return read(mockMvc.perform(auth(get(path), s)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString());
    }

    private ResultActions send(MockHttpServletRequestBuilder req, Session s, String body) throws Exception {
        return mockMvc.perform(auth(req, s).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode read(String body) {
        try {
            return om.readTree(body);
        } catch (Exception e) {
            throw new IllegalStateException(body, e);
        }
    }
}
