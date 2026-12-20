package mz.multicore.erp.modules.comercial;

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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * EN-10 (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.4): schedule, delivery, non-delivery, on-site return and
 * warehouse reception over HTTP, with management roles and always in the active company.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:delivery-schedule-http;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeliveryScheduleHttpIntegrationTest {

    private static final String BASE = "/api/comercial/delivery-guides";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Ctx(String token, String companyId) {}

    @Test
    void en10_agendaEntregaDevolucaoERecepcaoPeloHttp() throws Exception {
        Ctx manager = login("joao", null);
        Ctx admin = login("ana", manager.companyId());
        long warehouseId = getJson("/api/inventory/warehouses/sales?companyId=" + manager.companyId(), admin)
                .get(0).get("id").asLong();
        long productId = createStockedProduct(admin, warehouseId);
        long vehicleId = createVehicle(admin);
        JsonNode guide = approvedGuide(admin, warehouseId, productId);
        long guideId = guide.get("id").asLong();
        long lineId = guide.get("lines").get(0).get("id").asLong();
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        // Scheduling: a past day is refused; a scheduled one appears in tomorrow's schedule (default) for the truck.
        send(post(BASE + "/" + guideId + "/schedule"), manager, schedule(LocalDate.now().minusDays(1), vehicleId))
                .andExpect(status().isBadRequest());
        JsonNode scheduled = json(send(post(BASE + "/" + guideId + "/schedule"), manager, schedule(tomorrow, vehicleId)));
        assertThat(scheduled.get("deliveryStatus").asText()).isEqualTo("SCHEDULED");
        assertThat(agendaHas(getJson(BASE + "/agenda", manager), guideId)).isTrue();
        assertThat(agendaHas(getJson(BASE + "/agenda?day=" + tomorrow + "&vehicleId=" + vehicleId, manager), guideId))
                .isTrue();
        assertThat(agendaHas(getJson(BASE + "/agenda?day=" + tomorrow.plusDays(1), manager), guideId)).isFalse();

        // Não entregue exige motivo; reagendar volta a Agendada.
        send(post(BASE + "/" + guideId + "/not-delivered"), manager, "{\"reason\":\" \"}")
                .andExpect(status().isBadRequest());
        JsonNode notDelivered = json(send(post(BASE + "/" + guideId + "/not-delivered"), manager,
                "{\"reason\":\"Obra fechada\"}"));
        assertThat(notDelivered.get("deliveryStatus").asText()).isEqualTo("NOT_DELIVERED");
        assertThat(json(send(post(BASE + "/" + guideId + "/schedule"), manager, schedule(tomorrow, vehicleId)))
                .get("deliveryStatus").asText()).isEqualTo("SCHEDULED");

        // Proof of delivery: 204 before; name is required; afterwards it becomes Entregue with who received it.
        mockMvc.perform(auth(get(BASE + "/" + guideId + "/proof"), manager)).andExpect(status().isNoContent());
        send(post(BASE + "/" + guideId + "/deliver"), manager, "{\"receiverName\":\"\"}")
                .andExpect(status().isBadRequest());
        JsonNode proof = json(send(post(BASE + "/" + guideId + "/deliver"), manager,
                "{\"receiverName\":\"Carlos Mondlane\",\"receiverDocument\":\"110100123456B\"}"));
        assertThat(proof.get("deliveryStatus").asText()).isEqualTo("DELIVERED");
        assertThat(getJson(BASE + "/" + guideId + "/proof", manager).get("receiverName").asText())
                .isEqualTo("Carlos Mondlane");

        // On-site return: starts on its way without touching stock; management cancels with a reason and records another.
        BigDecimal afterApproval = stock(admin, productId, warehouseId);
        JsonNode firstReturn = json(send(post(BASE + "/" + guideId + "/site-returns"), manager, siteReturn(lineId, "2")));
        assertThat(firstReturn.get("status").asText()).isEqualTo("PENDING_RECEIPT");
        assertThat(stock(admin, productId, warehouseId)).isEqualByComparingTo(afterApproval);
        long firstId = firstReturn.get("id").asLong();
        send(post(BASE + "/site-returns/" + firstId + "/cancel"), manager, "{}").andExpect(status().isBadRequest());
        assertThat(json(send(post(BASE + "/site-returns/" + firstId + "/cancel"), manager,
                "{\"reason\":\"Quantidade errada\"}")).get("status").asText()).isEqualTo("CANCELLED");
        long returnId = json(send(post(BASE + "/" + guideId + "/site-returns"), manager, siteReturn(lineId, "3")))
                .get("id").asLong();
        JsonNode guideReturns = getJson(BASE + "/" + guideId + "/site-returns", manager);
        assertThat(guideReturns).hasSize(2);
        assertThat(guideReturns.get(0).get("id").asLong()).isEqualTo(returnId);

        // Roles: whoever is not in management does not reach the guide routes.
        Ctx employee = login("maria", manager.companyId());
        mockMvc.perform(auth(get(BASE + "/agenda"), employee)).andExpect(status().isForbidden());
        send(post(BASE + "/site-returns/" + returnId + "/receive"), employee, "{}").andExpect(status().isForbidden());
        send(post(BASE + "/" + guideId + "/schedule"), employee, schedule(tomorrow, vehicleId))
                .andExpect(status().isForbidden());

        // Active company: the guide and the return of another company are not found.
        String otherCompany = otherCompanyOf("ana", manager.companyId());
        if (otherCompany != null) {
            Ctx elsewhere = login("ana", otherCompany);
            mockMvc.perform(auth(get(BASE + "/" + guideId + "/site-returns"), elsewhere))
                    .andExpect(status().isBadRequest());
            send(post(BASE + "/site-returns/" + returnId + "/receive"), elsewhere, "{}")
                    .andExpect(status().isBadRequest());
            assertThat(agendaHas(getJson(BASE + "/agenda?day=" + tomorrow, elsewhere), guideId)).isFalse();
        }

        // Reception at the warehouse by management: stock comes back; receiving twice is refused.
        JsonNode received = json(send(post(BASE + "/site-returns/" + returnId + "/receive"), manager, "{}"));
        assertThat(received.get("status").asText()).isEqualTo("RECEIVED");
        assertThat(received.get("receivedBy").asText()).isEqualTo("joao");
        assertThat(stock(admin, productId, warehouseId)).isEqualByComparingTo(afterApproval.add(new BigDecimal("3")));
        send(post(BASE + "/site-returns/" + returnId + "/receive"), manager, "{}").andExpect(status().isBadRequest());

        // Management bell: guide still to be invoiced, so this return has no credit note notice.
        JsonNode issues = getJson(BASE + "/site-returns/credit-note-issues", manager);
        assertThat(issues.isArray()).isTrue();
        issues.forEach(i -> assertThat(i.get("id").asLong()).isNotEqualTo(returnId));
    }

    private static boolean agendaHas(JsonNode agenda, long guideId) {
        for (JsonNode vehicle : agenda.path("vehicles")) {
            for (JsonNode id : vehicle.findValues("guideId")) {
                if (id.asLong() == guideId) return true;
            }
        }
        return false;
    }

    private static String schedule(LocalDate day, long vehicleId) {
        return "{\"scheduledDate\":\"" + day + "\",\"scheduledPeriod\":\"MORNING\",\"vehicleId\":" + vehicleId + "}";
    }

    private static String siteReturn(long lineId, String quantity) {
        return "{\"reason\":\"Sobrou na obra\",\"lines\":[{\"guideLineId\":" + lineId + ",\"quantity\":" + quantity + "}]}";
    }

    private long createStockedProduct(Ctx c, long warehouseId) throws Exception {
        long productId = json(send(post("/api/comercial/products"), c, """
                {"sku":"EN10-%s","name":"Cimento 42.5 (teste entregas)","unitPrice":500,"purchasePrice":400,"minStock":0,
                 "unitsPerBox":1,"saleType":"UNIT","stockTracked":true}""".formatted(shortId()))).get("id").asLong();
        send(post("/api/inventory/movements"), c, """
                {"productId":%d,"warehouseId":%d,"quantity":50,"movementType":"ENTRY"}""".formatted(productId, warehouseId))
                .andExpect(status().isOk());
        return productId;
    }

    private long createVehicle(Ctx c) throws Exception {
        return json(send(post("/api/fleet/vehicles"), c, """
                {"licensePlate":"EN-%s","make":"Isuzu","model":"NPR","manufacturingYear":2020,"fuelType":"DIESEL",
                 "initialOdometerKm":1000}""".formatted(shortId().substring(0, 6)))).get("id").asLong();
    }

    private JsonNode approvedGuide(Ctx c, long warehouseId, long productId) throws Exception {
        String nuit = String.valueOf(400000000 + Math.floorMod(UUID.randomUUID().hashCode(), 99999999));
        long clientId = json(send(post("/api/comercial/clients"), c, """
                {"name":"Construtora %s","taxId":"%s","email":"obra%s@exemplo.co.mz","address":"Matola","paymentTermsDays":30}"""
                .formatted(nuit, nuit, nuit))).get("id").asLong();
        var created = send(post(BASE + "/standalone"), c, """
                {"clientId":%d,"warehouseId":%d,"responsible":"Motorista Jaime","vehicle":"AAA-123-MC","lines":[{"productId":%d,"quantity":10}]}"""
                .formatted(clientId, warehouseId, productId)).andReturn().getResponse();
        String body = created.getContentAsString(StandardCharsets.UTF_8);
        assertThat(created.getStatus()).as(body).isEqualTo(201);
        long guideId = read(body).get("id").asLong();
        return json(send(post(BASE + "/" + guideId + "/approve"), c, "{}"));
    }

    private BigDecimal stock(Ctx c, long productId, long warehouseId) throws Exception {
        BigDecimal total = BigDecimal.ZERO;
        for (JsonNode s : getJson("/api/inventory/stocks?warehouseId=" + warehouseId, c)) {
            if (s.get("productId").asLong() == productId) total = total.add(new BigDecimal(s.get("quantity").asText()));
        }
        return total;
    }

    private Ctx login(String username, String companyId) throws Exception {
        JsonNode login = loginJson(username);
        String company = companyId != null ? companyId : login.get("companies").get(0).get("id").asText();
        return new Ctx(login.get("token").asText(), company);
    }

    private String otherCompanyOf(String username, String companyId) throws Exception {
        for (JsonNode company : loginJson(username).get("companies")) {
            if (!companyId.equals(company.get("id").asText())) return company.get("id").asText();
        }
        return null;
    }

    private JsonNode loginJson(String username) throws Exception {
        return read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    private JsonNode json(ResultActions result) throws Exception {
        var response = result.andReturn().getResponse();
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).as(body).isEqualTo(200);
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
